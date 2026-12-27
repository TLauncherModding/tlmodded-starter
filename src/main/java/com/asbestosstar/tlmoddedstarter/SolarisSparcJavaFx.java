package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Unofficial OpenJFX port; only selected for 64-bit SPARC Solaris-family JVMs. */
final class SolarisSparcJavaFx {
	private static final String BASE = "https://asbestosstar.egoism.jp/sparcsolarisports/openjfx/solaris/sparc64/25/";
	// No WebKit or media natives are available. Keep only the usable modules.
	private static final String[][] FILES = {
			{ "javafx.base.jar", "eaae26b003bd649bda34d462919aa09a9281acca49f63271941c0a925b7af337" },
			{ "javafx.controls.jar", "d91d0329d9f9eaaa276e6e17c0c3527320bdd2de7ef5dea87d45edf9edd93bd5" },
			{ "javafx.fxml.jar", "17f719db9330b11154491ec22396d2c8612e4fbf3e3246d9845bf617f9ebdc38" },
			{ "javafx.graphics.jar", "407e2f2dae00a552013487c3f0a47f130e934f385d03d6ec7702fab23b19ec34" },
			{ "javafx.swing.jar", "99c573bdfa8a0b2ece41f27aa587ea762c00d590d823c1d9b096e8769265724c" },
			{ "libdecora_sse.so", "38b66e9709dd2d1b0d5078230a06be313e63cd46df85ee27786d934193514f71" },
			{ "libglass.so", "361ae61637d3ba6e927b1bb850ed988cb78c0caac9ffbdf1fe1498be1ebd24fc" },
			{ "libglassgtk3.so", "d71b34cf90f165b7b0e03f57a3d8034efc36450419d666459a782f26bb08bbf1" },
			{ "libjavafx_font.so", "412ef1a1ac5dd174e96da6114cf0498b2546a9b883c94eb056a8eb8fa42c949c" },
			{ "libjavafx_iio.so", "2a8c698d227e86711d20bc5378a9b6e7468207d6deca18a98c0b8315fce2b98b" },
			{ "libprism_common.so", "0ba00cf34bbd91de263b961b5cb8f4b18eaf83fc16b9a2268149562fec8a02a7" },
			{ "libprism_es2.so", "8c26130168f255134a1ac7a9c0d1d9c76589a0e929ccf958c26e6af4135b6876" },
			{ "libprism_sw.so", "6161e86db876befa573f513b79fc17221dbf12fee0cefd8e630173199553fc2f" }
	};

	private SolarisSparcJavaFx() {
	}

	static boolean supports(Platform platform, String architecture) {
		String arch = architecture == null ? "" : architecture.toLowerCase(Locale.ROOT);
		return platform == Platform.SOLARIS && ("sparcv9".equals(arch) || "sparc64".equals(arch)
				|| ("sparc".equals(arch) && "64".equals(System.getProperty("sun.arch.data.model"))));
	}

	static TLauncherInstallation prepare(TLauncherInstallation installation, Path workDirectory,
			HttpClientLite http, boolean offline, int javaMajor) throws IOException {
		// The port is named 25, but its shipped JavaFX classes are class-file version 67.
		if (javaMajor < 23)
			throw new IOException("This OpenJFX build requires Java 23 or later (found Java " + javaMajor + ")");

		// Keep native libraries beside the graphics JAR, where OpenJFX looks for SDK natives.
		Path directory = workDirectory.resolve("cache/openjfx/solaris-sparc64/25").toAbsolutePath();
		List<String> classpath = new ArrayList<String>();
		for (String entry : installation.getClasspath()) {
			if (!JavaFxPlatform.isJavaFxJar(Paths.get(entry)))
				classpath.add(entry);
		}
		for (String[] artifact : FILES) {
			Path target = directory.resolve(artifact[0]);
			if (!Files.isRegularFile(target) || !artifact[1].equals(Hashes.digest(target, "SHA-256"))) {
				if (offline)
					throw new IOException("Missing or invalid cached artifact " + artifact[0] + " in offline mode");
				Log.info("Downloading Solaris SPARC64 JavaFX artifact " + artifact[0]);
				http.download(BASE + artifact[0], target);
				if (!artifact[1].equals(Hashes.digest(target, "SHA-256"))) {
					Files.deleteIfExists(target);
					throw new IOException("SHA-256 mismatch for " + artifact[0]);
				}
			}
			if (artifact[0].endsWith(".jar"))
				classpath.add(target.toString());
		}

		List<String> jvmArguments = new ArrayList<String>();
		for (String argument : installation.getJvmArguments()) {
			String lower = argument.toLowerCase(Locale.ROOT);
			if (!lower.startsWith("-dtlmodded.nojavafx=") && !lower.contains("javafx.web/")
					&& !lower.contains("javafx.media/"))
				jvmArguments.add(argument);
		}
		Log.info("Using unofficial OpenJFX for Solaris SPARC64 (without WebKit or media natives).");
		return new TLauncherInstallation(installation.getVersion(), installation.getMainClass(), classpath,
				jvmArguments, installation.getAppArguments());
	}
}
