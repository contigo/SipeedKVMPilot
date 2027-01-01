package io.github.contigo.kvmpilot;

import java.net.*;

final class Endpoint {
    static int port(String value, boolean http) {
        if (value.isEmpty()) return http ? 80 : 443;
        if (!value.matches("[0-9]{1,5}")) return -1;
        int n = Integer.parseInt(value);
        return n > 0 && n <= 65535 ? n : -1;
    }

    static boolean valid(String host) {
        if (host.contains(":") && host.matches("[0-9a-fA-F:]+")) {
            try { return InetAddress.getByName(host) instanceof Inet6Address; }
            catch (UnknownHostException ignored) { return false; }
        }
        if (host.isEmpty() || host.length() > 253) return false;
        String[] parts = host.split("[.]", -1);
        boolean ip = host.matches("[0-9.]+");
        if (ip && parts.length != 4) return false;
        for (String part : parts) {
            if (!part.matches("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?")) return false;
            if (ip && (part.length() > 3 || Integer.parseInt(part) > 255 ||
                    part.length() > 1 && part.startsWith("0"))) return false;
        }
        return true;
    }
}
