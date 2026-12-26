package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.UtilityNode;

/**
 * A Netica node with names for its states and also number ranges ({@code levels}): it got its states twice, and a node below it
 * the wrong probabilities (#4118).
 * <p>
 * The network: <i>Age</i> and <i>Brand</i>, each half and half, are above <i>Works</i>. Works is "yes" with 1.0 (good, young),
 * 0.6 (good, old), 0.4 (cheap, young) and 0.1 (cheap, old), so by hand: 0.25 * (1.0 + 0.6 + 0.4 + 0.1) = 0.525. If Age is
 * "young", it is (1.0 + 0.4) / 2 = 0.7.
 */
public class DneRangesTest {

	private static final String FALSE = "discrete = FALSE;\n";
	private static final String STATES = "states = (young, old);\n";
	private static final String TITLES = "statetitles = (\"Young one\", \"Old one\");\n";
	private static final String LEVELS = "levels = (0, 2, 10);\n";
	private static final String PARENTS = "parents = ();\n";
	private static final String PROBS = "probs = (0.5, 0.5);\n";
	private static final String TABLE = PARENTS + PROBS;

	private static final String NAMES = "[young, old]";
	private static final String TITLE_NAMES = "[Young one, Old one]";

	/** The lines of Age, and its states when the file is open. */
	private static final String[][] NAMES_AND_RANGES = {
			{ FALSE + STATES + LEVELS + TABLE, NAMES },
			{ FALSE + LEVELS + STATES + TABLE, NAMES },
			{ FALSE + LEVELS + PARENTS + STATES + PROBS, NAMES },
			{ FALSE + TITLES + LEVELS + TABLE, TITLE_NAMES },
			{ FALSE + LEVELS + TITLES + TABLE, TITLE_NAMES },
			{ FALSE + STATES + TITLES + LEVELS + TABLE, TITLE_NAMES },
			{ FALSE + LEVELS + STATES + TITLES + TABLE, TITLE_NAMES },
			{ FALSE + STATES + LEVELS + TITLES + TABLE, TITLE_NAMES },
			{ FALSE + TITLES + LEVELS + STATES + TABLE, TITLE_NAMES },
			{ LEVELS + STATES + FALSE + TABLE, NAMES },
			{ STATES + LEVELS + TABLE + FALSE, NAMES },
			{ STATES + LEVELS + TABLE, NAMES } }; // no "discrete": three limits for two names can only be ranges

	private final DneIO io = new DneIO();

	@Test
	public void namesWinOverRanges() throws Exception {
		for (String[] age : NAMES_AND_RANGES) {
			for (boolean isFirst : new boolean[] { true, false }) {
				ProbabilisticNetwork network = load(network(age[0], isFirst));
				assertEquals(age[0], age[1], states(network));
				checkAnswers(age[0] + isFirst, network);
				assertEquals(age[0], "[" + LoadWarning.DNE_RANGES_LEFT_OUT + "]", codes());
			}
		}
	}

	/**
	 * Age has a parent too, so its table has more than one column, and needs the states before it. Old cars are 0.2 young and new
	 * ones 0.8, half and half: Age is half and half as before.
	 */
	@Test
	public void aNodeWithParents() throws Exception {
		String parents = "parents = (Car);\n";
		String probs = "probs = (0.2, 0.8, 0.8, 0.2);\n";
		String car = "node Car {\nkind = NATURE;\ndiscrete = TRUE;\nchance = CHANCE;\nstates = (used, unused);\n" + TABLE + "};\n";
		for (String[] age : new String[][] { { LEVELS + parents, "[0To2, 2To10]" }, { STATES + LEVELS + parents, NAMES },
				{ LEVELS + STATES + parents, NAMES }, { LEVELS + parents + STATES, NAMES }, { LEVELS + parents + TITLES, TITLE_NAMES },
				{ "levels = (0, 2, 5, 10);\n" + parents + STATES, NAMES }, { "levels = (0, 10);\n" + parents + STATES, NAMES } }) {
			for (boolean isFirst : new boolean[] { true, false }) {
				ProbabilisticNetwork network = load(network(FALSE + age[0] + probs, isFirst).replace("node Age", car + "node Age"));
				assertEquals(age[0], age[1], states(network));
				checkAnswers(age[0] + isFirst, network);
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
				algorithm.run(); // clears the finding on Age
				((ProbabilisticNode) network.getNode("Car")).addFinding(0);
				algorithm.propagate();
				assertEquals(age[0], 0.2f, ((ProbabilisticNode) network.getNode("Age")).getMarginalAt(0), 1e-5f);
			}
		}
	}

