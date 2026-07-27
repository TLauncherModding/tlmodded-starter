package com.asbestosstar.tlmoddedstarter;

import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.io.File;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** Swing fallback shown only when automatic Java 21+ discovery fails. */
public final class JavaPicker {
	private JavaPicker() {
	}

	public static JavaRuntime choose(final JavaFinder finder, final StarterConfig config, final I18n i18n) {
		if (GraphicsEnvironment.isHeadless()) {
			System.err.println(i18n.get("java.missing.message", Integer.valueOf(finder.getMinimum())));
			return null;
		}
		final JavaRuntime[] selected = new JavaRuntime[1];
		Runnable task = new Runnable() {
			@Override
			public void run() {
				JTextField field = new JTextField(config.get("java.path"), 42);
				JButton browse = new JButton(i18n.get("button.browse"));
				JPanel row = new JPanel(new BorderLayout(8, 0));
				row.add(field, BorderLayout.CENTER);
				row.add(browse, BorderLayout.EAST);
				JPanel panel = new JPanel(new GridLayout(0, 1, 0, 8));
				panel.add(new JLabel("<html>"
						+ html(i18n.get("java.missing.message", Integer.valueOf(finder.getMinimum()))) + "</html>"));
				panel.add(new JLabel(i18n.get("java.path.label")));
				panel.add(row);
				browse.addActionListener(e -> {
					JFileChooser chooser = new JFileChooser();
					chooser.setDialogTitle(i18n.get("java.chooser.title"));
					chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
					if (!field.getText().trim().isEmpty())
						chooser.setSelectedFile(new File(field.getText().trim()));
					if (chooser.showOpenDialog(panel) == JFileChooser.APPROVE_OPTION) {
						field.setText(chooser.getSelectedFile().getAbsolutePath());
					}
				});
				while (true) {
					int answer = JOptionPane.showConfirmDialog(null, panel, i18n.get("app.title"),
							JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
					if (answer != JOptionPane.OK_OPTION)
						return;
					JavaRuntime runtime = finder.validateUserSelection(field.getText());
					if (runtime != null) {
						selected[0] = runtime;
						config.set("java.path", runtime.getExecutable().toString());
						try {
							config.save();
						} catch (Exception e) {
							Log.warn("Could not save selected Java path: " + e.getMessage());
						}
						return;
					}
					JOptionPane.showMessageDialog(null, i18n.get("java.invalid", Integer.valueOf(finder.getMinimum())),
							i18n.get("app.title"), JOptionPane.ERROR_MESSAGE);
				}
			}
		};
		try {
			if (SwingUtilities.isEventDispatchThread())
				task.run();
			else
				SwingUtilities.invokeAndWait(task);
		} catch (Exception e) {
			Log.error("Could not show Java selection dialog", e);
		}
		return selected[0];
	}

	private static String html(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
	}
}
