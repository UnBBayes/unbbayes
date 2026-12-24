package unbbayes.gui.mebn.plugin.ontology;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.util.ResourceController;

/** The words of these tabs, in the language that UnBBayes shows. */
final class Texts {

	private Texts() {
	}

	/** @param values what goes in the place of {0}, {1} and so on; the words are a MessageFormat only if there are any */
	static String get(String key, Object... values) {
		ResourceBundle words = ResourceController.newInstance().getBundle(
				unbbayes.gui.mebn.plugin.ontology.resources.Resources.class.getName(), Locale.getDefault(),
				Texts.class.getClassLoader());
		return values.length == 0 ? words.getString(key) : MessageFormat.format(words.getString(key), values);
	}

	/** @return an exception's reason in one line: the OWL API's messages go on for pages, with one part for each format it tried */
	static String details(Exception e) {
		String message = e.getMessage() == null ? "" : e.getMessage().trim();
		String line = message.split("\\R", 2)[0];
		return line.isEmpty() ? e.getClass().getSimpleName() : line;
	}
}
