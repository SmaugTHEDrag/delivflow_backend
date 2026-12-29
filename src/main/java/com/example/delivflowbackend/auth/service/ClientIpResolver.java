package com.example.delivflowbackend.auth.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Resolves the client IP address for rate limiting without trusting arbitrary
 * {@code X-Forwarded-For} headers. Forwarded headers are inspected only when
 * {@link HttpServletRequest#getRemoteAddr()} matches an explicitly configured
 * trusted proxy IP or CIDR range.
 */
@Component
public class ClientIpResolver {

    static final String UNKNOWN_ADDRESS = "unknown";
    private static final String X_FORWARDED_FOR = "X-Forwarded-For";
    private static final Pattern IPV4_PATTERN =
            Pattern.compile("^(?:\\d{1,3}\\.){3}\\d{1,3}$");
    private static final Pattern IPV6_PATTERN =
            Pattern.compile("^[0-9a-fA-F:.]+$");

    private final List<CidrRange> trustedProxies;

    public ClientIpResolver(@Value("${app.security.trusted-proxies:}") String trustedProxiesConfig) {
        this.trustedProxies = parseTrustedProxies(trustedProxiesConfig);
    }

    public String resolve(HttpServletRequest request) {
        if (request == null) {
            return UNKNOWN_ADDRESS;
        }
        String remoteAddr = normalizeIp(request.getRemoteAddr());
        if (remoteAddr == null) {
            return UNKNOWN_ADDRESS;
        }
        if (trustedProxies.isEmpty() || !isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }

        String forwardedFor = request.getHeader(X_FORWARDED_FOR);
        if (forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddr;
        }

        String[] hops = forwardedFor.split(",");
        for (int index = hops.length - 1; index >= 0; index--) {
            String candidate = normalizeIp(hops[index]);
            if (candidate == null) {
                return remoteAddr;
            }
            if (!isTrustedProxy(candidate)) {
                return candidate;
            }
        }
        return remoteAddr;
    }

    private boolean isTrustedProxy(String ip) {
        InetAddress address = parseNumericIp(ip);
        if (address == null) {
            return false;
        }
        for (CidrRange range : trustedProxies) {
            if (range.matches(address)) {
                return true;
            }
        }
        return false;
    }

    private static List<CidrRange> parseTrustedProxies(String config) {
        if (config == null || config.isBlank()) {
            return List.of();
        }
        List<CidrRange> ranges = new ArrayList<>();
        for (String rawEntry : config.split(",")) {
            String entry = rawEntry.trim();
            if (entry.isEmpty()) {
                continue;
            }
            CidrRange range = CidrRange.parse(entry);
            if (range != null) {
                ranges.add(range);
            }
        }
        return List.copyOf(ranges);
    }

    private static String normalizeIp(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length() > 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        int zoneIndex = trimmed.indexOf('%');
        if (zoneIndex > 0) {
            trimmed = trimmed.substring(0, zoneIndex);
        }
        InetAddress parsed = parseNumericIp(trimmed);
        return parsed == null ? null : parsed.getHostAddress();
    }

    private static InetAddress parseNumericIp(String candidate) {
        if (candidate == null || candidate.isBlank() || candidate.length() > 64) {
            return null;
        }
        boolean looksIpv4 = IPV4_PATTERN.matcher(candidate).matches();
        boolean looksIpv6 = !looksIpv4 && candidate.contains(":") && IPV6_PATTERN.matcher(candidate).matches();
        if (!looksIpv4 && !looksIpv6) {
            return null;
        }
        try {
            return InetAddress.getByName(candidate);
        } catch (UnknownHostException ex) {
            return null;
        }
    }

    private record CidrRange(byte[] networkBytes, int prefixLength) {

        static CidrRange parse(String spec) {
            String[] parts = spec.split("/", -1);
            if (parts.length > 2) {
                return null;
            }
            InetAddress address = parseNumericIp(parts[0].trim());
            if (address == null) {
                return null;
            }
            byte[] bytes = address.getAddress();
            int maxBits = bytes.length * 8;
            int prefix = maxBits;
            if (parts.length == 2) {
                try {
                    prefix = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException ex) {
                    return null;
                }
                if (prefix < 0 || prefix > maxBits) {
                    return null;
                }
            }
            return new CidrRange(bytes, prefix);
        }

        boolean matches(InetAddress candidate) {
            byte[] target = candidate.getAddress();
            if (target.length != networkBytes.length) {
                return false;
            }
            int fullBytes = prefixLength / 8;
            for (int index = 0; index < fullBytes; index++) {
                if (networkBytes[index] != target[index]) {
                    return false;
                }
            }
            int remainingBits = prefixLength % 8;
            if (remainingBits == 0) {
                return true;
            }
            int mask = 0xFF << (8 - remainingBits);
            return (networkBytes[fullBytes] & mask) == (target[fullBytes] & mask);
        }
    }
}
