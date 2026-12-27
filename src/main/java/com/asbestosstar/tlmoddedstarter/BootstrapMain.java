package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Java 8-compatible entry point that locates Java 21+ and relaunches the core
 * when necessary.
 */
public final class BootstrapMain {
	static final String STARTUP_MARKER = "tlmodded.startupMarker";
	private BootstrapMain() {
	}

	public static void main(String[] args) {
		int exit = run(args);
		if (exit != 0)
			System.exit(exit);
	}

	static int run(String[] args) {
		CliOptions options = CliOptions.parse(args);
		try (StartupSplash splash = StartupSplash.open(options)) {
			AppPaths paths = AppPaths.detect(options.getConfigPath());
			StarterConfig config = StarterConfig.load(paths.getConfigFile());
			I18n i18n = new I18n(config.locale());
			splash.localize(i18n);
			if (options.isHelp()) {
				printHelp(i18n);
				return 0;
			}
			JavaFinder finder = new JavaFinder(paths, config);
			JavaRuntime runtime = finder.find(options.getJavaPath());
			if (runtime == null)
				runtime = JavaPicker.choose(finder, config, i18n);
			if (runtime == null)
				return 2;
			config.set("java.path", runtime.getExecutable().toString());
			config.save();
			Log.info("Using " + runtime);
			int currentMajor = VersionUtil.javaMajor(System.getProperty("java.version"));
			if (currentMajor >= finder.getMinimum()) {
				return CoreMain.run(args, splash::close, splash::setLauncherVersion);
			}
			return relaunch(runtime, args, splash);
		} catch (Throwable e) {
			e.printStackTrace(System.err);
			return 1;
		}
	}

	private static int relaunch(JavaRuntime runtime, String[] originalArgs, StartupSplash splash) throws Exception {
		// The parent owns the window even when preparation runs under another JVM.
		Path marker = splash.isOpen() ? Files.createTempFile("tlmodded-startup-", ".pending") : null;
		try {
			return runCoreProcess(runtime, originalArgs, splash, marker);
		} finally {
			if (marker != null)
				Files.deleteIfExists(marker);
		}
	}

	private static int runCoreProcess(JavaRuntime runtime, String[] originalArgs, StartupSplash splash, Path marker)
			throws Exception {
		List<String> command = new ArrayList<String>();
		command.add(runtime.getExecutable().toString());
		command.add("-Dtlmodded.relaunched=true");
		if (marker != null)
			command.add("-D" + STARTUP_MARKER + "=" + marker.toAbsolutePath());
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(CoreMain.class.getName());
		command.addAll(Arrays.asList(originalArgs));
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.inheritIO();
		Process child = builder.start();
		if (marker != null) {
			String shownVersion = "";
			while (true) {
				try {
					String version = new String(Files.readAllBytes(marker), StandardCharsets.UTF_8);
					// Ignore empty or incomplete records while the child rewrites the marker.
					if (version.endsWith("\n") && !version.equals(shownVersion)) {
						shownVersion = version;
						splash.setLauncherVersion(version);
					}
				} catch (NoSuchFileException e) {
					break;
				} catch (IOException e) {
					// An optional splash must not interrupt the launcher process.
					break;
				}
				if (child.waitFor(100, TimeUnit.MILLISECONDS))
					return child.exitValue();
			}
			splash.close();
		}
		return child.waitFor();
	}

	static Path ownJarOrClasspathEntry() {
		try {
			return Paths.get(BootstrapMain.class.getProtectionDomain().getCodeSource().getLocation().toURI())
					.toAbsolutePath();
		} catch (Exception e) {
			return Paths.get(System.getProperty("java.class.path", ".")).toAbsolutePath();
		}
	}

	private static void printHelp(I18n i18n) {
		System.out.println(i18n.get("help.text"));
	}
}
