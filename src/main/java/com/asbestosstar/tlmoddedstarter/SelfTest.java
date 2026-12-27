package com.asbestosstar.tlmoddedstarter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dependency-free smoke tests runnable from release JARs. */
public final class SelfTest {
	private SelfTest() {
	}

	public static int run() {
		try {
			assertEquals(21, VersionUtil.javaMajor("21.0.2"), "Java 21 parsing");
			assertEquals(8, VersionUtil.javaMajor("1.8.0_402"), "Java 8 parsing");
			assertTrue(VersionUtil.compare("2.9358", "2.9350") > 0, "version comparison");
			assertEquals(21, JavaFinder.parseMajor("openjdk version \"21.0.10\" 2026-01-20"), "java -version parsing");

			Object parsed = MiniJson.parse("{\"a\":1,\"b\":[true,\"x\"],\"c\":null}");
			Map<String, Object> map = MiniJson.object(parsed);
			assertEquals(1L, ((Number) map.get("a")).longValue(), "JSON number");
			assertEquals("x", MiniJson.array(map.get("b")).get(1), "JSON array");

			List<String> args = ArgumentTokenizer.split("-Xmx2g \"hello world\" 'third value'");
			assertEquals(3, args.size(), "argument count");
			assertEquals("hello world", args.get(1), "double quote parsing");

			Map<String, String> replacement = new HashMap<String, String>();
			replacement.put("x", "value");
			assertEquals("a=value", Launcher.substitute("a=${x}", replacement), "placeholder substitution");

			TLauncherDescriptor descriptor = TLauncherDescriptor
					.parse("{\"appVersion\":\"1.2\",\"mainClass\":\"x.Main\",\"appArguments\":[],\"jvmArguments\":[],"
							+ "\"appFileRepo\":{\"repositories\":[\"https://example/\"],\"resources\":[{\"path\":\"a.jar\",\"relativeUrl\":\"a.jar\",\"size\":1}]},"
							+ "\"appResources\":{},\"appDependencies\":{}}");
			assertEquals("1.2", descriptor.getAppVersion(), "descriptor version");
			assertEquals("a.jar", descriptor.getAppFileRepo().getResources().get(0).getPath(), "descriptor resource");

			CliOptions noFxOptions = CliOptions.parse(new String[] { "--no-javafx" });
			assertTrue(noFxOptions.isNoJavaFx(), "--no-javafx parsing");

			testLaunchWrapperCommand();
			testJavaFxClassifierSelection();
			testNoJavaFxModeIsTransient();
			testExistingInstallationDiscovery();

			System.out.println("TLModded Starter self-test: PASS");
			return 0;
		} catch (Throwable e) {
			System.err.println("TLModded Starter self-test: FAIL: " + e.getMessage());
			e.printStackTrace(System.err);
			return 1;
		}
	}

