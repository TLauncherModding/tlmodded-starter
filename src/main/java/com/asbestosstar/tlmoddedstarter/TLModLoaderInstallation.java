package com.asbestosstar.tlmoddedstarter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** LaunchWrapper main class and the JARs required to run it. */
public final class TLModLoaderInstallation {
	private final String version;
	private final String mainClass;
	private final List<Path> classpath;

	public TLModLoaderInstallation(String version, String mainClass, List<Path> classpath) {
		this.version = version;
		this.mainClass = mainClass;
		this.classpath = Collections.unmodifiableList(new ArrayList<Path>(classpath));
	}

	public String getVersion() {
		return version;
	}

	public String getMainClass() {
		return mainClass;
	}

	public List<Path> getClasspath() {
		return classpath;
	}
}
