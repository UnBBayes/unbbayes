package unbbayes.prs.mebn.kb.extension.triplestore;

import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources;
import unbbayes.util.ResourceController;

/** The words of the triplestore, in the language of the program. */
public final class TriplestoreWords {

	private TriplestoreWords() {
	}

	/** @return the words for this key */
	public static String get(String key) {
		ResourceBundle resource = ResourceController.newInstance().getBundle(Resources.class.getName(), Locale.getDefault(),
				TriplestoreWords.class.getClassLoader());
		return resource.getString(key);
	}
}
