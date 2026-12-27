package com.asbestosstar.tlmoddedstarter;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.function.Consumer;
import javax.swing.JOptionPane;

/** Java 21+ orchestration core. */
public final class CoreMain {
	private CoreMain() {
	}

	public static void main(String[] args) {
		int exit = run(args, CoreMain::signalStartupFinished, CoreMain::signalLauncherVersion);
		if (exit != 0)
			System.exit(exit);
	}

	private static void signalStartupFinished() {
		String marker = System.getProperty(BootstrapMain.STARTUP_MARKER);
		if (marker != null) {
			try {
				Files.deleteIfExists(Paths.get(marker));
			} catch (IOException | RuntimeException e) {
				Log.error("Could not signal end of startup", e);
			}
		}
	}

	private static void signalLauncherVersion(String version) {
		String marker = System.getProperty(BootstrapMain.STARTUP_MARKER);
		if (marker != null) {
			try {
				Files.write(Paths.get(marker), (version + "\n").getBytes(StandardCharsets.UTF_8),
						StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
			} catch (IOException | RuntimeException e) {
				Log.error("Could not signal TLauncher version", e);
			}
		}
	}

	static int run(String[] args, Runnable startupFinished, Consumer<String> launcherVersion) {
		CliOptions options = CliOptions.parse(args);
		AppPaths paths = AppPaths.detect(options.getConfigPath());
		StarterConfig config = null;
		I18n i18n = null;
		try {
			config = StarterConfig.load(paths.getConfigFile());
			i18n = new I18n(config.locale());
			Log.initialise(paths.getLogFile());
			int major = VersionUtil.javaMajor(System.getProperty("java.version"));
			if (major < config.getInt("java.minimumMajor", 21)) {
				throw new IllegalStateException(
						i18n.get("java.invalid", Integer.valueOf(config.getInt("java.minimumMajor", 21))));
			}
			if (options.isHelp()) {
				System.out.println(i18n.get("help.text"));
				return 0;
			}
			if (options.isSelfTest())
				return SelfTest.run();

			JavaFinder finder = new JavaFinder(paths, config);
			JavaRuntime runtime = finder.find(options.getJavaPath());
			if (runtime == null)
				throw new IllegalStateException(i18n.get("java.invalid", Integer.valueOf(finder.getMinimum())));

			if (options.isDiagnose()) {
				printDiagnostics(paths, config, runtime, options);
				return 0;
			}

			boolean offline = options.isOffline();
			HttpClientLite http = new HttpClientLite(config);
			if (!offline && !options.isNoUpdates() && config.getBoolean("updates.enabled", true)) {
				UpdateManager updates = new UpdateManager(config, http, i18n);
				updates.checkStarter();
				updates.checkTlModLoader();
			}

			boolean allowUpdates = !offline && !options.isNoUpdates() && config.getBoolean("updates.enabled", true);
			TLauncherManager tlauncher = new TLauncherManager(paths, config, http, i18n, runtime.getMajorVersion());
			TLauncherInstallation installation = tlauncher.prepare(offline, allowUpdates, options.isNoJavaFx(),
					launcherVersion);
			TLModLoaderManager modLoader = new TLModLoaderManager(paths, config, http);
			TLModLoaderInstallation modLoaderInstallation = modLoader.prepare(offline);
			return new Launcher(paths, config, runtime).launch(installation, modLoaderInstallation,
					options.getLauncherArguments(), startupFinished);
		} catch (Throwable e) {
			startupFinished.run();
			Log.error("Startup failed", e);
			String message = i18n == null ? String.valueOf(e.getMessage())
					: i18n.get("startup.failed", String.valueOf(e.getMessage()));
			if (!GraphicsEnvironment.isHeadless()) {
				try {
					JOptionPane.showMessageDialog(null, message,
							i18n == null ? "TLModded Starter" : i18n.get("app.title"), JOptionPane.ERROR_MESSAGE);
				} catch (Throwable displayFailure) {
					System.err.println(message);
				}
			} else {
				System.err.println(message);
			}
			return 1;
		}
	}

	private static void printDiagnostics(AppPaths paths, StarterConfig config, JavaRuntime runtime,
			CliOptions options) {
		System.out.println("TLModded Starter " + StarterConfig.STARTER_VERSION);
		System.out.println("Platform: " + paths.getPlatform() + " (" + System.getProperty("os.name") + ")");
		System.out.println("Architecture: " + System.getProperty("os.arch"));
		System.out.println("Current Java: " + System.getProperty("java.version"));
		System.out.println("Selected Java: " + runtime);
		System.out.println("TLauncher folder: " + paths.getLauncherFolder());
		System.out.println("TLauncher starter folder: " + paths.getWorkDirectory());
		System.out.println("Configuration: " + config.getPath());
		System.out.println("TLModLoader enabled: " + config.getBoolean("tlmodloader.enabled", true));
		System.out.println("TLModLoader version: " + config.get("tlmodloader.version"));
		System.out.println("Updates enabled: " + config.getBoolean("updates.enabled", true));
		System.out.println("Force no-JavaFX: " + options.isNoJavaFx());
		System.out.println("No TLauncher or TLModLoader files were downloaded in diagnose mode.");
	}
}
