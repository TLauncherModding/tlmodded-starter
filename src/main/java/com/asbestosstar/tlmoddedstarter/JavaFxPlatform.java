package com.asbestosstar.tlmoddedstarter;

import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses OpenJFX classifier JAR names and selects the native classifier for
 * this host.
 */
final class JavaFxPlatform {
	private static final Pattern CLASSIFIED_JAR = Pattern.compile(
			"^(javafx-[a-z0-9]+)-(.+)-(linux-aarch64-monocle|linux-aarch64|linux-monocle|mac-aarch64|win-aarch64|linux|mac|win)\\.jar$",
			Pattern.CASE_INSENSITIVE);

	private JavaFxPlatform() {
	}

	static boolean isJavaFxJar(Path path) {
		if (path == null || path.getFileName() == null)
			return false;
		String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
		return (name.startsWith("javafx-") || name.startsWith("javafx.")) && name.endsWith(".jar");
	}

	static Artifact parse(Path path) {
		if (path == null || path.getFileName() == null)
			return null;
		Matcher matcher = CLASSIFIED_JAR.matcher(path.getFileName().toString());
		if (!matcher.matches())
			return null;
		return new Artifact(matcher.group(1), matcher.group(2), matcher.group(3).toLowerCase(Locale.ROOT));
	}

	static boolean isJavaFx21OrLater(Path path) {
		Artifact artifact = parse(path);
		if (artifact == null)
			return false;
		String version = artifact.getVersion();
		int end = 0;
		while (end < version.length() && Character.isDigit(version.charAt(end)))
			end++;
		if (end == 0)
			return false;
		try {
			return Integer.parseInt(version.substring(0, end)) >= 21;
		} catch (NumberFormatException ignored) {
			return false;
		}
	}

	static boolean macOsTooOldForJavaFx21(Platform platform, String osVersion, java.util.List<String> classpath) {
		if (platform != Platform.MACOS || osVersion == null)
			return false;
		int end = 0;
		while (end < osVersion.length() && Character.isDigit(osVersion.charAt(end)))
			end++;
		if (end == 0)
			return false;
		int major;
		try {
			major = Integer.parseInt(osVersion.substring(0, end));
		} catch (NumberFormatException ignored) {
			return false;
		}
		if (major >= 11)
			return false;
		for (String item : classpath) {
			if (isJavaFx21OrLater(java.nio.file.Paths.get(item)))
				return true;
		}
		return false;
	}

	static String classifier(Platform platform, String architecture) {
		String arch = architecture == null ? "" : architecture.toLowerCase(Locale.ROOT).replace('-', '_');
		boolean arm64 = arch.contains("aarch64") || arch.contains("arm64");
		if (platform == Platform.LINUX)
			return arm64 ? "linux-aarch64" : "linux";
		if (platform == Platform.MACOS)
			return arm64 ? "mac-aarch64" : "mac";
		if (platform == Platform.WINDOWS)
			return arm64 ? "win-aarch64" : "win";
		return null;
	}

	static final class Artifact {
		private final String artifact;
		private final String version;
		private final String classifier;

		Artifact(String artifact, String version, String classifier) {
			this.artifact = artifact;
			this.version = version;
			this.classifier = classifier;
		}

		String getArtifact() {
			return artifact;
		}

		String getVersion() {
			return version;
		}

		String getClassifier() {
			return classifier;
		}

		String fileName(String replacementClassifier) {
			return artifact + "-" + version + "-" + replacementClassifier + ".jar";
		}

		String mavenPath(String replacementClassifier) {
			return "org/openjfx/" + artifact + "/" + version + "/" + fileName(replacementClassifier);
		}
	}
}
