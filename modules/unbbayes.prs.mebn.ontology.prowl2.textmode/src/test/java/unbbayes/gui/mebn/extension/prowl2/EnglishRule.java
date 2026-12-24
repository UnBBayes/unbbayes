package unbbayes.gui.mebn.extension.prowl2;

import java.util.Locale;

import org.junit.rules.ExternalResource;

/** The tests read the English words, whatever the computer's language is. */
class EnglishRule extends ExternalResource {

	private Locale before;

	@Override
	protected void before() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@Override
	protected void after() {
		Locale.setDefault(before);
	}
}