	private static void testLaunchWrapperCommand() throws Exception {
		String previousHome = System.getProperty("user.home");
		Path temp = Files.createTempDirectory("tlmodded-wrapper-selftest-");
		try {
			System.setProperty("user.home", temp.toString());
			AppPaths paths = AppPaths.detect(null);
			StarterConfig config = StarterConfig.load(paths.getConfigFile());
			Path app = temp.resolve("app.jar").toAbsolutePath();
			Path oldDependency = temp.resolve("old-dependency.jar").toAbsolutePath();
			Path wrapper = temp.resolve("tlmodloader.jar").toAbsolutePath();
			Path asm = temp.resolve("asm.jar").toAbsolutePath();

			TLauncherInstallation installation = new TLauncherInstallation("2.9369", "original.Main",
					java.util.Arrays.asList(app.toString(), oldDependency.toString()),
					java.util.Collections.<String>emptyList(), java.util.Collections.<String>emptyList());
			TLModLoaderInstallation loader = new TLModLoaderInstallation("1.0.1",
					TLModLoaderManager.DEFAULT_WRAPPER_MAIN_CLASS, java.util.Arrays.asList(wrapper, asm));
			JavaRuntime runtime = new JavaRuntime(java.nio.file.Paths.get("java"), 21, "21", "self-test");
			List<String> command = new Launcher(paths, config, runtime).buildCommand(installation, loader,
					java.util.Collections.<String>emptyList());

			for (String value : command) {
				assertTrue(!value.startsWith("-javaagent:"), "LaunchWrapper must not use -javaagent");
			}
			int cpIndex = command.indexOf("-cp");
			assertTrue(cpIndex >= 0, "classpath option");
			List<String> cp = java.util.Arrays
					.asList(command.get(cpIndex + 1).split(java.util.regex.Pattern.quote(java.io.File.pathSeparator)));
			assertEquals(java.util.Arrays.asList(wrapper.toString(), asm.toString()), cp,
					"only TLModLoader and its dependencies on the JVM classpath");
			assertTrue(command.contains("-Dtlmodloader.launcherClasspath=" + app + java.io.File.pathSeparator
					+ oldDependency), "launcher and dependencies on the transforming classpath");
			assertTrue(command.contains("-Dtlmodloader.launcherMainClass=original.Main"),
					"wrapper receives the original main class");
			assertEquals(TLModLoaderManager.DEFAULT_WRAPPER_MAIN_CLASS, command.get(cpIndex + 2),
					"LaunchWrapper main class");

			List<String> unmodded = new Launcher(paths, config, runtime).buildCommand(installation, null,
					java.util.Collections.<String>emptyList());
			int unmoddedCp = unmodded.indexOf("-cp");
			assertEquals("original.Main", unmodded.get(unmoddedCp + 2), "original main class when disabled");

			List<TLModLoaderManager.MavenDependency> dependencies = TLModLoaderManager.dependencies(config);
			assertEquals(10, dependencies.size(), "TLModLoader dependency count");
			assertEquals("asm", dependencies.get(0).getArtifact(), "first TLModLoader dependency");
			assertEquals("access-widener", dependencies.get(7).getArtifact(), "access widener dependency");
			assertEquals("fabric-loader", dependencies.get(8).getArtifact(), "Fabric Loader runtime dependency");
			assertEquals("gson", dependencies.get(9).getArtifact(), "Gson runtime dependency");
			assertEquals("1.0.5", config.get("tlmodloader.version"), "default TLModLoader release");
			String github = "https://github.com/TLauncherModding/tlmodloader/releases/download/v1.0.5/tlmodloader-1.0.5.jar";
			assertEquals(github, config.expand(config.get("tlmodloader.url")), "GitHub wrapper download");
			Path oldConfig = temp.resolve("old.properties");
			String legacy = "https://repo1.maven.org/maven2/com/asbestosstar/tlmodloader/${version}/tlmodloader-${version}.jar";
			Files.write(oldConfig, java.util.Collections.singletonList("tlmodloader.url=" + legacy));
			StarterConfig migrated = StarterConfig.load(oldConfig);
			assertEquals(github, migrated.expand(migrated.get("tlmodloader.url")), "legacy wrapper URL migration");
			String custom = "https://mirror.example/tlmodloader-${version}.jar";
			Files.write(oldConfig, java.util.Collections.singletonList("tlmodloader.url=" + custom));
			assertEquals(custom, StarterConfig.load(oldConfig).get("tlmodloader.url"), "custom wrapper URL preserved");
			String release = "{\"tag_name\":\"v1.0.6\",\"assets\":[{\"name\":\"tlmodloader-1.0.6.jar\",\"state\":\"uploaded\"}]}";
			assertEquals("1.0.6", UpdateManager.loaderReleaseVersion(release), "GitHub update with wrapper asset");
			assertEquals("", UpdateManager.loaderReleaseVersion(release.replace("uploaded", "new")),
					"ignore incomplete releases");
		} finally {
			if (previousHome == null)
				System.clearProperty("user.home");
			else
				System.setProperty("user.home", previousHome);
			deleteTree(temp);
		}
	}

