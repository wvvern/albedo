package dev.albedo.core.config;

import java.util.Locale;
import java.util.Objects;

public final class ServerRule {
    private final String server;
    private final String profile;

    public ServerRule(String server, String profile) {
        this.server = host(server);
        this.profile = profile;
    }

    public String server() { return server; }

    public String profile() { return profile; }

    public ServerRule withProfile(String name) {
        return new ServerRule(server, name);
    }

    boolean matches(String host, boolean ipAddress) {
        return host.equals(server) || !ipAddress && host.endsWith("." + server);
    }

    static boolean isIpAddress(String host) {
        if (host.indexOf(':') >= 0) return true;
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            if (c != '.' && (c < '0' || c > '9')) return false;
        }
        return true;
    }

    public static String host(String address) {
        if (address == null) return "";
        String h = address.trim().toLowerCase(Locale.ROOT);
        if (h.startsWith("[")) {
            int end = h.indexOf(']');
            return end < 0 ? h.substring(1) : h.substring(1, end);
        }
        int colon = h.lastIndexOf(':');
        if (colon >= 0 && h.indexOf(':') == colon) h = h.substring(0, colon); // an IPv6 address has more than one colon
        while (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        return h;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ServerRule)) return false;
        ServerRule r = (ServerRule) o;
        return r.server.equals(server) && Objects.equals(r.profile, profile);
    }

    @Override
    public int hashCode() { return Objects.hash(server, profile); }
}