	/** Only ranges: they are the states, as before, now also if "discrete" comes after them. */
	@Test
	public void rangesAloneAreTheStates() throws Exception {
		for (String age : new String[] { FALSE + LEVELS + TABLE, FALSE + PARENTS + LEVELS + PROBS, LEVELS + FALSE + TABLE }) {
			for (boolean isFirst : new boolean[] { true, false }) {
				ProbabilisticNetwork network = load(network(age, isFirst));
				assertEquals(age, "[0To2, 2To10]", states(network));
				checkAnswers(age + isFirst, network);
				assertEquals(age, "[]", codes());
			}
		}
	}

	/** Without "discrete = FALSE", the three levels are the values of three states, and the table has only two: it isn't opened wrongly. */
	@Test
	public void rangesWithoutDiscreteAreRefused() throws Exception {
		checkRefused(LEVELS + TABLE);
	}

	/** Netica allows any order (#4119): names after the table count, and so does "discrete = FALSE". */
	@Test
	public void afterTheTable() throws Exception {
		String[][] ages = { { LEVELS + TABLE + FALSE, "[0To2, 2To10]" }, { FALSE + LEVELS + TABLE + STATES, NAMES },
				{ FALSE + LEVELS + TABLE + TITLES, TITLE_NAMES }, { TABLE + TITLES + LEVELS + STATES + FALSE, TITLE_NAMES } };
		for (String[] age : ages) {
			ProbabilisticNetwork network = load(network(age[0], true));
			assertEquals(age[0], age[1], states(network));
			checkAnswers(age[0], network);
		}
	}

	/** The values of a discrete node, one for each state, aren't ranges. */
	@Test
	public void valuesOfDiscreteStatesAreNoRanges() throws Exception {
		ProbabilisticNetwork network = load(network("discrete = TRUE;\n" + STATES + "levels = (1, 5);\n" + TABLE, false));
		assertEquals(NAMES, states(network));
		checkAnswers("values", network);
		assertEquals("[]", codes());
	}

	/** "levels" without numbers used to eat the next attribute. */
	@Test
	public void emptyLevels() throws Exception {
		ProbabilisticNetwork network = load(network(FALSE + STATES + "levels = ();\n" + TABLE, false));
		assertEquals(NAMES, states(network));
		checkAnswers("empty", network);
		assertEquals("[]", codes());
	}

	/** The "absurd" state stands for impossible cases: it comes once, after the names. */
	@Test
	public void withTheAbsurdState() throws Exception {
		io.setToUseAbsurdState(true);
		for (String[] age : NAMES_AND_RANGES) {
			for (boolean isFirst : new boolean[] { true, false }) {
				ProbabilisticNetwork network = load(network(age[0], isFirst));
				assertEquals(age[0], age[1].replace("]", ", absurd]"), states(network));
				checkAnswers(age[0] + isFirst, network);
			}
		}
	}

	@Test
	public void savedAndOpenedAgain() throws Exception {
		for (String[] age : NAMES_AND_RANGES) {
			ProbabilisticNetwork network = load(network(age[0], false));
			File file = tempFile(".dne");
			io.save(file, network);
			ProbabilisticNetwork again = io.load(file);
			assertEquals(age[0], age[1], states(again));
			checkAnswers(age[0], again);
			assertEquals("the ranges aren't in the new file", "[]", codes());
		}
	}

	/** Netica writes large numbers so; the "+" used to cut the limit in two, and the node got four states. */
	@Test
	public void limitsWithAPlus() throws Exception {
		String levels = "levels = (0, 1e+006, 2e+006);\n";
		for (boolean isFirst : new boolean[] { true, false }) {
			ProbabilisticNetwork network = load(network(FALSE + levels + TABLE, isFirst));
			assertEquals("[0To1e+006, 1e+006To2e+006]", states(network));
			checkAnswers("ranges " + isFirst, network);
			assertEquals("[]", codes());
			network = load(network(FALSE + STATES + levels + PARENTS + "probs = (5e-001, 0.005e+002);\n", isFirst));
			assertEquals(NAMES, states(network));
			checkAnswers("names " + isFirst, network);
			assertEquals("two names and two ranges", 0, io.getLoadWarnings().get(0).getArguments()[2]);
		}
	}

