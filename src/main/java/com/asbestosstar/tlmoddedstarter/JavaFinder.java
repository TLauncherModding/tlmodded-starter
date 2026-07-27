package com.asbestosstar.tlmoddedstarter;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds and validates a real Java 21+ executable without downloading a runtime.
 */
public final class JavaFinder {
	private static final Pattern QUOTED_VERSION = Pattern.compile("(?:java|openjdk) version \\\"([^\\\"]+)\\\"",
			Pattern.CASE_INSENSITIVE);
	private static final Pattern BUILD_VERSION = Pattern.compile("(?:version|build)[^0-9]*([0-9]+)(?:\\.[0-9]+)*",
			Pattern.CASE_INSENSITIVE);

	private final AppPaths paths;
	private final StarterConfig config;
	private final int minimum;
	private final Set<String> seen = new LinkedHashSet<String>();

	public JavaFinder(AppPaths paths, StarterConfig config) {
		this.paths = paths;
		this.config = config;
		this.minimum = config.getInt("java.minimumMajor", 21);
	}

	public JavaRuntime find(String commandLineOverride) {
		JavaRuntime runtime;
		runtime = validate(commandLineOverride, "--java");
		if (runtime != null)
			return runtime;
		runtime = validate(config.get("java.path"), "configuration");
		if (runtime != null)
			return runtime;
		runtime = validate(currentProcessCommand(), "current ProcessHandle");
		if (runtime != null)
			return runtime;
		runtime = validate(javaHomeExecutable(), "java.home");
		if (runtime != null)
			return runtime;
		runtime = validateFromHome(System.getenv("JAVA_HOME"), "JAVA_HOME");
		if (runtime != null)
			return runtime;
		runtime = validateFromHome(System.getenv("JDK_HOME"), "JDK_HOME");
		if (runtime != null)
			return runtime;
		runtime = searchPath();
		if (runtime != null)
			return runtime;
		return searchCommonLocations();
	}

	public JavaRuntime validateUserSelection(String value) {
		return validate(value, "user selection");
	}

	public int getMinimum() {
		return minimum;
	}

	private JavaRuntime searchPath() {
		String path = System.getenv("PATH");
		if (path == null)
			return null;
		String binary = AppPaths.executableName(paths.getPlatform());
		for (String element : path.split(Pattern.quote(File.pathSeparator))) {
			JavaRuntime runtime = validate(Paths.get(element, binary).toString(), "PATH");
			if (runtime != null)
				return runtime;
		}
		return null;
	}

	private JavaRuntime searchCommonLocations() {
		for (String direct : directCandidates()) {
			JavaRuntime runtime = validate(direct, "common location");
			if (runtime != null)
				return runtime;
		}
		int maxDepth = config.getInt("java.searchMaximumDepth", 5);
		int maxDirectories = config.getInt("java.searchMaximumDirectories", 6000);
		for (String root : scanRoots()) {
			JavaRuntime runtime = scanRoot(Paths.get(root), maxDepth, maxDirectories);
			if (runtime != null)
				return runtime;
		}
		return null;
	}

	private JavaRuntime scanRoot(Path root, int maxDepth, int maxDirectories) {
		if (!Files.isDirectory(root))
			return null;
		Deque<Node> queue = new ArrayDeque<Node>();
		queue.add(new Node(root, 0));
		int visited = 0;
		String binary = AppPaths.executableName(paths.getPlatform());
		while (!queue.isEmpty() && visited < maxDirectories) {
			Node node = queue.removeFirst();
			visited++;
			JavaRuntime runtime = validate(node.path.resolve("bin").resolve(binary).toString(), "scan " + root);
			if (runtime != null)
				return runtime;
			runtime = validate(node.path.resolve("Contents").resolve("Home").resolve("bin").resolve(binary).toString(),
					"scan " + root);
			if (runtime != null)
				return runtime;
			if (node.depth >= maxDepth)
				continue;
			File[] children = node.path.toFile().listFiles();
			if (children == null)
				continue;
			for (File child : children) {
				if (child.isDirectory() && shouldDescend(child.getName(), node.depth)) {
					queue.addLast(new Node(child.toPath(), node.depth + 1));
				}
			}
		}
		return null;
	}

	private static boolean shouldDescend(String name, int depth) {
		if (depth < 2)
			return true;
		String n = name.toLowerCase(Locale.ROOT);
		return n.contains("java") || n.contains("jdk") || n.contains("jre") || n.contains("openjdk")
				|| n.contains("temurin") || n.contains("zulu") || n.contains("corretto") || n.contains("liberica")
				|| n.contains("semeru") || n.contains("graal") || n.contains("redhat") || n.contains("21")
				|| n.contains("22") || n.contains("23") || n.contains("24") || n.contains("25") || n.contains("current")
				|| n.contains("latest") || n.contains("home") || n.contains("contents");
	}

