package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.List;
import java.util.ArrayList;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * CBL refuses a separating set with more combinations of states than an int holds (issue #5087). Before, the number
 * wrapped: CBL-B counted rows in the wrong places and answered without a word.
 */
public class CblManyStatesTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/**
	 * A and B are weakly linked and share 13 effects of 6 states, which depend on each other too little to be linked. So
	 * the test of A and B separates them by all 13: 13 billion combinations.
	 */
	private File sharedEffects() throws IOException {
		File data = folder.newFile("shared-effects.txt");
		Random random = new Random(5087);
		try (PrintWriter out = new PrintWriter(data, "UTF-8")) {
			out.print("A B");
			for (int i = 0; i < 13; i++) {
				out.print(" X" + i);
			}
			out.println();
			for (int row = 0; row < 20000; row++) {
				int a = random.nextInt(2);
				int b = random.nextInt(10) < 3 ? a : random.nextInt(2);
				out.print("a" + a + " b" + b);
				for (int i = 0; i < 13; i++) {
					out.print(" x" + (random.nextInt(10) < 3 ? 2 * a + b : random.nextInt(6)));
				}
				out.println();
			}
		}
		return data;
	}

	private static final String[] CBLB = { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLB, "", "0.02" };

	@Test
	public void cblBRefusesTooManyCombinations() throws Exception {
		File data = sharedEffects();
		TextModeConstructionController controller = new TextModeConstructionController(data, null);
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, controller.getVariablesList());
		kit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());
		kit.setParadigmAlgorithmMetricParam(CBLB);
		kit.setClassVariableIndex(-1);
		try {
			kit.buildNet(true);
			fail("CBL-B learned");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("combinations of states"));
		}
	}

	/** The window's search (Tools) says so instead of letting the exception reach the event thread. */
	@Test
	public void theWindowReportsTheRefusal() throws Exception {
		List<Exception> reported = new ArrayList<Exception>();
		class Loaded extends ConstructionController {
			Loaded(File data) {
				super(data);
			}

			@Override
			protected void reportLearningError(Exception e) {
				reported.add(e);
			}

			boolean learn() {
				return learnStructure(() -> new AlgorithmController(getVariables(), getMatrix(), getVector(),
						getCaseNumber(), CBLB, isCompacted()));
			}
		}
		assertFalse(new Loaded(sharedEffects()).learn());
		assertEquals(1, reported.size());
		assertTrue(reported.get(0).getMessage(), reported.get(0).getMessage().contains("combinations of states"));
	}
}
