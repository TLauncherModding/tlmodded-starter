package com.asbestosstar.tlmoddedstarter;

import java.util.ArrayList;
import java.util.List;

/**
 * Version parsing and comparison for Java, TLauncher, GitHub, and Maven
 * metadata.
 */
public final class VersionUtil {
	private VersionUtil() {
	}

	public static int javaMajor(String value) {
		if (value == null)
			return -1;
		String v = value.trim();
		int quote = v.indexOf('"');
		if (quote >= 0) {
			int end = v.indexOf('"', quote + 1);
			if (end > quote)
				v = v.substring(quote + 1, end);
		}
		if (v.startsWith("1."))
			v = v.substring(2);
		StringBuilder digits = new StringBuilder();
		for (int i = 0; i < v.length(); i++) {
			char c = v.charAt(i);
			if (Character.isDigit(c))
				digits.append(c);
			else if (digits.length() > 0)
				break;
		}
		try {
			return digits.length() == 0 ? -1 : Integer.parseInt(digits.toString());
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	public static int compare(String left, String right) {
		List<String> a = split(left);
		List<String> b = split(right);
		int max = Math.max(a.size(), b.size());
		for (int i = 0; i < max; i++) {
			String x = i < a.size() ? a.get(i) : "0";
			String y = i < b.size() ? b.get(i) : "0";
			int c;
			if (isDigits(x) && isDigits(y)) {
				c = stripLeadingZeroes(x).length() - stripLeadingZeroes(y).length();
				if (c == 0)
					c = stripLeadingZeroes(x).compareTo(stripLeadingZeroes(y));
			} else {
				c = x.compareToIgnoreCase(y);
			}
			if (c != 0)
				return c < 0 ? -1 : 1;
		}
		return 0;
	}

	private static List<String> split(String value) {
		List<String> result = new ArrayList<String>();
		if (value == null)
			return result;
		StringBuilder current = new StringBuilder();
		Boolean digit = null;
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (!Character.isLetterOrDigit(c)) {
				flush(result, current);
				digit = null;
				continue;
			}
			boolean d = Character.isDigit(c);
			if (digit != null && digit.booleanValue() != d)
				flush(result, current);
			current.append(c);
			digit = Boolean.valueOf(d);
		}
		flush(result, current);
		return result;
	}

	private static void flush(List<String> result, StringBuilder current) {
		if (current.length() > 0) {
			result.add(current.toString());
			current.setLength(0);
		}
	}

	private static boolean isDigits(String s) {
		if (s.isEmpty())
			return false;
		for (int i = 0; i < s.length(); i++)
			if (!Character.isDigit(s.charAt(i)))
				return false;
		return true;
	}

	private static String stripLeadingZeroes(String s) {
		int i = 0;
		while (i < s.length() - 1 && s.charAt(i) == '0')
			i++;
		return s.substring(i);
	}
}
