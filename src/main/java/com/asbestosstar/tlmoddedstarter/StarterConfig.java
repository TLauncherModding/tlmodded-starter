package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Persistent user-editable configuration stored beside the TLauncher data
 * folder.
 */
public final class StarterConfig {
	public static final String STARTER_VERSION = starterVersion();

	private static String starterVersion() {
		String version = StarterConfig.class.getPackage().getImplementationVersion();
		return version == null ? "0.0.0-dev" : version;
	}
	public static final String DEFAULT_TLMODLOADER_VERSION = "1.0.5";
	public static final String DEFAULT_TLMODLOADER_URL = "https://github.com/TLauncherModding/tlmodloader/releases/download/v${version}/tlmodloader-${version}.jar";

	private static final String LEGACY_TLMODLOADER_URL = "https://repo1.maven.org/maven2/com/asbestosstar/tlmodloader/${version}/tlmodloader-${version}.jar";

	private final Path path;
	private final Properties properties;

	private StarterConfig(Path path, Properties properties) {
		this.path = path;
		this.properties = properties;
	}

	public static StarterConfig load(Path path) throws IOException {
		Properties p = defaults();
		if (Files.isRegularFile(path)) {
			try (java.io.Reader in = Files.newBufferedReader(path, java.nio.charset.StandardCharsets.UTF_8)) {
				Properties loaded = new Properties();
				loaded.load(in);
				for (String name : loaded.stringPropertyNames())
					p.setProperty(name, loaded.getProperty(name));
			}
		}
		if (LEGACY_TLMODLOADER_URL.equals(p.getProperty("tlmodloader.url").trim()))
			p.setProperty("tlmodloader.url", DEFAULT_TLMODLOADER_URL);
		StarterConfig config = new StarterConfig(path, p);
		if (!Files.exists(path))
			config.save();
		return config;
	}

	private static Properties defaults() {
		Properties p = new Properties();
		p.setProperty("language", "auto");
		p.setProperty("java.path", "");
		p.setProperty("java.minimumMajor", "21");
		p.setProperty("java.searchMaximumDepth", "5");
		p.setProperty("java.searchMaximumDirectories", "6000");

		p.setProperty("tlauncher.version", "latest");
		p.setProperty("tlauncher.repositoryBases",
				"https://repo.tlauncher.org/tlauncher-sources/prod/release/tlauncher/,"
						+ "https://repo.fastrepo.org/tlauncher-sources/prod/release/tlauncher/");
		p.setProperty("tlauncher.mainClass", "org.tlauncher.tlauncher.rmo.TLauncher");
		p.setProperty("tlauncher.jar", "");
		p.setProperty("tlauncher.classpath", "");
		p.setProperty("tlauncher.jvmArgs", "");
		p.setProperty("tlauncher.appArgs", "");
		p.setProperty("tlauncher.country", "");
		p.setProperty("tlauncher.quickStartServer", "empty");
		p.setProperty("tlauncher.waitForExit", "false");
		p.setProperty("tlauncher.javafxRepositoryBases", "https://repo1.maven.org/maven2/");

		p.setProperty("tlmodloader.enabled", "true");
		p.setProperty("tlmodloader.version", DEFAULT_TLMODLOADER_VERSION);
		p.setProperty("tlmodloader.url", DEFAULT_TLMODLOADER_URL);
		p.setProperty("tlmodloader.wrapperMainClass", TLModLoaderManager.DEFAULT_WRAPPER_MAIN_CLASS);
		p.setProperty("tlmodloader.sha256", "");
		p.setProperty("tlmodloader.mavenCentralBase", "https://repo1.maven.org/maven2/");
		p.setProperty("tlmodloader.fabricMavenBase", "https://maven.fabricmc.net/");
		p.setProperty("tlmodloader.asm.version", "9.10.1");
		p.setProperty("tlmodloader.spongeMixin.version", "0.17.3+mixin.0.8.7");
		p.setProperty("tlmodloader.fabricLoader.version", "0.16.2");
		p.setProperty("tlmodloader.gson.version", "2.13.2");
		p.setProperty("tlmodloader.mixinExtras.version", "0.5.4");
		p.setProperty("tlmodloader.accessWidener.version", "2.1.0");

		p.setProperty("updates.enabled", "true");
		p.setProperty("updates.starter.url",
				"https://api.github.com/repos/TLauncherModding/tlmodded-starter/releases/latest");
		p.setProperty("updates.starter.never", "false");
		p.setProperty("updates.starter.snoozeUntil", "0");
		p.setProperty("updates.tlauncher.never", "false");
		p.setProperty("updates.tlauncher.snoozeUntil", "0");
		p.setProperty("updates.tlmodloader.url",
				"https://api.github.com/repos/TLauncherModding/tlmodloader/releases/latest");
		p.setProperty("updates.tlmodloader.never", "false");
		p.setProperty("updates.tlmodloader.snoozeUntil", "0");

		p.setProperty("network.connectTimeoutMillis", "8000");
		p.setProperty("network.readTimeoutMillis", "30000");
		p.setProperty("network.userAgent", "TLModded-Starter/" + STARTER_VERSION);
		return p;
	}

	public synchronized void save() throws IOException {
		Files.createDirectories(path.getParent());
		Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
		try (java.io.Writer out = Files.newBufferedWriter(tmp, java.nio.charset.StandardCharsets.UTF_8)) {
			properties.store(out, "TLModded Starter configuration - " + Instant.now());
		}
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException atomicUnsupported) {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	public Path getPath() {
		return path;
	}

	public String get(String key) {
		return properties.getProperty(key, "").trim();
	}

	public String get(String key, String fallback) {
		String value = properties.getProperty(key);
		return value == null || value.trim().isEmpty() ? fallback : value.trim();
	}

	public boolean getBoolean(String key, boolean fallback) {
		String value = properties.getProperty(key);
		return value == null ? fallback : Boolean.parseBoolean(value.trim());
	}

	public int getInt(String key, int fallback) {
		try {
			return Integer.parseInt(get(key));
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	public long getLong(String key, long fallback) {
		try {
			return Long.parseLong(get(key));
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	public List<String> getCsv(String key) {
		String raw = get(key);
		if (raw.isEmpty())
			return Collections.emptyList();
		List<String> result = new ArrayList<String>();
		for (String item : raw.split(",")) {
			String clean = item.trim();
			if (!clean.isEmpty())
				result.add(clean);
		}
		return result;
	}

	public void set(String key, String value) {
		properties.setProperty(key, value == null ? "" : value);
	}

	public Locale locale() {
		String configured = get("language", "auto").replace('-', '_');
		if ("auto".equalsIgnoreCase(configured))
			return Locale.getDefault();
		String[] parts = configured.split("_", 3);
		if (parts.length >= 2)
			return new Locale(parts[0], parts[1]);
		return new Locale(parts[0]);
	}

	public String expand(String value) {
		if (value == null)
			return "";
		return value.replace("${version}", get("tlmodloader.version", DEFAULT_TLMODLOADER_VERSION));
	}
}
