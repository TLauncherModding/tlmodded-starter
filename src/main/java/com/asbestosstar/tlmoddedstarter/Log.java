package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/** Tiny dependency-free logger. */
public final class Log {
	private static Path logFile;

	private Log() {
	}

	public static synchronized void initialise(Path path) {
		logFile = path;
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException ignored) {
			logFile = null;
		}
	}

	public static void info(String message) {
		write("INFO", message, null);
	}

	public static void warn(String message) {
		write("WARN", message, null);
	}

	public static void error(String message, Throwable error) {
		write("ERROR", message, error);
	}

	private static synchronized void write(String level, String message, Throwable error) {
		String line = Instant.now() + " [" + level + "] " + message;
		if ("ERROR".equals(level))
			System.err.println(line);
		else
			System.out.println(line);
		StringBuilder all = new StringBuilder(line).append(System.lineSeparator());
		if (error != null) {
			StringWriter sw = new StringWriter();
			error.printStackTrace(new PrintWriter(sw));
			all.append(sw.toString());
		}
		if (logFile != null) {
			try {
				Files.write(logFile, all.toString().getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
						StandardOpenOption.APPEND);
			} catch (IOException ignored) {
				// Console output remains available.
			}
		}
	}
}