	private List<String> directCandidates() {
		List<String> c = new ArrayList<String>();
		String home = System.getProperty("user.home", ".");
		Platform p = paths.getPlatform();
		if (p == Platform.WINDOWS) {
			String pf = envOr("ProgramFiles", "C:\\Program Files");
			String pf86 = envOr("ProgramFiles(x86)", "C:\\Program Files (x86)");
			String local = System.getenv("LOCALAPPDATA");
			for (String base : Arrays.asList(pf, pf86)) {
				c.add(base + "\\Java\\jdk-21\\bin\\java.exe");
				c.add(base + "\\Eclipse Adoptium\\jdk-21*\\bin\\java.exe");
				c.add(base + "\\RedHat\\java-21-openjdk\\bin\\java.exe");
				c.add(base + "\\Zulu\\zulu-21\\bin\\java.exe");
				c.add(base + "\\Microsoft\\jdk-21*\\bin\\java.exe");
				c.add(base + "\\Amazon Corretto\\jdk21*\\bin\\java.exe");
			}
			if (local != null)
				c.add(local + "\\Programs\\Eclipse Adoptium\\jdk-21*\\bin\\java.exe");
		} else {
			c.add("/usr/bin/java");
			c.add("/usr/local/bin/java");
			c.add("/opt/java/bin/java");
			c.add("/opt/jdk/bin/java");
		}
		if (p == Platform.MACOS) {
			c.add("/opt/homebrew/opt/openjdk@21/bin/java");
			c.add("/usr/local/opt/openjdk@21/bin/java");
			c.add("/opt/local/libexec/openjdk21/bin/java");
		}
		if (p == Platform.SOLARIS) {
			c.add("/usr/jdk/latest/bin/java");
			c.add("/usr/jdk/instances/jdk-21/bin/java");
			c.add("/opt/ooce/java-21/bin/java");
			c.add("/opt/tribblix/java/bin/java");
		}
		if (p == Platform.AIX) {
			c.add("/usr/java21_64/bin/java");
			c.add("/usr/java21/bin/java");
		}
		if (p == Platform.ZOS) {
			c.add("/usr/lpp/java/J21.0_64/bin/java");
			c.add("/usr/lpp/java/J21.0/bin/java");
		}
		if (p == Platform.HAIKU) {
			c.add("/boot/system/apps/OpenJDK/bin/java");
			c.add("/boot/system/non-packaged/apps/OpenJDK/bin/java");
		}
		if (p == Platform.ARCAOS) {
			c.add("C:\\JAVA21\\bin\\java.exe");
			c.add("C:\\OPENJDK21\\bin\\java.exe");
		}
		if (p == Platform.AMIGA) {
			c.add("SYS:Java/bin/java");
			c.add("PROGDIR:Java/bin/java");
			c.add("Work:Java/bin/java");
		}
		c.add(Paths.get(home, ".sdkman", "candidates", "java", "current", "bin", AppPaths.executableName(p))
				.toString());
		return c;
	}

	private List<String> scanRoots() {
		List<String> roots = new ArrayList<String>();
		String home = System.getProperty("user.home", ".");
		Platform p = paths.getPlatform();
		if (p == Platform.WINDOWS) {
			String pf = envOr("ProgramFiles", "C:\\Program Files");
			String pf86 = envOr("ProgramFiles(x86)", "C:\\Program Files (x86)");
			for (String base : Arrays.asList(pf, pf86)) {
				for (String vendor : Arrays.asList("Java", "OpenJDK", "Eclipse Adoptium", "Eclipse Foundation",
						"RedHat", "Zulu", "Azul", "Amazon Corretto", "Microsoft", "BellSoft", "IBM", "Semeru",
						"GraalVM")) {
					roots.add(base + "\\" + vendor);
				}
			}
			String local = System.getenv("LOCALAPPDATA");
			if (local != null)
				roots.add(local + "\\Programs");
		} else if (p == Platform.MACOS) {
			roots.add("/Library/Java/JavaVirtualMachines");
			roots.add(Paths.get(home, "Library", "Java", "JavaVirtualMachines").toString());
			roots.add("/opt/homebrew/opt");
			roots.add("/usr/local/opt");
			roots.add("/Library/Java");
			roots.add("/opt/local/libexec");
		} else if (p == Platform.LINUX || p == Platform.ANDROID) {
			roots.addAll(Arrays.asList("/usr/lib/jvm", "/usr/java", "/usr/local/java", "/opt/java", "/opt/jdk",
					"/opt/openjdk"));
			roots.add(Paths.get(home, ".sdkman", "candidates", "java").toString());
			roots.add("/data/data/com.termux/files/usr/lib/jvm");
		} else if (p == Platform.BSD) {
			roots.addAll(Arrays.asList("/usr/local/openjdk21", "/usr/local", "/usr/pkg/java", "/usr/pkg/java/openjdk21",
					"/opt"));
		} else if (p == Platform.SOLARIS) {
			roots.addAll(
					Arrays.asList("/usr/jdk/instances", "/usr/jdk", "/usr/java", "/opt/ooce", "/opt/tribblix", "/opt"));
		} else if (p == Platform.AIX) {
			roots.addAll(Arrays.asList("/usr/java21_64", "/usr/java21", "/usr/java", "/opt/IBM", "/opt/java"));
		} else if (p == Platform.ZOS) {
			roots.addAll(Arrays.asList("/usr/lpp/java", "/opt/java", "/java"));
		} else if (p == Platform.HAIKU) {
			roots.addAll(Arrays.asList("/boot/system/apps", "/boot/system/non-packaged/apps", "/system/apps",
					"/system/non-packaged/apps"));
		} else if (p == Platform.ARCAOS) {
			roots.addAll(Arrays.asList("C:\\JAVA21", "C:\\OPENJDK21", envOr("UNIXROOT", "C:\\usr") + "\\lib\\jvm"));
		} else if (p == Platform.UNIXWARE) {
			roots.addAll(Arrays.asList("/usr/java", "/usr/local/java", "/opt/java21", "/opt/java"));
		} else if (p == Platform.HPUX) {
			roots.addAll(Arrays.asList("/opt/java", "/opt/java21", "/usr/java"));
		} else if (p == Platform.QNX) {
			roots.addAll(Arrays.asList("/usr/qnx/java", "/opt/java", "/usr/local/java"));
		} else if (p == Platform.OS400) {
			roots.addAll(Arrays.asList("/QOpenSys/QIBM/ProdData/JavaVM", "/QOpenSys/usr/lib/jvm"));
		} else {
			roots.addAll(
					Arrays.asList("/usr/lib/jvm", "/usr/java", "/usr/local/java", "/opt/java", "/opt/jdk", "/opt"));
		}
		return roots;
	}

