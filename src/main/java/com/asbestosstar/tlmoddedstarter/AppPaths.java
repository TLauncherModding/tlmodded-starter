package com.asbestosstar.tlmoddedstarter;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * TLauncher-compatible paths plus TLModded Starter's own configuration files.
 */
public final class AppPaths {
	private final Platform platform;
	private final Path launcherFolder;
	private final Path workDirectory;
	private final Path configFile;

	private AppPaths(Platform platform, Path launcherFolder, Path workDirectory, Path configFile) {
		this.platform = platform;
		this.launcherFolder = launcherFolder;
		this.workDirectory = workDirectory;
		this.configFile = configFile;
	}

	public static AppPaths detect(String overrideConfigPath) {
		Platform platform = Platform.current();
		String home = System.getProperty("user.home", ".");
		Path launcherFolder;
		if (platform == Platform.MACOS) {
			Path appSupport = Paths.get(home, "Library", "Application Support");
			Path lower = appSupport.resolve("tlauncher");
			Path upper = appSupport.resolve("TLauncher");
			launcherFolder = upper.toFile().exists() && !lower.toFile().exists() ? upper : lower;
		} else if (platform == Platform.WINDOWS) {
			String appData = System.getenv("APPDATA");
			launcherFolder = Paths.get(appData == null || appData.trim().isEmpty() ? home : appData, ".tlauncher");
		} else {
			launcherFolder = Paths.get(home, ".tlauncher");
		}
		Path config = overrideConfigPath == null ? launcherFolder.resolve("tlmodded-starter.properties")
				: Paths.get(overrideConfigPath).toAbsolutePath().normalize();
		return new AppPaths(platform, launcherFolder.toAbsolutePath().normalize(),
				launcherFolder.resolve("starter").toAbsolutePath().normalize(), config);
	}

	public Platform getPlatform() {
		return platform;
	}

	public Path getLauncherFolder() {
		return launcherFolder;
	}

	public Path getWorkDirectory() {
		return workDirectory;
	}

	public Path getConfigFile() {
		return configFile;
	}

	public Path getStarterJson() {
		return workDirectory.resolve("starter.json");
	}

	public Path getDomainAvailabilityJson() {
		return workDirectory.resolve("domainAvailability.json");
	}

	public Path getInstallMetadata() {
		return workDirectory.resolve("tlmodded-install.properties");
	}

	public Path getTlModLoaderDirectory() {
		return workDirectory.resolve("tlmodloader");
	}

	public Path getLogFile() {
		return workDirectory.resolve("logs").resolve("tlmodded-starter.log");
	}

	public static String executableName(Platform platform) {
		return platform.isWindowsLike() ? "java.exe" : "java";
	}

	@Override
	public String toString() {
		return "AppPaths{" + platform + ", launcherFolder=" + launcherFolder + ", workDirectory=" + workDirectory
				+ ", configFile=" + configFile + File.pathSeparator + "}";
	}
}
