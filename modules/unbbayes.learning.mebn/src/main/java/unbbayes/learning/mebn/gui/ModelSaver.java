package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.HeadlessException;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks where the learned model goes (<i>Save as…</i> on the <i>Review</i> page, #3022), and writes it there. */
interface ModelSaver {

	/** What the user chose. */
	final class Choice {
		/** The .ubf file. */
		final File ubf;
		/** Whether the rows go into a file beside it (#4121). */
		final boolean data;

		Choice(File ubf, boolean data) {
			this.ubf = ubf;
			this.data = data;
		}
	}

	/** @return where the model goes, or null when the user changed their mind */
	Choice ask(Component over, ResourceBundle words, File proposed, SaveDataPanel data);

	/** The system's way to ask. */
	ModelSaver FILES = new ModelSaver() {
		public Choice ask(Component over, final ResourceBundle words, File proposed, final SaveDataPanel data) {
			final Locale locale = Locale.getDefault();
			String title = PageWords.format(words, locale, "review.save.title");
			final JFileChooser chooser = new JFileChooser() {
				private static final long serialVersionUID = 1L;

				@Override
				public void approveSelection() {
					if (!data.isWaiting()) { // Enter in the list gets here too
						super.approveSelection();
					}
				}

				@Override
				protected JDialog createDialog(Component parent) throws HeadlessException {
					final JDialog dialog = super.createDialog(parent);
					JLabel stays = Ui.wrapped(PageWords.format(words, locale, "review.save.stays"), 440, Ui.CAPTION, Ui.palette().mutedText());
					data.setAlignmentX(LEFT_ALIGNMENT);
					stays.setAlignmentX(LEFT_ALIGNMENT);
					dialog.getContentPane().add(Ui.pad(Ui.column(data, Ui.gap(10), stays), 4, 16, 12, 16), BorderLayout.SOUTH);
					final JFileChooser self = this;
					final Runnable fit = new Runnable() {
						public void run() {
							JButton save = getUI().getDefaultButton(self);
							if (save != null) {
								save.setEnabled(!data.isWaiting());
							}
							Dimension now = dialog.getSize(), least = dialog.getPreferredSize();
							dialog.setSize(Math.max(now.width, least.width), least.height); // a line that comes or goes takes no room from the list of files
						}
					};
					data.onChange(fit);
					dialog.pack();
					dialog.setLocationRelativeTo(parent);
					return dialog;
				}
			};
			chooser.setDialogTitle(title);
			chooser.setAcceptAllFileFilterUsed(false);
			chooser.setFileFilter(new FileNameExtensionFilter(PageWords.format(words, locale, "review.save.kind"), "ubf"));
			chooser.setSelectedFile(proposed);
			follow(chooser, proposed.getName(), data);
			try {
				while (chooser.showSaveDialog(over) == JFileChooser.APPROVE_OPTION) {
					File file = named(chooser.getSelectedFile());
					String there = replaces(new SaveDataWords(words, locale), file, data.isWanted());
					if (there == null) {
						return new Choice(file, data.isWanted());
					}
					JOptionPane question = QualitySaver.question(words, locale, there);
					question.createDialog(over, title).setVisible(true);
					if (question.getOptions()[0].equals(question.getValue())) {
						return new Choice(file, data.isWanted());
					}
				}
				return null;
			} finally {
				data.close();
			}
		}
	};

	/** The name of the data follows the name of the model, also while it is typed: the dialog itself only tells which file was picked. */
	static void follow(JFileChooser chooser, String name, final SaveDataPanel data) {
		data.named(name);
		final JTextField field = field(chooser);
		if (field != null) {
			field.getDocument().addDocumentListener(new DocumentListener() {
				public void insertUpdate(DocumentEvent e) {
					data.named(field.getText());
				}

				public void removeUpdate(DocumentEvent e) {
					if (field.getDocument().getLength() > 0) { // another name comes in two steps: the old one goes, and the new one comes
						data.named(field.getText());
					}
				}

				public void changedUpdate(DocumentEvent e) {
					// the font
				}
			});
		}
	}

	static JTextField field(Container in) {
		for (Component c : in.getComponents()) {
			JTextField found = c instanceof JTextField ? (JTextField) c : c instanceof Container ? field((Container) c) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	static File named(File file) {
		return file.getName().toLowerCase(Locale.ROOT).endsWith(".ubf") ? file : new File(file.getParentFile(), file.getName() + ".ubf");
	}

	/** @return the question before files are replaced, which names each of them, or null when all names are free */
	static String replaces(SaveDataWords say, File ubf, boolean data) {
		List<String> there = new ArrayList<String>();
		File plm = dataOf(ubf);
		for (File f : data ? new File[] { ubf, owlOf(ubf), plm } : new File[] { ubf, owlOf(ubf) }) {
			if (f.exists()) {
				there.add(f.getName());
			}
		}
		if (there.isEmpty()) {
			return null;
		}
		String question = there.size() == 1 ? say.shared("export.replace", there.get(0)) : say.say("replace", say.names(there));
		return data || !plm.exists() ? question : PageWords.join(question, say.say("stays", plm.getName()));
	}

	/** The knowledge base with the rows, beside the .ubf (#4121). */
	static File dataOf(File ubf) {
		return new File(ubf.getParentFile(), ubf.getName().replaceFirst("(?i)\\.ubf$", "") + ".plm");
	}

	/**
	 * The second file of a model, beside the .ubf, which names it. The .ubf is read in the computer's own encoding, so the name has only letters that are the
	 * same in all of them.
	 */
	static File owlOf(File ubf) {
		return new File(ubf.getParentFile(), ubf.getName().replaceFirst("(?i)\\.ubf$", "").replaceAll("[^A-Za-z0-9 ._()-]", "_") + ".owl");
	}

	/** Writes the files of a learned model: the .owl, the .ubf that names it and, unless it is null, the file with the rows. */
	static void write(File learned, File ubf, byte[] data) throws IOException {
		String text = new String(Files.readAllBytes(learned.toPath()), StandardCharsets.ISO_8859_1); // every byte stays as it is
		Matcher name = Pattern.compile("(?m)^PrOwl=\"([^\"\\r\\n]*)\"").matcher(text);
		if (!name.find()) {
			throw new IOException(learned + " doesn't name its .owl file");
		}
		File owl = owlOf(ubf);
		byte[] model = Files.readAllBytes(new File(learned.getParentFile(), name.group(1)).toPath());
		byte[] names = (text.substring(0, name.start(1)) + owl.getName() + text.substring(name.end(1))).getBytes(StandardCharsets.ISO_8859_1);
		if (data == null) {
			put(new File[] { owl, ubf }, new byte[][] { model, names });
		} else {
			put(new File[] { owl, ubf, dataOf(ubf) }, new byte[][] { model, names, data });
		}
	}

	/**
	 * Writes files that belong together. None takes its place before all of them are complete, so a full disk leaves the old ones as they were. When one can't take
	 * its place, because another program has the old one open on Windows, for example, those before it get their old content back.
	 */
	static void put(File[] files, byte[][] bytes) throws IOException {
		File[] parts = new File[files.length], old = new File[files.length];
		int moved = 0;
		boolean done = false;
		try {
			for (int i = 0; i < files.length; i++) {
				parts[i] = File.createTempFile("saving", ".part", files[i].getAbsoluteFile().getParentFile());
				Files.write(parts[i].toPath(), bytes[i]);
			}
			for (int i = 0; i < files.length; i++) {
				if (files[i].exists()) {
					old[i] = File.createTempFile("saving", ".old", files[i].getAbsoluteFile().getParentFile());
					Files.copy(files[i].toPath(), old[i].toPath(), StandardCopyOption.REPLACE_EXISTING);
				}
			}
			for (; moved < files.length; moved++) {
				Files.move(parts[moved].toPath(), files[moved].toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
			done = true;
		} finally {
			for (int i = 0; i < moved && !done; i++) {
				if (old[i] == null) {
					files[i].delete();
				} else {
					Files.move(old[i].toPath(), files[i].toPath(), StandardCopyOption.REPLACE_EXISTING);
				}
			}
			for (File before : old) {
				if (before != null) {
					before.delete();
				}
			}
			for (File part : parts) {
				if (part != null) {
					part.delete();
				}
			}
		}
	}
}