	private JavaRuntime validateFromHome(String home, String source) {
		if (home == null || home.trim().isEmpty())
			return null;
		return validate(Paths.get(home, "bin", AppPaths.executableName(paths.getPlatform())).toString(), source);
	}

	private JavaRuntime validate(String raw, String source) {
		if (raw == null || raw.trim().isEmpty() || raw.indexOf('*') >= 0)
			return null;
		Path path;
		try {
			path = Paths.get(raw.trim()).toAbsolutePath().normalize();
		} catch (RuntimeException e) {
			return null;
		}
		String key = path.toString().toLowerCase(Locale.ROOT);
		if (!seen.add(key) || !Files.isRegularFile(path))
			return null;
		String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
		if (!("java".equals(fileName) || "java.exe".equals(fileName)))
			return null;
		Process process = null;
		try {
			ProcessBuilder builder = new ProcessBuilder(path.toString(), "-version");
			builder.redirectErrorStream(true);
			process = builder.start();
			if (!process.waitFor(6, TimeUnit.SECONDS)) {
				process.destroy();
				return null;
			}
			StringBuilder output = new StringBuilder();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) {
				String line;
				while ((line = reader.readLine()) != null)
					output.append(line).append('\n');
			}
			int major = parseMajor(output.toString());
			return major >= minimum ? new JavaRuntime(path, major, output.toString().trim(), source) : null;
		} catch (Throwable e) {
			if (process != null)
				process.destroy();
			return null;
		}
	}

	static int parseMajor(String output) {
		Matcher quoted = QUOTED_VERSION.matcher(output == null ? "" : output);
		if (quoted.find())
			return VersionUtil.javaMajor(quoted.group(1));
		Matcher generic = BUILD_VERSION.matcher(output == null ? "" : output);
		return generic.find() ? VersionUtil.javaMajor(generic.group(1)) : -1;
	}

	private String javaHomeExecutable() {
		String home = System.getProperty("java.home");
		return home == null ? null : Paths.get(home, "bin", AppPaths.executableName(paths.getPlatform())).toString();
	}

	/**
	 * Uses reflection so this Java 8-bytecode class can call ProcessHandle only
	 * when Java 9+ is running.
	 */
	private static String currentProcessCommand() {
		try {
			Class<?> processHandle = Class.forName("java.lang.ProcessHandle");
			Method current = processHandle.getMethod("current");
			Object handle = current.invoke(null);
			Object info = processHandle.getMethod("info").invoke(handle);
			Class<?> infoInterface = Class.forName("java.lang.ProcessHandle$Info");
			Method command = infoInterface.getMethod("command");
			Object optional = command.invoke(info);
			Method isPresent = optional.getClass().getMethod("isPresent");
			if (Boolean.TRUE.equals(isPresent.invoke(optional))) {
				return String.valueOf(optional.getClass().getMethod("get").invoke(optional));
			}
		} catch (Throwable ignored) {
			// Java 8 or a restricted process environment; java.home is the fallback.
		}
		return null;
	}

	private static String envOr(String name, String fallback) {
		String value = System.getenv(name);
		return value == null || value.trim().isEmpty() ? fallback : value;
	}

	private static final class Node {
		private final Path path;
		private final int depth;

		private Node(Path path, int depth) {
			this.path = path;
			this.depth = depth;
		}
	}
}
