package com.asbestosstar.tlmoddedstarter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** HttpURLConnection wrapper with bounded redirects and atomic downloads. */
public final class HttpClientLite {
	private final int connectTimeout;
	private final int readTimeout;
	private final String userAgent;

	public HttpClientLite(StarterConfig config) {
		this.connectTimeout = config.getInt("network.connectTimeoutMillis", 8000);
		this.readTimeout = config.getInt("network.readTimeoutMillis", 30000);
		this.userAgent = config.get("network.userAgent", "TLModded-Starter/" + StarterConfig.STARTER_VERSION);
	}

	public String getText(String url) throws IOException {
		HttpURLConnection connection = open(url, 0);
		try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			copy(in, out);
			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		} finally {
			connection.disconnect();
		}
	}

	public void download(String url, Path destination) throws IOException {
		Files.createDirectories(destination.getParent());
		Path tmp = destination.resolveSibling(destination.getFileName().toString() + ".part");
		HttpURLConnection connection = open(url, 0);
		try (InputStream in = connection.getInputStream(); OutputStream out = Files.newOutputStream(tmp)) {
			copy(in, out);
		} catch (IOException e) {
			Files.deleteIfExists(tmp);
			throw e;
		} finally {
			connection.disconnect();
		}
		try {
			Files.move(tmp, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException atomicUnsupported) {
			Files.move(tmp, destination, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	public boolean canReach(String url) {
		HttpURLConnection c = null;
		try {
			c = open(url, 0);
			return c.getResponseCode() >= 200 && c.getResponseCode() < 400;
		} catch (IOException e) {
			return false;
		} finally {
			if (c != null)
				c.disconnect();
		}
	}

	private HttpURLConnection open(String value, int redirects) throws IOException {
		if (redirects > 7)
			throw new IOException("Too many redirects for " + value);
		URL url = URI.create(value).toURL();
		String scheme = url.getProtocol();
		if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
			throw new IOException("Unsupported URL scheme: " + scheme);
		}
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		connection.setInstanceFollowRedirects(false);
		connection.setConnectTimeout(connectTimeout);
		connection.setReadTimeout(readTimeout);
		connection.setRequestProperty("User-Agent", userAgent);
		connection.setRequestProperty("Accept", "application/json, application/xml, text/xml, */*");
		int status = connection.getResponseCode();
		if (status >= 300 && status < 400) {
			String location = connection.getHeaderField("Location");
			connection.disconnect();
			if (location == null)
				throw new IOException("Redirect without Location from " + value);
			return open(URI.create(value).resolve(location).toString(), redirects + 1);
		}
		if (status < 200 || status >= 300) {
			String message = "HTTP " + status + " for " + value;
			connection.disconnect();
			throw new IOException(message);
		}
		return connection;
	}

	private static void copy(InputStream in, OutputStream out) throws IOException {
		byte[] buffer = new byte[65536];
		int count;
		while ((count = in.read(buffer)) >= 0)
			out.write(buffer, 0, count);
	}
}
