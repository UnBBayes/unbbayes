package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.HeadlessException;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks where the learned model goes (<i>Save as…</i> on the <i>Review</i> page, #3022), and writes it there. */
interface ModelSaver {

	/** @return the .ubf file, or null when the user changed their mind */
	File ask(Component over, ResourceBundle words, File proposed);

	/** The system's way to ask. */
	ModelSaver FILES = new ModelSaver() {
		public File ask(Component over, final ResourceBundle words, File proposed) {
			final Locale locale = Locale.getDefault();
			String title = PageWords.format(words, locale, "review.save.title");
			JFileChooser chooser = new JFileChooser() {
				private static final long serialVersionUID = 1L;

				@Override
				protected JDialog createDialog(Component parent) throws HeadlessException {
					JDialog dialog = super.createDialog(parent);
					dialog.getContentPane().add(Ui.pad(Ui.column(Ui.wrapped(PageWords.format(words, locale, "review.save.stays"), 440, Ui.BODY, Ui.palette().text())), 4, 16, 12, 16),
							BorderLayout.SOUTH);
					dialog.pack();
					dialog.setLocationRelativeTo(parent);
					return dialog;
				}
			};
			chooser.setDialogTitle(title);
			chooser.setAcceptAllFileFilterUsed(false);
			chooser.setFileFilter(new FileNameExtensionFilter(PageWords.format(words, locale, "review.save.kind"), "ubf"));
			chooser.setSelectedFile(proposed);
			while (chooser.showSaveDialog(over) == JFileChooser.APPROVE_OPTION) {
				File file = named(chooser.getSelectedFile()), there = replaced(file);
				if (there == null) {
					return file;
				}
				JOptionPane question = QualitySaver.replace(words, locale, there.getName());
				question.createDialog(over, title).setVisible(true);
				if (question.getOptions()[0].equals(question.getValue())) {
					return file;
				}
			}
			return null;
		}
	};

	static File named(File file) {
		return file.getName().toLowerCase(Locale.ROOT).endsWith(".ubf") ? file : new File(file.getParentFile(), file.getName() + ".ubf");
	}

	/** @return the file that a model saved as this .ubf would replace: the .ubf or, without one, the .owl beside it. Null when both names are free */
	static File replaced(File ubf) {
		File owl = owlOf(ubf);
		return ubf.exists() ? ubf : owl.exists() ? owl : null;
	}

	/**
	 * The second file of a model, beside the .ubf, which names it. The .ubf is read in the computer's own encoding, so the name has only letters that are the
	 * same in all of them.
	 */
	static File owlOf(File ubf) {
		return new File(ubf.getParentFile(), ubf.getName().replaceFirst("(?i)\\.ubf$", "").replaceAll("[^A-Za-z0-9 ._()-]", "_") + ".owl");
	}

	/** Writes both files of a learned model: the .owl, and the .ubf that names it. */
	static void write(File learned, File ubf) throws IOException {
		String text = new String(Files.readAllBytes(learned.toPath()), StandardCharsets.ISO_8859_1); // every byte stays as it is
		Matcher name = Pattern.compile("(?m)^PrOwl=\"([^\"\\r\\n]*)\"").matcher(text);
		if (!name.find()) {
			throw new IOException(learned + " doesn't name its .owl file");
		}
		File owl = owlOf(ubf);
		byte[] model = Files.readAllBytes(new File(learned.getParentFile(), name.group(1)).toPath());
		put(new File[] { owl, ubf }, new byte[][] { model,
				(text.substring(0, name.start(1)) + owl.getName() + text.substring(name.end(1))).getBytes(StandardCharsets.ISO_8859_1) });
	}

	/** Writes files that belong together. None takes its place before all of them are complete, so a full disk leaves the old ones as they were. */
	static void put(File[] files, byte[][] bytes) throws IOException {
		File[] parts = new File[files.length];
		try {
			for (int i = 0; i < files.length; i++) {
				parts[i] = File.createTempFile("saving", ".part", files[i].getAbsoluteFile().getParentFile());
				Files.write(parts[i].toPath(), bytes[i]);
			}
			for (int i = 0; i < files.length; i++) {
				Files.move(parts[i].toPath(), files[i].toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			for (File part : parts) {
				if (part != null) {
					part.delete();
				}
			}
		}
	}
}
