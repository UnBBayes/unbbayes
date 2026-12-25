package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.io.LoadWarning;

/** MEBN tells the user about incomplete conditions, so this plug-in's own dialog must leave them out (#3958). */
public class ReadingWarningsShownOnceTest {

	private static final LoadWarning CONDITION = new LoadWarning(ReadingWarnings.INCOMPLETE_CONDITION, "a part is missing");
	private static final LoadWarning TYPE = new LoadWarning(ReadingWarnings.NO_PARENT, "a type without its parent");

	/** With nothing left to show, {@link ReadingWarnings#show} opens no dialog. */
	@Test
	public void anIncompleteConditionAloneLeavesNothingToShow() {
		assertTrue(ReadingWarnings.withoutThoseOfMebn(Collections.singletonList(CONDITION)).isEmpty());
	}

	@Test
	public void anotherWarningIsStillShown() {
		List<LoadWarning> shown = ReadingWarnings.withoutThoseOfMebn(Arrays.asList(CONDITION, TYPE));
		assertEquals(Collections.singletonList(TYPE), shown);
	}
}