	private static void testJavaFxClassifierSelection() {
		assertTrue(SolarisSparcJavaFx.supports(Platform.SOLARIS, "sparcv9"), "Solaris SPARC V9 port");
		assertTrue(SolarisSparcJavaFx.supports(Platform.SOLARIS, "sparc64"), "Solaris SPARC64 port");
		assertTrue(!SolarisSparcJavaFx.supports(Platform.SOLARIS, "amd64"), "no port on Solaris x64");
		assertTrue(!SolarisSparcJavaFx.supports(Platform.LINUX, "sparc64"), "no port on Linux SPARC64");
		JavaFxPlatform.Artifact artifact = JavaFxPlatform
				.parse(java.nio.file.Paths.get("javafx-graphics-21.0.11-win.jar"));
		assertTrue(artifact != null, "JavaFX classifier parsing");
		assertEquals("javafx-graphics", artifact.getArtifact(), "JavaFX artifact name");
		assertEquals("21.0.11", artifact.getVersion(), "JavaFX artifact version");
		assertEquals("win", artifact.getClassifier(), "JavaFX source classifier");
		assertEquals("linux", JavaFxPlatform.classifier(Platform.LINUX, "x86_64"), "Linux x64 JavaFX classifier");
		assertEquals("linux-aarch64", JavaFxPlatform.classifier(Platform.LINUX, "aarch64"),
				"Linux ARM64 JavaFX classifier");
		assertEquals("mac-aarch64", JavaFxPlatform.classifier(Platform.MACOS, "arm64"),
				"macOS ARM64 JavaFX classifier");
		assertEquals("javafx-graphics-21.0.11-linux.jar", artifact.fileName("linux"), "JavaFX replacement filename");
		assertTrue(JavaFxPlatform.isJavaFxJar(java.nio.file.Paths.get("javafx-controls-21-linux.jar")),
				"JavaFX JAR detection");
		assertTrue(JavaFxPlatform.macOsTooOldForJavaFx21(Platform.MACOS, "10.15.7",
				java.util.Arrays.asList("javafx-graphics-21.0.11-mac.jar")), "JavaFX 21 old macOS detection");
	}

	private static void testNoJavaFxModeIsTransient() throws Exception {
		String previousHome = System.getProperty("user.home");
		Path temp = Files.createTempDirectory("tlmodded-no-javafx-selftest-");
		try {
			System.setProperty("user.home", temp.toString());
			AppPaths paths = AppPaths.detect(null);
			Files.createDirectories(paths.getWorkDirectory().resolve("dependencies"));
			Path app = paths.getWorkDirectory().resolve("original-TLauncher-2.6.jar");
			Path normal = paths.getWorkDirectory().resolve("dependencies/example.jar");
			Path javafx = paths.getWorkDirectory().resolve("dependencies/javafx-graphics-21.0.11-win.jar");
			Files.write(app, new byte[] { 1 });
			Files.write(normal, new byte[] { 2 });
			Files.write(javafx, new byte[] { 3 });

			TLauncherInstallation complete = new TLauncherInstallation("2.6", "original.Main",
					java.util.Arrays.asList(app.toString(), normal.toString(), javafx.toString()),
					java.util.Arrays.asList("-Xmx1g", "--add-opens=javafx.web/javafx.scene.web=ALL-UNNAMED"),
					java.util.Collections.<String>emptyList());
			complete.save(paths.getInstallMetadata());

			StarterConfig config = StarterConfig.load(paths.getConfigFile());
			TLauncherInstallation active = new TLauncherManager(paths, config, new HttpClientLite(config),
					new I18n(config.locale())).prepare(true, false, true);
			assertEquals(2, active.getClasspath().size(), "no-JavaFX active classpath size");
			for (String item : active.getClasspath()) {
				assertTrue(!JavaFxPlatform.isJavaFxJar(java.nio.file.Paths.get(item)),
						"JavaFX removed from active classpath");
			}
			assertTrue(active.getJvmArguments().contains("-Dtlmodded.noJavaFx=true"), "no-JavaFX marker property");
			for (String argument : active.getJvmArguments()) {
				assertTrue(!argument.toLowerCase(java.util.Locale.ROOT).contains("javafx."),
						"JavaFX module flags removed");
			}

			TLauncherInstallation saved = TLauncherInstallation.load(paths.getInstallMetadata());
			assertEquals(3, saved.getClasspath().size(), "no-JavaFX mode is not persisted");
		} finally {
			if (previousHome == null)
				System.clearProperty("user.home");
			else
				System.setProperty("user.home", previousHome);
			deleteTree(temp);
		}
	}

