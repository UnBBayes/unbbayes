package unbbayes.learning.mebn.gui;

import java.awt.Component;
import java.io.File;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks where the Quality page's export goes, and as which kind of file (#3021). */
interface QualitySaver {

	/** @return the file, whose name says what kind it is, or null when the user changed their mind */
	File ask(Component over, ResourceBundle words, File proposed);

	/** The system's way to ask. */
	QualitySaver FILES = new QualitySaver() {
		public File ask(Component over, ResourceBundle words, File proposed) {
			Locale locale = Locale.getDefault();
			FileNameExtensionFilter html = new FileNameExtensionFilter(QualityWords.say(words, locale, "export.html"), "html", "htm");
			FileNameExtensionFilter md = new FileNameExtensionFilter(QualityWords.say(words, locale, "export.md"), "md", "markdown");
			JFileChooser chooser = new JFileChooser();
			chooser.setDialogTitle(QualityWords.say(words, locale, "export"));
			chooser.setAcceptAllFileFilterUsed(false);
			chooser.addChoosableFileFilter(html);
			chooser.addChoosableFileFilter(md);
			chooser.setFileFilter(html);
			chooser.setSelectedFile(proposed);
			while (chooser.showSaveDialog(over) == JFileChooser.APPROVE_OPTION) {
				File file = named(chooser.getSelectedFile(), chooser.getFileFilter() == md);
				if (!file.exists()) {
					return file;
				}
				JOptionPane question = replace(words, locale, file.getName());
				question.createDialog(over, QualityWords.say(words, locale, "export")).setVisible(true);
				if (question.getOptions()[0].equals(question.getValue())) {
					return file;
				}
			}
			return null;
		}
	};

	/** @return the question before a file is replaced: <i>Replace</i> or <i>Cancel</i>, which has the focus */
	static JOptionPane replace(ResourceBundle words, Locale locale, String name) {
		return question(words, locale, QualityWords.say(words, locale, "export.replace", name));
	}

	static JOptionPane question(ResourceBundle words, Locale locale, String text) {
		String cancel = words.getString("cancel");
		JLabel question = new JLabel();
		question.putClientProperty("html.disable", Boolean.TRUE); // the name is the user's
		question.setText(text);
		return new JOptionPane(question, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null, new Object[] { QualityWords.say(words, locale, "export.replaceIt"), cancel }, cancel);
	}

	/** @return the file with the extension of the chosen kind, which wins over the one in the name */
	static File named(File file, boolean markdown) {
		String name = file.getName(), lower = name.toLowerCase(Locale.ROOT);
		boolean known = markdown ? lower.endsWith(".md") || lower.endsWith(".markdown") : lower.endsWith(".html") || lower.endsWith(".htm");
		if (known) {
			return file;
		}
		String plain = name.replaceFirst("(?i)\\.(html?|md|markdown)$", "");
		return new File(file.getParentFile(), plain + (markdown ? ".md" : ".html"));
	}
}
