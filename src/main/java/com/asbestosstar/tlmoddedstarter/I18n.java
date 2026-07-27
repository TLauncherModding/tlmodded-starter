package com.asbestosstar.tlmoddedstarter;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** UTF-8-safe messages loaded from small built-in bundles. */
public final class I18n {
	private final ResourceBundle bundle;

	public I18n(Locale requested) {
		Locale locale = normalise(requested);
		this.bundle = ResourceBundle.getBundle("com.asbestosstar.tlmoddedstarter.i18n.messages", locale,
				new Utf8ResourceBundleControl());
	}

	private static Locale normalise(Locale locale) {
		String language = locale == null ? "en" : locale.getLanguage();
		String country = locale == null ? "" : locale.getCountry();
		if ("es".equalsIgnoreCase(language))
			return new Locale("es", "MX");
		if ("ru".equalsIgnoreCase(language))
			return new Locale("ru");
		if ("en".equalsIgnoreCase(language) && "GB".equalsIgnoreCase(country))
			return new Locale("en", "GB");
		return new Locale("en", "GB");
	}

	public String get(String key, Object... values) {
		String pattern;
		try {
			pattern = bundle.getString(key);
		} catch (MissingResourceException e) {
			pattern = key;
		}
		return values == null || values.length == 0 ? pattern : MessageFormat.format(pattern, values);
	}
}
