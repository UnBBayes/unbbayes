package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static unbbayes.learning.OrdenationWindowBootstrapGuiTest.onEdt;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.concurrent.Callable;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.learning.constraint.PCStable;

/**
 * The algorithm window shows PC-stable's bound on sparse tests and offers "no limit (may be slow)", which
 * reaches the learner as {@code rows=0} (issue #2266). Built but not shown; needs a display, skipped when headless.
 */
public class OrdenationWindowPcBoundGuiTest {

	private OrdenationWindow window;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		window = onEdt(new Callable<OrdenationWindow>() {
			public OrdenationWindow call() {
				ConstructionController chest = new ConstructionController(new File("examples/Chest_Clinic.txt"));
				assertTrue(chest.isLoaded());
				return new OrdenationWindow(chest.getVariables(), chest.getMatrix(), chest.getVector(),
						chest.getCaseNumber(), chest.isCompacted(), false);
			}
		});
	}

	@After
	public void tearDown() throws Exception {
		if (window != null) {
			onEdt(new Callable<Void>() {
				public Void call() {
					window.dispose();
					return null;
				}
			});
		}
	}

	private void choose(final int paradigm, final String algorithm) throws Exception {
		onEdt(new Callable<Void>() {
			public Void call() {
				window.getParadigmList().setSelectedIndex(paradigm);
				window.getAlgorithmList().setSelectedItem(algorithm);
				assertEquals(algorithm, window.getAlgorithmList().getSelectedItem());
				return null;
			}
		});
	}

	private <T> T read(Callable<T> task) throws Exception {
		return onEdt(task);
	}

	@Test
	public void theBoundIsShownAndCanBeLiftedForPcStableOnly() throws Exception {
		choose(0, "GES");
		assertFalse(read(() -> window.getPcNoLimitCheck().isEnabled()));
		assertEquals("0.01", read(() -> {
			window.getPcNoLimitCheck().setSelected(true); // set while disabled: not applied to other learners
			return withParam("0.01");
		}));

		choose(1, AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE);
		assertTrue(read(() -> window.getPcNoLimitCheck().isEnabled()));
		assertEquals("0.01, rows=0", read(() -> withParam("0.01")));
		assertEquals(0, PCStable.parseRowsPerDegreeOfFreedom(read(() -> withParam(""))), 0);
		assertEquals(LearningWindows.text("pcNoBoundLabel"), read(() -> window.getPcBoundLabel().getText()));

		read(() -> {
			window.getPcNoLimitCheck().setSelected(false);
			return null;
		});
		assertEquals("0.01", read(() -> withParam("0.01")));
		assertEquals(LearningWindows.text("pcBoundLabel").replace("{0}", "5"),
				read(() -> window.getPcBoundLabel().getText()));

		choose(1, AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE_DAG);
		assertTrue(read(() -> window.getPcNoLimitCheck().isEnabled()));
	}

	/** Puts {@code text} in the parameter field and returns what the learner gets; on the event thread. */
	private String withParam(String text) {
		window.getParameterField().setText(text);
		return window.learnerParameter();
	}
}
