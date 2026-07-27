package com.asbestosstar.tlmoddedstarter;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

public final class Utf8ResourceBundleControl extends ResourceBundle.Control {
	@Override
	public ResourceBundle newBundle(String baseName, Locale locale, String format, ClassLoader loader, boolean reload)
			throws IllegalAccessException, InstantiationException, IOException {
		if (!"java.properties".equals(format))
			return super.newBundle(baseName, locale, format, loader, reload);
		String resourceName = toResourceName(toBundleName(baseName, locale), "properties");
		URL url = loader.getResource(resourceName);
		if (url == null)
			return null;
		URLConnection connection = url.openConnection();
		if (reload)
			connection.setUseCaches(false);
		try (InputStream in = connection.getInputStream();
				InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			return new PropertyResourceBundle(reader);
		}
	}
}
