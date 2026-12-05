package com.lucas.pcremote;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Endereços da rede local pelos quais o celular consegue abrir o controle. */
final class NetworkInfo {

    private NetworkInfo() {
    }

    static List<String> urls(int port) {
        List<String> urls = new ArrayList<>();
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        urls.add("http://" + addr.getHostAddress() + ":" + port);
                    }
                }
            }
        } catch (Exception e) {
            // sem rede: devolve o que já achou
        }
        return urls;
    }
}
