package com.asbestosstar.tlmoddedstarter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small JSON parser sufficient for TLauncher, GitHub, and Maven metadata
 * responses.
 */
public final class MiniJson {
	private final String text;
	private int index;

	private MiniJson(String text) {
		this.text = text;
	}

	public static Object parse(String text) {
		MiniJson parser = new MiniJson(text == null ? "" : text);
		Object value = parser.readValue();
		parser.skipWhitespace();
		if (parser.index != parser.text.length())
			throw parser.error("Trailing data");
		return value;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> object(Object value) {
		return value instanceof Map ? (Map<String, Object>) value : new LinkedHashMap<String, Object>();
	}

	@SuppressWarnings("unchecked")
	public static List<Object> array(Object value) {
		return value instanceof List ? (List<Object>) value : new ArrayList<Object>();
	}

	public static String string(Map<String, Object> map, String key, String fallback) {
		Object value = map.get(key);
		return value == null ? fallback : String.valueOf(value);
	}

	public static long longValue(Map<String, Object> map, String key, long fallback) {
		Object value = map.get(key);
		if (value instanceof Number)
			return ((Number) value).longValue();
		try {
			return value == null ? fallback : Long.parseLong(String.valueOf(value));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static boolean booleanValue(Map<String, Object> map, String key, boolean fallback) {
		Object value = map.get(key);
		return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
	}

	private Object readValue() {
		skipWhitespace();
		if (index >= text.length())
			throw error("Expected value");
		char c = text.charAt(index);
		if (c == '{')
			return readObject();
		if (c == '[')
			return readArray();
		if (c == '"')
			return readString();
		if (c == 't')
			return readLiteral("true", Boolean.TRUE);
		if (c == 'f')
			return readLiteral("false", Boolean.FALSE);
		if (c == 'n')
			return readLiteral("null", null);
		return readNumber();
	}

	private Map<String, Object> readObject() {
		LinkedHashMap<String, Object> map = new LinkedHashMap<String, Object>();
		expect('{');
		skipWhitespace();
		if (peek('}')) {
			index++;
			return map;
		}
		while (true) {
			skipWhitespace();
			String key = readString();
			skipWhitespace();
			expect(':');
			map.put(key, readValue());
			skipWhitespace();
			if (peek('}')) {
				index++;
				return map;
			}
			expect(',');
		}
	}

	private List<Object> readArray() {
		ArrayList<Object> list = new ArrayList<Object>();
		expect('[');
		skipWhitespace();
		if (peek(']')) {
			index++;
			return list;
		}
		while (true) {
			list.add(readValue());
			skipWhitespace();
			if (peek(']')) {
				index++;
				return list;
			}
			expect(',');
		}
	}

	private String readString() {
		expect('"');
		StringBuilder out = new StringBuilder();
		while (index < text.length()) {
			char c = text.charAt(index++);
			if (c == '"')
				return out.toString();
			if (c != '\\') {
				out.append(c);
				continue;
			}
			if (index >= text.length())
				throw error("Unterminated escape");
			char e = text.charAt(index++);
			switch (e) {
			case '"':
				out.append('"');
				break;
			case '\\':
				out.append('\\');
				break;
			case '/':
				out.append('/');
				break;
			case 'b':
				out.append('\b');
				break;
			case 'f':
				out.append('\f');
				break;
			case 'n':
				out.append('\n');
				break;
			case 'r':
				out.append('\r');
				break;
			case 't':
				out.append('\t');
				break;
			case 'u':
				if (index + 4 > text.length())
					throw error("Bad Unicode escape");
				out.append((char) Integer.parseInt(text.substring(index, index + 4), 16));
				index += 4;
				break;
			default:
				throw error("Bad escape " + e);
			}
		}
		throw error("Unterminated string");
	}

	private Object readNumber() {
		int start = index;
		if (peek('-'))
			index++;
		while (index < text.length() && Character.isDigit(text.charAt(index)))
			index++;
		if (peek('.')) {
			index++;
			while (index < text.length() && Character.isDigit(text.charAt(index)))
				index++;
		}
		if (peek('e') || peek('E')) {
			index++;
			if (peek('+') || peek('-'))
				index++;
			while (index < text.length() && Character.isDigit(text.charAt(index)))
				index++;
		}
		if (start == index)
			throw error("Expected number");
		String raw = text.substring(start, index);
		try {
			if (raw.indexOf('.') >= 0 || raw.indexOf('e') >= 0 || raw.indexOf('E') >= 0) {
				return Double.valueOf(raw);
			}
			return Long.valueOf(raw);
		} catch (NumberFormatException e) {
			throw error("Bad number " + raw);
		}
	}

	private Object readLiteral(String literal, Object value) {
		if (!text.regionMatches(index, literal, 0, literal.length()))
			throw error("Expected " + literal);
		index += literal.length();
		return value;
	}

	private void skipWhitespace() {
		while (index < text.length() && Character.isWhitespace(text.charAt(index)))
			index++;
	}

	private void expect(char expected) {
		skipWhitespace();
		if (index >= text.length() || text.charAt(index) != expected)
			throw error("Expected '" + expected + "'");
		index++;
	}

	private boolean peek(char c) {
		return index < text.length() && text.charAt(index) == c;
	}

	private IllegalArgumentException error(String message) {
		return new IllegalArgumentException(message + " at character " + index);
	}
}
