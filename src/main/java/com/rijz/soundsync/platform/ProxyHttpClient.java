package com.rijz.soundsync.platform;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.core.UrlSafety;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public final class ProxyHttpClient {
	private static final String USER_AGENT = "SoundSyncMC/1.0";
	private static final int MAX_REDIRECTS = 5;

	private final ConfigStore config;

	public ProxyHttpClient(ConfigStore config) {
		this.config = config;
	}

	public byte[] getBytes(String url, Map<String, String> headers, int timeoutSec, long maxBytes) throws IOException {
		Response resp = get(url, headers, timeoutSec, maxBytes);
		if (!resp.ok()) {
			throw new IOException("HTTP " + resp.status());
		}
		return resp.body();
	}

	public String getString(String url, Map<String, String> headers, int timeoutSec, long maxBytes) throws IOException {
		return new String(getBytes(url, headers, timeoutSec, maxBytes), StandardCharsets.UTF_8);
	}

	public Response get(String url, Map<String, String> headers, int timeoutSec, long maxBytes) throws IOException {
		return getInternal(url, headers, timeoutSec, maxBytes, 0);
	}

	public String activeProxy() {
		Settings cfg = config.get();
		List<String> list = cfg.proxyList();
		if (list.isEmpty()) {
			return null;
		}
		return list.get(0);
	}

	public void checkAllowed() throws IOException {
		Settings cfg = config.get();
		if (cfg.offlineMode) {
			throw new IOException("offline_mode");
		}
		if (cfg.strictProxy && activeProxy() == null) {
			throw new IOException("proxy_required");
		}
	}

	public String resolveHeadLocation(String url, int timeoutSec) throws IOException {
		Response resp = requestWithMethod("HEAD", url, Map.of(), timeoutSec, 64 * 1024L, 0, false);
		return resp.header("location");
	}

	private Response getInternal(String url, Map<String, String> headers, int timeoutSec, long maxBytes, int depth)
			throws IOException {
		return requestWithMethod("GET", url, headers, timeoutSec, maxBytes, depth, true);
	}

	private Response requestWithMethod(String method, String rawUrl, Map<String, String> headers, int timeoutSec,
			long maxBytes, int depth, boolean followRedirects) throws IOException {
		if (depth > MAX_REDIRECTS) {
			throw new IOException("Too many redirects");
		}
		checkAllowed();
		String safe = UrlSafety.safeRemoteUrl(rawUrl);
		if (safe == null) {
			throw new IOException("blocked_private_url");
		}
		URI uri;
		try {
			uri = new URI(safe);
		} catch (URISyntaxException ex) {
			throw new IOException("blocked_private_url", ex);
		}

		String proxyRaw = activeProxy();
		if (proxyRaw != null) {
			if (!UrlSafety.isValidProxy(proxyRaw)) {
				throw new IOException("proxy_failed: invalid proxy url");
			}
			URI proxyUri;
			try {
				proxyUri = new URI(proxyRaw);
			} catch (URISyntaxException ex) {
				throw new IOException("proxy_failed: invalid proxy url", ex);
			}
			String scheme = proxyUri.getScheme().toLowerCase(Locale.ROOT);
			if (scheme.startsWith("socks")) {
				Response resp = sendViaSocks(method, uri, proxyUri, headers, timeoutSec, maxBytes);
				return maybeRedirect(method, uri, resp, headers, timeoutSec, maxBytes, depth, followRedirects);
			}
			Response resp = sendViaJavaHttp(method, uri, proxyUri, headers, timeoutSec, maxBytes);
			return maybeRedirect(method, uri, resp, headers, timeoutSec, maxBytes, depth, followRedirects);
		}

		Response resp = sendViaJavaHttp(method, uri, null, headers, timeoutSec, maxBytes);
		return maybeRedirect(method, uri, resp, headers, timeoutSec, maxBytes, depth, followRedirects);
	}

	private Response maybeRedirect(String method, URI base, Response resp, Map<String, String> headers, int timeoutSec,
			long maxBytes, int depth, boolean follow) throws IOException {
		if (!follow) {
			return resp;
		}
		if (resp.status() == 301 || resp.status() == 302 || resp.status() == 303 || resp.status() == 307
				|| resp.status() == 308) {
			String loc = resp.header("location");
			if (loc != null && !loc.isBlank()) {
				String next = base.resolve(loc).toASCIIString();
				return requestWithMethod(method, next, headers, timeoutSec, maxBytes, depth + 1, true);
			}
		}
		return resp;
	}

	private Response sendViaJavaHttp(String method, URI uri, URI proxyUri, Map<String, String> headers, int timeoutSec,
			long maxBytes) throws IOException {
		HttpClient.Builder cb = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(Math.max(3, timeoutSec)))
				.followRedirects(HttpClient.Redirect.NEVER);

		String proxyAuth = null;
		if (proxyUri != null) {
			int port = proxyUri.getPort() > 0
					? proxyUri.getPort()
					: (proxyUri.getScheme().equalsIgnoreCase("https") ? 443 : 8080);
			cb.proxy(ProxySelector.of(new InetSocketAddress(proxyUri.getHost(), port)));
			if (proxyUri.getRawUserInfo() != null && !proxyUri.getRawUserInfo().isEmpty()) {
				String decoded = URLDecoder.decode(proxyUri.getRawUserInfo(), StandardCharsets.UTF_8);
				proxyAuth = "Basic " + Base64.getEncoder().encodeToString(decoded.getBytes(StandardCharsets.UTF_8));
			}
		}

		HttpRequest.Builder rb = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(Math.max(3, timeoutSec)))
				.header("User-Agent", USER_AGENT).header("Accept-Encoding", "gzip");
		if (headers != null) {
			headers.forEach(rb::header);
		}
		if (proxyAuth != null) {
			rb.header("Proxy-Authorization", proxyAuth);
		}
		rb.method(method, HttpRequest.BodyPublishers.noBody());

		try {
			HttpResponse<InputStream> resp = cb.build().send(rb.build(), HttpResponse.BodyHandlers.ofInputStream());
			Map<String, String> respHeaders = new HashMap<>();
			resp.headers().map().forEach((k, v) -> {
				if (!v.isEmpty()) {
					respHeaders.put(k.toLowerCase(Locale.ROOT), v.get(0));
				}
			});
			byte[] body = readCapped(resp.body(), respHeaders.get("content-encoding"), maxBytes);
			return new Response(resp.statusCode(), body, respHeaders);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IOException("Request interrupted", ex);
		} catch (IOException ex) {
			if (proxyUri != null) {
				throw new IOException("proxy_failed: " + UrlSafety.redactSecrets(ex.getMessage()), ex);
			}
			throw ex;
		}
	}

	// keep host unresolved so SOCKS5 does DNS
	private Response sendViaSocks(String method, URI uri, URI proxyUri, Map<String, String> headers, int timeoutSec,
			long maxBytes) throws IOException {
		int proxyPort = proxyUri.getPort() > 0 ? proxyUri.getPort() : 1080;
		Proxy proxy = new Proxy(Proxy.Type.SOCKS, new InetSocketAddress(proxyUri.getHost(), proxyPort));
		boolean tls = "https".equalsIgnoreCase(uri.getScheme());
		int targetPort = uri.getPort() > 0 ? uri.getPort() : (tls ? 443 : 80);
		String host = uri.getHost();
		String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
		if (uri.getRawQuery() != null && !uri.getRawQuery().isEmpty()) {
			path += "?" + uri.getRawQuery();
		}

		int timeoutMs = Math.max(3, timeoutSec) * 1000;
		try (Socket raw = new Socket(proxy)) {
			raw.setSoTimeout(timeoutMs);
			raw.connect(InetSocketAddress.createUnresolved(host, targetPort), timeoutMs);
			if (tls) {
				SSLSocketFactory sf = (SSLSocketFactory) SSLSocketFactory.getDefault();
				try (SSLSocket ssl = (SSLSocket) sf.createSocket(raw, host, targetPort, true)) {
					SSLParameters params = ssl.getSSLParameters();
					params.setEndpointIdentificationAlgorithm("HTTPS");
					params.setServerNames(List.of(new SNIHostName(host)));
					ssl.setSSLParameters(params);
					ssl.setSoTimeout(timeoutMs);
					ssl.startHandshake();
					return sendRawHttp(ssl, method, host, path, headers, maxBytes);
				}
			}
			return sendRawHttp(raw, method, host, path, headers, maxBytes);
		} catch (IOException ex) {
			throw new IOException("proxy_failed: " + UrlSafety.redactSecrets(ex.getMessage()), ex);
		}
	}

	private Response sendRawHttp(Socket sock, String method, String host, String path, Map<String, String> headers,
			long maxBytes) throws IOException {
		StringBuilder req = new StringBuilder();
		req.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
		req.append("Host: ").append(host).append("\r\n");
		req.append("User-Agent: ").append(USER_AGENT).append("\r\n");
		req.append("Accept-Encoding: identity\r\n");
		req.append("Connection: close\r\n");
		if (headers != null) {
			for (Map.Entry<String, String> entry : headers.entrySet()) {
				req.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
			}
		}
		req.append("\r\n");

		OutputStream out = sock.getOutputStream();
		out.write(req.toString().getBytes(StandardCharsets.ISO_8859_1));
		out.flush();

		return parseHttpResponse(sock.getInputStream(), maxBytes);
	}

	private Response parseHttpResponse(InputStream in, long maxBytes) throws IOException {
		String statusLine = readLine(in);
		if (statusLine == null || statusLine.isEmpty()) {
			throw new IOException("Empty HTTP response");
		}
		String[] parts = statusLine.split(" ");
		int status = parts.length >= 2 ? Integer.parseInt(parts[1]) : 0;
		Map<String, String> headers = new HashMap<>();
		String line;
		while ((line = readLine(in)) != null && !line.isEmpty()) {
			int colon = line.indexOf(':');
			if (colon > 0) {
				headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT), line.substring(colon + 1).trim());
			}
		}
		byte[] body;
		if ("chunked".equalsIgnoreCase(headers.get("transfer-encoding"))) {
			body = readChunked(in, maxBytes);
		} else {
			body = readCapped(in, headers.get("content-encoding"), maxBytes);
		}
		return new Response(status, body, headers);
	}

	private byte[] readChunked(InputStream in, long maxBytes) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		while (true) {
			String lenLine = readLine(in);
			if (lenLine == null) {
				break;
			}
			int semi = lenLine.indexOf(';');
			String hex = (semi >= 0 ? lenLine.substring(0, semi) : lenLine).trim();
			if (hex.isEmpty()) {
				continue;
			}
			int chunkSize = Integer.parseInt(hex, 16);
			if (chunkSize == 0) {
				break;
			}
			int remaining = chunkSize;
			byte[] buf = new byte[Math.min(8192, chunkSize)];
			while (remaining > 0) {
				int r = in.read(buf, 0, Math.min(buf.length, remaining));
				if (r < 0) {
					break;
				}
				if (out.size() + r > maxBytes) {
					throw new IOException("Response exceeded size cap");
				}
				out.write(buf, 0, r);
				remaining -= r;
			}
			readLine(in);
		}
		return out.toByteArray();
	}

	private byte[] readCapped(InputStream raw, String encoding, long maxBytes) throws IOException {
		try (InputStream in = "gzip".equalsIgnoreCase(encoding) ? new GZIPInputStream(raw) : raw;
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			byte[] buf = new byte[8192];
			int r;
			while ((r = in.read(buf)) != -1) {
				if (out.size() + r > maxBytes) {
					throw new IOException("Response exceeded size cap");
				}
				out.write(buf, 0, r);
			}
			return out.toByteArray();
		}
	}

	private static String readLine(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		int prev = -1;
		int cur;
		while ((cur = in.read()) != -1) {
			if (cur == '\n') {
				break;
			}
			if (prev == '\r') {
				out.write(prev);
			}
			if (cur != '\r') {
				out.write(cur);
			}
			prev = cur;
		}
		if (cur == -1 && out.size() == 0) {
			return null;
		}
		return out.toString(StandardCharsets.ISO_8859_1);
	}

	public record Response(int status, byte[] body, Map<String, String> headers) {
		public String header(String name) {
			return headers.get(name.toLowerCase(Locale.ROOT));
		}

		public boolean ok() {
			return status >= 200 && status < 300;
		}
	}
}
