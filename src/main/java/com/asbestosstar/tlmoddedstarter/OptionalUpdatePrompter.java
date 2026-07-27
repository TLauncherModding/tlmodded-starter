package com.asbestosstar.tlmoddedstarter;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.net.URI;
import javax.swing.JOptionPane;

/** Four-choice update prompt: accept, later, snooze 30 days, or never. */
public final class OptionalUpdatePrompter {
	public enum Choice {
		UPDATE, LATER, SNOOZE_30_DAYS, NEVER
	}

	private final StarterConfig config;
	private final I18n i18n;

	public OptionalUpdatePrompter(StarterConfig config, I18n i18n) {
		this.config = config;
		this.i18n = i18n;
	}

	public boolean mayPrompt(String component) {
		if (!config.getBoolean("updates.enabled", true))
			return false;
		if (config.getBoolean("updates." + component + ".never", false))
			return false;
		return System.currentTimeMillis() >= config.getLong("updates." + component + ".snoozeUntil", 0L);
	}

	public Choice prompt(String component, String displayName, String current, String latest) {
		if (!mayPrompt(component) || GraphicsEnvironment.isHeadless())
			return Choice.LATER;
		Object[] choices = { i18n.get("update.now"), i18n.get("update.later"), i18n.get("update.30days"),
				i18n.get("update.never") };
		int selected = JOptionPane.showOptionDialog(null, i18n.get("update.available", displayName, current, latest),
				i18n.get("update.title"), JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, choices,
				choices[1]);
		Choice choice = selected == 0 ? Choice.UPDATE
				: selected == 2 ? Choice.SNOOZE_30_DAYS : selected == 3 ? Choice.NEVER : Choice.LATER;
		try {
			if (choice == Choice.SNOOZE_30_DAYS) {
				config.set("updates." + component + ".snoozeUntil",
						String.valueOf(System.currentTimeMillis() + 30L * 24L * 60L * 60L * 1000L));
				config.save();
			} else if (choice == Choice.NEVER) {
				config.set("updates." + component + ".never", "true");
				config.save();
			}
		} catch (Exception e) {
			Log.warn("Could not save update preference: " + e.getMessage());
		}
		return choice;
	}

	public void open(String url) {
		try {
			if (Desktop.isDesktopSupported())
				Desktop.getDesktop().browse(URI.create(url));
		} catch (Exception e) {
			Log.warn("Could not open update page: " + e.getMessage());
		}
	}
}
