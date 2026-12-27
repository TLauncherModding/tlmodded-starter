package com.asbestosstar.tlmoddedstarter;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.plaf.basic.BasicProgressBarUI;

/** Optional loading window; launcher preparation always runs off the EDT. */
final class StartupSplash implements AutoCloseable {
	private volatile JDialog window;
	private JLabel message;
	private JLabel launcherVersion;
	private JProgressBar progress;

	static StartupSplash open(CliOptions options) {
		StartupSplash splash = new StartupSplash();
		if (options.isHelp() || options.isDiagnose() || options.isSelfTest())
			return splash;
		try {
			if (!GraphicsEnvironment.isHeadless()) {
				I18n i18n = new I18n(Locale.getDefault());
				SwingUtilities.invokeAndWait(() -> splash.show(i18n));
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			SwingUtilities.invokeLater(splash::dispose);
		} catch (InvocationTargetException | LinkageError | RuntimeException e) {
			// A display may be unavailable even when Java does not report headless mode.
			System.err.println("Could not show starter loading window: " + e);
		}
		return splash;
	}

	private void show(I18n i18n) {
		JDialog dialog = new JDialog();
		try {
			dialog.setTitle(i18n.get("app.title"));
			dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
			dialog.setResizable(false);
			message = new JLabel(i18n.get("startup.loading"));
			launcherVersion = new JLabel("", SwingConstants.RIGHT);
			JPanel header = new JPanel(new BorderLayout(16, 0));
			header.add(message, BorderLayout.CENTER);
			header.add(launcherVersion, BorderLayout.EAST);
			progress = new JProgressBar();
			// Use Swing's bouncing animation regardless of the platform look and feel.
			progress.setUI(new BasicProgressBarUI());
			progress.setIndeterminate(true);
			progress.setPreferredSize(new Dimension(336, progress.getPreferredSize().height));
			JPanel content = new JPanel(new BorderLayout(0, 12));
			content.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
			content.add(header, BorderLayout.NORTH);
			URL logo = StartupSplash.class.getResource("tlmoddinglogo.png");
			if (logo != null) {
				Image image = new ImageIcon(logo).getImage().getScaledInstance(336, -1, Image.SCALE_SMOOTH);
				content.add(new JLabel(new ImageIcon(image), SwingConstants.CENTER), BorderLayout.CENTER);
			}
			content.add(progress, BorderLayout.SOUTH);
			dialog.setContentPane(content);
			dialog.pack();
			dialog.setLocationRelativeTo(null);
			dialog.setVisible(true);
			window = dialog;
		} catch (RuntimeException | Error e) {
			dialog.dispose();
			throw e;
		}
	}

	boolean isOpen() {
		return window != null;
	}

	void setLauncherVersion(String version) {
		if (!isOpen() || version == null)
			return;
		String resolved = version.trim();
		if (resolved.isEmpty() || "unknown".equalsIgnoreCase(resolved))
			return;
		SwingUtilities.invokeLater(() -> {
			if (window != null) {
				launcherVersion.setText("TLauncher " + resolved);
				window.pack();
			}
		});
	}

	void localize(I18n i18n) {
		if (isOpen()) {
			SwingUtilities.invokeLater(() -> {
				if (window != null) {
					window.setTitle(i18n.get("app.title"));
					message.setText(i18n.get("startup.loading"));
					window.pack();
				}
			});
		}
	}

	@Override
	public void close() {
		if (isOpen())
			SwingUtilities.invokeLater(this::dispose);
	}

	private void dispose() {
		if (window != null) {
			progress.setIndeterminate(false);
			window.dispose();
			window = null;
		}
	}
}
