package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Forms of a .dne file that UnBBayes didn't open (#4119): attributes in another order, templates, states that have only numbers,
 * {@code #0} and {@code @imposs} in a function table. The expected numbers are calculated by hand.
 */
public class DneOtherFormsTest {

	private static final String CHANCE = "kind = NATURE;\ndiscrete = TRUE;\n";
	private static final String YES_NO = "states = (yes, no);\n";
	private static final String RAIN = node("Rain", CHANCE + YES_NO + "parents = ();\nprobs = (0.2, 0.8);\n");

	private final DneIO io = new DneIO();

	/** Norsys: the attributes of a node can be in any order. */
	@Test
	public void statesAfterTheParentsAndTheTable() throws Exception {
		String[] parts = { "kind = NATURE;\n", "discrete = TRUE;\n", YES_NO, "parents = (Rain);\n", "probs = ((0.9, 0.1), (0.3, 0.7));\n" };
		int[][] orders = { { 0, 1, 2, 3, 4 }, { 0, 1, 3, 2, 4 }, { 0, 1, 3, 4, 2 }, { 4, 3, 2, 1, 0 } };
		for (int[] order : orders) {
			String body = IntStream.of(order).mapToObj(i -> parts[i]).collect(Collectors.joining());
			ProbabilisticNetwork network = load(RAIN + node("Wet", body));
			assertTable(network, "Wet", .9, .1, .3, .7);
			assertAnswer(network, "Wet", .42, .58); // .2 * .9 + .8 * .3
			assertEquals("[]", io.getLoadWarnings().toString());
		}
	}

	@Test
	public void decisionAndUtilityInAnotherOrder() throws Exception {
		ProbabilisticNetwork network = load(RAIN + node("Umbrella", "parents = ();\nstates = (take, leave);\ndiscrete = TRUE;\nkind = DECISION;\n")
				+ node("Joy", "functable = (70, 0, 20, 100);\nparents = (Rain, Umbrella);\ndiscrete = FALSE;\nkind = UTILITY;\n"));
		assertAnswer(network, "Umbrella", .2 * 70 + .8 * 20, .8 * 100);
	}

	/** Without a "parents" line, the node has none. */
	@Test
	public void noParentsLine() throws Exception {
		assertTable(load(node("A", CHANCE + YES_NO + "probs = (0.2, 0.8);\n")), "A", .2, .8);
		assertTable(load(node("A", CHANCE + "probs = (0.2, 0.8);\n" + YES_NO)), "A", .2, .8);
		assertAnswer(load(node("A", CHANCE + YES_NO + "probs = (0.2, 0.8);\n") + node("B", CHANCE + YES_NO + "parents = (A);\n"
				+ "probs = (1, 0, 0.5, 0.5);\n")), "B", .6, .4);
	}

	/** A word in an attribute that isn't read isn't an attribute. */
	@Test
	public void namesOfAttributesAsValues() throws Exception {
		assertTable(load(node("A", CHANCE + YES_NO + "inputs = (states, probs);\nprobs = (0.2, 0.8);\n")), "A", .2, .8);
	}

	/** What is known before a decision needs no table, however much it is. */
	@Test(timeout = 20000)
	public void aDecisionThatKnowsMuch() throws Exception {
		StringBuilder nodes = new StringBuilder();
		StringBuilder names = new StringBuilder();
		for (int i = 0; i < 70; i++) { // 2^70 cases
			nodes.append(node("A" + i, CHANCE + YES_NO + "parents = ();\nprobs = (0.2, 0.8);\n"));
			names.append(i == 0 ? "" : ", ").append("A" + i);
		}
		ProbabilisticNetwork network = load(nodes + node("D", "kind = DECISION;\ndiscrete = TRUE;\n" + YES_NO + "parents = (" + names + ");\n")
				+ node("U", "kind = UTILITY;\ndiscrete = FALSE;\nparents = (D);\nfunctable = (3, 7);\n"));
		assertEquals(70, network.getNode("D").getParents().size());
		assertAnswer(network, "D", 3, 7);
	}

	/** A few bytes must not keep UnBBayes busy or take all memory. */
	@Test(timeout = 20000)
	public void tooLarge() throws Exception {
		assertRefused(node("A", CHANCE + "numstates = 999999;\nparents = ();\n"),
				"l.6: node A has numstates = 999999. UnBBayes reads at most 10,000 states without names.");
		assertRefused(node("A", CHANCE + "numstates = 99999999999999;\n"), "node A has numstates = 99999999999999.");
		String large = CHANCE + "numstates = 10000;\n";
		assertRefused(node("A", large) + node("B", large) + node("C", CHANCE + YES_NO + "parents = (A, B);\n"),
				"the table of node C would have more than 10,000,000 values");
		StringBuilder same = new StringBuilder("5");
		for (int i = 0; i < 20000; i++) {
			same.append(", 5");
		}
		assertEquals("5_20001", load(node("A", CHANCE + "levels = (" + same + ");\n")).getNode("A").getStateAt(20000));
	}

	/** A node has all attributes of its template that it doesn't declare itself. */
	@Test
	public void templates() throws Exception {
		ProbabilisticNetwork network = load("define " + node("tf", CHANCE + "states = (True, False);\nparents = ();\nprobs = (0.6, 0.4);\n")
				+ node("A (tf)", "title = \"a\";\n")
				+ node("B (tf)", "states = (t, f);\n")
				+ node("C (tf)", "parents = (A);\nprobs = (0.9, 0.1, 0.3, 0.7);\n"));
		assertEquals("[A, B, C]", names(network));
		assertStates(network, "A", "True", "False");
		assertStates(network, "B", "t", "f");
		assertTable(network, "A", .6, .4);
		assertTable(network, "B", .6, .4);
		assertAnswer(network, "C", .66, .34); // .6 * .9 + .4 * .3
		assertEquals("[]", io.getLoadWarnings().toString());
	}

	/** Of two templates the first counts, and a template can have a template. */
	@Test
	public void templatesOfTemplates() throws Exception {
		ProbabilisticNetwork network = load("define " + node("base", CHANCE + "states = (a, b);\nparents = ();\nprobs = (0.6, 0.4);\n")
				+ "define " + node("named (base)", "states = (c, d);\n")
				+ "define " + node("other", "states = (e, f);\nprobs = (0.1, 0.9);\n")
				+ node("A (named)", "") + node("B (other, base)", "") + node("C (base, other)", ""));
		assertStates(network, "A", "c", "d");
		assertTable(network, "A", .6, .4);
		assertStates(network, "B", "e", "f");
		assertTable(network, "B", .1, .9);
		assertStates(network, "C", "a", "b");
	}

	/** Norsys: a node has all fields of its template that it doesn't have itself, so also the table if it has other parents. */
	@Test
	public void theTableOfTheTemplateWithOtherParents() throws Exception {
		String table = "define " + node("tf", CHANCE + YES_NO + "probs = (0.9, 0.1, 0.3, 0.7);\n");
		ProbabilisticNetwork network = load(table + RAIN + node("A (tf)", "parents = (Rain);\n") + node("B (tf)", "parents = (A);\n"));
		assertTable(network, "A", .9, .1, .3, .7);
		assertAnswer(network, "B", .552, .448); // A is yes with .2 * .9 + .8 * .3 = .42; .42 * .9 + .58 * .3
		assertEquals("[]", io.getLoadWarnings().toString());
		assertRefused(table + node("A (tf)", "parents = ();\n"), "the table of node A has 4 values, but its states and parents need 2.");
	}

	@Test
	public void unknownTemplate() throws Exception {
		assertRefused(RAIN + node("A (tf)", "parents = ();\n"), "l.10: node A uses the template tf, which is not defined before it.");
	}

	/** Each level is the value of one state. A number that is there twice gets another name the second time. */
	@Test
	public void levelsWithoutNames() throws Exception {
		ProbabilisticNetwork network = load(node("Year", CHANCE + "levels = (2020, 2030, 2020);\nparents = ();\nprobs = (0.2, 0.3, 0.5);\n")
				+ node("High", CHANCE + YES_NO + "parents = (Year);\nprobs = (1, 0, 0.5, 0.5, 0, 1);\n"));
		assertStates(network, "Year", "2020", "2030", "2020_2");
		assertAnswer(network, "High", .35, .65); // .2 + .3 * .5
	}

	/** Netica counts states without names from 0. */
	@Test
	public void onlyTheNumberOfStates() throws Exception {
		ProbabilisticNetwork network = load(node("A", CHANCE + "numstates = 3;\nparents = ();\nprobs = (0.2, 0.3, 0.5);\nevidence = #2;\n")
				+ node("B", CHANCE + YES_NO + "numstates = 2;\nparents = (A);\nfunctable = (yes, #1, 0);\n")
				+ node("T", "kind = CONSTANT;\ndiscrete = TRUE;\nnumstates = 1;\nparents = ();\n"));
		assertStates(network, "A", "state0", "state1", "state2");
		assertEquals(2, io.getEvidence().getState(network.getNode("A")));
		assertStates(network, "B", "yes", "no");
		assertAnswer(network, "B", .7, .3); // states 0 and 2 of A
		assertStates(network, "T", DneIO.CONSTANT_STATE);
	}

	/** By its position, with titles and levels but no names; and a number on a node with ranges. */
	@Test
	public void functionTables() throws Exception {
		ProbabilisticNetwork network = load(RAIN
				+ node("Value", CHANCE + "statetitles = (\"2\", \"3\", \"4\");\nlevels = (2, 3, 4);\nparents = (Rain);\nfunctable = (#0, #2);\n")
				+ node("Temp", "kind = NATURE;\ndiscrete = FALSE;\nlevels = (-5, 0, 10, 30);\nparents = (Rain);\nfunctable = (0, 12.5);\n"));
		assertTable(network, "Value", 1, 0, 0, 0, 0, 1);
		assertTable(network, "Temp", 0, 1, 0, 0, 0, 1);
		assertRefused(RAIN + node("A", CHANCE + YES_NO + "parents = (Rain);\nfunctable = (yes, maybe);\n"),
				"l.15: the table of node A has the value maybe, which is none of its states.");
		assertRefused(node("A", CHANCE + YES_NO + "parents = ();\nfunctable = (#2);\n"), "the table of node A has the value #2");
	}

	/**
	 * Netica: the author holds this case for impossible. The state "absurd" stands for it, and what is left has the right
	 * probabilities: a shot that comes only after rain.
	 */
	@Test
	public void impossibleCasesInAFunctionTable() throws Exception {
		ProbabilisticNetwork network = load(node("Rain", CHANCE + YES_NO + "parents = ();\nprobs = (1, 0);\n")
				+ node("Wet", CHANCE + YES_NO + "parents = (Rain);\nfunctable = (no, @imposs);\n")
				+ node("Dry", CHANCE + YES_NO + "parents = (Wet);\nprobs = (0.1, 0.9, 0.8, 0.2);\n"));
		assertStates(network, "Wet", "yes", "no", "absurd");
		assertAnswer(network, "Wet", 0, 1, 0);
		assertAnswer(network, "Dry", .8, .2, 0);
	}

	/** Netica: these numbers aren't there yet. */
	@Test
	public void undefinedCases() throws Exception {
		ProbabilisticNetwork network = load(RAIN + node("A", CHANCE + YES_NO + "parents = (Rain);\nprobs = (@undef, @undef, 0.3, 0.7);\n")
				+ node("B", CHANCE + YES_NO + "parents = (Rain);\nfunctable = (no, @undef);\n"));
		assertTable(network, "A", .5, .5, .3, .7);
		assertTable(network, "B", 0, 1, .5, .5);
		assertEquals(1, io.getLoadWarnings().size());
		assertEquals("The tables of 2 nodes have cases without probabilities (@undef): A, B. UnBBayes made all states equally likely"
				+ " there. Please fill them in.", io.getLoadWarnings().get(0).getMessage(java.util.Locale.ENGLISH));
	}

	/** These gave zeros, or a Java error. */
	@Test
	public void tablesThatDoNotFit() throws Exception {
		assertTable(load(node("A", CHANCE + YES_NO + "parents = ();\nprobs = ();\n")), "A", .5, .5);
		assertEquals(LoadWarning.DNE_PROBS_MISSING, io.getLoadWarnings().get(0).getCode());
		for (String values : new String[] { "0.2, 0.8", "0.2, 0.8, 0.3, 0.7, 0.4, 0.6" }) {
			assertRefused(RAIN + node("A", CHANCE + YES_NO + "parents = (Rain);\nprobs = (" + values + ");\n"),
					"l.15: the table of node A has " + values.split(",").length + " values, but its states and parents need 4.");
		}
		assertRefused(node("A", CHANCE + YES_NO + "parents = ();\nprobs = (0.2, x);\n"), "the table of node A has the value x, which is not a number.");
		assertRefused(node("A", "kind = NATURE;\ndiscrete = FALSE;\nparents = ();\n"), "node A has no states.");
	}

	/** What isn't read has a message with the node and the line, never a Java error. */
	@Test
	public void refusals() throws Exception {
		assertRefused(RAIN + node("A", CHANCE + YES_NO + "parents = (A);\ndelays = ((1));\n"), "l.14: node A is its own parent, through a time-delay"
				+ " link ('delays' of a dynamic network). UnBBayes does not support dynamic networks.");
		assertRefused(node("A", CHANCE + YES_NO + "parents = (B);\n"), "l.7: parent B of node A is not declared before it.");
		assertRefused(RAIN + node("A", CHANCE + YES_NO + "parents = (Rain);\ndelays = (1);\n"), "l.15: node A has a time-delay link");
		assertRefused(node("A", "kind = ADVERSARY;\n"), "l.4: node A has kind = ADVERSARY, which UnBBayes does not support");
		assertRefused("param P {\nstates = (a, b);\n};\n", "param P is a disconnected input node");
		assertRefused(RAIN + node("U", "kind = UTILITY;\ndiscrete = FALSE;\nparents = (Rain);\nfunctable = (1, 2, 3);\n"),
				"l.14: the table of node U has 3 values, but its states and parents need 2.");
		assertRefused(RAIN + "node A {\nkind = NATURE;\nvisual V1 {\n", "the file ends");
		assertRefused(node("A", CHANCE + YES_NO + "visual V1 {\ncenter = (a, b);\n};\n"), "l.8: the file is damaged here");
	}

	/** Norsys: also comments of this kind, which can have several lines. */
	@Test
	public void comments() throws Exception {
		ProbabilisticNetwork network = load("/# node X {\n # of 2 #/\n" + RAIN + node("A", CHANCE + YES_NO + "probs = (0.2, /# 0.3, #/ 0.8);\n"));
		assertEquals("[Rain, A]", names(network));
		assertTable(network, "A", .2, .8);
	}

	private void assertRefused(String nodes, String message) throws Exception {
		try {
			load(nodes);
			fail("opened");
		} catch (LoadException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(message));
		}
	}

	private static String node(String name, String body) {
		return "node " + name + " {\n" + body + "};\n";
	}

	private ProbabilisticNetwork load(String nodes) throws Exception {
		File file = tempFile(".dne");
		Files.write(file.toPath(), ("// ~->[DNET-1]->~\nbnet Test {\n" + nodes + "};\n").getBytes(StandardCharsets.ISO_8859_1));
		return io.load(file);
	}

	private static String names(ProbabilisticNetwork network) {
		return network.getNodes().stream().map(Node::getName).collect(Collectors.toList()).toString();
	}

	private static void assertStates(ProbabilisticNetwork network, String name, String... states) {
		Node node = network.getNode(name);
		List<String> found = IntStream.range(0, node.getStatesSize()).mapToObj(node::getStateAt).collect(Collectors.toList());
		assertEquals(java.util.Arrays.asList(states), found);
	}

	private static void assertTable(ProbabilisticNetwork network, String name, double... expected) {
		PotentialTable table = ((ProbabilisticNode) network.getNode(name)).getProbabilityFunction();
		assertArrayEquals(expected, IntStream.range(0, table.tableSize()).mapToDouble(table::getValue).toArray(), 1e-6);
	}

	private static void assertAnswer(ProbabilisticNetwork network, String name, double... expected) throws Exception {
		new JunctionTreeAlgorithm(network).run();
		TreeVariable node = (TreeVariable) network.getNode(name);
		assertArrayEquals(expected, IntStream.range(0, node.getStatesSize()).mapToDouble(node::getMarginalAt).toArray(), 1e-4);
	}
}
