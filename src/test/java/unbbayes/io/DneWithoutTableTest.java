package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * A Netica node without a table: its states are equally likely, and its {@code belief}, which has the evidence of the moment it was
 * saved in it, is never read as the table (#4140).
 */
public class DneWithoutTableTest {

	private static final String CHANCE = "kind = NATURE;\ndiscrete = TRUE;\nchance = CHANCE;\n";
	private static final String DOORS = "states = (Door_1, Door_2, Door_3);\n";
	private static final String NO_PARENTS = "parents = ();\n";

	/**
	 * Monty Hall, saved after door 1 was chosen and door 2 opened. <i>Prize</i> has no table, only this result. Monty never opens the
	 * chosen door or the one with the prize, and takes one at random if he can choose.
	 */
	private static final String MONTY_HALL = network(
			node("Prize", CHANCE + DOORS + NO_PARENTS + "belief = (0.3333333, 0, 0.6666667);\n"),
			node("Chosen", CHANCE + DOORS + NO_PARENTS + "probs = (0.25, 0.5, 0.25);\n"),
			node("Opened", CHANCE + DOORS + "parents = (Prize, Chosen);\nprobs = ("
					+ "0, 0.5, 0.5,  0, 0, 1,  0, 1, 0,  "
					+ "0, 0, 1,  0.5, 0, 0.5,  1, 0, 0,  "
					+ "0, 1, 0,  1, 0, 0,  0.5, 0.5, 0);\n"),
			node("Plan", "kind = DECISION;\ndiscrete = TRUE;\nstates = (swap, stay);\nparents = (Chosen, Opened);\n"),
			node("Win", "kind = UTILITY;\ndiscrete = FALSE;\nparents = (Prize, Chosen, Plan);\nfunctable = ("
					+ "0, 100, 100, 0, 100, 0,  100, 0, 0, 100, 100, 0,  100, 0, 100, 0, 0, 100);\n"));

	private final DneIO io = new DneIO();

	/** By hand: door 2 is opened with 1/2 if the prize is behind door 1, never if behind 2, always if behind 3. So 1/3, 0, 2/3. */
	@Test
	public void montyHall() throws Exception {
		ProbabilisticNetwork network = load(MONTY_HALL);
		assertTable(network, "Prize", 1 / 3f, 1 / 3f, 1 / 3f);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		assertAnswer(network, "Prize", 1 / 3f, 1 / 3f, 1 / 3f);
		((ProbabilisticNode) network.getNode("Chosen")).addFinding(0);
		algorithm.propagate();
		assertAnswer(network, "Prize", 1 / 3f, 1 / 3f, 1 / 3f);
		((ProbabilisticNode) network.getNode("Opened")).addFinding(1);
		algorithm.propagate();
		assertAnswer(network, "Prize", 1 / 3f, 0, 2 / 3f);
		assertAnswer(network, "Plan", 200 / 3f, 100 / 3f);
	}

	/** An example of UnBBayes against the answers that Netica saved in it, with the evidence Fpp = p1. <i>D</i> has no table. */
	@Test
	public void theAnswersOfNetica() throws Exception {
		ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(new File("examples/bn/dne/testModel_DEF_FgivenE.dne"));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		((ProbabilisticNode) network.getNode("Fpp")).addFinding(0);
		algorithm.propagate();
		assertAnswer(network, "D", 0.5208104f, 0.4791896f);
		assertAnswer(network, "E", 0.6502231f, 0.3497768f);
		assertAnswer(network, "F", 0.294671f, 0.705329f);
	}

	@Test
	public void theMessageNamesTheNode() throws Exception {
		load(MONTY_HALL);
		assertMessage("The file has no probability table for node Prize. As in Netica, all states of such a node are equally likely.",
				"O arquivo não tem tabela de probabilidades para o nó Prize. Como no Netica, todos os estados de um nó assim são"
				+ " igualmente prováveis.");
		assertEquals("Prize", io.getLoadWarnings().get(0).getNodeName());
		assertEquals(3, io.getLoadWarnings().get(0).getLine());
	}

	/** A node with parents: the same in every column. The parent has three states and the node two, and the other way round. */
	@Test
	public void aNodeWithParents() throws Exception {
		String yesNo = "states = (yes, no);\n";
		String belief = "belief = (0.9, 0.1);\n";
		for (String saved : new String[] { "", belief }) {
			ProbabilisticNetwork network = load(network(
					node("A", CHANCE + DOORS + NO_PARENTS + "probs = (0.2, 0.3, 0.5);\n"),
					node("B", CHANCE + yesNo + "parents = (A);\n" + saved),
					node("C", CHANCE + DOORS + "parents = (B, A);\n")));
			assertTable(network, "B", .5f, .5f, .5f, .5f, .5f, .5f);
			float[] thirds = new float[18];
			Arrays.fill(thirds, 1 / 3f);
			assertTable(network, "C", thirds);
			new JunctionTreeAlgorithm(network).run();
			assertAnswer(network, "A", .2f, .3f, .5f);
			assertAnswer(network, "B", .5f, .5f);
			assertAnswer(network, "C", 1 / 3f, 1 / 3f, 1 / 3f);
			assertMessage("The file has no probability table for 2 nodes: B, C. As in Netica, all states of such a node are equally likely.",
					"O arquivo não tem tabela de probabilidades para 2 nós: B, C. Como no Netica, todos os estados de um nó assim são"
					+ " igualmente prováveis.");
		}
	}

	/** The states are number ranges, also with names that come after the belief. */
	@Test
	public void numberRanges() throws Exception {
		String lines = "kind = NATURE;\ndiscrete = FALSE;\nchance = CHANCE;\nlevels = (0, 2, 5, 10, 20);\n" + NO_PARENTS;
		String belief = "belief = (0.7, 0.1, 0.1, 0.1);\n";
		for (String saved : new String[] { "", belief }) {
			ProbabilisticNetwork network = load(network(node("Age", lines + saved)));
			assertEquals("0To2", network.getNode("Age").getStateAt(0));
			assertTable(network, "Age", .25f, .25f, .25f, .25f);
		}
		ProbabilisticNetwork network = load(network(node("Age", lines + belief + "states = (baby, child, young, old);\n")));
		assertEquals(4, network.getNode("Age").getStatesSize());
		assertEquals("baby", network.getNode("Age").getStateAt(0));
		assertTable(network, "Age", .25f, .25f, .25f, .25f);
	}

	/** With a table, the belief changes nothing, wherever it stands. */
	@Test
	public void theTableWins() throws Exception {
		String belief = "belief = (0.9, 0.05, 0.05);\n";
		String probs = "probs = (0.2, 0.3, 0.5);\n";
		for (String lines : new String[] { belief + probs, probs + belief }) {
			assertTable(load(network(node("A", CHANCE + DOORS + NO_PARENTS + lines))), "A", .2f, .3f, .5f);
			assertEquals(0, io.getLoadWarnings().size());
		}
		assertTable(load(network(node("A", CHANCE + DOORS + NO_PARENTS + "functable = (Door_2);\n" + belief))), "A", 0, 1, 0);
		assertEquals(0, io.getLoadWarnings().size());
	}

	/** For Netica, an equation gives the table. It isn't read here, so a message of its own asks for the table. */
	@Test
	public void anEquation() throws Exception {
		String equation = "equation = \"p (A | ) = (A == Door_1) ? 1 : 0\";\n";
		assertTable(load(network(node("A", CHANCE + DOORS + NO_PARENTS + equation), node("B", CHANCE + DOORS + NO_PARENTS))), "A",
				1 / 3f, 1 / 3f, 1 / 3f);
		assertEquals(2, io.getLoadWarnings().size());
		assertMessage(0, LoadWarning.DNE_PROBS_MISSING,
				"The file has no probability table for node B. As in Netica, all states of such a node are equally likely.",
				"O arquivo não tem tabela de probabilidades para o nó B. Como no Netica, todos os estados de um nó assim são"
				+ " igualmente prováveis.");
		assertMessage(1, LoadWarning.DNE_EQUATION_ONLY, "Node A has an equation and no table. UnBBayes does not read equations and gave"
				+ " all states the same probability, which is not what Netica calculates. Fill in its table before you use the answers.",
				"O nó A tem uma equação e não tem tabela. O UnBBayes não lê equações e deu a todos os estados a mesma probabilidade, que"
				+ " não é o que o Netica calcula. Preencha a tabela dele antes de usar as respostas.");
		assertEquals("A", io.getLoadWarnings().get(1).getNodeName());
		assertEquals(3, io.getLoadWarnings().get(1).getLine());
		load(network(node("A", CHANCE + DOORS + NO_PARENTS + equation), node("B", CHANCE + DOORS + NO_PARENTS + equation)));
		assertEquals(1, io.getLoadWarnings().size());
		assertMessage(0, LoadWarning.DNE_EQUATION_ONLY, "2 nodes have an equation and no table: A, B. UnBBayes does not read equations"
				+ " and gave all states the same probability, which is not what Netica calculates. Fill in their tables before you use"
				+ " the answers.",
				"2 nós têm uma equação e não têm tabela: A, B. O UnBBayes não lê equações e deu a todos os estados a mesma"
				+ " probabilidade, que não é o que o Netica calcula. Preencha as tabelas deles antes de usar as respostas.");
		load(network(node("A", CHANCE + DOORS + NO_PARENTS + "probs = (0.2, 0.3, 0.5);\n" + equation)));
		assertEquals("the table was calculated by Netica", 0, io.getLoadWarnings().size());
	}

	/** {@code @imposs} gives every node a state "absurd": it stays impossible here, unless a parent is in its own. */
	@Test
	public void theAbsurdState() throws Exception {
		String yesNo = "states = (yes, no);\n";
		ProbabilisticNetwork network = load(network(
				node("A", CHANCE + yesNo + NO_PARENTS + "probs = (0.4, 0.6);\n"),
				node("B", CHANCE + yesNo + "parents = (A);\nprobs = (0.5, 0.5, @imposs, @imposs);\n"),
				node("C", CHANCE + yesNo + "parents = (A);\nbelief = (0.9, 0.1);\n")));
		assertTable(network, "C", .5f, .5f, 0, .5f, .5f, 0, 0, 0, 1);
	}

	/** What was opened is saved with its table, and opens again without a message. */
	@Test
	public void savedAndOpenedAgain() throws Exception {
		File file = tempFile(".dne");
		io.save(file, load(MONTY_HALL));
		assertTable(io.load(file), "Prize", 1 / 3f, 1 / 3f, 1 / 3f);
		assertEquals(0, io.getLoadWarnings().size());
	}

	/** A file that ends inside the belief isn't opened (and the reader stops). */
	@Test(timeout = 20000)
	public void aFileThatEndsInTheBelief() throws Exception {
		try {
			load(MONTY_HALL.substring(0, MONTY_HALL.indexOf("0.6666667")));
			fail("opened");
		} catch (LoadException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("the file ends"));
		}
	}

	private void assertMessage(String english, String portuguese) {
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals(warnings.toString(), 1, warnings.size());
		assertMessage(0, LoadWarning.DNE_PROBS_MISSING, english, portuguese);
	}

	private void assertMessage(int index, String code, String english, String portuguese) {
		LoadWarning warning = io.getLoadWarnings().get(index);
		assertEquals(code, warning.getCode());
		assertEquals(english, warning.getMessage(Locale.ENGLISH));
		assertEquals(portuguese, warning.getMessage(new Locale("pt", "BR")));
	}

	private static void assertTable(ProbabilisticNetwork network, String name, float... expected) {
		PotentialTable table = ((ProbabilisticNode) network.getNode(name)).getProbabilityFunction();
		float[] is = new float[table.tableSize()];
		for (int i = 0; i < is.length; i++) {
			is[i] = table.getValue(i);
		}
		assertArrayEquals(name, expected, is, 1e-6f);
	}

	/** For a decision, the values are its expected utilities. */
	private static void assertAnswer(ProbabilisticNetwork network, String name, float... expected) {
		Node node = network.getNode(name);
		float[] is = new float[node.getStatesSize()];
		for (int i = 0; i < is.length; i++) {
			is[i] = ((TreeVariable) node).getMarginalAt(i);
		}
		assertArrayEquals(name, expected, is, 1e-5f * Math.max(1, expected[0]));
	}

	private ProbabilisticNetwork load(String text) throws Exception {
		File file = tempFile(".dne");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
		return io.load(file);
	}

	private static String node(String name, String lines) {
		return "node " + name + " {\n" + lines + "};\n";
	}

	private static String network(String... nodes) {
		return "// ~->[DNET-1]->~\nbnet test {\n" + String.join("", nodes) + "};\n";
	}
}
