package com.asbestosstar.tlmoddedstarter;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the final Java 21+ command and starts TLauncher through TLModLoader's
 * LaunchWrapper.
 */
public final class Launcher {
	private final AppPaths paths;
	private final StarterConfig config;
	private final JavaRuntime java;

	public Launcher(AppPaths paths, StarterConfig config, JavaRuntime java) {
		this.paths = paths;
		this.config = config;
		this.java = java;
	}

	public int launch(TLauncherInstallation installation, TLModLoaderInstallation modLoader, List<String> passthrough)
			throws IOException, InterruptedException {
		return launch(installation, modLoader, passthrough, () -> {});
	}

	int launch(TLauncherInstallation installation, TLModLoaderInstallation modLoader, List<String> passthrough,
			Runnable startupFinished) throws IOException, InterruptedException {
		List<String> command = buildCommand(installation, modLoader, passthrough);
		Log.info("Starting TLauncher " + installation.getVersion() + " with Java " + java.getMajorVersion()
				+ (modLoader == null ? " without TLModLoader"
						: " through TLModLoader LaunchWrapper " + modLoader.getVersion()));
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.directory(paths.getWorkDirectory().toFile());
		builder.inheritIO();
		Process process = builder.start();
		startupFinished.run();
		if (config.getBoolean("tlauncher.waitForExit", false))
			return process.waitFor();
		return 0;
	}

	List<String> buildCommand(TLauncherInstallation installation, TLModLoaderInstallation modLoader,
			List<String> passthrough) {
		List<String> command = new ArrayList<String>();
		command.add(java.getExecutable().toString());
		command.addAll(installation.getJvmArguments());

		List<String> classpath = installation.getClasspath();
		if (modLoader != null) {
			// Keep launcher classes and dependencies out of the JVM application loader.
			command.add("-Dtlmodloader.launcherClasspath=" + join(classpath, File.pathSeparator));
			command.add("-Dtlmodloader.launcherMainClass=" + installation.getMainClass());
			classpath = new ArrayList<String>();
			for (Path entry : modLoader.getClasspath())
				classpath.add(entry.toAbsolutePath().toString());
		}
		command.add("-cp");
		command.add(join(classpath, File.pathSeparator));
		command.add(modLoader == null ? installation.getMainClass() : modLoader.getMainClass());

		Map<String, String> values = placeholders(installation);
		for (String arg : installation.getAppArguments())
			command.add(substitute(arg, values));
		command.addAll(passthrough);
		return command;
	}

	private Map<String, String> placeholders(TLauncherInstallation installation) {
		Map<String, String> map = new HashMap<String, String>();
		map.put("starterConfig", paths.getStarterJson().toAbsolutePath().toString());
		map.put("requireUpdate", "false");
		map.put("currentAppVersion", installation.getVersion());
		map.put("starterDomainAvailabilityV1", paths.getDomainAvailabilityJson().toAbsolutePath().toString());
		map.put("country", config.get("tlauncher.country"));
		map.put("starterJVM", java.getExecutable().toAbsolutePath().toString());
		map.put("starterWorkingDirectory", System.getProperty("user.dir", "."));
		map.put("starterJarFile", BootstrapMain.ownJarOrClasspathEntry().toString());
		map.put("starterFileEncoding", Charset.defaultCharset().name());
		map.put("runVersionWithServer", config.get("tlauncher.quickStartServer", "empty"));
		return map;
	}

	static String substitute(String value, Map<String, String> replacements) {
		String result = value;
		for (Map.Entry<String, String> entry : replacements.entrySet()) {
			result = result.replace("${" + entry.getKey() + "}", entry.getValue());
		}
		return result;
	}

	private static String join(List<String> values, String separator) {
		StringBuilder result = new StringBuilder();
		for (String value : values) {
			if (result.length() > 0)
				result.append(separator);
			result.append(value);
		}
		return result.toString();
	}
}
