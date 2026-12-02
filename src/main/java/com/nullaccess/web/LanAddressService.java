package com.nullaccess.web;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LanAddressService {

    private LanAddressService() {
    }

    public static List<Map<String, String>> addresses(int port) {
        List<Map<String, String>> result = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) continue;
                Enumeration<InetAddress> inetAddresses = iface.getInetAddresses();
                while (inetAddresses.hasMoreElements()) {
                    InetAddress address = inetAddresses.nextElement();
                    if (!(address instanceof Inet4Address) || address.isLoopbackAddress()) continue;
                    if (!address.isSiteLocalAddress() && !address.isLinkLocalAddress()) continue;
                    Map<String, String> row = new LinkedHashMap<>();
                    row.put("interface", iface.getDisplayName());
                    row.put("address", address.getHostAddress());
                    row.put("url", "http://" + address.getHostAddress() + ":" + port);
                    result.add(row);
                }
            }
        } catch (Exception ignored) {
            // Fall through to localhost below.
        }
        result.sort(Comparator.comparing((Map<String, String> m) -> m.get("address")));
        Map<String, String> localhost = new LinkedHashMap<>();
        localhost.put("interface", "loopback");
        localhost.put("address", "127.0.0.1");
        localhost.put("url", "http://localhost:" + port);
        result.add(localhost);
        return result;
    }
}
