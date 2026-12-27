package com.asbestosstar.tlmoddedstarter;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Locates an existing TLauncher installation or bootstraps one from its public
 * manifests.
 */
public final class TLauncherManager {
	private final AppPaths paths;
	private final StarterConfig config;
	private final HttpClientLite http;
	private final I18n i18n;
	private final OptionalUpdatePrompter prompts;
	private final int javaMajor;

	public TLauncherManager(AppPaths paths, StarterConfig config, HttpClientLite http, I18n i18n) {
		this(paths, config, http, i18n, VersionUtil.javaMajor(System.getProperty("java.version")));
	}

	TLauncherManager(AppPaths paths, StarterConfig config, HttpClientLite http, I18n i18n, int javaMajor) {
		this.javaMajor = javaMajor;
		this.paths = paths;
		this.config = config;
		this.http = http;
		this.i18n = i18n;
		this.prompts = new OptionalUpdatePrompter(config, i18n);
	}

	public TLauncherInstallation prepare(boolean offline, boolean allowUpdates) throws IOException {
		return prepare(offline, allowUpdates, false);
	}

	public TLauncherInstallation prepare(boolean offline, boolean allowUpdates, boolean forceNoJavaFx)
			throws IOException {
		return prepare(offline, allowUpdates, forceNoJavaFx, version -> { });
	}

	TLauncherInstallation prepare(boolean offline, boolean allowUpdates, boolean forceNoJavaFx,
			Consumer<String> launcherVersion) throws IOException {
		Files.createDirectories(paths.getWorkDirectory());
		ensureCompatibilityFiles();

		TLauncherInstallation configured = fromExplicitConfiguration();
		if (configured != null) {
			launcherVersion.accept(configured.getVersion());
			configured = normaliseForPlatform(configured, offline, forceNoJavaFx);
			ensureStarterJson(configured.getVersion());
			return configured;
		}

		TLauncherInstallation existing = TLauncherInstallation.load(paths.getInstallMetadata());
		if (existing == null)
			existing = discoverExisting();
		if (existing != null) {
			launcherVersion.accept(existing.getVersion());
			existing = normaliseForPlatform(existing, offline, forceNoJavaFx);
		}

		if (offline) {
			if (existing == null)
				throw new IOException(i18n.get("tlauncher.missing.offline"));
			ensureStarterJson(existing.getVersion());
			return existing;
		}

		String selected = config.get("tlauncher.version", "latest");
		boolean pinned = !"latest".equalsIgnoreCase(selected);
		if (existing != null && pinned && selected.equals(existing.getVersion())) {
			ensureStarterJson(existing.getVersion());
			return existing;
		}
		if (existing != null && !pinned && (!allowUpdates || !prompts.mayPrompt("tlauncher"))) {
			ensureStarterJson(existing.getVersion());
			return existing;
		}

		TLauncherDescriptor remote = fetchDescriptor();
		if (existing == null) {
			Log.info("No existing TLauncher installation was found; installing " + remote.getAppVersion());
			return install(remote, forceNoJavaFx, launcherVersion);
		}

		if (pinned && !remote.getAppVersion().equals(existing.getVersion())) {
			Log.info("Installing explicitly selected TLauncher build " + remote.getAppVersion());
			return install(remote, forceNoJavaFx, launcherVersion);
		}

		if (VersionUtil.compare(remote.getAppVersion(), existing.getVersion()) > 0) {
			OptionalUpdatePrompter.Choice choice = prompts.prompt("tlauncher", "TLauncher", existing.getVersion(),
					remote.getAppVersion());
			if (choice == OptionalUpdatePrompter.Choice.UPDATE)
				return install(remote, forceNoJavaFx, launcherVersion);
		}
		ensureStarterJson(existing.getVersion());
		return existing;
	}