	private static void testExistingInstallationDiscovery() throws Exception {
		String previousHome = System.getProperty("user.home");
		Path temp = Files.createTempDirectory("tlmodded-selftest-");
		try {
			System.setProperty("user.home", temp.toString());
			AppPaths paths = AppPaths.detect(null);
			Files.createDirectories(paths.getWorkDirectory().resolve("dependencies"));
			Files.write(paths.getWorkDirectory().resolve("original-TLauncher-2.5.jar"), new byte[] { 1 });
			Files.write(paths.getWorkDirectory().resolve("dependencies").resolve("example.jar"), new byte[] { 2 });
			String desired = JavaFxPlatform.classifier(paths.getPlatform(), System.getProperty("os.arch", ""));
			if (desired != null) {
				String wrong = desired.equals("win") ? "linux" : "win";
				Files.write(paths.getWorkDirectory().resolve("dependencies")
						.resolve("javafx-graphics-21.0.11-" + wrong + ".jar"), new byte[] { 3 });
				Files.write(paths.getWorkDirectory().resolve("dependencies")
						.resolve("javafx-graphics-21.0.11-" + desired + ".jar"), new byte[] { 4 });
			}
			StarterConfig config = StarterConfig.load(paths.getConfigFile());
			TLauncherInstallation install = new TLauncherManager(paths, config, new HttpClientLite(config),
					new I18n(config.locale())).prepare(true, false);
			assertEquals("2.5", install.getVersion(), "existing TLauncher version");
			assertEquals(desired == null ? 4 : 3, install.getClasspath().size(), "existing TLauncher classpath");
			if (desired != null) {
				boolean foundDesired = false;
				for (String item : install.getClasspath()) {
					assertTrue(!item.endsWith("-win.jar") || desired.equals("win"),
							"foreign JavaFX classifier excluded");
					if (item.endsWith("-" + desired + ".jar"))
						foundDesired = true;
				}
				assertTrue(foundDesired, "host JavaFX classifier retained");
			}
			assertTrue(Files.isRegularFile(paths.getStarterJson()), "starter.json creation");
			assertTrue(Files.isRegularFile(paths.getDomainAvailabilityJson()), "domainAvailability.json creation");
		} finally {
			if (previousHome == null)
				System.clearProperty("user.home");
			else
				System.setProperty("user.home", previousHome);
			deleteTree(temp);
		}
	}

	private static void deleteTree(Path root) throws Exception {
		if (!Files.exists(root))
			return;
		Files.walkFileTree(root, new java.nio.file.SimpleFileVisitor<Path>() {
			@Override
			public java.nio.file.FileVisitResult visitFile(Path file, java.nio.file.attribute.BasicFileAttributes attrs)
					throws java.io.IOException {
				Files.deleteIfExists(file);
				return java.nio.file.FileVisitResult.CONTINUE;
			}

			@Override
			public java.nio.file.FileVisitResult postVisitDirectory(Path dir, java.io.IOException exc)
					throws java.io.IOException {
				Files.deleteIfExists(dir);
				return java.nio.file.FileVisitResult.CONTINUE;
			}
		});
	}

	private static void assertTrue(boolean value, String name) {
		if (!value)
			throw new AssertionError(name);
	}

	private static void assertEquals(Object expected, Object actual, String name) {
		if (expected == null ? actual != null : !expected.equals(actual)) {
			throw new AssertionError(name + ": expected " + expected + " but got " + actual);
		}
	}
}
