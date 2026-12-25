package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.CountingChains.Mode;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Counting chains in an SSBN (#2593). In {@code or.ubf}, {@code OR(x)} is No if {@code all y have (~ Parent=Yes)}, so with n entities
 * {@code OR__a} has n two-state ground parents: 2^(n+1) cells as one table, and a few cells per parent as a chain.
 */
public class CountingChainsTest {

	private static final File OR_UBF = new File("src/test/resources/tablebudget/or.ubf");

	@BeforeClass
	public static void quiet() {
		Debug.setDebug(false);
	}

	// ---------------------------------------------------------------- when

	/** Chains are for the nodes over the budget unless the property says otherwise; a word that is no mode changes nothing. */
	@Test
	public void chainsAreForTheNodesOverTheBudgetByDefault() throws Exception {
		assertNull("another test left the property set", System.getProperty(CountingChains.MODE_PROPERTY));
		assertEquals(Mode.OVER_BUDGET, CountingChains.defaultMode());
		assertEquals(Mode.OVER_BUDGET, generator().getCountingChains());
		try {
			System.setProperty(CountingChains.MODE_PROPERTY, "Off");
			assertEquals(Mode.OFF, generator().getCountingChains());
			System.setProperty(CountingChains.MODE_PROPERTY, "yes please");
			assertEquals(Mode.OVER_BUDGET, generator().getCountingChains());
		} finally {
			System.clearProperty(CountingChains.MODE_PROPERTY);
		}
		SSBN small = query(generator(), 10, "a");
		assertEquals("a table that fits stays", 11, small.getNetwork().getNodeCount());
		assertTrue(small.getHelperNodes().isEmpty());
	}

	/** 30 parents are 2^31 cells: refused before, answered now. OR(a) is No when no parent is Yes, and the parents are independent. */
	@Test
	public void aNodeOverTheBudgetIsAnswered() throws Exception {
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(Mode.OVER_BUDGET);
		ProbabilisticNetwork net = (ProbabilisticNetwork) query(generator, 30, "a").getNetwork();
		double none = 1;
		int parents = 0;
		for (Node node : net.getNodes()) {
			if (node.getName().startsWith("Parent__")) {
				none *= ((ProbabilisticNode) node).getProbabilityFunction().getValue(state(node, "No"));
				parents++;
			}
			assertTrue(node + " is small", ((ProbabilisticNode) node).getProbabilityFunction().tableSize() <= 16);
		}
		assertEquals(30, parents);
		assertEquals(none, marginal(net, "OR__a", "No"), 1e-6);
	}

	/** Only a node over the budget gets a chain; with the budget off, none does. */
	@Test
	public void aNodeWithinTheBudgetKeepsItsTable() throws Exception {
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(Mode.OVER_BUDGET);
		generator.setMaxTableCells(2048);
		assertEquals("2,048 cells", 11, query(generator, 10, "a").getNetwork().getNodeCount());
		generator.setMaxTableCells(2047);
		assertTrue(query(generator, 10, "a").getNetwork().getNodeCount() > 11);
		generator.setMaxTableCells(0);
		assertEquals(11, query(generator, 10, "a").getNetwork().getNodeCount());
	}

	/** An arm over a variable that no parent has, after one that reads them: the chain gives the posteriors of the full table (#3227). */
	@Test
	public void armsOverDifferentVariablesGetAChain() throws Exception {
		LaskeySSBNGenerator generator = generator();
		double[] yes = new double[2];
		for (Mode mode : new Mode[] { Mode.OFF, Mode.ALWAYS }) {
			generator.setCountingChains(mode);
			MultiEntityBayesianNetwork model = model(10);
			model.getDomainResidentNode("OR").setTableFunction(
					"if any y have ( Parent=Yes ) [ Yes = 1 ] else if any x have ( Parent=Yes ) [ Yes = .5, No = .5 ] else [ Yes = .125, No = .875 ]");
			SSBN answer = query(generator, model, "a");
			assertEquals(mode == Mode.OFF, answer.getHelperNodes().isEmpty());
			yes[mode == Mode.OFF ? 0 : 1] = marginal((ProbabilisticNetwork) answer.getNetwork(), "OR__a", "Yes");
		}
		assertEquals(yes[0], yes[1], 1e-6);
	}

	/** A refused node keeps the message it had, and with chains on it also says why it has no chain. */
	@Test
	public void aRefusedNodeSaysWhyItHasNoChain() throws Exception {
		String[] messages = new String[2];
		for (Mode mode : new Mode[] { Mode.OFF, Mode.OVER_BUDGET }) {
			LaskeySSBNGenerator generator = generator();
			generator.setMaxTableCells(2047);
			generator.setCountingChains(mode);
			MultiEntityBayesianNetwork model = model(10);
			model.getDomainResidentNode("OR").setTableFunction("if any y have ( Parent=Yes ) [ Yes = 1 - .4 * CARDINALITY(y) ] else [ No = 1 ]");
			try {
				query(generator, model, "a");
				fail("OR__a has 2,048 cells");
			} catch (SSBNTableTooLargeException e) {
				messages[mode.ordinal()] = e.getMessage();
				assertEquals("OR__a", e.getWhat());
			}
		}
		assertFalse(messages[0], messages[0].contains("chain"));
		assertTrue(messages[1], messages[1].startsWith(messages[0]));
		assertTrue(messages[1], messages[1].contains("negative"));
	}

	/** A script in LPD 2 has no chain yet: within the budget it is answered, over it the reason names LPD 2 (#3227). */
	@Test
	public void aScriptInLpd2IsRefusedWithItsReason() throws Exception {
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(Mode.OVER_BUDGET);
		MultiEntityBayesianNetwork model = model(10);
		double inTheOldLanguage = marginal((ProbabilisticNetwork) query(generator, model, "a").getNetwork(), "OR__a", "Yes");
		model.getDomainResidentNode("OR").setTableFunction("lpd2\ncase { any { y : Parent(y) = Yes } -> Yes; else -> No }");
		assertEquals(inTheOldLanguage, marginal((ProbabilisticNetwork) query(generator, model, "a").getNetwork(), "OR__a", "Yes"), 1e-6);
		generator.setMaxTableCells(2047);
		try {
			query(generator, model, "a");
			fail("OR__a has 2,048 cells");
		} catch (SSBNTableTooLargeException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("the script is in LPD 2"));
		}
	}

	/** Every text has a translation. */
	@Test
	public void theTextsAreInBothLanguages() {
		for (Class<?> resources : new Class<?>[] { unbbayes.prs.mebn.ssbn.resources.Resources.class,
				unbbayes.prs.mebn.compiler.resources.Resources.class }) {
			ResourceBundle english = ResourceBundle.getBundle(resources.getName(), Locale.ROOT);
			ResourceBundle portuguese = ResourceBundle.getBundle(resources.getName(), new Locale("pt"));
			int chains = 0;
			for (String key : english.keySet()) {
				if (key.startsWith("NoChain.") || key.equals("NoCountingChain") || key.endsWith("NodeDescription")) {
					assertFalse(key, english.getString(key).equals(portuguese.getString(key)));
					for (String argument : new String[] { "{0}", "{1}", "{2}" }) {
						assertEquals(key + " " + argument, english.getString(key).contains(argument), portuguese.getString(key).contains(argument));
					}
					chains++;
				}
			}
			assertTrue(resources + ": " + chains, chains >= 10);
		}
	}

	// ---------------------------------------------------------------- the same answers

	/** Findings on a parent, on the node itself, on both, and a query for a parent: the posteriors of the full table. */
	@Test
	public void findingsGiveThePosteriorsOfTheFullTable() throws Exception {
		HeadlessMebn.Model model = HeadlessMebn.load(OR_UBF, null);
		HeadlessMebn.Finding parent = new HeadlessMebn.Finding("Parent", new String[] { "b" }, "No");
		HeadlessMebn.Finding itself = new HeadlessMebn.Finding("OR", new String[] { "a" }, "Yes");
		HeadlessMebn.Question node = new HeadlessMebn.Question("OR", "a");
		HeadlessMebn.Question ofParent = new HeadlessMebn.Question("Parent", "c");
		Object[][] cases = { { node }, { node, parent }, { ofParent, itself }, { ofParent, itself, parent } };
		for (Object[] one : cases) {
			List<HeadlessMebn.Finding> findings = new ArrayList<HeadlessMebn.Finding>();
			for (int i = 1; i < one.length; i++) {
				findings.add((HeadlessMebn.Finding) one[i]);
			}
			HeadlessMebn.Options options = new HeadlessMebn.Options().doublePosterior(true);
			HeadlessMebn.Result full = HeadlessMebn.query(model, findings, Collections.singletonList((HeadlessMebn.Question) one[0]), options);
			HeadlessMebn.Result chain;
			System.setProperty(CountingChains.MODE_PROPERTY, "always");
			try {
				chain = HeadlessMebn.query(model, findings, Collections.singletonList((HeadlessMebn.Question) one[0]), options);
			} finally {
				System.clearProperty(CountingChains.MODE_PROPERTY);
			}
			assertTrue("there is a chain", chain.getHelperNodes() > 0);
			assertEquals(0, full.getHelperNodes());
			assertEquals("the helper nodes are not counted as nodes of the model", full.getSsbnNodes(), chain.getSsbnNodes());
			assertEquals("the helper nodes are no answers", 1, chain.getAnswers().size());
			for (int i = 0; i < 2; i++) {
				assertEquals(full.getAnswers().get(0).getDoubleMarginals()[i], chain.getAnswers().get(0).getDoubleMarginals()[i], 1e-9);
				assertEquals(full.getAnswers().get(0).getMarginals()[i], chain.getAnswers().get(0).getMarginals()[i], 1e-6);
			}
		}
	}

	/** The cap of a headless call lets a node with a chain through, and still refuses the node without one. */
	@Test
	public void theCapOfAHeadlessCallKnowsTheChains() throws Exception {
		HeadlessMebn.Model model = HeadlessMebn.load(OR_UBF, null);
		List<HeadlessMebn.Question> question = Collections.singletonList(new HeadlessMebn.Question("OR", "a"));
		HeadlessMebn.Options options = new HeadlessMebn.Options().maxCells(100); // the table has 2,048 cells
		System.setProperty(CountingChains.MODE_PROPERTY, "off");
		try {
			HeadlessMebn.query(model, tenEntities(), null, question, options);
			fail("2,048 cells");
		} catch (HeadlessMebn.HeadlessMebnException e) {
			assertEquals(HeadlessMebn.ErrorCode.CELL_CAP_EXCEEDED, e.getCode());
		} finally {
			System.clearProperty(CountingChains.MODE_PROPERTY);
		}
		assertEquals("the default", 1, HeadlessMebn.query(model, tenEntities(), null, question, options).getAnswers().size());
	}

	/** With chains on, a node without one is refused as before: the same code, the same node and the same words, plus the reason. */
	@Test
	public void aHeadlessRefusalKeepsItsCodeAndItsWords() throws Exception {
		List<HeadlessMebn.Question> question = Collections.singletonList(new HeadlessMebn.Question("OR", "a"));
		for (long cap : new long[] { 100, 0 }) { // the call's own cap, then the engine's budget
			String[] messages = new String[2];
			for (Mode mode : new Mode[] { Mode.OFF, Mode.OVER_BUDGET }) {
				HeadlessMebn.Model model = HeadlessMebn.load(OR_UBF, null);
				model.getMebn().getDomainResidentNode("OR").setTableFunction(
						"if any y have ( Parent=Yes ) [ Yes = 1 - .4 * CARDINALITY(y), No = .4 * CARDINALITY(y), absurd = 0 ] else [ Yes = 0, No = 1, absurd = 0 ]");
				System.setProperty(CountingChains.MODE_PROPERTY, mode.name());
				System.setProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY, "100");
				try {
					HeadlessMebn.query(model, tenEntities(), null, question, new HeadlessMebn.Options().maxCells(cap));
					fail("2,048 cells");
				} catch (HeadlessMebn.HeadlessMebnException e) {
					assertEquals(HeadlessMebn.ErrorCode.CELL_CAP_EXCEEDED, e.getCode());
					messages[mode.ordinal()] = e.getMessage().replaceAll("\\[\\d+\\]", ""); // the number of the simple node
				} finally {
					System.clearProperty(CountingChains.MODE_PROPERTY);
					System.clearProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY);
				}
			}
			assertTrue(messages[0], messages[0].contains("OR") && messages[0].contains("2048 cells"));
			assertFalse(messages[0], messages[0].contains("chain"));
			assertTrue(messages[1], messages[1].startsWith(messages[0]));
			assertTrue(messages[1], messages[1].contains("negative"));
		}
	}

	/** Whoever reads the tables or the JSON of a headless answer can tell the helper nodes from those of the model. */
	@Test
	public void aHeadlessAnswerSaysWhichNodesAreHelpers() throws Exception {
		HeadlessMebn.Model model = HeadlessMebn.load(OR_UBF, null);
		List<HeadlessMebn.Question> question = Collections.singletonList(new HeadlessMebn.Question("OR", "a"));
		HeadlessMebn.Result full = HeadlessMebn.query(model, tenEntities(), null, question, new HeadlessMebn.Options());
		assertFalse("nothing new for an SSBN without chains", full.toJson().contains("helperNodes"));
		HeadlessMebn.Result chain = HeadlessMebn.query(model, tenEntities(), null, question,
				new HeadlessMebn.Options().maxCells(100).nodeTables(true));
		assertEquals(11, full.getSsbnNodes());
		assertEquals(11, chain.getSsbnNodes());
		assertEquals(10, chain.getHelperNodes());
		assertTrue(chain.toJson(), chain.toJson().contains("\"ssbn\":{\"nodes\":11,\"helperNodes\":10,"));
		int helpers = 0;
		for (HeadlessMebn.NodeTable table : chain.getNodeTables().values()) {
			assertEquals(table.getNode(), table.getNode().contains("__chain"), table.isHelper());
			helpers += table.isHelper() ? 1 : 0;
		}
		assertEquals(10, helpers);
	}

	// ---------------------------------------------------------------- the network

	/** The parents of the model stay in the SSBN's own node; the network has the helper nodes between them, each with a description. */
	@Test
	public void theNetworkHasHelperNodesWithDescriptions() throws Exception {
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(Mode.ALWAYS);
		SSBN ssbn = query(generator, 4, "a");
		ProbabilisticNetwork net = ssbn.getProbabilisticNetwork();
		ProbabilisticNode or = (ProbabilisticNode) net.getNode("OR__a");
		assertEquals("[OR__a__chain4]", names(or.getParentNodes()).toString());
		assertEquals("[OR__a__chain3, Parent__E4]", names(net.getNode("OR__a__chain4").getParentNodes()).toString());
		for (int i = 1; i <= 4; i++) {
			String description = net.getNode("OR__a__chain" + i).getDescription();
			assertTrue(description, description.contains("OR__a") && description.contains("after " + i + " of its 4 instances"));
		}
		for (SSBNNode node : ssbn.getSsbnNodeList()) {
			assertFalse("a helper node is no node of the model", node.getProbNode().getName().contains("chain"));
			if (node.getProbNode() == or) {
				assertEquals(4, node.getParents().size());
				assertTrue(node.isInCountingChain());
			}
		}
		assertEquals("no simple node is kept", null, ssbn.getCountingChains());
		assertEquals(4, ssbn.getHelperNodes().size());
		for (Node helper : ssbn.getHelperNodes()) {
			assertTrue(net.getNodes().contains(helper) && helper.getName().contains("__chain"));
		}
	}

	/** An entity called a__chain1 makes a node OR__a__chain1: the helper node of OR(a) takes another name, and both answers are right. */
	@Test
	public void aHelperNodeNeverTakesTheNameOfAnotherNode() throws Exception {
		double[][] answers = new double[2][];
		for (Mode mode : new Mode[] { Mode.OFF, Mode.ALWAYS }) {
			MultiEntityBayesianNetwork model = model(3);
			ObjectEntity type = model.getObjectEntityContainer().getEntityInstanceByName("a").getInstanceOf();
			model.getObjectEntityContainer().addEntityInstance(type.addInstance("A__CHAIN1"));
			LaskeySSBNGenerator generator = generator();
			generator.setCountingChains(mode);
			ProbabilisticNetwork net = (ProbabilisticNetwork) query(generator, model, "a", "A__CHAIN1").getNetwork();
			Set<String> names = new HashSet<String>();
			for (Node node : net.getNodes()) {
				assertTrue("twice, in some case: " + node, names.add(node.getName().toLowerCase(Locale.ROOT)));
			}
			assertEquals(mode == Mode.ALWAYS, net.getNode("OR__a__chain1_2") != null);
			answers[mode.ordinal() / 2] = new double[] { marginal(net, "OR__a", "No"), marginal(net, "OR__A__CHAIN1", "No") };
		}
		assertTrue(Arrays.toString(answers[1]), Math.abs(answers[0][0] - answers[1][0]) < 1e-6 && Math.abs(answers[0][1] - answers[1][1]) < 1e-6);
	}

	/** The network with its helper nodes is saved and opened again like any other. */
	@Test
	public void theNetworkCanBeSaved() throws Exception {
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(Mode.ALWAYS);
		ProbabilisticNetwork net = (ProbabilisticNetwork) query(generator, 4, "a").getNetwork();
		File file = File.createTempFile("chains", ".net");
		try {
			new NetIO().save(file, net);
			ProbabilisticNetwork again = (ProbabilisticNetwork) new NetIO().load(file);
			assertEquals(net.getNodeCount(), again.getNodeCount());
			for (Node node : net.getNodes()) {
				PotentialTable expected = ((ProbabilisticNode) node).getProbabilityFunction();
				PotentialTable actual = ((ProbabilisticNode) again.getNode(node.getName())).getProbabilityFunction();
				assertEquals(new HashSet<String>(names(node.getParentNodes())), new HashSet<String>(names(again.getNode(node.getName()).getParentNodes())));
				assertEquals(node.getName(), expected.tableSize(), actual.tableSize());
			}
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
			algorithm.setNetwork(again);
			algorithm.run();
			assertEquals(marginal(net, "OR__a", "No"), marginal(again, "OR__a", "No"), 1e-5); // the file rounds
		} finally {
			assertTrue(file.delete());
		}
	}

	// ---------------------------------------------------------------- who doesn't get a chain

	/** A subclass, as the plug-ins have, gets full tables: it may read the parents in the network. */
	@Test
	public void aGeneratorOfAPlugInGetsFullTables() throws Exception {
		LaskeySSBNGenerator plugIn = new LaskeySSBNGenerator((LaskeyAlgorithmParameters) generator().getParameters()) {
		};
		plugIn.setCountingChains(Mode.ALWAYS);
		assertEquals(5, query(plugIn, 4, "a").getNetwork().getNodeCount());
		LaskeySSBNGenerator otherStep = generator();
		otherStep.setBuildLocalDistribution(new BuilderLocalDistributionImpl() {
		});
		otherStep.setCountingChains(Mode.ALWAYS);
		assertEquals(5, query(otherStep, 4, "a").getNetwork().getNodeCount());
	}

	/** A compiler that fills utilities (MEDG) or another compiler keeps the table: a chain would make its rows add up to 1. */
	@Test
	public void aTableOfAnotherCompilerIsKept() throws Exception {
		MultiEntityBayesianNetwork model = model(4);
		Compiler utilities = (Compiler) model.getDomainResidentNode("OR").getCompiler();
		utilities.setToNormalize(false);
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(Mode.ALWAYS);
		assertEquals(5, query(generator, model, "a").getNetwork().getNodeCount());
		utilities.setToNormalize(true);
		assertTrue(query(generator, model, "a").getNetwork().getNodeCount() > 5);
		// the refusal says which setting it is
		generator.setCountingChains(Mode.OVER_BUDGET);
		generator.setMaxTableCells(31);
		for (boolean exactMatch : new boolean[] { false, true }) {
			utilities.setToNormalize(exactMatch);
			utilities.setExactMatchStrongOV(exactMatch);
			try {
				query(generator, model, "a");
				fail("32 cells");
			} catch (SSBNTableTooLargeException e) {
				assertTrue(e.getMessage(), e.getMessage().contains(exactMatch ? "exactly the variables of the condition" : "add up to 1"));
			} finally {
				utilities.setToNormalize(true);
				utilities.setExactMatchStrongOV(false);
			}
		}
	}

	/** The nodes under an undecided context node keep their tables. */
	@Test
	public void aNodeWithAContextParentKeepsItsTable() throws Exception {
		int[] nodes = new int[2];
		for (Mode mode : new Mode[] { Mode.OFF, Mode.ALWAYS }) {
			MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("src/test/resources/duplicateMultiplexor2.ubf"));
			LaskeySSBNGenerator generator = generator();
			generator.setCountingChains(mode);
			MEBNQueryService service = new MEBNQueryService();
			SSBN ssbn = service.executeQuery(model, PowerLoomKB.getNewInstanceKB(), generator,
					Collections.singletonList(service.createQuery(model, "Main", "E1")));
			nodes[mode.ordinal() / 2] = ssbn.getNetwork().getNodeCount();
			assertNotNull(ssbn.getNetwork().getNode("Main__E1"));
		}
		assertEquals(nodes[0], nodes[1]);
	}

	/** Danger to self at T1 has a report of ST4 as a parent: the instance is ST4, and the time, which is the node's own, is no part of it. */
	@Test
	public void theInstanceOfAParentIsWhatTheNodeDoesNotSay() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("src/test/resources/mebn/StarTrek.ubf"));
		SimpleSSBNNode child = simple(model, "DangerToSelf", "ST0", "T1");
		MFrag mFrag = child.getResidentNode().getMFrag();
		SimpleSSBNNode parent = simple(model, "HarmPotential", "ST4", "T1");
		InputNode input = input(parent, mFrag);
		OrdinaryVariable[] variables = { (OrdinaryVariable) input.getOrdinaryVariableList().get(0),
				(OrdinaryVariable) input.getOrdinaryVariableList().get(1) };
		assertEquals("the time is the node's own variable", child.getOvArray()[1], variables[1]);
		parent.setOVArrayForMFrag(mFrag, variables);
		assertEquals(Collections.singletonMap(variables[0].getName(), "ST4"), CountingChains.instance(child, parent));
		// the same node through a second input node, under another variable (#2086): the compiler offers it to the arms of both
		parent.setOVArrayForMFrag(mFrag, new OrdinaryVariable[] { child.getOvArray()[0], variables[1] });
		assertEquals("ST0 is not ST4, so the compiler never reads it so", 1, CountingChains.instance(child, parent).size());
		OrdinaryVariable another = new OrdinaryVariable("another", variables[0].getValueType(), mFrag);
		parent.setOVArrayForMFrag(mFrag, new OrdinaryVariable[] { another, variables[1] });
		assertNull(CountingChains.instance(child, parent));
	}

	/** A node that is its own parent at the time before is read under the variable of its input node only, not under its own. */
	@Test
	public void aNodeThatIsItsOwnParentIsReadUnderTheTimeBefore() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("src/test/resources/mebn/StarTrek.ubf"));
		SimpleSSBNNode child = simple(model, "DistFromOwn", "ST4", "T1");
		SimpleSSBNNode parent = simple(model, "DistFromOwn", "ST4", "T0");
		MFrag mFrag = child.getResidentNode().getMFrag();
		InputNode input = input(parent, mFrag);
		OrdinaryVariable before = (OrdinaryVariable) input.getOrdinaryVariableList().get(1);
		assertFalse(before.equals(child.getOvArray()[1]));
		parent.setOVArrayForMFrag(mFrag, new OrdinaryVariable[] { (OrdinaryVariable) input.getOrdinaryVariableList().get(0), before });
		assertEquals(Collections.singletonMap(before.getName(), "T0"), CountingChains.instance(child, parent));
	}

	// ---------------------------------------------------------------- helpers

	/** @return seven entities besides the a, b and c of or.ubf, so OR(a) has ten parents and 2,048 cells */
	private static Map<String, List<String>> tenEntities() throws Exception {
		String type = model(3).getObjectEntityContainer().getEntityInstanceByName("a").getInstanceOf().getName();
		return Collections.singletonMap(type, Arrays.asList("E4", "E5", "E6", "E7", "E8", "E9", "E10"));
	}

	private static SimpleSSBNNode simple(MultiEntityBayesianNetwork model, String resident, String... entities) {
		SimpleSSBNNode node = SimpleSSBNNode.getInstance(model.getDomainResidentNode(resident));
		for (int i = 0; i < entities.length; i++) {
			OrdinaryVariable variable = node.getOvArray()[i];
			node.setEntityForOv(variable, LiteralEntityInstance.getInstance(entities[i], variable.getValueType()));
		}
		return node;
	}

	private static InputNode input(SimpleSSBNNode parent, MFrag mFrag) {
		for (InputNode input : parent.getResidentNode().getInputInstanceFromList()) {
			if (input.getMFrag().equals(mFrag)) {
				return input;
			}
		}
		throw new AssertionError(parent + " has no input node in " + mFrag);
	}

	private static List<String> names(List<? extends INode> nodes) {
		List<String> names = new ArrayList<String>();
		for (INode node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	private static int state(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new AssertionError(node + " has no state " + state);
	}

	private static double marginal(ProbabilisticNetwork net, String node, String state) {
		ProbabilisticNode found = (ProbabilisticNode) net.getNode(node);
		assertNotNull(node, found);
		return found.getMarginalAt(state(found, state));
	}

	private static MultiEntityBayesianNetwork model(int entities) throws Exception {
		MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(OR_UBF);
		ObjectEntity type = model.getObjectEntityContainer().getEntityInstanceByName("a").getInstanceOf();
		for (int i = 4; i <= entities; i++) { // a, b and c are the model's
			model.getObjectEntityContainer().addEntityInstance(type.addInstance("e" + i));
		}
		return model;
	}

	private static LaskeySSBNGenerator generator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		return new LaskeySSBNGenerator(parameters);
	}

	private static SSBN query(LaskeySSBNGenerator generator, int entities, String of) throws Exception {
		return query(generator, model(entities), of);
	}

	private static SSBN query(LaskeySSBNGenerator generator, MultiEntityBayesianNetwork model, String... of) throws Exception {
		MEBNQueryService service = new MEBNQueryService();
		List<Query> queries = new ArrayList<Query>();
		for (String entity : of) {
			queries.add(service.createQuery(model, "OR", entity));
		}
		return service.executeQuery(model, PowerLoomKB.getNewInstanceKB(), generator, queries);
	}
}
