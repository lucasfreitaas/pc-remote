package com.lucas.pcremote;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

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

    private final PinStore pins;
    private final Activity activity;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    RemoteAuthFilter(PinStore pins, Activity activity) {
        this.pins = pins;
        this.activity = activity;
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

        if (!pins.isSet()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "PIN ainda não definido. Abra o ícone do controle na bandeja do PC e escolha um PIN.");
            return;
        }

        Attempts a = attempts.computeIfAbsent(ip, k -> new Attempts());
        synchronized (a) {
            if (Instant.now().isBefore(a.lockedUntil)) {
                response.sendError(429, "Muitas tentativas. Aguarde 1 minuto.");
                return;
            }
            if (!pins.matches(request.getHeader("X-Pin"))) {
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
        activity.record(ip);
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
