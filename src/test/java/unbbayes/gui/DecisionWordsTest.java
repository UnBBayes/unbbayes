package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.ChoiceRows;
import unbbayes.util.PercentText;

/** The product designer's words for the panel of a decision (#2993). */
public class DecisionWordsTest {

	private PercentText numbers = new PercentText(1, Locale.ROOT);

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), Locale.ENGLISH);
	private Locale before;

	@Before
	public void inEnglish() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.US);
	}

	@After
	public void asBefore() {
		Locale.setDefault(before);
	}

	@Test
	public void saysHowMuchLessTheNextBestOptionHas() {
		assertSays("Best choice: a", "Expected value 22.5. The other option, \u201cb\u201d, has 20.0: 2.5 less.", -1, row("a", 22.5, true), row("b", 20, false));
		assertSays("Best choice: a", "Expected value 3.0. The next best option, \u201cc\u201d, has 2.0: 1.0 less.", -1, row("a", 3, true), row("b", 1, false),
				row("c", 2, false));
		assertSays("Best choice: a", "Expected value 3.0. The next best options have 2.0: 1.0 less.", -1, row("a", 3, true), row("b", 2, false), row("c", 2, false));
		// the two look the same and are not a tie
		assertSays("Best choice: a", "Expected value 2.0. The other option, \u201cb\u201d, has 2.0: <0.1 less.", -1, row("a", 2.01, true), row("b", 1.99, false));
	}

	@Test
	public void saysWhenNoOptionIsBest() {
		assertSays("No single best choice", "\u201ca\u201d and \u201cb\u201d are equally good. Each has the expected value 2.0.", -1, row("a", 2, true),
				row("b", 2, true), row("c", 1, false));
		assertSays("No single best choice", "3 options are equally good. Each has the expected value 2.0.", -1, row("a", 2, true), row("b", 2, true),
				row("c", 2, true));
	}

	@Test
	public void saysWhatIsLeftAndWhatWasDecided() {
		assertSays("Only choice left: a", "Expected value 2.0. The evidence rules out every other option.", -1, row("a", 2, true), row("b", Double.NaN, false));
		assertSays("You decided: b", "Expected value 1.0.", 1, row("a", Double.NaN, false), row("b", 1, false));
		assertSays("", "", 0, row("a", Double.NaN, false), row("b", 1, false));
	}

	/** The numbers have the decimals and the decimal sign of the options, and so has the difference (#2993). */
	@Test
	public void writesTheDecimalsOfTheOptions() {
		numbers = new PercentText(3, new Locale("pt", "BR"));
		assertSays("Best choice: a", "Expected value 2,010. The other option, \u201cb\u201d, has 1,990: 0,020 less.", -1, row("a", 2.01, true),
				row("b", 1.99, false));
		numbers = new PercentText(0, Locale.ROOT);
		assertSays("Best choice: a", "Expected value 2. The other option, \u201cb\u201d, has 2: <1 less.", -1, row("a", 2.01, true), row("b", 1.99, false));
	}

	private void assertSays(String heading, String sentence, int decided, ChoiceRows.Row... rows) {
		List<ChoiceRows.Row> list = new ArrayList<ChoiceRows.Row>();
		for (ChoiceRows.Row row : rows) {
			list.add(row);
		}
		DecisionWords said = DecisionWords.of(list, decided, words, numbers);
		assertEquals(heading, said.heading);
		assertEquals(sentence, said.sentence.replace(String.valueOf(DecisionWords.BOLD), ""));
	}

	private static ChoiceRows.Row row(String option, double value, boolean best) {
		return new ChoiceRows.Row(option, null, value, best);
	}
}
