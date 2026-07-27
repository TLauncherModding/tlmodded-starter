package com.asbestosstar.tlmoddedstarter;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Java 8-compatible entry point that locates Java 21+ and relaunches the core
 * when necessary.
 */
public final class BootstrapMain {
	private BootstrapMain() {
	}

	public static void main(String[] args) {
		int exit = run(args);
		if (exit != 0)
			System.exit(exit);
	}

	static int run(String[] args) {
		try {
			CliOptions options = CliOptions.parse(args);
			AppPaths paths = AppPaths.detect(options.getConfigPath());
			StarterConfig config = StarterConfig.load(paths.getConfigFile());
			I18n i18n = new I18n(config.locale());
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
				return CoreMain.run(args);
			}
			return relaunch(runtime, args);
		} catch (Throwable e) {
			e.printStackTrace(System.err);
			return 1;
		}
	}

	private static int relaunch(JavaRuntime runtime, String[] originalArgs) throws Exception {
		List<String> command = new ArrayList<String>();
		command.add(runtime.getExecutable().toString());
		command.add("-Dtlmodded.relaunched=true");
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(CoreMain.class.getName());
		command.addAll(Arrays.asList(originalArgs));
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.inheritIO();
		return builder.start().waitFor();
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
