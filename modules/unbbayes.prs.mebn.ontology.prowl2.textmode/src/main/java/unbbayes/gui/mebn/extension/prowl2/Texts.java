package unbbayes.gui.mebn.extension.prowl2;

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
				unbbayes.gui.mebn.extension.prowl2.resources.Resources.class.getName(), Locale.getDefault(),
				Texts.class.getClassLoader());
		return values.length == 0 ? words.getString(key) : MessageFormat.format(words.getString(key), values);
	}
}
