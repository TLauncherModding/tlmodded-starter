package com.asbestosstar.tlmoddedstarter;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a configuration string into arguments while preserving quoted spaces.
 */
public final class ArgumentTokenizer {
	private ArgumentTokenizer() {
	}

	public static List<String> split(String text) {
		List<String> result = new ArrayList<String>();
		if (text == null || text.trim().isEmpty())
			return result;
		StringBuilder current = new StringBuilder();
		boolean single = false;
		boolean doub = false;
		boolean escape = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (escape) {
				current.append(c);
				escape = false;
			} else if (c == '\\' && !single) {
				escape = true;
			} else if (c == '\'' && !doub) {
				single = !single;
			} else if (c == '"' && !single) {
				doub = !doub;
			} else if (Character.isWhitespace(c) && !single && !doub) {
				if (current.length() > 0) {
					result.add(current.toString());
					current.setLength(0);
				}
			} else {
				current.append(c);
			}
		}
		if (escape)
			current.append('\\');
		if (current.length() > 0)
			result.add(current.toString());
		return result;
	}
}
