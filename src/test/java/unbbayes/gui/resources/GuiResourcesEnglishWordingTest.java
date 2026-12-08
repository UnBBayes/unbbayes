package unbbayes.gui.resources;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Collections;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * English wording of the core's GUI resources (issue #245, SourceForge bug #151): titles and
 * tooltips said "edition" (as in "edition pane") where English says "editing" or "edit". The
 * last one was the title of the learning dialog, "Net Learning Edition".
 */
public class GuiResourcesEnglishWordingTest {

	/** "Edition" as a whole word, in any case. */
	private static final Pattern EDITION = Pattern.compile("\\bedition\\b", Pattern.CASE_INSENSITIVE);

	/**
	 * The English bundle is read directly, not through ResourceBundle.getBundle, so the test does
	 * not depend on the default locale of the machine that runs it.
	 */
	private static final GuiResources ENGLISH = new GuiResources();

	/** The learning dialog's title reads as an action, like the other dialog titles. */
	@Test
	public void learningDialogTitleSaysEdit() {
		assertEquals("Edit the Learned Network", ENGLISH.getString("aprendizagemTitle"));
	}

	/** No English text shown to the user says "edition". */
	@Test
	public void noEnglishTextSaysEdition() {
		for (String key : Collections.list(ENGLISH.getKeys())) {
			Object value = ENGLISH.getObject(key);
			// Only texts are checked; some entries hold other objects (for example icons).
			if (value instanceof String) {
				assertFalse(key + " = \"" + value + "\" says 'edition'", EDITION.matcher((String) value).find());
			}
		}
	}
}
