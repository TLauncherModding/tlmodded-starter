package com.asbestosstar.tlmoddedstarter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Minimal command-line parser shared by the Java 8 bootstrap and Java 21 core.
 */
public final class CliOptions {
	private String configPath;
	private String javaPath;
	private boolean noUpdates;
	private boolean offline;
	private boolean noJavaFx;
	private boolean diagnose;
	private boolean selfTest;
	private boolean help;
	private final List<String> launcherArguments = new ArrayList<String>();

	private CliOptions() {
	}

	public static CliOptions parse(String[] args) {
		CliOptions result = new CliOptions();
		boolean passthrough = false;
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (passthrough) {
				result.launcherArguments.add(arg);
			} else if ("--".equals(arg)) {
				passthrough = true;
			} else if ("--config".equals(arg) && i + 1 < args.length) {
				result.configPath = args[++i];
			} else if ("--java".equals(arg) && i + 1 < args.length) {
				result.javaPath = args[++i];
			} else if ("--no-updates".equals(arg)) {
				result.noUpdates = true;
			} else if ("--offline".equals(arg)) {
				result.offline = true;
			} else if ("--no-javafx".equals(arg)) {
				result.noJavaFx = true;
			} else if ("--diagnose".equals(arg)) {
				result.diagnose = true;
			} else if ("--self-test".equals(arg)) {
				result.selfTest = true;
			} else if ("--help".equals(arg) || "-h".equals(arg)) {
				result.help = true;
			} else {
				result.launcherArguments.add(arg);
			}
		}
		return result;
	}

	public String getConfigPath() {
		return configPath;
	}

	public String getJavaPath() {
		return javaPath;
	}

	public boolean isNoUpdates() {
		return noUpdates;
	}

	public boolean isOffline() {
		return offline;
	}

	public boolean isNoJavaFx() {
		return noJavaFx;
	}

	public boolean isDiagnose() {
		return diagnose;
	}

	public boolean isSelfTest() {
		return selfTest;
	}

	public boolean isHelp() {
		return help;
	}

	public List<String> getLauncherArguments() {
		return Collections.unmodifiableList(launcherArguments);
	}
}
