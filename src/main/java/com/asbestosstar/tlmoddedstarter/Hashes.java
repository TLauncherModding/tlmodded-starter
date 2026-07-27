package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class Hashes {
	private Hashes() {
	}

	public static String digest(Path path, String algorithm) throws IOException {
		try {
			MessageDigest md = MessageDigest.getInstance(algorithm);
			byte[] buffer = new byte[65536];
			try (InputStream in = Files.newInputStream(path)) {
				int count;
				while ((count = in.read(buffer)) >= 0)
					md.update(buffer, 0, count);
			}
			StringBuilder hex = new StringBuilder();
			for (byte b : md.digest())
				hex.append(String.format("%02x", b & 0xff));
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("Missing digest algorithm " + algorithm, e);
		}
	}
}
