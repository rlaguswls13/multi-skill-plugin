package com.msp.net.sockaddr;

/**
 * Pure Java 21 safe socket address parser supporting {@code host:port}, {@code ipv4:port},
 * {@code [ipv6]:port}, and optional default-port fallback.
 *
 * <p>Performs strict offline validation of RFC 1123 hostnames, IPv4 addresses, bracketed
 * IPv6 literals, and TCP/UDP port bounds ({@code 1..65535}) with zero DNS resolution.</p>
 */
public final class SocketAddressParser {

    private static final int MIN_PORT = 1;
    private static final int MAX_PORT = 65_535;
    private static final int MAX_HOSTNAME_LENGTH = 253;

    private SocketAddressParser() {
    }

    /**
     * Parses a socket address string that MUST include an explicit port
     * (e.g. {@code "api.example.com:443"}, {@code "192.168.1.1:8080"}, {@code "[2001:db8::1]:443"}).
     *
     * @throws IllegalArgumentException if the host or port is missing or invalid
     */
    public static ParsedSocketAddress parse(String input) {
        return parseInternal(input, -1);
    }

    /**
     * Parses a socket address string, falling back to {@code defaultPort} if no explicit port is provided.
     *
     * <p>Accepts {@code host}, {@code host:port}, {@code ipv4}, {@code ipv4:port},
     * {@code [ipv6]}, {@code [ipv6]:port}, and unbracketed {@code ipv6} (using {@code defaultPort}).</p>
     *
     * @throws IllegalArgumentException if {@code defaultPort} is out of {@code 1..65535} or the input is invalid
     */
    public static ParsedSocketAddress parse(String input, int defaultPort) {
        if (defaultPort < MIN_PORT || defaultPort > MAX_PORT) {
            throw new IllegalArgumentException("defaultPort must be within 1..65535: " + defaultPort);
        }
        return parseInternal(input, defaultPort);
    }

    /**
     * Returns {@code true} if {@code input} is a valid socket address with an explicit port.
     */
    public static boolean isValid(String input) {
        try {
            parse(input);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Returns {@code true} if {@code input} is a valid socket address using {@code defaultPort} when omitted.
     */
    public static boolean isValid(String input, int defaultPort) {
        try {
            parse(input, defaultPort);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static ParsedSocketAddress parseInternal(String input, int defaultPort) {
        if (input == null || input.isEmpty()) {
            throw new IllegalArgumentException("Socket address must not be null or empty");
        }
        for (int i = 0; i < input.length(); i++) {
            if (Character.isWhitespace(input.charAt(i))) {
                throw new IllegalArgumentException("Whitespace is not allowed in socket address: " + input);
            }
        }

        if (input.charAt(0) == '[') {
            return parseBracketedIpv6(input, defaultPort);
        }
        if (input.indexOf('[') >= 0 || input.indexOf(']') >= 0) {
            throw new IllegalArgumentException("Unexpected bracket in socket address: " + input);
        }

        int firstColon = input.indexOf(':');
        int lastColon = input.lastIndexOf(':');

        if (firstColon != lastColon) {
            // Multiple colons -> unbracketed IPv6 literal (only allowed when defaultPort is provided)
            if (defaultPort == -1) {
                throw new IllegalArgumentException(
                        "Unbracketed IPv6 address requires brackets with explicit port: " + input);
            }
            validateIpv6(input);
            return new ParsedSocketAddress(input, defaultPort, HostType.IPV6, false);
        }

        String hostPart;
        int port;
        boolean portExplicit;
        if (firstColon == -1) {
            if (defaultPort == -1) {
                throw new IllegalArgumentException("Missing port in socket address: " + input);
            }
            hostPart = input;
            port = defaultPort;
            portExplicit = false;
        } else {
            hostPart = input.substring(0, firstColon);
            String portPart = input.substring(firstColon + 1);
            if (hostPart.isEmpty()) {
                throw new IllegalArgumentException("Missing host in socket address: " + input);
            }
            port = parsePort(portPart);
            portExplicit = true;
        }

        HostType hostType = classifyAndValidateIpv4OrHostname(hostPart);
        return new ParsedSocketAddress(hostPart, port, hostType, portExplicit);
    }

    private static ParsedSocketAddress parseBracketedIpv6(String input, int defaultPort) {
        int closeBracket = input.indexOf(']');
        if (closeBracket <= 1) {
            throw new IllegalArgumentException("Malformed bracketed IPv6 address: " + input);
        }
        if (input.indexOf('[', 1) >= 0 || input.indexOf(']', closeBracket + 1) >= 0) {
            throw new IllegalArgumentException("Duplicate brackets in socket address: " + input);
        }
        String ipv6 = input.substring(1, closeBracket);
        validateIpv6(ipv6);

        if (closeBracket == input.length() - 1) {
            if (defaultPort == -1) {
                throw new IllegalArgumentException("Missing port after bracketed IPv6 address: " + input);
            }
            return new ParsedSocketAddress(ipv6, defaultPort, HostType.IPV6, false);
        }

        if (input.charAt(closeBracket + 1) != ':') {
            throw new IllegalArgumentException("Expected ':' after ']' in socket address: " + input);
        }
        int port = parsePort(input.substring(closeBracket + 2));
        return new ParsedSocketAddress(ipv6, port, HostType.IPV6, true);
    }

    private static HostType classifyAndValidateIpv4OrHostname(String host) {
        if (host.isEmpty() || host.length() > MAX_HOSTNAME_LENGTH) {
            throw new IllegalArgumentException("Invalid host length: " + host);
        }
        if (host.startsWith(".") || host.endsWith(".")) {
            throw new IllegalArgumentException("Host must not start or end with '.': " + host);
        }
        String[] labels = host.split("\\.", -1);

        boolean allLabelsDigits = true;
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63) {
                throw new IllegalArgumentException("Invalid host label in: " + host);
            }
            if (!isAllDigits(label)) {
                allLabelsDigits = false;
            }
        }

        if (allLabelsDigits) {
            if (labels.length == 4 && isValidIpv4Labels(labels)) {
                return HostType.IPV4;
            }
            throw new IllegalArgumentException("Invalid IPv4 address: " + host);
        }

        // RFC 1123 hostname validation (final label must not be all digits if multi-label)
        if (labels.length > 1 && isAllDigits(labels[labels.length - 1])) {
            throw new IllegalArgumentException("Hostname TLD must not be all numeric: " + host);
        }
        for (String label : labels) {
            if (label.charAt(0) == '-' || label.charAt(label.length() - 1) == '-') {
                throw new IllegalArgumentException("Hostname label must not start or end with '-': " + host);
            }
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                boolean ok = (c >= 'a' && c <= 'z')
                        || (c >= 'A' && c <= 'Z')
                        || (c >= '0' && c <= '9')
                        || c == '-';
                if (!ok) {
                    throw new IllegalArgumentException("Illegal character '" + c + "' in hostname: " + host);
                }
            }
        }
        return HostType.HOSTNAME;
    }

    private static boolean isAllDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return !s.isEmpty();
    }