	private TLauncherInstallation fromExplicitConfiguration() {
		String jarValue = config.get("tlauncher.jar");
		if (jarValue.isEmpty())
			return null;
		Path jar = Paths.get(jarValue).toAbsolutePath().normalize();
		if (!Files.isRegularFile(jar))
			return null;
		List<String> cp = new ArrayList<String>();
		cp.add(jar.toString());
		for (String item : config.get("tlauncher.classpath").split(java.util.regex.Pattern.quote(File.pathSeparator))) {
			if (!item.trim().isEmpty())
				cp.add(Paths.get(item.trim()).toAbsolutePath().normalize().toString());
		}
		return new TLauncherInstallation(extractVersion(jar.getFileName().toString()),
				config.get("tlauncher.mainClass", "org.tlauncher.tlauncher.rmo.TLauncher"), cp,
				chooseArguments(ArgumentTokenizer.split(config.get("tlauncher.jvmArgs")), defaultJvmArguments()),
				chooseArguments(ArgumentTokenizer.split(config.get("tlauncher.appArgs")), defaultAppArguments()));
	}

	private TLauncherInstallation discoverExisting() throws IOException {
		final List<Path> appJars = new ArrayList<Path>();
		if (Files.isDirectory(paths.getWorkDirectory())) {
			try (java.nio.file.DirectoryStream<Path> stream = Files.newDirectoryStream(paths.getWorkDirectory(),
					"original-TLauncher-*.jar")) {
				for (Path p : stream)
					if (Files.isRegularFile(p))
						appJars.add(p);
			}
		}
		if (appJars.isEmpty())
			return null;
		Collections.sort(appJars, new Comparator<Path>() {
			@Override
			public int compare(Path a, Path b) {
				return -VersionUtil.compare(extractVersion(a.getFileName().toString()),
						extractVersion(b.getFileName().toString()));
			}
		});
		Path appJar = appJars.get(0);
		List<String> classpath = new ArrayList<String>();
		classpath.add(appJar.toAbsolutePath().toString());
		final List<Path> dependencies = new ArrayList<Path>();
		Path dependencyRoot = paths.getWorkDirectory().resolve("dependencies");
		if (Files.isDirectory(dependencyRoot)) {
			Files.walkFileTree(dependencyRoot, new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
					if (file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
						dependencies.add(file);
					return FileVisitResult.CONTINUE;
				}
			});
		}
		Collections.sort(dependencies);
		for (Path p : dependencies)
			classpath.add(p.toAbsolutePath().toString());
		List<String> configuredJvm = ArgumentTokenizer.split(config.get("tlauncher.jvmArgs"));
		List<String> configuredApp = ArgumentTokenizer.split(config.get("tlauncher.appArgs"));
		TLauncherInstallation installation = new TLauncherInstallation(extractVersion(appJar.getFileName().toString()),
				config.get("tlauncher.mainClass", "org.tlauncher.tlauncher.rmo.TLauncher"), classpath,
				chooseArguments(configuredJvm, defaultJvmArguments()),
				chooseArguments(configuredApp, defaultAppArguments()));
		installation.save(paths.getInstallMetadata());
		Log.info("Using existing TLauncher installation " + installation.getVersion());
		return installation;
	}

	private TLauncherDescriptor fetchDescriptor() throws IOException {
		String selected = config.get("tlauncher.version", "latest");
		String suffix = "latest".equalsIgnoreCase(selected) ? "appConfig.json" : selected + "/appConfig.json";
		IOException last = null;
		for (String base : config.getCsv("tlauncher.repositoryBases")) {
			try {
				String url = joinUrl(base, suffix);
				Log.info("Reading TLauncher descriptor " + url);
				return TLauncherDescriptor.parse(http.getText(url));
			} catch (IOException e) {
				last = e;
			}
		}
		throw last == null ? new IOException("No TLauncher repositories configured") : last;
	}

	private TLauncherInstallation install(TLauncherDescriptor descriptor, boolean forceNoJavaFx,
			Consumer<String> launcherVersion) throws IOException {
		launcherVersion.accept(descriptor.getAppVersion());
		Log.info("Installing TLauncher " + descriptor.getAppVersion() + " without downloading its Java runtime");
		List<Path> appFiles = downloadRepo(descriptor.getAppFileRepo());
		TLauncherDescriptor.Repo dependencies = downloadManifestRepo(descriptor.getAppDependencies(), "dependencies",
				forceNoJavaFx);
		downloadManifestRepo(descriptor.getAppResources(), "resources", false);
		boolean skipJavaFx = shouldSkipJavaFxForFreshInstall(dependencies, forceNoJavaFx);
		List<Path> dependencyFiles = pathsForRepo(dependencies, skipJavaFx);

		if (appFiles.isEmpty())
			throw new IOException("TLauncher descriptor did not contain an application JAR");
		List<String> classpath = new ArrayList<String>();
		for (Path p : appFiles)
			if (p.getFileName().toString().endsWith(".jar"))
				classpath.add(p.toAbsolutePath().toString());
		for (Path p : dependencyFiles)
			if (p.getFileName().toString().endsWith(".jar"))
				classpath.add(p.toAbsolutePath().toString());
		if (classpath.isEmpty())
			throw new IOException("TLauncher classpath is empty after installation");

		List<String> jvmArgs = chooseArguments(ArgumentTokenizer.split(config.get("tlauncher.jvmArgs")),
				descriptor.getJvmArguments());
		List<String> appArgs = chooseArguments(ArgumentTokenizer.split(config.get("tlauncher.appArgs")),
				descriptor.getAppArguments());
		TLauncherInstallation installation = new TLauncherInstallation(descriptor.getAppVersion(),
				descriptor.getMainClass(), classpath, jvmArgs, appArgs);
		// Save the complete installation first. A no-JavaFX launch is intentionally
		// transient so a later normal run can use JavaFX again.
		installation.save(paths.getInstallMetadata());
		installation = normaliseForPlatform(installation, false, forceNoJavaFx);
		writeStarterJson(descriptor.getAppVersion());
		return installation;
	}

	private TLauncherDescriptor.Repo downloadManifestRepo(TLauncherDescriptor.Repo wrapper, String label,
			boolean forceNoJavaFx) throws IOException {
		if (wrapper == null || wrapper.getResources().isEmpty())
			return TLauncherDescriptor.Repo.parse(null);
		TLauncherDescriptor.Resource manifest = wrapper.getResources().get(0);
		String text = getResourceText(wrapper, manifest);
		TLauncherDescriptor.Repo actual = TLauncherDescriptor.Repo.parse(MiniJson.parse(text));
		boolean skipJavaFx = shouldSkipJavaFxForFreshInstall(actual, forceNoJavaFx);
		Log.info("Downloading TLauncher " + label + " manifest resources: " + actual.getResources().size()
				+ (skipJavaFx ? " (JavaFX entries skipped)" : ""));
		downloadRepo(actual, skipJavaFx);
		return actual;
	}

	private boolean shouldSkipJavaFxForFreshInstall(TLauncherDescriptor.Repo repo, boolean forceNoJavaFx) {
		if (forceNoJavaFx)
			return true;
		if (JavaFxPlatform.classifier(paths.getPlatform(), System.getProperty("os.arch", "")) == null)
			return true;
		if (paths.getPlatform() != Platform.MACOS)
			return false;
		List<String> candidates = new ArrayList<String>();
		for (TLauncherDescriptor.Resource resource : repo.getResources()) {
			candidates.add(resource.getPath());
		}
		return JavaFxPlatform.macOsTooOldForJavaFx21(paths.getPlatform(), System.getProperty("os.version", ""),
				candidates);
	}

	private String getResourceText(TLauncherDescriptor.Repo repo, TLauncherDescriptor.Resource resource)
			throws IOException {
		String safeName = resource.getPath().replace('\\', '_').replace('/', '_');
		Path cached = paths.getWorkDirectory().resolve("cache").resolve("tlmodded-manifests").resolve(safeName)
				.normalize();
		if (!validExisting(cached, resource)) {
			IOException last = null;
			for (String url : candidateUrls(repo, resource)) {
				try {
					http.download(url, cached);
					verify(cached, resource);
					last = null;
					break;
				} catch (IOException e) {
					last = e;
					Files.deleteIfExists(cached);
				}
			}
			if (last != null)
				throw last;
		}
		return new String(Files.readAllBytes(cached), StandardCharsets.UTF_8);
	}

	private List<Path> downloadRepo(TLauncherDescriptor.Repo repo) throws IOException {
		return downloadRepo(repo, false);
	}

	private List<Path> downloadRepo(TLauncherDescriptor.Repo repo, boolean skipJavaFx) throws IOException {
		if (repo == null)
			return Collections.emptyList();
		List<Path> result = new ArrayList<Path>();
		List<TLauncherDescriptor.Resource> links = new ArrayList<TLauncherDescriptor.Resource>();
		for (TLauncherDescriptor.Resource resource : repo.getResources()) {
			if (skipJavaFx && JavaFxPlatform.isJavaFxJar(Paths.get(resource.getPath())))
				continue;
			if (!resource.getLink().isEmpty()) {
				links.add(resource);
				continue;
			}
			Path target = safeTarget(resource.getPath());
			if (!validExisting(target, resource)) {
				IOException last = null;
				for (String url : candidateUrls(repo, resource)) {
					try {
						Log.info("Downloading " + resource.getPath());
						http.download(url, target);
						verify(target, resource);
						last = null;
						break;
					} catch (IOException e) {
						last = e;
						Files.deleteIfExists(target);
					}
				}
				if (last != null)
					throw last;
			}
			makeExecutable(target, resource.isExecutable());
			result.add(target);
		}
		for (TLauncherDescriptor.Resource resource : links) {
			Path link = safeTarget(resource.getPath());
			Path target = safeTarget(resource.getLink());
			Files.createDirectories(link.getParent());
			Files.deleteIfExists(link);
			try {
				Files.createSymbolicLink(link, target.toAbsolutePath());
			} catch (Exception unsupported) {
				if (!Files.exists(target))
					throw new IOException("Link target does not exist: " + target, unsupported);
				Files.copy(target, link, StandardCopyOption.REPLACE_EXISTING);
			}
			result.add(link);
		}
		return result;
	}

	private List<Path> pathsForRepo(TLauncherDescriptor.Repo repo, boolean skipJavaFx) throws IOException {
		List<Path> result = new ArrayList<Path>();
		for (TLauncherDescriptor.Resource resource : repo.getResources()) {
			if (skipJavaFx && JavaFxPlatform.isJavaFxJar(Paths.get(resource.getPath())))
				continue;
			result.add(safeTarget(resource.getPath()));
		}
		return result;
	}

	private Path safeTarget(String relative) throws IOException {
		Path target = paths.getWorkDirectory().resolve(relative).normalize();
		if (!target.startsWith(paths.getWorkDirectory()))
			throw new IOException("Repository path escapes work directory: " + relative);
		return target;
	}

	private boolean validExisting(Path target, TLauncherDescriptor.Resource resource) {
		try {
			verify(target, resource);
			return true;
		} catch (IOException e) {
			return false;
		}
	}

	private static void verify(Path target, TLauncherDescriptor.Resource resource) throws IOException {
		if (!Files.isRegularFile(target))
			throw new IOException("Missing file " + target);
		if (resource.getSize() >= 0 && Files.size(target) != resource.getSize()) {
			throw new IOException("Size mismatch for " + target);
		}
		if (!resource.getSha1().isEmpty()) {
			String actual = Hashes.digest(target, "SHA-1");
			if (!resource.getSha1().equalsIgnoreCase(actual))
				throw new IOException("SHA-1 mismatch for " + target);
		}
	}

	private static void makeExecutable(Path path, boolean executable) {
		if (!executable)
			return;
		try {
			Set<PosixFilePermission> permissions = new HashSet<PosixFilePermission>(
					Files.getPosixFilePermissions(path));
			permissions.add(PosixFilePermission.OWNER_EXECUTE);
			permissions.add(PosixFilePermission.GROUP_EXECUTE);
			permissions.add(PosixFilePermission.OTHERS_EXECUTE);
			Files.setPosixFilePermissions(path, permissions);
		} catch (Exception ignored) {
			path.toFile().setExecutable(true, false);
		}
	}

	private List<String> candidateUrls(TLauncherDescriptor.Repo repo, TLauncherDescriptor.Resource resource) {
		List<String> urls = new ArrayList<String>();
		for (String direct : resource.getUrls()) {
			if (direct.startsWith("http://") || direct.startsWith("https://"))
				urls.add(direct);
		}
		for (String base : repo.getRepositories())
			urls.add(joinUrl(base, resource.getRelativeUrl()));
		return urls;
	}

	private static String joinUrl(String base, String relative) {
		return (base.endsWith("/") ? base : base + "/") + (relative.startsWith("/") ? relative.substring(1) : relative);
	}

	private TLauncherInstallation normaliseForPlatform(TLauncherInstallation installation, boolean offline,
			boolean forceNoJavaFx) throws IOException {
		List<String> originalClasspath = installation.getClasspath();
		boolean hasJavaFx = containsJavaFx(originalClasspath);

		if (forceNoJavaFx) {
			Log.warn(
					"JavaFX disabled for this run by --no-javafx. Some launcher panels or modules may use fallbacks or lose features.");
			return withoutJavaFx(installation);
		}

		if (SolarisSparcJavaFx.supports(paths.getPlatform(), System.getProperty("os.arch"))) {
			try {
				return SolarisSparcJavaFx.prepare(installation, paths.getWorkDirectory(), http, offline, javaMajor);
			} catch (IOException failure) {
				Log.warn("Solaris SPARC64 JavaFX unavailable; starting without JavaFX: " + failure.getMessage());
				return withoutJavaFx(installation);
			}
		}

		if (!hasJavaFx) {
			Log.info("No JavaFX JARs were found; starting TLauncher without JavaFX.");
			return withoutJavaFx(installation);
		}

		if (JavaFxPlatform.macOsTooOldForJavaFx21(paths.getPlatform(), System.getProperty("os.version", ""),
				originalClasspath)) {
			Log.warn("JavaFX 21 requires macOS 11 or later; starting without JavaFX on macOS "
					+ System.getProperty("os.version", "unknown") + ".");
			return withoutJavaFx(installation);
		}

		String desiredClassifier = JavaFxPlatform.classifier(paths.getPlatform(), System.getProperty("os.arch", ""));
		if (desiredClassifier == null) {
			Log.warn("No supported OpenJFX native classifier is available for " + paths.getPlatform() + "/"
					+ System.getProperty("os.arch", "unknown") + "; starting without JavaFX.");
			return withoutJavaFx(installation);
		}

		try {
			List<String> repaired = repairJavaFxClasspath(originalClasspath, offline, desiredClassifier);
			if (!containsMatchingJavaFxGraphics(repaired, desiredClassifier)) {
				Log.warn("A usable JavaFX graphics classifier was not found; starting without JavaFX.");
				return withoutJavaFx(installation);
			}
			if (repaired.equals(originalClasspath))
				return installation;
			TLauncherInstallation normalised = new TLauncherInstallation(installation.getVersion(),
					installation.getMainClass(), repaired, installation.getJvmArguments(),
					installation.getAppArguments());
			// A successful platform repair is safe to persist. Unlike no-JavaFX mode,
			// it preserves JavaFX and prevents the stale foreign classifier returning.
			normalised.save(paths.getInstallMetadata());
			return normalised;
		} catch (IOException repairFailure) {
			Log.warn("JavaFX could not be prepared for this system; starting without JavaFX instead. Cause: "
					+ repairFailure.getMessage());
			return withoutJavaFx(installation);
		}
	}

	private static boolean containsJavaFx(List<String> classpath) {
		for (String item : classpath) {
			if (JavaFxPlatform.isJavaFxJar(Paths.get(item)))
				return true;
		}
		return false;
	}

	private static boolean containsMatchingJavaFxGraphics(List<String> classpath, String classifier) {
		for (String item : classpath) {
			JavaFxPlatform.Artifact artifact = JavaFxPlatform.parse(Paths.get(item));
			if (artifact != null && "javafx-graphics".equalsIgnoreCase(artifact.getArtifact())
					&& classifier.equalsIgnoreCase(artifact.getClassifier()))
				return true;
		}
		return false;
	}

	private static TLauncherInstallation withoutJavaFx(TLauncherInstallation installation) {
		List<String> classpath = new ArrayList<String>();
		for (String item : installation.getClasspath()) {
			if (!JavaFxPlatform.isJavaFxJar(Paths.get(item)))
				classpath.add(item);
		}

		List<String> jvmArguments = new ArrayList<String>();
		for (String argument : installation.getJvmArguments()) {
			String lower = argument.toLowerCase(java.util.Locale.ROOT);
			if (lower.contains("javafx."))
				continue;
			if (lower.startsWith("-dtlmodded.nojavafx="))
				continue;
			jvmArguments.add(argument);
		}
		jvmArguments.add("-Dtlmodded.noJavaFx=true");

		return new TLauncherInstallation(installation.getVersion(), installation.getMainClass(), classpath,
				jvmArguments, installation.getAppArguments());
	}

	private List<String> repairJavaFxClasspath(List<String> classpath, boolean offline, String desiredClassifier)
			throws IOException {
		LinkedHashSet<String> result = new LinkedHashSet<String>();
		for (String item : classpath) {
			Path original = Paths.get(item).toAbsolutePath().normalize();
			JavaFxPlatform.Artifact artifact = JavaFxPlatform.parse(original);
			if (artifact == null || desiredClassifier.equals(artifact.getClassifier())) {
				result.add(original.toString());
				continue;
			}

			Path replacement = original.resolveSibling(artifact.fileName(desiredClassifier));
			if (!Files.isRegularFile(replacement)) {
				if (offline) {
					throw new IOException("TLauncher has " + original.getFileName() + " but requires "
							+ replacement.getFileName() + " on " + paths.getPlatform());
				}
				downloadJavaFxArtifact(artifact, desiredClassifier, replacement);
			}
			Log.warn("Ignoring incompatible JavaFX JAR " + original.getFileName() + " on " + paths.getPlatform()
					+ "; using " + replacement.getFileName());
			result.add(replacement.toString());
		}
		return new ArrayList<String>(result);
	}

	private void downloadJavaFxArtifact(JavaFxPlatform.Artifact artifact, String classifier, Path destination)
			throws IOException {
		IOException last = null;
		for (String base : config.getCsv("tlauncher.javafxRepositoryBases")) {
			String url = joinUrl(base, artifact.mavenPath(classifier));
			try {
				Log.info("Downloading platform JavaFX dependency " + destination.getFileName() + " from " + url);
				http.download(url, destination);
				String expected = http.getText(url + ".sha1").trim();
				int whitespace = firstWhitespace(expected);
				if (whitespace >= 0)
					expected = expected.substring(0, whitespace);
				if (!expected.matches("(?i)[0-9a-f]{40}")) {
					throw new IOException("Invalid SHA-1 response for " + url);
				}
				String actual = Hashes.digest(destination, "SHA-1");
				if (!expected.equalsIgnoreCase(actual)) {
					throw new IOException("SHA-1 mismatch for " + destination);
				}
				return;
			} catch (IOException e) {
				last = e;
				Files.deleteIfExists(destination);
			}
		}
		throw last == null ? new IOException("No JavaFX repositories configured") : last;
	}

	private static int firstWhitespace(String value) {
		for (int i = 0; i < value.length(); i++)
			if (Character.isWhitespace(value.charAt(i)))
				return i;
		return -1;
	}

	private void ensureCompatibilityFiles() throws IOException {
		Files.createDirectories(paths.getWorkDirectory());
		if (!Files.exists(paths.getDomainAvailabilityJson())) {
			Files.write(paths.getDomainAvailabilityJson(), "{}\n".getBytes(StandardCharsets.UTF_8));
		}
	}

	private void ensureStarterJson(String version) throws IOException {
		if (!Files.exists(paths.getStarterJson()))
			writeStarterJson(version);
	}

	private void writeStarterJson(String version) throws IOException {
		if (Files.exists(paths.getStarterJson()))
			return;
		String v = version == null ? "" : version;
		String json = "{\n" + "  \"currentAppVersion\": \"" + escape(v) + "\",\n" + "  \"skipUpdateVersion\": null,\n"
				+ "  \"updaterDelay\": 0,\n" + "  \"lang\": \"" + escape(config.locale().toString()) + "\",\n"
				+ "  \"country\": \"" + escape(config.get("tlauncher.country")) + "\"\n" + "}\n";
		Files.write(paths.getStarterJson(), json.getBytes(StandardCharsets.UTF_8));
	}

	private static String escape(String value) {
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	private static List<String> chooseArguments(List<String> configured, List<String> defaults) {
		return configured.isEmpty() ? new ArrayList<String>(defaults) : configured;
	}

	static List<String> defaultJvmArguments() {
		List<String> args = new ArrayList<String>();
		Collections.addAll(args, "-Dsun.java2d.uiScale.enabled=false", "-Xmx1536m", "-Dfile.encoding=UTF8",
				"-Djava.net.preferIPv4Stack=true", "--add-opens=java.base/java.lang=ALL-UNNAMED",
				"--add-opens=java.base/java.time=ALL-UNNAMED", "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
				"--add-opens=java.desktop/sun.awt.image=ALL-UNNAMED", "--add-opens=java.desktop/sun.java2d=ALL-UNNAMED",
				"--add-opens=java.desktop/java.awt.color=ALL-UNNAMED",
				"--add-opens=java.desktop/java.awt.image=ALL-UNNAMED",
				"--add-opens=java.desktop/com.apple.eawt=ALL-UNNAMED",
				"--add-opens=java.base/java.util.regex=ALL-UNNAMED", "--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
				"--add-opens=java.desktop/java.beans=ALL-UNNAMED",
				"--add-opens=javafx.web/com.sun.webkit.network=ALL-UNNAMED",
				"--add-opens=javafx.web/javafx.scene.web=ALL-UNNAMED",
				"--add-opens=javafx.web/com.sun.webkit=ALL-UNNAMED",
				"--add-opens=javafx.web/com.sun.webkit.event=ALL-UNNAMED");
		return args;
	}

	static List<String> defaultAppArguments() {
		List<String> args = new ArrayList<String>();
		Collections.addAll(args, "-starterConfig=${starterConfig}", "-requireUpdate=${requireUpdate}",
				"-currentAppVersion=${currentAppVersion}",
				"-starterDomainAvailabilityV1=${starterDomainAvailabilityV1}", "-country=${country}",
				"-starterJVM=${starterJVM}", "-starterWorkingDirectory=${starterWorkingDirectory}",
				"-starterJarFile=${starterJarFile}", "-starterFileEncoding=${starterFileEncoding}");
		return args;
	}

	static String extractVersion(String fileName) {
		String prefix = "original-TLauncher-";
		String suffix = ".jar";
		if (fileName.startsWith(prefix) && fileName.endsWith(suffix)) {
			return fileName.substring(prefix.length(), fileName.length() - suffix.length());
		}
		return "unknown";
	}
}
