package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Required and forbidden arcs and a variable order in hill climbing and K2 (issue #737), on data
 * sampled from Asia and Alarm.
 */
public class StructureConstraintsTest {

	private static final long SEED = 737L;

	private static final String[] PAMP_HILL_CLIMBING = { "Scoring", "HillClimbing", "BDEU", "" };

	/** Asia's causal tiers: background, diseases, the "either" node, findings. */
	private static StructureConstraints asiaTiers() {
		return new StructureConstraints().addTier(Arrays.asList("A", "S")).addTier(Arrays.asList("T", "L", "B"))
				.addTier(Arrays.asList("E")).addTier(Arrays.asList("X", "D"));
	}

	// ---------------------------------------------------------------- the constraints themselves

	@Test
	public void allowedArcsFollowForbiddenArcsAndTheOrder() {
		StructureConstraints c = new StructureConstraints().forbid("X", "Y").addTier(Arrays.asList("A"))
				.addTier(Arrays.asList("B", "C"));
		assertFalse(c.isAllowed("X", "Y"));
		assertTrue("only one direction is forbidden", c.isAllowed("Y", "X"));
		assertTrue(c.isAllowed("A", "B"));
		assertFalse("against the order", c.isAllowed("B", "A"));
		assertTrue("same tier", c.isAllowed("C", "B"));
		assertTrue("outside the order", c.isAllowed("Z", "A"));
		c.forbidEither("P", "Q");
		assertFalse(c.isAllowed("P", "Q"));
		assertFalse(c.isAllowed("Q", "P"));
	}

	@Test
	public void checkReportsEveryProblem() {
		StructureConstraints c = new StructureConstraints().require("A", "B").forbid("A", "B").require("B", "C")
				.require("C", "B").require("Nope", "A").setOrder(Arrays.asList("C", "A"));
		try {
			c.check(Arrays.asList("A", "B", "C"));
			fail("contradictory constraints should be rejected");
		} catch (IllegalArgumentException e) {
			String message = e.getMessage();
			assertTrue(message, message.contains("A -> B is required but also forbidden"));
			assertTrue(message, message.contains("No variable is named Nope"));
			assertTrue(message, message.contains("cycle"));
		}
		new StructureConstraints().require("A", "B").setOrder(Arrays.asList("A", "B"))
				.check(Arrays.asList("A", "B"));
	}

	@Test
	public void aVariableIsInOneTierOnly() {
		try {
			new StructureConstraints().addTier(Arrays.asList("A")).addTier(Arrays.asList("B", "A"));
			fail("A twice");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("A"));
		}
	}

	@Test
	public void orderVariablesPutsTheTiersFirst() {
		List<Node> nodes = new ArrayList<Node>();
		for (String name : new String[] { "D", "C", "B", "A" }) {
			nodes.add(new LearningNode(name, 0));
		}
		List<Node> ordered = new StructureConstraints().addTier(Arrays.asList("A")).addTier(Arrays.asList("C", "B"))
				.orderVariables(nodes);
		List<String> names = new ArrayList<String>();
		for (Node node : ordered) {
			names.add(node.getName());
		}
		// tier 1, then tier 2 in the list's own order, then the rest
		assertEquals(Arrays.asList("A", "C", "B", "D"), names);
	}

	// ---------------------------------------------------------------- hill climbing

	@Test
	public void hillClimbingRespectsEveryConstraintOnAsia() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(asia, 5000, SEED);
		// keep two true arcs out, force a false one in, and give the causal tiers
		StructureConstraints c = asiaTiers().forbidEither("S", "L").forbid("B", "D").require("A", "X");
		List<Node> nodes = KnownNetworks.learningVariables(asia);
		new HillClimbing(nodes, data, null, data.length, "BDEU", null, false, c);
		assertRespected(nodes, c);
		Map<String, TreeSet<String>> learned = KnownNetworks.structure(nodes);
		assertTrue(learned.toString(), learned.get("X").contains("A"));
		assertFalse(learned.toString(), learned.get("L").contains("S") || learned.get("S").contains("L"));
		assertFalse(learned.toString(), learned.get("D").contains("B"));
	}

	@Test
	public void knowledgeBringsHillClimbingCloserToTheTruth() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		Map<String, TreeSet<String>> truth = KnownNetworks.structure(asia.getNodes());
		StringBuilder report = new StringBuilder("Asia, hill climbing with BDeu; SHD directed / skeleton:");
		int[] sizes = { 500, 5000 };
		for (int rows : sizes) {
			int[][] data = KnownNetworks.sample(asia, rows, SEED);
			List<Node> plain = KnownNetworks.learningVariables(asia);
			new HillClimbing(plain, data, null, rows, "BDEU", null, false);
			List<Node> informed = KnownNetworks.learningVariables(asia);
			// what an expert (or a language model) knows: the causal tiers, and that tuberculosis
			// comes from the visit to Asia
			StructureConstraints c = asiaTiers().require("A", "T");
			new HillClimbing(informed, data, null, rows, "BDEU", null, false, c);
			int plainShd = HillClimbingBDeuTest.shd(truth, KnownNetworks.structure(plain), false);
			int informedShd = HillClimbingBDeuTest.shd(truth, KnownNetworks.structure(informed), false);
			report.append("\n  ").append(rows).append(" rows: without ").append(plainShd).append(", with ")
					.append(informedShd).append("  ").append(KnownNetworks.structure(informed));
			assertRespected(informed, c);
			assertTrue(report.toString(), informedShd <= plainShd);
			if (rows == 5000) {
				assertTrue(report.toString(), informedShd <= 1);
			}
		}
		System.out.println(report);
	}

	@Test
	public void hillClimbingRespectsConstraintsOnAlarm() throws Exception {
		ProbabilisticNetwork alarm = KnownNetworks.load("alarm");
		int[][] data = KnownNetworks.sample(alarm, 2000, SEED);
		Map<String, TreeSet<String>> truth = KnownNetworks.structure(alarm.getNodes());
		// forbid five true arcs and require three that are not in the network
		List<String[]> trueArcs = new ArrayList<String[]>();
		for (Map.Entry<String, TreeSet<String>> entry : truth.entrySet()) {
			for (String parent : entry.getValue()) {
				trueArcs.add(new String[] { parent, entry.getKey() });
			}
		}
		Collections.sort(trueArcs, (a, b) -> (a[0] + a[1]).compareTo(b[0] + b[1]));
		Collections.shuffle(trueArcs, new Random(SEED));
		StructureConstraints c = new StructureConstraints();
		for (String[] arc : trueArcs.subList(0, 5)) {
			c.forbidEither(arc[0], arc[1]);
		}
		String[] names = KnownNetworks.columns(alarm);
		int required = 0;
		Random random = new Random(SEED);
		while (required < 3) {
			String from = names[random.nextInt(names.length)];
			String to = names[random.nextInt(names.length)];
			if (from.equals(to) || truth.get(to).contains(from) || truth.get(from).contains(to)
					|| !c.isAllowed(from, to) || c.isRequired(to, from)) {
				continue;
			}
			c.require(from, to);
			required++;
		}
		List<Node> nodes = KnownNetworks.learningVariables(alarm);
		long start = System.nanoTime();
		new HillClimbing(nodes, data, null, data.length, "BDEU", null, false, c);
		System.out.println("Alarm, 2000 rows, constraints " + c + ": SHD "
				+ HillClimbingBDeuTest.shd(truth, KnownNetworks.structure(nodes), false) + " in "
				+ (System.nanoTime() - start) / 1000000 + " ms");
		assertRespected(nodes, c);
	}

	@Test
	public void requiredArcsAreKeptAboveTheParentLimit() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(asia, 2000, SEED);
		List<Node> nodes = KnownNetworks.learningVariables(asia);
		for (Node node : nodes) {
			((LearningNode) node).setNumMaxParents(1);
		}
		StructureConstraints c = new StructureConstraints().require("A", "D").require("S", "D");
		new HillClimbing(nodes, data, null, data.length, "BDEU", null, false, c);
		assertRespected(nodes, c);
		TreeSet<String> dParents = KnownNetworks.structure(nodes).get("D");
		assertTrue(dParents.toString(), dParents.containsAll(Arrays.asList("A", "S")));
		assertTrue("one learned parent beyond the two required: " + dParents, dParents.size() <= 3);
	}

	@Test
	public void forbiddenStartArcsAreDroppedAndACyclicStartIsRejected() {
		int[][] data = new int[200][3];
		Random random = new Random(SEED);
		for (int[] row : data) {
			row[0] = random.nextInt(2);
			row[1] = random.nextDouble() < 0.9 ? row[0] : 1 - row[0];
			row[2] = random.nextInt(2);
		}
		List<Node> nodes = binaries(3);
		nodes.get(1).getParents().add(nodes.get(0)); // V0 -> V1, which will be forbidden
		new HillClimbing(nodes, data, null, data.length, "BDEU", null, false,
				new StructureConstraints().forbid("V0", "V1"));
		assertFalse(nodes.get(1).getParents().contains(nodes.get(0)));

		List<Node> cyclic = binaries(3);
		cyclic.get(0).getParents().add(cyclic.get(1)); // V1 -> V0 at the start
		try {
			new HillClimbing(cyclic, data, null, data.length, "BDEU", null, false,
					new StructureConstraints().require("V0", "V1"));
			fail("the start and the required arc make a cycle");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("cycle"));
		}
	}

	// ---------------------------------------------------------------- K2

	@Test
	public void k2TakesItsOrderFromTheConstraints() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(asia, 5000, SEED);
		Map<String, TreeSet<String>> truth = KnownNetworks.structure(asia.getNodes());
		String[] trueOrder = { "A", "S", "T", "L", "B", "E", "X", "D" };

		// the variables listed backwards, the true order given as constraints
		List<Node> reversed = KnownNetworks.learningVariables(asia);
		Collections.reverse(reversed);
		new K2(reversed, data, null, data.length, "MDL", "", false,
				new StructureConstraints().setOrder(Arrays.asList(trueOrder)));
		// the same as K2 on the variables listed in the true order
		List<Node> listed = new ArrayList<Node>();
		List<Node> fresh = KnownNetworks.learningVariables(asia);
		for (String name : trueOrder) {
			for (Node node : fresh) {
				if (node.getName().equals(name)) {
					listed.add(node);
				}
			}
		}
		new K2(listed, data, null, data.length, "MDL", "", false);
		assertEquals(KnownNetworks.structure(listed), KnownNetworks.structure(reversed));
		assertTrue(HillClimbingBDeuTest.shd(truth, KnownNetworks.structure(reversed), false) <= 2);
	}

	@Test
	public void k2RespectsRequiredAndForbiddenArcs() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(asia, 5000, SEED);
		StructureConstraints c = new StructureConstraints()
				.setOrder(Arrays.asList("A", "S", "T", "L", "B", "E", "X", "D")).forbid("S", "B").require("A", "D");
		List<Node> nodes = KnownNetworks.learningVariables(asia);
		new K2(nodes, data, null, data.length, "MDL", "", false, c);
		assertRespected(nodes, c);

		try {
			new K2(KnownNetworks.learningVariables(asia), data, null, data.length, "MDL", "", false,
					new StructureConstraints().setOrder(Arrays.asList("A", "S", "T", "L", "B", "E", "X", "D"))
							.require("D", "A"));
			fail("a required arc against the order");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("D -> A"));
		}
	}

	// ---------------------------------------------------------------- the toolkit

	@Test
	public void theToolkitPassesConstraintsToTheSearch() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(asia, 3000, SEED);
		List<LearningNode> variables = new ArrayList<LearningNode>();
		for (Node node : KnownNetworks.learningVariables(asia)) {
			variables.add((LearningNode) node);
		}
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, variables);
		learner.setData(variables, data, null, data.length, false);
		learner.setParadigmAlgorithmMetricParam(PAMP_HILL_CLIMBING);
		StructureConstraints c = asiaTiers().require("A", "X").forbidEither("E", "X");
		learner.setStructureConstraints(c);
		learner.buildNet(true);
		assertRespected(variables, c);

		TextModeLearningToolkit other = new TextModeLearningToolkit(null, variables);
		other.setData(variables, data, null, data.length, false);
		other.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "B", "MDL", "" });
		other.setStructureConstraints(c);
		try {
			other.buildNet(true);
			fail("B does not apply constraints");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("K2 and HillClimbing"));
		}
	}

	// ---------------------------------------------------------------- helpers

	private static List<Node> binaries(int count) {
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < count; i++) {
			LearningNode node = new LearningNode("V" + i, i);
			node.setPos(i);
			node.setParticipa(true);
			node.appendState("s0");
			node.appendState("s1");
			nodes.add(node);
		}
		return nodes;
	}

	/** Every required arc is present, no forbidden arc or arc against the order is, no cycle. */
	private static void assertRespected(List<? extends Node> nodes, StructureConstraints c) {
		Map<String, TreeSet<String>> learned = KnownNetworks.structure(nodes);
		for (String[] arc : c.getRequiredArcs()) {
			assertTrue("required " + arc[0] + " -> " + arc[1] + " missing: " + learned,
					learned.get(arc[1]).contains(arc[0]));
		}
		for (Map.Entry<String, TreeSet<String>> entry : learned.entrySet()) {
			for (String parent : entry.getValue()) {
				assertTrue(parent + " -> " + entry.getKey() + " is not allowed: " + learned,
						c.isRequired(parent, entry.getKey()) || c.isAllowed(parent, entry.getKey()));
			}
		}
		assertTrue("cycle: " + learned, KnownNetworks.isAcyclic(nodes));
	}

	@Test
	public void aCopyIsOnItsOwn() {
		StructureConstraints facts = new StructureConstraints().require("a", "b").forbid("b", "c")
				.addTier(java.util.Arrays.asList("a", "b")).addTier(java.util.Arrays.asList("c"));
		StructureConstraints copy = facts.copy();
		assertEquals(facts.toString(), copy.toString());
		copy.require("a", "c").forbid("c", "b").addTier(java.util.Arrays.asList("d"));
		assertFalse(facts.isRequired("a", "c"));
		assertTrue(facts.getForbiddenArcs().size() == 1 && facts.getTiers().size() == 2);
	}

	@Test
	public void theCircleGoesTheWayOfItsArcs() {
		StructureConstraints facts = new StructureConstraints().require("x", "a").require("a", "b").require("b", "c");
		assertTrue(facts.getRequiredCircle().isEmpty());
		java.util.List<String> circle = facts.require("c", "a").getRequiredCircle();
		assertEquals(3, circle.size());
		for (int i = 0; i < 3; i++) {
			assertTrue(circle.toString(), facts.isRequired(circle.get(i), circle.get((i + 1) % 3)));
		}
	}
}