    private static boolean isValidIpv4Labels(String[] labels) {
        if (labels.length != 4) {
            return false;
        }
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 3 || (label.length() > 1 && label.charAt(0) == '0')) {
                return false;
            }
            int value = 0;
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                if (c < '0' || c > '9') {
                    return false;
                }
                value = value * 10 + (c - '0');
            }
            if (value > 255) {
                return false;
            }
        }
        return true;
    }

    private static void validateIpv6(String ipv6) {
        if (ipv6.isEmpty() || ipv6.indexOf('%') >= 0) {
            throw new IllegalArgumentException("Invalid IPv6 literal: " + ipv6);
        }
        int doubleColon = ipv6.indexOf("::");
        if (doubleColon != -1 && ipv6.indexOf("::", doubleColon + 2) != -1) {
            throw new IllegalArgumentException("Multiple '::' in IPv6 literal: " + ipv6);
        }

        boolean hasCompression = doubleColon != -1;
        String leftPart;
        String rightPart;
        if (hasCompression) {
            leftPart = ipv6.substring(0, doubleColon);
            rightPart = ipv6.substring(doubleColon + 2);
            if (leftPart.startsWith(":") || leftPart.endsWith(":")
                    || rightPart.startsWith(":") || rightPart.endsWith(":")) {
                throw new IllegalArgumentException("Invalid colon placement in IPv6 literal: " + ipv6);
            }
        } else {
            if (ipv6.startsWith(":") || ipv6.endsWith(":")) {
                throw new IllegalArgumentException("Invalid colon placement in IPv6 literal: " + ipv6);
            }
            leftPart = ipv6;
            rightPart = "";
        }

        int leftCount = countAndValidateHextets(leftPart, !hasCompression, ipv6);
        int rightCount = hasCompression ? countAndValidateHextets(rightPart, true, ipv6) : 0;
        int total = leftCount + rightCount;

        if (hasCompression) {
            if (total >= 8) {
                throw new IllegalArgumentException("Too many groups with '::' in IPv6 literal: " + ipv6);
            }
        } else {
            if (total != 8) {
                throw new IllegalArgumentException("IPv6 literal must have 8 groups: " + ipv6);
            }
        }
    }

    private static int countAndValidateHextets(String part, boolean allowIpv4Tail, String full) {
        if (part.isEmpty()) {
            return 0;
        }
        String[] tokens = part.split(":", -1);
        int count = 0;
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.isEmpty()) {
                throw new IllegalArgumentException("Empty group in IPv6 literal: " + full);
            }
            if (token.indexOf('.') >= 0) {
                if (!allowIpv4Tail || i != tokens.length - 1 || !isValidIpv4Labels(token.split("\\.", -1))) {
                    throw new IllegalArgumentException("Invalid embedded IPv4 in IPv6 literal: " + full);
                }
                count += 2;
            } else {
                if (token.length() > 4) {
                    throw new IllegalArgumentException("Hextet too long in IPv6 literal: " + full);
                }
                for (int j = 0; j < token.length(); j++) {
                    if (Character.digit(token.charAt(j), 16) < 0) {
                        throw new IllegalArgumentException("Non-hex character in IPv6 literal: " + full);
                    }
                }
                count += 1;
            }
        }
        return count;
    }

    private static int parsePort(String portPart) {
        if (portPart.isEmpty() || portPart.length() > 5) {
            throw new IllegalArgumentException("Invalid port: " + portPart);
        }
        if (portPart.charAt(0) == '0') {
            throw new IllegalArgumentException("Port must not be zero or have leading zeros: " + portPart);
        }
        int port = 0;
        for (int i = 0; i < portPart.length(); i++) {
            char c = portPart.charAt(i);
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException("Non-digit in port: " + portPart);
            }
            port = port * 10 + (c - '0');
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("Port out of range (1..65535): " + port);
        }
        return port;
    }
}
