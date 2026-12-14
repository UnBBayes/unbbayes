package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.ResourceBundle;

import javax.swing.JComboBox;

import org.junit.Test;

import unbbayes.learning.LearnerDefaults.OrderWarningChoice;
import unbbayes.learning.LearnerDefaults.OrderWarningPrompt;
import unbbayes.prs.Node;

/**
 * The dialog defaults to the benchmark's best learner and warns on K2 without an order (#1083; D2 and D4 of
 * {@code docs/design/learning-dialog.md}). Before the change the dialog preselected the first items, K2 and MDL, and
 * ran K2 on the file's column order with no word.
 */
public class LearnerDefaultsTest {

	private static final String SCORING = AlgorithmController.PARADIGMS.Scoring.name();
	private static final String K2 = AlgorithmController.SCORING_ALGORITHMS.K2.name();
	private static final String MDL = AlgorithmController.METRICS.MDL.name();

	/** A prompt that answers {@code choice} and counts how often it was asked. */
	private static final class Answer implements OrderWarningPrompt {
		private final OrderWarningChoice choice;
		int asked = 0;

		Answer(OrderWarningChoice choice) {
			this.choice = choice;
		}

		public OrderWarningChoice ask() {
			asked++;
			return choice;
		}
	}

	@Test
	public void theDefaultIsGesWithBic() {
		assertEquals("Scoring", LearnerDefaults.PARADIGM);
		assertEquals("GES", LearnerDefaults.ALGORITHM);
		assertEquals("BIC", LearnerDefaults.METRIC);
	}

	/** The dialog's combo boxes list K2 and MDL first; the default must be selected, not the first item. */
	@Test
	public void theDialogsListsSelectTheDefault() {
		JComboBox algorithms = new JComboBox(new String[] { K2, "B", "HillClimbing", "Tabu", "GES", "GES_DAG", "MMHC" });
		JComboBox metrics = new JComboBox(new String[] { MDL, "GH", "GHS", "BDEU", "BIC", "AIC", "K2" });
		assertEquals(K2, algorithms.getSelectedItem()); // what the dialog showed before

		LearnerDefaults.select(algorithms, metrics);
		assertEquals("GES", algorithms.getSelectedItem());
		assertEquals("BIC", metrics.getSelectedItem());
	}

	/** Lists without the defaults (the IC paradigm's) keep their selection. */
	@Test
	public void listsWithoutTheDefaultAreLeftAlone() {
		JComboBox algorithms = new JComboBox(new String[] { "PC-stable", "PC-stable-DAG" });
		JComboBox metrics = new JComboBox();
		LearnerDefaults.select(algorithms, metrics);
		assertEquals("PC-stable", algorithms.getSelectedItem());
	}

	@Test
	public void onlyK2OnAnUnchangedOrderIsWarned() {
		assertTrue(LearnerDefaults.needsOrderWarning(K2, false));
		assertTrue(LearnerDefaults.needsOrderWarning("k2", false));
		assertFalse("the user set an order", LearnerDefaults.needsOrderWarning(K2, true));
		assertFalse(LearnerDefaults.needsOrderWarning("GES", false));
		assertFalse(LearnerDefaults.needsOrderWarning("Tabu", false));
		assertFalse(LearnerDefaults.needsOrderWarning(null, false));
	}

	@Test
	public void theWarningCanSwitchToTheRecommendedLearner() {
		Answer answer = new Answer(OrderWarningChoice.USE_RECOMMENDED);
		String[] run = LearnerDefaults.resolve(SCORING, K2, MDL, "some=option", false, answer);
		assertEquals(1, answer.asked);
		assertArrayEquals(new String[] { SCORING, "GES", "BIC", "" }, run);
	}

	@Test
	public void theWarningCanKeepK2() {
		Answer answer = new Answer(OrderWarningChoice.KEEP_K2);
		assertArrayEquals(new String[] { SCORING, K2, MDL, "x" }, LearnerDefaults.resolve(SCORING, K2, MDL, "x", false, answer));
	}

	@Test
	public void cancellingGoesBackToSetTheOrder() {
		assertNull(LearnerDefaults.resolve(SCORING, K2, MDL, "", false, new Answer(OrderWarningChoice.CANCEL)));
	}

	@Test
	public void noWarningWhenItDoesNotApply() {
		Answer answer = new Answer(OrderWarningChoice.CANCEL);
		assertArrayEquals(new String[] { SCORING, K2, MDL, "" }, LearnerDefaults.resolve(SCORING, K2, MDL, "", true, answer));
		assertArrayEquals(new String[] { SCORING, "GES", "BIC", "" },
				LearnerDefaults.resolve(SCORING, "GES", "BIC", "", false, answer));
		assertEquals(0, answer.asked);
	}

	/** The dialog's controller applies it: Continue with K2 and the file's order asks, and the answer is run. */
	@Test
	public void theControllerAsksBeforeK2OnTheFilesOrder() {
		OrdenationInterationController controller = new OrdenationInterationController(new ArrayList<Node>(), null);
		assertFalse(controller.isOrderChanged());

		controller.setOrderWarningPrompt(new Answer(OrderWarningChoice.CANCEL));
		controller.continueEvent(SCORING, K2, MDL, "");
		assertNull("cancel leaves the dialog open, with nothing to run", controller.getPamp()[1]);

		controller.setOrderWarningPrompt(new Answer(OrderWarningChoice.USE_RECOMMENDED));
		controller.continueEvent(SCORING, K2, MDL, "");
		assertArrayEquals(new String[] { SCORING, "GES", "BIC", "" }, controller.getPamp());
	}

	/** The warning's texts are in both bundles. */
	@Test
	public void theWarningIsTranslated() {
		// the classes themselves, not getBundle: a pt machine would serve pt for "en" through the default locale
		for (ResourceBundle bundle : new ResourceBundle[] { new unbbayes.learning.resources.Resources(),
				new unbbayes.learning.resources.Resources_pt() }) {
			for (String key : new String[] { "k2OrderWarningTitle", "k2OrderWarning", "k2UseRecommended", "k2KeepK2",
					"k2SetOrder" }) {
				assertFalse(bundle.getClass().getSimpleName() + " " + key, bundle.getString(key).isEmpty());
			}
		}
		assertTrue(new unbbayes.learning.resources.Resources_pt().getString("k2SetOrder").startsWith("Definir"));
	}
}
