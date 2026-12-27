package com.asbestosstar.tlmoddedstarter;

import java.util.Map;

/**
 * Checks starter and TLModLoader releases; it never installs without an
 * explicit choice.
 */
public final class UpdateManager {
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
			String latest = loaderReleaseVersion(http.getText(config.get("updates.tlmodloader.url")));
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

	static String loaderReleaseVersion(String response) {
		Map<String, Object> release = MiniJson.object(MiniJson.parse(response));
		String tag = MiniJson.string(release, "tag_name", "");
		if (!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+") || MiniJson.booleanValue(release, "draft", false)
				|| MiniJson.booleanValue(release, "prerelease", false))
			return "";
		String version = tag.substring(1);
		String fileName = "tlmodloader-" + version + ".jar";
		for (Object item : MiniJson.array(release.get("assets"))) {
			Map<String, Object> asset = MiniJson.object(item);
			if (fileName.equals(MiniJson.string(asset, "name", ""))
					&& "uploaded".equals(MiniJson.string(asset, "state", "")))
				return version;
		}
		return "";
	}
}
