package com.asbestosstar.tlmoddedstarter;

import java.util.Locale;

/**
 * Normalised operating-system family names without limiting unknown Unix
 * systems.
 */
public enum Platform {
	WINDOWS, MACOS, LINUX, BSD, SOLARIS, AIX, ZOS, HAIKU, ARCAOS, AMIGA, UNIXWARE, HPUX, QNX, OS400, ANDROID, UNIX,
	UNKNOWN;

	public static Platform current() {
		String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (name.contains("windows"))
			return WINDOWS;
		if (name.contains("mac") || name.contains("darwin"))
			return MACOS;
		if (name.contains("linux"))
			return LINUX;
		if (name.contains("freebsd") || name.contains("openbsd") || name.contains("netbsd")
				|| name.contains("dragonfly"))
			return BSD;
		if (name.contains("sunos") || name.contains("solaris") || name.contains("illumos") || name.contains("tribblix"))
			return SOLARIS;
		if (name.contains("aix"))
			return AIX;
		if (name.contains("z/os") || name.contains("os/390"))
			return ZOS;
		if (name.contains("haiku"))
			return HAIKU;
		if (name.contains("arcaos") || name.contains("os/2"))
			return ARCAOS;
		if (name.contains("amiga"))
			return AMIGA;
		if (name.contains("unixware") || name.contains("openserver"))
			return UNIXWARE;
		if (name.contains("hp-ux") || name.contains("hpux"))
			return HPUX;
		if (name.contains("qnx"))
			return QNX;
		if (name.contains("os/400") || name.contains("ibm i"))
			return OS400;
		if (name.contains("android"))
			return ANDROID;
		if (name.contains("unix") || name.contains("nix") || name.contains("nux"))
			return UNIX;
		return UNKNOWN;
	}

	public boolean isWindowsLike() {
		return this == WINDOWS || this == ARCAOS;
	}
}
