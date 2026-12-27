package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Installs TLModLoader as a LaunchWrapper plus its required libraries; never as
 * a Java agent.
 */
public final class TLModLoaderManager {
	public static final String DEFAULT_WRAPPER_MAIN_CLASS = "com.asbestosstar.tlmodloader.TLLaunchWrapper";

	private final AppPaths paths;
	private final StarterConfig config;
	private final HttpClientLite http;

	public TLModLoaderManager(AppPaths paths, StarterConfig config, HttpClientLite http) {
		this.paths = paths;
		this.config = config;
		this.http = http;
	}

	public TLModLoaderInstallation prepare(boolean offline) throws IOException {
		if (!config.getBoolean("tlmodloader.enabled", true))
			return null;

		String version = config.get("tlmodloader.version", StarterConfig.DEFAULT_TLMODLOADER_VERSION);
		Path versionDirectory = paths.getTlModLoaderDirectory().resolve(version);
		Path wrapper = versionDirectory.resolve("tlmodloader-" + version + ".jar");
		installFile(wrapper, config.expand(config.get("tlmodloader.url", StarterConfig.DEFAULT_TLMODLOADER_URL)),
				offline, "TLModLoader " + version);
		verifyOptionalSha256(wrapper, config.get("tlmodloader.sha256"), "TLModLoader");

		Path dependencyDirectory = versionDirectory.resolve("dependencies");
		List<Path> classpath = new ArrayList<Path>();
		classpath.add(wrapper);
		for (MavenDependency dependency : dependencies(config)) {
			Path target = dependencyDirectory.resolve(dependency.fileName());
			installFile(target, dependency.url(), offline, dependency.artifact + " " + dependency.version);
			String hashKey = "tlmodloader.dependency." + dependency.artifact + ".sha256";
			verifyOptionalSha256(target, config.get(hashKey), dependency.artifact);
			classpath.add(target);
		}

		return new TLModLoaderInstallation(version,
				config.get("tlmodloader.wrapperMainClass", DEFAULT_WRAPPER_MAIN_CLASS), classpath);
	}

	private void installFile(Path target, String url, boolean offline, String label) throws IOException {
		if (Files.isRegularFile(target))
			return;
		if (offline)
			throw new IOException(label + " is not installed and offline mode is active");
		Log.info("Downloading " + label + " from " + url);
		http.download(url, target);
	}

	private static void verifyOptionalSha256(Path file, String expected, String label) throws IOException {
		if (expected == null || expected.trim().isEmpty())
			return;
		String actual = Hashes.digest(file, "SHA-256");
		if (!expected.trim().equalsIgnoreCase(actual)) {
			Files.deleteIfExists(file);
			throw new IOException(label + " SHA-256 mismatch: expected " + expected + " but got " + actual);
		}
	}

	static List<MavenDependency> dependencies(StarterConfig config) {
		String central = ensureTrailingSlash(
				config.get("tlmodloader.mavenCentralBase", "https://repo1.maven.org/maven2/"));
		String fabric = ensureTrailingSlash(config.get("tlmodloader.fabricMavenBase", "https://maven.fabricmc.net/"));
		String asm = config.get("tlmodloader.asm.version", "9.10.1");
		String mixin = config.get("tlmodloader.spongeMixin.version", "0.17.3+mixin.0.8.7");
		String extras = config.get("tlmodloader.mixinExtras.version", "0.5.4");
		String accessWidener = config.get("tlmodloader.accessWidener.version", "2.1.0");

		List<MavenDependency> result = new ArrayList<MavenDependency>();
		result.add(new MavenDependency("org.ow2.asm", "asm", asm, central));
		result.add(new MavenDependency("org.ow2.asm", "asm-tree", asm, central));
		result.add(new MavenDependency("org.ow2.asm", "asm-analysis", asm, central));
		result.add(new MavenDependency("org.ow2.asm", "asm-commons", asm, central));
		result.add(new MavenDependency("org.ow2.asm", "asm-util", asm, central));
		result.add(new MavenDependency("net.fabricmc", "sponge-mixin", mixin, fabric));
		result.add(new MavenDependency("io.github.llamalad7", "mixinextras-common", extras, central));
		result.add(new MavenDependency("net.fabricmc", "access-widener", accessWidener, fabric));
		result.add(new MavenDependency("net.fabricmc", "fabric-loader",
				config.get("tlmodloader.fabricLoader.version", "0.16.2"), fabric));
		result.add(new MavenDependency("com.google.code.gson", "gson",
				config.get("tlmodloader.gson.version", "2.13.2"), central));
		return Collections.unmodifiableList(result);
	}

	private static String ensureTrailingSlash(String value) {
		return value.endsWith("/") ? value : value + "/";
	}

	static final class MavenDependency {
		private final String group;
		private final String artifact;
		private final String version;
		private final String repository;

		MavenDependency(String group, String artifact, String version, String repository) {
			this.group = group;
			this.artifact = artifact;
			this.version = version;
			this.repository = repository;
		}

		String fileName() {
			return artifact + "-" + version + ".jar";
		}

		String mavenPath() {
			return group.replace('.', '/') + "/" + artifact + "/" + version + "/" + fileName();
		}

		String url() {
			return repository + mavenPath();
		}

		String getArtifact() {
			return artifact;
		}

		String getVersion() {
			return version;
		}
	}
}
