package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.LearningBenchmark;
import unbbayes.learning.bench.LearningTask;
import unbbayes.learning.bench.UnBBayesLearner;
import unbbayes.learning.bootstrap.AveragedNetworkLearner;
import unbbayes.learning.bootstrap.BootstrapArcStrength;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Bootstrap averaging from the learning window (issue #1863): the window's path gives the averaged network the API
 * gives, compacted data count as written out in full, a run can be cancelled, and the options are checked. None of
 * these ran before the change: the window could only learn once. Headless: no window is opened (the window itself is
 * in {@link OrdenationWindowBootstrapGuiTest}).
 */
public class BootstrapStructureRunnerTest {

	private static final String SCORING = AlgorithmController.PARADIGMS.Scoring.name();
	private static final String[] TABU_BIC = { SCORING, "Tabu", "BIC", "" };

	/** Chest Clinic as the window gets it: 8 variables, 1000 cases, read by the learning flow's own reader. */
	private static ConstructionController chest;

	@BeforeClass
	public static void readChestClinic() {
		// surefire runs in the module's folder; the File constructor opens no window
		chest = new ConstructionController(new File("examples/Chest_Clinic.txt"));
		assertTrue(chest.isLoaded());
	}

	private static Dataset chestData() {
		return BootstrapStructureRunner.dataset(chest.getVariables(), chest.getMatrix(), chest.getVector(),
				chest.getCaseNumber(), chest.isCompacted());
	}

	private static int[] identity(int n) {
		int[] ret = new int[n];
		for (int i = 0; i < n; i++) {
			ret[i] = i;
		}
		return ret;
	}

	/** Fresh variables named as in {@code data}, with no parents, standing for the window's. */
	private static ArrayList<Node> variables(Dataset data) {
		ArrayList<Node> ret = new ArrayList<Node>();
		for (int i = 0; i < data.getVariableCount(); i++) {
			LearningNode node = new LearningNode(data.getName(i), i);
			node.setParticipa(true);
			for (String state : data.getStates(i)) {
				node.adicionaEstado(state);
			}
			ret.add(node);
		}
		return ret;
	}

	// ---- the same network as the API ----

	/** Tabu with BIC, 5 resamples, threshold 0.5, seed 7: the window's path and the API's give the same network. */
	@Test
	public void theWindowsPathGivesTheApisAveragedNetwork() {
		Dataset data = chestData();
		assertEquals("the matrix's unused last row is left out", 1000, data.size());
		BootstrapStructureRunner runner = new BootstrapStructureRunner(5, 0.5, 7);
		Dag window = runner.learn(BootstrapStructureRunner.baseLearner(TABU_BIC, chest.getVariables()), data, null,
				null);

		int[] order = identity(data.getVariableCount());
		Dag api = new AveragedNetworkLearner(UnBBayesLearner.tabuBic(), 5, 0.5)
				.learn(new LearningTask("chest", data, 7, order, order));
		Dag direct = new BootstrapArcStrength(UnBBayesLearner.tabuBic(), data).setReplicates(5).setSeed(7).run()
				.averagedNetwork(0.5);

		assertTrue("Tabu finds arcs in Chest Clinic", window.arcCount() > 0);
		assertEquals(api.arcNames(), window.arcNames());
		assertEquals(direct.arcNames(), window.arcNames());
	}

	/** HillClimbing too; and the seed matters, so the test above is not equal by accident. */
	@Test
	public void hillClimbingMatchesTheApiAndTheSeedIsUsed() {
		Dataset data = chestData();
		String[] hc = { SCORING, "HillClimbing", "BDEU:10", "" };
		Dag window = new BootstrapStructureRunner(4, 0.5, 3)
				.learn(BootstrapStructureRunner.baseLearner(hc, chest.getVariables()), data, null, null);
		Dag api = new BootstrapArcStrength(UnBBayesLearner.hillClimbingBdeu(), data).setReplicates(4).setSeed(3).run()
				.averagedNetwork(0.5);
		assertEquals(api.arcNames(), window.arcNames());
	}

	/** The defaults are the benchmark's: 50 resamples of tabu, threshold 0.5; seed 1 as BootstrapArcStrength. */
	@Test
	public void theDefaultsAreTheBenchmarks() {
		BootstrapStructureRunner runner = new BootstrapStructureRunner();
		assertEquals(LearningBenchmark.BOOTSTRAP_REPLICATES, runner.getResamples());
		assertEquals(0.5, runner.getThreshold(), 0);
		assertEquals(1, runner.getSeed());
	}

	// ---- compacted data ----

	/**
	 * Chest Clinic compacted (each distinct case once, with its count) gives the same averaged network as the same
	 * cases written out in full. Without the counts it is a different data set.
	 */
	@Test
	public void compactedDataGiveTheNetworkOfTheDataWrittenOutInFull() {
		Dataset full = chestData();
		// the distinct cases in order of first occurrence, with their counts
		Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
		Map<String, int[]> rowOf = new LinkedHashMap<String, int[]>();
		for (int[] row : full.getRows()) {
			String key = Arrays.toString(row);
			counts.put(key, counts.containsKey(key) ? counts.get(key) + 1 : 1);
			rowOf.put(key, row);
		}
		int distinct = counts.size();
		assertTrue("Chest Clinic repeats cases", distinct < full.size());
		int[][] compactMatrix = new int[distinct][];
		int[] vector = new int[distinct];
		int[][] expandedMatrix = new int[full.size()][];
		int k = 0;
		int e = 0;
		for (String key : counts.keySet()) {
			compactMatrix[k] = rowOf.get(key);
			vector[k] = counts.get(key);
			for (int t = 0; t < vector[k]; t++) {
				expandedMatrix[e++] = rowOf.get(key); // each case written out as many times as it counts
			}
			k++;
		}
		ArrayList<Node> vars = variables(full);
		Dataset fromCompact = BootstrapStructureRunner.dataset(vars, compactMatrix, vector, distinct, true);
		Dataset fromExpanded = BootstrapStructureRunner.dataset(vars, expandedMatrix, null, full.size(), false);
		assertEquals(full.size(), fromCompact.size());
		assertArrayEquals(fromExpanded.getRows(), fromCompact.getRows());
		assertEquals("ignoring the counts would learn from the distinct cases only", distinct,
				BootstrapStructureRunner.dataset(vars, compactMatrix, vector, distinct, false).size());

		Dataset counted = BootstrapStructureRunner.countedDataset(vars, compactMatrix, vector, distinct, true);
		assertEquals("the counts aren't written out (#3131)", distinct, counted.size());
		assertEquals(full.size(), counted.getCaseCount());

		BootstrapStructureRunner runner = new BootstrapStructureRunner(4, 0.5, 11);
		Dag compact = runner.learn(BootstrapStructureRunner.baseLearner(TABU_BIC, vars), fromCompact, null, null);
		Dag expanded = runner.learn(BootstrapStructureRunner.baseLearner(TABU_BIC, vars), fromExpanded, null, null);
		assertEquals(expanded.arcNames(), compact.arcNames());
		assertEquals(expanded.arcNames(), runner
				.learn(BootstrapStructureRunner.baseLearner(TABU_BIC, vars), counted, null, null).arcNames());
	}

	/** Bootstrap averaging needs complete data; a missing value is refused with the window's message. */
	@Test
	public void missingValuesAreRefusedWithAMessage() {
		Dataset full = chestData();
		ArrayList<Node> vars = variables(full);
		int[][] matrix = { full.getRows()[0].clone(), full.getRows()[1].clone() };
		matrix[1][2] = -1;
		try {
			BootstrapStructureRunner.dataset(vars, matrix, null, 2, false);
			fail("a missing value was accepted");
		} catch (IllegalArgumentException ex) {
			String first = LearningWindows.text("bootstrapCompleteDataError").split("\n")[0];
			assertTrue(ex.getMessage(), ex.getMessage().startsWith(first));
			assertTrue(ex.getMessage(), ex.getMessage().contains(full.getName(2)));
		}
	}

	// ---- cancel ----

	/** Cancel after the first resample: the run throws and returns no network; no second resample is reported. */
	@Test(timeout = 60000)
	public void cancellingAfterTheFirstResampleStopsTheRun() {
		Dataset data = chestData();
		final CancelFlag cancel = new CancelFlag();
		final AtomicInteger reported = new AtomicInteger();
		Dag result = null;
		try {
			result = new BootstrapStructureRunner(20, 0.5, 1).learn(
					BootstrapStructureRunner.baseLearner(TABU_BIC, chest.getVariables()), data, cancel,
					new BootstrapArcStrength.Progress() {
						public void resampleDone(int done, int total) {
							reported.incrementAndGet();
							assertEquals(20, total);
							if (done == 1) {
								cancel.cancel();
							}
						}
					});
			fail("the run was not cancelled");
		} catch (LearningCancelledException expected) {
			// no network
		}
		assertNull(result);
		assertEquals(1, reported.get());
	}

	/** Interrupting the thread that runs it (what the window's Cancel does too) stops it as well. */
	@Test(timeout = 60000)
	public void interruptingTheThreadStopsTheRun() {
		Dataset data = chestData();
		Thread.currentThread().interrupt();
		try {
			new BootstrapStructureRunner(3, 0.5, 1).learn(
					BootstrapStructureRunner.baseLearner(TABU_BIC, chest.getVariables()), data, null, null);
			fail("the run was not cancelled");
		} catch (LearningCancelledException expected) {
			// no network
		} finally {
			Thread.interrupted(); // clear it for the next test
		}
	}

	/** A cancel inside the search ends the run at once; before #1863 it counted as a failed resample. */
	@Test
	public void aCancelInsideTheSearchIsNotAFailedResample() {
		Dataset data = chestData();
		final AtomicInteger calls = new AtomicInteger();
		try {
			new BootstrapArcStrength(new unbbayes.learning.bench.StructureLearner() {
				public String getName() {
					return "cancelled";
				}

				public Dag learn(LearningTask task) {
					calls.incrementAndGet();
					throw new LearningCancelledException();
				}
			}, data).setReplicates(5).run();
			fail("the run went on");
		} catch (LearningCancelledException expected) {
			assertEquals(1, calls.get());
		}
	}

	// ---- options ----

	@Test
	public void blankFieldsTakeTheDefaults() {
		BootstrapStructureRunner runner = BootstrapStructureRunner.parse(" ", "", null);
		assertEquals(50, runner.getResamples());
		assertEquals(0.5, runner.getThreshold(), 0);
		assertEquals(1, runner.getSeed());
		runner = BootstrapStructureRunner.parse(" 7 ", "0,75", "-3");
		assertEquals(7, runner.getResamples());
		assertEquals("a comma is a decimal separator too", 0.75, runner.getThreshold(), 0);
		assertEquals(-3, runner.getSeed());
		assertEquals(0, BootstrapStructureRunner.parse("1", "0", "0").getThreshold(), 0);
	}

	@Test
	public void resamplesMustBeAtLeastOne() {
		for (String bad : new String[] { "0", "-5", "abc", "2.5" }) {
			assertRefused(LearningWindows.text("bootstrapResamplesError"), bad, "0.5", "1");
		}
	}

	@Test
	public void theThresholdMustBeInZeroToOne() {
		for (String bad : new String[] { "1", "1.5", "-0.1", "NaN", "half" }) {
			assertRefused(LearningWindows.text("bootstrapThresholdError"), "50", bad, "1");
		}
	}

	@Test
	public void theSeedMustBeAWholeNumber() {
		for (String bad : new String[] { "x", "1.5" }) {
			assertRefused(LearningWindows.text("bootstrapSeedError"), "50", "0.5", bad);
		}
	}

	@Test
	public void theConstructorChecksTooWithTheSameMessages() {
		try {
			new BootstrapStructureRunner(0, 0.5, 1);
			fail();
		} catch (IllegalArgumentException e) {
			assertEquals(LearningWindows.text("bootstrapResamplesError"), e.getMessage());
		}
		try {
			new BootstrapStructureRunner(5, 1, 1);
			fail();
		} catch (IllegalArgumentException e) {
			assertEquals(LearningWindows.text("bootstrapThresholdError"), e.getMessage());
		}
	}

	private static void assertRefused(String message, String resamples, String threshold, String seed) {
		try {
			BootstrapStructureRunner.parse(resamples, threshold, seed);
			fail("accepted " + resamples + ", " + threshold + ", " + seed);
		} catch (IllegalArgumentException e) {
			assertEquals(message, e.getMessage());
		}
	}

	@Test
	public void onlyTabuAndHillClimbingAreOffered() {
		assertTrue(BootstrapStructureRunner.supports(SCORING, "Tabu"));
		assertTrue(BootstrapStructureRunner.supports(SCORING, "HillClimbing"));
		for (String other : new String[] { "K2", "B", "GES", "GES_DAG", "MMHC", null }) {
			assertFalse(other, BootstrapStructureRunner.supports(SCORING, other));
		}
		assertFalse(BootstrapStructureRunner.supports(AlgorithmController.PARADIGMS.IC.name(), "Tabu"));
		assertFalse(BootstrapStructureRunner.supports(AlgorithmController.PARADIGMS.IC.name(),
				AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE));
	}

	// ---- back onto the window's variables ----

	/** The averaged network replaces the parents; an undirected edge is oriented without a cycle. */
	@Test
	public void theAveragedNetworkBecomesTheParents() {
		Dataset data = new Dataset(new String[] { "A", "B", "C" },
				new String[][] { { "0", "1" }, { "0", "1" }, { "0", "1" } }, new int[][] { { 0, 0, 0 } });
		ArrayList<Node> vars = variables(data);
		vars.get(0).getParents().add(vars.get(2)); // an old parent, to be replaced
		Dag averaged = new Dag(data.getNames()).addArc(0, 1).addEdge(1, 2);
		BootstrapStructureRunner.applyTo(averaged, vars);
		assertTrue(vars.get(0).getParents().isEmpty());
		assertEquals(Arrays.asList(vars.get(0)), vars.get(1).getParents());
		// A -> B - C: orienting C -> B would add the v-structure A -> B <- C, so B -> C
		assertEquals(Arrays.asList(vars.get(1)), vars.get(2).getParents());
	}

	// ---- the window's controller ----

	/** Waits until the controller's run ended, its end handled on the event thread. */
	private static void waitForTheRun(final OrdenationInterationController controller) throws Exception {
		final boolean[] running = { true };
		for (int i = 0; i < 600 && running[0]; i++) {
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					running[0] = controller.isBootstrapRunning();
				}
			});
			if (running[0]) {
				Thread.sleep(50);
			}
		}
		assertFalse("the run did not end", running[0]);
	}

	private static OrdenationInterationController controllerWithChestClinic(final List<String> errors) {
		OrdenationInterationController controller = new OrdenationInterationController(chest.getVariables(), null);
		controller.setLearningData(chest.getMatrix(), chest.getVector(), chest.getCaseNumber(), chest.isCompacted());
		controller.setErrorPrompt(new OrdenationInterationController.ErrorPrompt() {
			public void show(String message) {
				errors.add(message);
			}
		});
		return controller;
	}

	/** Continue with Tabu and bootstrap runs on a worker thread and keeps the averaged network and the choice. */
	@Test(timeout = 60000)
	public void theControllerRunsTheResamplesAndKeepsTheNetwork() throws Exception {
		List<String> errors = new ArrayList<String>();
		final OrdenationInterationController controller = controllerWithChestClinic(errors);
		final BootstrapStructureRunner runner = new BootstrapStructureRunner(3, 0.5, 5);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				controller.continueEvent(SCORING, "Tabu", "BIC", "", runner);
				assertTrue("the run goes on off the event thread", controller.isBootstrapRunning());
			}
		});
		waitForTheRun(controller);
		assertEquals(new ArrayList<String>(), errors);
		assertNotNull(controller.getBootstrapNetwork());
		assertArrayEquals(TABU_BIC, controller.getPamp());
		Dag expected = runner.learn(BootstrapStructureRunner.baseLearner(TABU_BIC, chest.getVariables()), chestData(),
				null, null);
		assertEquals(expected.arcNames(), controller.getBootstrapNetwork().arcNames());
	}

	/** Without the option, or for an algorithm it does not apply to, Continue learns once as before. */
	@Test
	public void withoutBootstrapNothingRuns() {
		List<String> errors = new ArrayList<String>();
		OrdenationInterationController controller = controllerWithChestClinic(errors);
		controller.continueEvent(SCORING, "GES", "BIC", "", new BootstrapStructureRunner(3, 0.5, 1));
		assertFalse(controller.isBootstrapRunning());
		assertNull(controller.getBootstrapNetwork());
		assertEquals("GES", controller.getPamp()[1]);
		controller.continueEvent(SCORING, "Tabu", "BIC", "");
		assertNull(controller.getBootstrapNetwork());
		assertEquals("Tabu", controller.getPamp()[1]);
	}

	/** Cancel: back to the window with no network, no choice kept and no message. */
	@Test(timeout = 60000)
	public void cancellingInTheControllerLeavesNoNetworkAndNoMessage() throws Exception {
		List<String> errors = new ArrayList<String>();
		final OrdenationInterationController controller = controllerWithChestClinic(errors);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				controller.continueEvent(SCORING, "Tabu", "BIC", "", new BootstrapStructureRunner(10000, 0.5, 1));
				controller.cancelBootstrap();
			}
		});
		waitForTheRun(controller);
		assertNull(controller.getBootstrapNetwork());
		assertNull("nothing chosen: the window stays open", controller.getPamp()[1]);
		assertEquals(new ArrayList<String>(), errors);
	}

	/** Data with a missing value: a message, no run. */
	@Test
	public void theControllerReportsMissingValues() {
		List<String> errors = new ArrayList<String>();
		OrdenationInterationController controller = controllerWithChestClinic(errors);
		int[][] matrix = { chest.getMatrix()[0].clone(), chest.getMatrix()[1].clone() };
		matrix[0][0] = -1;
		controller.setLearningData(matrix, null, 2, false);
		controller.continueEvent(SCORING, "Tabu", "BIC", "", new BootstrapStructureRunner(3, 0.5, 1));
		assertFalse(controller.isBootstrapRunning());
		assertEquals(1, errors.size());
		assertNotEquals(-1, errors.get(0).indexOf(chest.getVariables().get(0).getName()));
		assertNull(controller.getPamp()[1]);
	}

	/** A count is worth that many rows, but isn't written out; above two billion cases there is a message (#3131). */
	@Test(timeout = 60000)
	public void theControllerTakesAVeryLargeCount() throws Exception {
		List<String> errors = new ArrayList<String>();
		final OrdenationInterationController controller = controllerWithChestClinic(errors);
		int[][] matrix = { chest.getMatrix()[0], chest.getMatrix()[1] };
		controller.setLearningData(matrix, new int[] { 500000000, 1 }, 2, true);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				controller.continueEvent(SCORING, "Tabu", "BIC", "", new BootstrapStructureRunner(3, 0.5, 1));
			}
		});
		waitForTheRun(controller);
		assertEquals(new ArrayList<String>(), errors);
		assertNotNull(controller.getBootstrapNetwork());

		controller.setLearningData(matrix, new int[] { 2000000000, 2000000000 }, 2, true);
		controller.continueEvent(SCORING, "Tabu", "BIC", "", new BootstrapStructureRunner(3, 0.5, 1));
		assertFalse(controller.isBootstrapRunning());
		assertEquals(1, errors.size());
		assertNotEquals(errors.get(0), -1, errors.get(0).indexOf("4")); // 4,000,000,000 in the interface's language
	}
}
