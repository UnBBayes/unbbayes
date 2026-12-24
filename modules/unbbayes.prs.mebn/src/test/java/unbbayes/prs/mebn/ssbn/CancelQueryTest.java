package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.prs.mebn.ssbn.pruner.impl.PruneStructureImpl;

/** Stopping a query of the default algorithm (#2960). Nothing here needs a display. */
public class CancelQueryTest {

	private PrintStream out;

	/** The engine prints a trace of every query. */
	@Before
	public void quiet() {
		out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
	}

	@After
	public void loud() {
		System.setOut(out);
	}

	/** Counts how often it is asked, and says stop from one of those times on. */
	private static class StopAt implements BooleanSupplier {
		private final int stopAt;
		private int asked;

		/** @param stopAt the time it says stop, from 1; 0 for never */
		StopAt(int stopAt) {
			this.stopAt = stopAt;
		}

		@Override
		public boolean getAsBoolean() {
			asked++;
			return stopAt > 0 && asked >= stopAt;
		}
	}

	private static MultiEntityBayesianNetwork load(String file) throws Exception {
		return UbfIO.getInstance().loadMebn(new File("src/test/resources/" + file));
	}

	/** The model where a node has one parent for each of n entities, so its table has 2 to the n columns. */
	private static MultiEntityBayesianNetwork orWithEntities(int n) throws Exception {
		MultiEntityBayesianNetwork mebn = load("tablebudget/or.ubf");
		ObjectEntity type = mebn.getObjectEntityContainer().getEntityInstanceByName("a").getInstanceOf();
		for (int i = type.getInstanceList().size() + 1; i <= n; i++) {
			mebn.getObjectEntityContainer().addEntityInstance(type.addInstance("e" + i));
		}
		return mebn;
	}

