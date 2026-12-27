package com.asbestosstar.tlmoddedstarter;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.InvocationTargetException;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/** Optional loading window; launcher preparation always runs off the EDT. */
final class StartupSplash implements AutoCloseable {
	private volatile JDialog window;
	private JLabel message;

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
			JProgressBar progress = new JProgressBar();
			progress.setIndeterminate(true);
			progress.setPreferredSize(new Dimension(300, progress.getPreferredSize().height));
			JPanel content = new JPanel(new BorderLayout(0, 12));
			content.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
			content.add(message, BorderLayout.NORTH);
			content.add(progress, BorderLayout.CENTER);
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
			window.dispose();
			window = null;
		}
	}
}
