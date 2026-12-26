package com.rijz.soundsync.core;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class UrlSafety {
	private static final Set<String> PROXY_SCHEMES = Set.of("http", "https", "socks4", "socks5", "socks5h");
	private static final Set<String> BLOCKED_HOSTS = Set.of("localhost", "localhost.localdomain",
			"metadata.google.internal");
	private static final Pattern IPV4_LITERAL = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");
	private static final Pattern REDACT_PROXY_CREDS = Pattern.compile("((?:https?|socks(?:4|5h?))://)[^@\\s/]+@",
			Pattern.CASE_INSENSITIVE);

	private UrlSafety() {
	}

	public static String safeRemoteUrl(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			URI uri = new URI(raw.trim());
			String scheme = uri.getScheme();
			String host = uri.getHost();
			if (scheme == null || host == null) {
				return null;
			}
			String lower = scheme.toLowerCase(Locale.ROOT);
			if (!lower.equals("http") && !lower.equals("https")) {
				return null;
			}
			if (isPrivateOrLocalHost(host)) {
				return null;
			}
			return uri.toASCIIString();
		} catch (URISyntaxException ex) {
			return null;
		}
	}

	public static boolean isValidProxy(String raw) {
		if (raw == null || raw.isBlank()) {
			return false;
		}
		try {
			URI uri = new URI(raw.trim());
			String scheme = uri.getScheme();
			String host = uri.getHost();
			return scheme != null && host != null && !host.isBlank()
					&& PROXY_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT));
		} catch (URISyntaxException ex) {
			return false;
		}
	}

	public static boolean isPrivateOrLocalHost(String host) {
		if (host == null || host.isBlank()) {
			return true;
		}
		String norm = host.trim().toLowerCase(Locale.ROOT);
		if (norm.startsWith("[") && norm.endsWith("]")) {
			norm = norm.substring(1, norm.length() - 1);
		}
		if (BLOCKED_HOSTS.contains(norm) || norm.endsWith(".local") || norm.endsWith(".localhost")) {
			return true;
		}
		if (IPV4_LITERAL.matcher(norm).matches() || norm.contains(":")) {
			try {
				return isNonPublicAddress(InetAddress.getByName(norm));
			} catch (UnknownHostException ex) {
				return true;
			}
		}
		return false;
	}

	public static boolean isNonPublicAddress(InetAddress addr) {
		if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
				|| addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
			return true;
		}
		byte[] b = addr.getAddress();
		if (b.length == 4) {
			int first = b[0] & 0xFF;
			int second = b[1] & 0xFF;
			// CGNAT 100.64.0.0/10
			if (first == 100 && second >= 64 && second <= 127) {
				return true;
			}
			// 0.0.0.0/8
			return first == 0;
		}
		if (addr instanceof Inet6Address && b.length == 16) {
			// unique local fc00::/7
			return (b[0] & 0xFE) == 0xFC;
		}
		return false;
	}

	public static String redactSecrets(String input) {
		if (input == null || input.isEmpty()) {
			return "";
		}
		return REDACT_PROXY_CREDS.matcher(input).replaceAll("$1<redacted>@");
	}
}
