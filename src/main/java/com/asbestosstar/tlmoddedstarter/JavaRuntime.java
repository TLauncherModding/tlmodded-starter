package com.asbestosstar.tlmoddedstarter;

import java.nio.file.Path;

public final class JavaRuntime {
	private final Path executable;
	private final int majorVersion;
	private final String versionOutput;
	private final String source;

	public JavaRuntime(Path executable, int majorVersion, String versionOutput, String source) {
		this.executable = executable;
		this.majorVersion = majorVersion;
		this.versionOutput = versionOutput;
		this.source = source;
	}

	public Path getExecutable() {
		return executable;
	}

	public int getMajorVersion() {
		return majorVersion;
	}

	public String getVersionOutput() {
		return versionOutput;
	}

	public String getSource() {
		return source;
	}

	@Override
	public String toString() {
		return executable + " (Java " + majorVersion + ", " + source + ")";
	}
}
