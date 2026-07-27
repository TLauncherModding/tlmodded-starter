package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/** Launch-ready TLauncher classpath and arguments. */
public final class TLauncherInstallation {
	private final String version;
	private final String mainClass;
	private final List<String> classpath;
	private final List<String> jvmArguments;
	private final List<String> appArguments;

	public TLauncherInstallation(String version, String mainClass, List<String> classpath, List<String> jvmArguments,
			List<String> appArguments) {
		this.version = version;
		this.mainClass = mainClass;
		this.classpath = Collections.unmodifiableList(new ArrayList<String>(classpath));
		this.jvmArguments = Collections.unmodifiableList(new ArrayList<String>(jvmArguments));
		this.appArguments = Collections.unmodifiableList(new ArrayList<String>(appArguments));
	}

	public String getVersion() {
		return version;
	}

	public String getMainClass() {
		return mainClass;
	}

	public List<String> getClasspath() {
		return classpath;
	}

	public List<String> getJvmArguments() {
		return jvmArguments;
	}

	public List<String> getAppArguments() {
		return appArguments;
	}

	public void save(Path path) throws IOException {
		Properties p = new Properties();
		p.setProperty("version", version);
		p.setProperty("mainClass", mainClass);
		p.setProperty("classpath", join(classpath, java.io.File.pathSeparator));
		p.setProperty("jvmArguments", join(jvmArguments, "\u001f"));
		p.setProperty("appArguments", join(appArguments, "\u001f"));
		Files.createDirectories(path.getParent());
		try (OutputStream out = Files.newOutputStream(path)) {
			p.store(out, "Managed by TLModded Starter");
		}
	}

	public static TLauncherInstallation load(Path path) throws IOException {
		if (!Files.isRegularFile(path))
			return null;
		Properties p = new Properties();
		try (InputStream in = Files.newInputStream(path)) {
			p.load(in);
		}
		List<String> cp = split(p.getProperty("classpath", ""), java.io.File.pathSeparator);
		for (String item : cp)
			if (!Files.isRegularFile(java.nio.file.Paths.get(item)))
				return null;
		return new TLauncherInstallation(p.getProperty("version", "unknown"),
				p.getProperty("mainClass", "org.tlauncher.tlauncher.rmo.TLauncher"), cp,
				split(p.getProperty("jvmArguments", ""), "\u001f"), split(p.getProperty("appArguments", ""), "\u001f"));
	}

	private static String join(List<String> values, String separator) {
		StringBuilder out = new StringBuilder();
		for (String value : values) {
			if (out.length() > 0)
				out.append(separator);
			out.append(value);
		}
		return out.toString();
	}

	private static List<String> split(String value, String separator) {
		List<String> result = new ArrayList<String>();
		if (value == null || value.isEmpty())
			return result;
		for (String item : value.split(java.util.regex.Pattern.quote(separator), -1))
			if (!item.isEmpty())
				result.add(item);
		return result;
	}
}
