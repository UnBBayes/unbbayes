package unbbayes.learning.gui.page;

import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

/** The picture of What you already know cuts a very long name where it says it (#3136). */
public class KnownPictureNameTest {

	@Test
	public void aVeryLongNameIsCutWhereItIsSaid() {
		String name = String.join("", Collections.nCopies(1000, "n"));
		KnownLines known = new KnownLines();
		known.lines.add(new KnownLines.Line(name, KnownLines.Kind.MUST, "b"));
		KnownPicture picture = new KnownPicture(
				ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH), known, line -> {
				});
		picture.show(Arrays.asList(name, "b"), Collections.emptySet());

		String said = picture.getAccessibleContext().getAccessibleDescription();
		assertTrue(said, said.contains("n\u2026") && said.length() < 400);
	}
}
