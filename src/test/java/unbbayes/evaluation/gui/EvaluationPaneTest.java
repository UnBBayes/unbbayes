package unbbayes.evaluation.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;

/**
 * Tests the warning of the evaluation pane about target states that were never sampled (#69).
 */
public class EvaluationPaneTest {

	/** The warning names the states, and disappears when every state was sampled. */
	@Test
	public void testUnsampledTargetStatesWarning() {
		EvaluationPane pane = new EvaluationPane();
		assertEquals("", pane.getUnsampledTargetStatesWarning());

		pane.setUnsampledTargetStates(Arrays.asList("rare", "rarer"));
		String warning = pane.getUnsampledTargetStatesWarning();
		assertTrue(warning, warning.contains("rare, rarer"));

		pane.setUnsampledTargetStates(Collections.<String>emptyList());
		assertEquals("", pane.getUnsampledTargetStatesWarning());
	}

	/** The warning is translated: English and Portuguese bundles both have it. */
	@Test
	public void testWarningInBothLanguages() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, Locale.forLanguageTag("pt") }) {
			ResourceBundle bundle = ResourceBundle.getBundle(GuiResources.class.getName(), locale);
			assertTrue(locale.toString(), bundle.getString("evaluationUnsampledTargetStates").contains("{0}"));
			assertTrue(locale.toString(), bundle.getString("evaluationUnsampledTargetStatesToolTip").length() > 0);
		}
		assertTrue(ResourceBundle.getBundle(GuiResources.class.getName(), Locale.forLanguageTag("pt"))
				.getString("evaluationUnsampledTargetStates").startsWith("Nunca"));
	}
}