	/** In tables too, where such a number was refused; but in quotation marks a "+" was always read right. */
	@Test
	public void tablesWithAPlus() throws Exception {
		ProbabilisticNetwork network = load(network(FALSE + STATES + "title = \"1e+006 + more\";\n" + TABLE, false)
				.replace("(1.0, 0.0,", "(1e+00, 0.0e+000,").replace("(yes, no)", "(yes, no);\nstatetitles = (\"a+b\", \"no + no\")"));
		checkAnswers("probabilities", network);
		assertEquals("1e+006 + more", network.getNode("Age").getDescription());
		assertEquals("a+b", network.getNode("Works").getStateAt(0));
		assertEquals("no + no", network.getNode("Works").getStateAt(1));

		network = load("// ~->[DNET-1]->~\nbnet shop {\nnode Age {\nkind = DECISION;\ndiscrete = TRUE;\n" + STATES + PARENTS
				+ "};\nnode Gain {\nkind = UTILITY;\n" + FALSE + "parents = (Age);\nfunctable = (1e+006, -2.5e+003);\n};\n};\n");
		assertEquals(1e6f, ((UtilityNode) network.getNode("Gain")).getProbabilityFunction().getValue(0), 0);
		assertEquals(-2500f, ((UtilityNode) network.getNode("Gain")).getProbabilityFunction().getValue(1), 0);
	}

	/** Without a table, the states are equally likely, whatever "belief" says (#4140); and an empty name gets one from UnBBayes. */
	@Test
	public void otherTablesAndNames() throws Exception {
		for (String lines : new String[] { STATES + LEVELS, LEVELS + STATES, LEVELS }) {
			ProbabilisticNetwork network = load(network(FALSE + lines + PARENTS + "belief = (0.9, 0.1);\n", false));
			assertEquals(2, network.getNode("Age").getStatesSize());
			checkAnswers("belief", network);
		}
		ProbabilisticNetwork network = load(network(FALSE + LEVELS + "states = (, old);\n" + TABLE, false));
		assertEquals(2, network.getNode("Age").getStatesSize());
		checkAnswers("empty name", network);
	}

	/** A decision node with names and ranges: the file was refused, because the utility had too few values. */
	@Test
	public void aDecision() throws Exception {
		for (String lines : new String[] { STATES + LEVELS, LEVELS + STATES }) {
			ProbabilisticNetwork network = load("// ~->[DNET-1]->~\nbnet shop {\nnode Age {\nkind = DECISION;\n" + FALSE + lines + PARENTS
					+ "};\nnode Gain {\nkind = UTILITY;\n" + FALSE + "parents = (Age);\nfunctable = (10, 30);\n};\n};\n");
			assertEquals(Node.DECISION_NODE_TYPE, network.getNode("Age").getType());
			assertEquals(NAMES, states(network));
			assertEquals("[" + LoadWarning.DNE_RANGES_LEFT_OUT + "]", codes());
		}
	}

	/** The reader doesn't enter the evidence of a file, and one message says for which nodes; the answers are those without evidence. */
	@Test
	public void evidenceIsLeftOut() throws Exception {
		for (String evidence : new String[] { "young", "#0", "(0.5, 0.1)" }) {
			ProbabilisticNetwork network = load(network("discrete = TRUE;\n" + STATES + TABLE + "evidence = " + evidence + ";\n", false));
			checkAnswers(evidence, network);
			assertEquals("[" + LoadWarning.DNE_EVIDENCE_LEFT_OUT + "]", codes());
			assertEquals(10, io.getLoadWarnings().get(0).getLine());
		}
		assertMessages("The file has evidence for node Age. Opening the file does not enter it, so the answers do not count it."
				+ " Saving the file does not write it.",
				"O arquivo tem evidência para o nó Age. Abrir o arquivo não a insere, então as respostas não a levam em conta."
				+ " Salvar o arquivo não a grava.");
		load(network("discrete = TRUE;\n" + STATES + "inputs = (evidence, other);\n" + TABLE, false));
		assertEquals("a link with this name is no evidence", "[]", codes());
		load(network("discrete = TRUE;\n" + STATES + TABLE + "evidence = young;\n", false).replace("states = (good, cheap);\n",
				"states = (good, cheap);\nevidence = #1;\n"));
		assertMessages("The file has evidence for 2 nodes: Age, Brand. Opening the file does not enter it, so the answers do not count"
				+ " it. Saving the file does not write it.",
				"O arquivo tem evidência para 2 nós: Age, Brand. Abrir o arquivo não a insere, então as respostas não a levam em"
				+ " conta. Salvar o arquivo não a grava.");
	}