	private static LaskeySSBNGenerator generator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		return new LaskeySSBNGenerator(parameters);
	}

	private static List<Query> query(MultiEntityBayesianNetwork mebn, String node, String... arguments) throws Exception {
		return Collections.singletonList(new MEBNQueryService().createQuery(mebn, node, arguments));
	}

	/** Every node's parents, table and probabilities. */
	private static Map<String, String> answer(SSBN ssbn) {
		Map<String, String> answer = new TreeMap<String, String>();
		for (Node node : ssbn.getNetwork().getNodes()) {
			ProbabilisticNode probabilistic = (ProbabilisticNode) node;
			PotentialTable table = probabilistic.getProbabilityFunction();
			StringBuilder text = new StringBuilder();
			for (int i = 0; i < table.variableCount(); i++) {
				text.append(table.getVariableAt(i).getName()).append(' ');
			}
			for (int i = 0; i < table.tableSize(); i++) {
				text.append(table.getValue(i)).append(' ');
			}
			for (int i = 0; i < node.getStatesSize(); i++) {
				text.append(node.getStateAt(i)).append('=').append(probabilistic.getMarginalAt(i)).append(' ');
			}
			answer.put(node.getName(), text.toString());
		}
		return answer;
	}

	/** The compilers keep the tables of earlier queries; without them, each query fills its own. */
	private static void forgetTables(MultiEntityBayesianNetwork mebn) {
		for (MFrag mFrag : mebn.getMFragList()) {
			for (ResidentNode node : mFrag.getResidentNodeList()) {
				if (node.getCompiler() instanceof Compiler) {
					((Compiler) node.getCompiler()).clearCache();
				}
			}
		}
	}

	/**
	 * Stops a query at each of its checks in turn. Each time the stop is reported as one, and asking again, with the same
	 * model, knowledge base and algorithm, gives the answer of a fresh run.
	 *
	 * @return the methods that noticed a stop, as Class.method
	 */
	private static Set<String> stopEverywhere(MultiEntityBayesianNetwork mebn, boolean polymorphism, String node,
			String... arguments) throws Exception {
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(polymorphism);
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		service.fillKnowledgeBase(mebn, kb);
		LaskeySSBNGenerator generator = generator();
		Map<String, String> fresh = answer(service.generateSSBN(query(mebn, node, arguments), kb, generator));

		StopAt never = new StopAt(0);
		forgetTables(mebn);
		SSBN complete = service.generateSSBN(query(mebn, node, arguments), kb, generator, never);
		assertEquals("a signal that never says stop changes nothing", fresh, answer(complete));
		assertNull("the answer doesn't keep the signal", complete.getCancelled());

		Set<String> stoppedIn = new TreeSet<String>();
		for (int check = 1; check <= never.asked; check++) {
			StopAt signal = new StopAt(check);
			forgetTables(mebn);
			try {
				service.generateSSBN(query(mebn, node, arguments), kb, generator, signal);
				fail("check " + check + " of " + never.asked + " didn't stop the query");
			} catch (QueryCancelledException e) {
				assertEquals("nothing goes on after the stop", check, signal.asked);
				for (StackTraceElement line : e.getStackTrace()) {
					String type = line.getClassName().substring(line.getClassName().lastIndexOf('.') + 1);
					if (!type.equals("SSBN") && !type.equals("QueryCancelledException")) {
						stoppedIn.add(type + "." + line.getMethodName());
						break;
					}
				}
			}
			assertEquals("asked again after a stop at check " + check, fresh,
					answer(service.generateSSBN(query(mebn, node, arguments), kb, generator)));
		}
		return stoppedIn;
	}

	@Test
	public void aStopAnywhereLeavesNothingBehind() throws Exception {
		Set<String> stoppedIn = stopEverywhere(orWithEntities(4), false, "OR", "a");
		assertTrue(stoppedIn.toString(), stoppedIn.contains("BuilderStructureImpl.buildStructure"));
		assertTrue(stoppedIn.toString(), stoppedIn.contains("BuilderStructureImpl.createParents"));
		assertTrue(stoppedIn.toString(), stoppedIn.contains("LaskeySSBNGenerator.generateSSBN"));
	}

	/** With a context node that the knowledge base can't decide, which has a table step of its own. */
	@Test
	public void aStopAnywhereWithAnUndecidedContextLeavesNothingBehind() throws Exception {
		Set<String> stoppedIn = stopEverywhere(load("duplicateMultiplexor2.ubf"), false, "Main", "E1");
		assertTrue(stoppedIn.toString(), stoppedIn.contains("MFragContextNodeAvaliator2.evaluateMFragContextNodes"));
	}

	/** A table of 2,048 columns is checked twice while it is filled; the second time, half of it is there. */
	@Test
	public void aStopInTheMiddleOfATableLeavesNothingBehind() throws Exception {
		assertTrue(stopEverywhere(orWithEntities(11), false, "OR", "a").contains("Compiler.getCPT"));
	}

	@Test
	public void aHalfFilledTableIsNotKeptAndTheParentsMFragsArePutBack() throws Exception {
		MultiEntityBayesianNetwork mebn = orWithEntities(11);
		MEBNQueryService service = new MEBNQueryService();
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator((LaskeyAlgorithmParameters) generator().getParameters()) {
			@Override
			protected void cleanUpSSBN(SSBN ssbn) {
				// keep what a table is built from
			}
		};
		SSBN ssbn = service.executeQuery(mebn, PowerLoomKB.getNewInstanceKB(), generator, query(mebn, "OR", "a"));
		SSBNNode node = null;
		for (SSBNNode candidate : ssbn.getSsbnNodeList()) {
			node = candidate.getParents().size() == 11 ? candidate : node;
		}
		Compiler compiler = (Compiler) node.getCompiler();
		// parents that look at another MFrag than the child's, as nodes that several MFrags read do
		MFrag other = new MFrag("Other", mebn);
		for (SSBNNode parent : node.getParents()) {
			parent.addArgumentsForMFrag(other, new ArrayList<OVInstance>()); // none there, so they can be told apart
			parent.turnArgumentsForMFrag(other);
		}
		PotentialTable table = node.getProbNode().getProbabilityFunction();
		float[] expected = table.getValues().clone();
		compiler.clearCache();
		Arrays.fill(table.getValues(), -1f);

		compiler.setCancelled(new StopAt(2));
		try {
			compiler.generateLPD(node);
			fail("it didn't stop");
		} catch (QueryCancelledException e) {
			// expected
		}
		assertEquals("the first half was filled", expected[0], table.getValue(0), 0f);
		assertEquals("the second half was not", -1f, table.getValue(table.tableSize() - 1), 0f);
		assertTrue("nothing is cached", compiler.getNameToParentProbValuesCache().isEmpty());
		for (SSBNNode parent : node.getParents()) {
			assertSame(other, parent.getCurrentlySelectedMFragByTurnArguments());
			assertTrue("the arguments of the other MFrag", parent.getArguments().isEmpty());
		}

		compiler.setCancelled(null);
		compiler.generateLPD(node);
		assertArrayEquals(expected, table.getValues(), 0f);
	}

	/** The controller changes the structure builder for polymorphism; that one stops too. */
	@Test
	public void aStopAnywhereWithPolymorphismLeavesNothingBehind() throws Exception {
		stopEverywhere(orWithEntities(3), true, "OR", "a");
	}

	@Test
	public void theControllerReportsAStopAsAStop() throws Exception {
		MultiEntityBayesianNetwork mebn = orWithEntities(3);
		ModelController controller = new ModelController(mebn);
		assertTrue(controller.isQueryCancellable());
		Map<String, String> fresh = answer(controller.query(query(mebn, "OR", "a")));
		try {
			controller.query(query(mebn, "OR", "a"), () -> true);
			fail("it didn't stop");
		} catch (QueryCancelledException expected) {
			// not a MEBNException, which is a query that failed
		}
		assertNull("the engine is free again", EngineLock.getInstance().getHolder());
		assertEquals(fresh, answer(controller.query(query(mebn, "OR", "a"))));

		controller.setSSBNGenerator(new LaskeySSBNGenerator((LaskeyAlgorithmParameters) generator().getParameters()) { });
		assertFalse(controller.isQueryCancellable());
		assertEquals("one that can't stop runs to its end", fresh,
				answer(controller.query(query(mebn, "OR", "a"), () -> true)));
	}

	/** An error stays an error, also when the query could have been stopped. */
	@Test
	public void aFailureIsNotAStop() throws Exception {
		MultiEntityBayesianNetwork mebn = orWithEntities(4);
		ModelController controller = new ModelController(mebn);
		LaskeySSBNGenerator small = generator();
		small.setMaxTableCells(2);
		controller.setSSBNGenerator(small);
		try {
			controller.query(query(mebn, "OR", "a"), () -> false);
			fail("the table is over the budget");
		} catch (MEBNException expected) {
			// expected
		}
	}

	@Test
	public void onlyTheDefaultAlgorithmWithItsOwnStepsCanStop() {
		assertTrue(generator().isCancellable());
		LaskeyAlgorithmParameters parameters = (LaskeyAlgorithmParameters) generator().getParameters();
		assertFalse("a subclass", new LaskeySSBNGenerator(parameters) { }.isCancellable());

		LaskeySSBNGenerator generator = generator();
		generator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());
		assertFalse("another structure builder, as in PR-OWL 2's text mode", generator.isCancellable());

		generator = generator();
		BuilderStructureImpl builder = (BuilderStructureImpl) BuilderStructureImpl.newInstance();
		builder.setContextEvaluationFactory(ssbn -> new MFragContextNodeAvaliator2(ssbn));
		generator.setBuilderStructure(builder);
		assertFalse("another evaluator of context nodes", generator.isCancellable());

		generator = generator();
		generator.setPruneStructure(ssbn -> { });
		assertFalse("another pruner", generator.isCancellable());
		generator.setPruneStructure(PruneStructureImpl.newInstance());
		assertTrue(generator.isCancellable());

		generator.setBuildLocalDistribution(new BuilderLocalDistributionImpl() { });
		assertFalse("another table step", generator.isCancellable());
		generator.setBuildLocalDistribution(null);
		assertFalse("no table step", generator.isCancellable());
	}
}
