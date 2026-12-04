package com.lucas.pcremote;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Protege /api/**: só aceita IPs da rede local e exige o PIN no header X-Pin.
 * Depois de 5 PINs errados seguidos, o IP fica bloqueado por 1 minuto.
 */
@Component
class RemoteAuthFilter extends OncePerRequestFilter {

    private static final int MAX_FAILURES = 5;
    private static final long LOCK_SECONDS = 60;

    private static final class Attempts {
        int failures;
        Instant lockedUntil = Instant.EPOCH;
    }

    private final byte[] pin;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    RemoteAuthFilter(@Value("${remote.pin}") String pin) {
        if (pin == null || pin.isBlank() || "CHANGE_ME".equals(pin)) {
            throw new IllegalStateException(
                    "Defina o PIN em application.properties (remote.pin) ou na variável de ambiente REMOTE_PIN.");
        }
        this.pin = pin.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ip = request.getRemoteAddr();
        if (!isLocalNetwork(ip)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Apenas rede local.");
            return;
        }

        Attempts a = attempts.computeIfAbsent(ip, k -> new Attempts());
        synchronized (a) {
            if (Instant.now().isBefore(a.lockedUntil)) {
                response.sendError(429, "Muitas tentativas. Aguarde 1 minuto.");
                return;
            }
            String sent = request.getHeader("X-Pin");
            boolean valid = sent != null
                    && MessageDigest.isEqual(pin, sent.getBytes(StandardCharsets.UTF_8));
            if (!valid) {
                a.failures++;
                if (a.failures >= MAX_FAILURES) {
                    a.failures = 0;
                    a.lockedUntil = Instant.now().plusSeconds(LOCK_SECONDS);
                }
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "PIN inválido.");
                return;
            }
            a.failures = 0;
        }
        chain.doFilter(request, response);
    }

    private static boolean isLocalNetwork(String ip) {
        try {
            InetAddress addr = InetAddress.getByName(ip);
            return addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