	/** One message for the file, with all its nodes, in both languages. */
	@Test
	public void theMessageNamesTheNodes() throws Exception {
		load(network(FALSE + STATES + LEVELS + TABLE, false));
		assertMessages("Node Age has names for its states and also number ranges. UnBBayes uses the names and leaves the ranges out."
				+ " Saving the file does not write them.",
				"O nó Age tem nomes para os estados e também faixas de números. O UnBBayes usa os nomes e deixa as faixas de fora."
				+ " Salvar o arquivo não as grava.");
		assertEquals("Age", io.getLoadWarnings().get(0).getNodeName());
		assertEquals(8, io.getLoadWarnings().get(0).getLine());

		String text = network(FALSE + "states = (young, middle, old);\n" + LEVELS + PARENTS + "probs = (0.5, 0.3, 0.2);\n", false);
		text = text.replaceAll("(?s)node Works.*", "node Size {\nkind = NATURE;\n" + FALSE + STATES + LEVELS + TABLE + "};\n};\n");
		load(text);
		assertMessages("2 nodes have names for their states and also number ranges: Age, Size. UnBBayes uses the names and leaves the"
				+ " ranges out. Saving the file does not write them. The number of names and the number of ranges differ in: Age.",
				"2 nós têm nomes para os estados e também faixas de números: Age, Size. O UnBBayes usa os nomes e deixa as faixas de"
				+ " fora. Salvar o arquivo não as grava. O número de nomes e o número de faixas são diferentes em: Age.");
	}

	private void assertMessages(String english, String portuguese) {
		assertEquals(1, io.getLoadWarnings().size());
		assertEquals(english, io.getLoadWarnings().get(0).getMessage(Locale.ENGLISH));
		assertEquals(portuguese, io.getLoadWarnings().get(0).getMessage(new Locale("pt", "BR")));
	}

	private void checkRefused(String age) throws Exception {
		try {
			load(network(age, false));
			fail("opened: " + age);
		} catch (LoadException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("l."));
		}
	}

	private static void checkAnswers(String what, ProbabilisticNetwork network) throws Exception {
		assertEquals(what, 0.525f, works(network, false), 1e-5f);
		assertEquals(what, 0.7f, works(network, true), 1e-5f);
	}

	/** @return the probability that Works is "yes" */
	private static float works(ProbabilisticNetwork network, boolean isYoung) throws Exception {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		if (isYoung) {
			((ProbabilisticNode) network.getNode("Age")).addFinding(0);
			algorithm.propagate();
		}
		return ((ProbabilisticNode) network.getNode("Works")).getMarginalAt(0);
	}

	private String codes() {
		List<String> codes = new ArrayList<String>();
		io.getLoadWarnings().forEach(warning -> codes.add(warning.getCode()));
		return codes.toString();
	}

	private static String states(ProbabilisticNetwork network) {
		Node age = network.getNode("Age");
		String[] names = new String[age.getStatesSize()];
		Arrays.setAll(names, age::getStateAt);
		return Arrays.toString(names);
	}

	private ProbabilisticNetwork load(String text) throws Exception {
		File file = tempFile(".dne");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
		return io.load(file);
	}

	/**
	 * @param age the lines of the node Age
	 * @param isFirst whether Age is the first or the last of the two parents of Works; the last one varies fastest in the file
	 */
	private static String network(String age, boolean isFirst) {
		return "// ~->[DNET-1]->~\nbnet battery {\nnode Age {\nkind = NATURE;\nchance = CHANCE;\n" + age + "};\n"
				+ "node Brand {\nkind = NATURE;\ndiscrete = TRUE;\nchance = CHANCE;\nstates = (good, cheap);\n" + TABLE + "};\n"
				+ "node Works {\nkind = NATURE;\ndiscrete = TRUE;\nchance = CHANCE;\nstates = (yes, no);\n"
				+ (isFirst ? "parents = (Age, Brand);\nprobs = (1.0, 0.0, 0.4, 0.6, 0.6, 0.4, 0.1, 0.9);\n"
						: "parents = (Brand, Age);\nprobs = (1.0, 0.0, 0.6, 0.4, 0.4, 0.6, 0.1, 0.9);\n")
				+ "};\n};\n";
	}
}
