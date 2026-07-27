package com.asbestosstar.tlmoddedstarter;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks starter and TLModLoader releases; it never installs without an
 * explicit choice.
 */
public final class UpdateManager {
	private static final Pattern RELEASE = Pattern.compile("<release>\\s*([^<]+)\\s*</release>",
			Pattern.CASE_INSENSITIVE);
	private static final Pattern LATEST = Pattern.compile("<latest>\\s*([^<]+)\\s*</latest>", Pattern.CASE_INSENSITIVE);

	private final StarterConfig config;
	private final HttpClientLite http;
	private final OptionalUpdatePrompter prompts;

	public UpdateManager(StarterConfig config, HttpClientLite http, I18n i18n) {
		this.config = config;
		this.http = http;
		this.prompts = new OptionalUpdatePrompter(config, i18n);
	}

	public void checkStarter() {
		if (!prompts.mayPrompt("starter"))
			return;
		try {
			String endpoint = config.get("updates.starter.url");
			Map<String, Object> json = MiniJson.object(MiniJson.parse(http.getText(endpoint)));
			String tag = MiniJson.string(json, "tag_name", "").replaceFirst("^[vV]", "");
			String page = MiniJson.string(json, "html_url",
					"https://github.com/TLauncherModding/tlmodded-starter/releases");
			if (!tag.isEmpty() && VersionUtil.compare(tag, StarterConfig.STARTER_VERSION) > 0
					&& prompts.prompt("starter", "TLModded Starter", StarterConfig.STARTER_VERSION,
							tag) == OptionalUpdatePrompter.Choice.UPDATE) {
				prompts.open(page);
			}
		} catch (Exception e) {
			Log.warn("Starter update check failed: " + e.getMessage());
		}
	}

	public void checkTlModLoader() {
		if (!prompts.mayPrompt("tlmodloader"))
			return;
		try {
			String xml = http.getText(config.get("updates.tlmodloader.metadataUrl"));
			String latest = match(RELEASE, xml);
			if (latest.isEmpty())
				latest = match(LATEST, xml);
			String current = config.get("tlmodloader.version", StarterConfig.DEFAULT_TLMODLOADER_VERSION);
			if (!latest.isEmpty() && VersionUtil.compare(latest, current) > 0 && prompts.prompt("tlmodloader",
					"TLModLoader", current, latest) == OptionalUpdatePrompter.Choice.UPDATE) {
				config.set("tlmodloader.version", latest);
				config.save();
				Log.info("TLModLoader " + latest + " selected; it will be downloaded before launch.");
			}
		} catch (Exception e) {
			Log.warn("TLModLoader update check failed: " + e.getMessage());
		}
	}

	private static String match(Pattern pattern, String text) {
		Matcher m = pattern.matcher(text == null ? "" : text);
		return m.find() ? m.group(1).trim() : "";
	}
}
