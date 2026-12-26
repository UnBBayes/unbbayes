package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericType;

/** The evidence that a Netica file was saved with (#4119): the reader gives it, and a program enters it after compiling. */
public class DneEvidenceTest {

	private static final String CHANCE = "kind = NATURE;\ndiscrete = TRUE;\n";
	private static final String RANGES = "kind = NATURE;\ndiscrete = FALSE;\nlevels = (0, 2, 5, 10);\nparents = ();\nprobs = (0.2, 0.3, 0.5);\n";
	private static final String SICK = "node Sick {\n" + CHANCE + "states = (yes, no);\nparents = ();\nprobs = (0.1, 0.9);\n};\n";

	/**
	 * <i>Sick</i> is yes with 0.1. <i>Test</i> is positive with 0.8 if yes, 0.2 if no. <i>Treat</i> is a decision, with a utility:
	 * treated 70 (sick) and 40, not treated 0 and 100.
	 */
	public static String diagram(String test, String treat) {
		return SICK + "node Test {\n" + CHANCE + "states = (positive, negative);\nparents = (Sick);\nprobs = (0.8, 0.2, 0.2, 0.8);\n" + test
				+ "};\nnode Treat {\nkind = DECISION;\ndiscrete = TRUE;\nstates = (treat, wait);\nparents = (Test);\n" + treat
				+ "};\nnode Good {\nkind = UTILITY;\ndiscrete = FALSE;\nparents = (Sick, Treat);\nfunctable = (70, 0, 40, 100);\n};\n";
	}

	public static String network(String nodes) {
		return "// ~->[DNET-1]->~\nbnet test {\n" + nodes + "};\n";
	}

	private final DneIO io = new DneIO();

	/**
	 * The examples that ship with UnBBayes and have evidence, against the results that Netica saved in them. In seven of the nine files,
	 * the nodes with evidence have only one state, so it says nothing new and there is no message.
	 */
	@Test
	public void theAnswersOfNetica() throws Exception {
		Pattern beliefs = Pattern.compile("\\snode (\\w+) \\{|\\sbelief = \\(([^)]*)\\)");
		Map<String, Integer> findings = new TreeMap<String, Integer>();
		for (File file : new File("examples/bn/dne").listFiles((folder, name) -> name.endsWith(".dne"))) {
			String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			if (!text.contains("evidence = ")) {
				continue;
			}
			ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(file);
			findings.put(file.getName(), io.getEvidence().getNodes().size());
			calculate(network);
			String name = null;
			for (Matcher found = beliefs.matcher(text); found.find();) {
				if (found.group(1) != null) {
					name = found.group(1);
					continue;
				}
				float[] is = answer(network, name);
				String[] saved = found.group(2).split(",");
				for (int i = 0; i < saved.length; i++) {
					assertEquals(file.getName() + " " + name, Double.parseDouble(saved[i].trim()), is[i], 1e-6);
				}
			}
		}
		assertEquals("{AirID.dne=7, AirID_2009_new.dne=0, AirID_2009_new1.dne=0, AirID_2009_new2.dne=0, AirID_2009_new3.dne=0,"
				+ " AirID_2009_new3_05%.dne=0, AirID_2009_new3_10%.dne=0, AirID_2009_new3_20%.dne=0, testModel_DEF_FgivenE.dne=1}",
				findings.toString());
	}

	/** By hand. Positive: 0.08 sick and 0.18 not, so 4/13. Then treated: 70 * 4/13 + 40 * 9/13 = 640/13. */
	@Test
	public void aStateAndAnOption() throws Exception {
		for (String[] evidence : new String[][] { { "positive", "treat" }, { "#0", "#0" }, { "(1, 0)", "treat" } }) {
			ProbabilisticNetwork network = load(diagram("evidence = " + evidence[0] + ";\n", "evidence = " + evidence[1] + ";\n"));
			assertEquals("[Test, Treat]", names(io.getEvidence().getNodes()));
			assertEquals(0, io.getEvidence().getState(network.getNode("Test")));
			calculate(network);
			assertArrayEquals(new float[] { 4 / 13f, 9 / 13f }, answer(network, "Sick"), 1e-6f);
			assertArrayEquals(new float[] { 640 / 13f, 0 }, answer(network, "Treat"), 1e-4f);
		}
		ProbabilisticNetwork network = load(diagram("evidence = #1;\n", "evidence = wait;\n"));
		calculate(network); // 0.02 sick and 0.72 not
		assertArrayEquals(new float[] { 1 / 37f, 36 / 37f }, answer(network, "Sick"), 1e-6f);
		assertArrayEquals(new float[] { 0, 3600 / 37f }, answer(network, "Treat"), 1e-4f);
	}

	/** By hand: 0.1 * (0.8 * 0.5 + 0.2 * 0.1) = 0.042 sick, 0.9 * (0.2 * 0.5 + 0.8 * 0.1) = 0.162 not, so 7/34. */
	@Test
	public void likelihoods() throws Exception {
		ProbabilisticNetwork network = load(diagram("evidence = (0.5, 0.1);\n", ""));
		Node test = network.getNode("Test");
		assertEquals(-1, io.getEvidence().getState(test));
		assertArrayEquals(new float[] { .5f, .1f }, io.getEvidence().getLikelihoods(test), 0);
		calculate(network);
		assertArrayEquals(new float[] { 7 / 34f, 27 / 34f }, answer(network, "Sick"), 1e-6f);
	}

	/** A number is in the same range as in a numeric node of UnBBayes: a border is in the upper range, the last end in the last one. */
	@Test
	public void aNumberInARange() throws Exception {
		BinEdges edges = BinEdges.of(NumericType.real(0, 10), Arrays.asList(2.0, 5.0), Arrays.<Double>asList(), Arrays.<Double>asList());
		for (String number : new String[] { "0", "1.5", "2", "4.999", "5", "+5.0", "1e0", "9", "10" }) {
			ProbabilisticNetwork network = load(node("Age", RANGES + "value = " + number + ";\n"));
			assertEquals(number, edges.binOf(Double.parseDouble(number)), io.getEvidence().getState(network.getNode("Age")));
		}
		for (String number : new String[] { "0.0", "1.5", "2.5", "4.999", "5.0", "1e1" }) { // no whole number, so not a state's
			ProbabilisticNetwork network = load(node("Age", RANGES + "evidence = " + number + ";\n"));
			assertEquals(number, edges.binOf(Double.parseDouble(number)), io.getEvidence().getState(network.getNode("Age")));
		}
		String open = RANGES.replace("(0, 2, 5, 10)", "(-INFINITY, 2, 5, INFINITY)");
		for (String[] each : new String[][] { { "-1e+006", "0" }, { "5", "2" }, { "1e30", "2" } }) {
			ProbabilisticNetwork network = load(node("Age", open + "value = " + each[0] + ";\n"));
			assertEquals(each[0], Integer.parseInt(each[1]), io.getEvidence().getState(network.getNode("Age")));
		}
		String down = RANGES.replace("(0, 2, 5, 10)", "(10, 5, 2, 0)");
		for (String[] each : new String[][] { { "10", "0" }, { "5", "0" }, { "4", "1" }, { "2", "1" }, { "0", "2" } }) {
			ProbabilisticNetwork network = load(node("Age", down + "value = " + each[0] + ";\n"));
			assertEquals(each[0], Integer.parseInt(each[1]), io.getEvidence().getState(network.getNode("Age")));
		}
		// names beside the ranges, and a discrete node with a number for each state
		ProbabilisticNetwork network = load(node("Age", "states = (young, middle, old);\n" + RANGES + "value = 7;\n"));
		assertEquals(2, io.getEvidence().getState(network.getNode("Age")));
		String discrete = CHANCE + "states = (few, some, many);\nlevels = (1, 5, 20);\nparents = ();\nprobs = (0.2, 0.3, 0.5);\n";
		network = load(node("Count", discrete + "value = 5;\n"));
		assertEquals(1, io.getEvidence().getState(network.getNode("Count")));
		load(node("Count", discrete + "value = 6;\n"));
		assertTrue(io.getEvidence().isEmpty());
	}

	/** Norsys: a whole number in "evidence" is the number of the state from 0, also on a node with ranges, never a measured value. */
	@Test
	public void theNumberOfAState() throws Exception {
		String names = CHANCE + "states = (few, some, many);\nparents = ();\nprobs = (0.2, 0.3, 0.5);\n";
		String values = CHANCE + "levels = (1, 5, 2);\nparents = ();\nprobs = (0.2, 0.3, 0.5);\n"; // here, 2 is also the value of a state
		for (String node : new String[] { names, RANGES, "states = (young, middle, old);\n" + RANGES, values, names + "levels = (2, 5, 9);\n" }) {
			for (int state = 0; state < 3; state++) {
				for (String sign : new String[] { "", "#" }) {
					ProbabilisticNetwork network = load(node("A", node + "evidence = " + sign + state + ";\n"));
					assertEquals(node + sign + state, state, io.getEvidence().getState(network.getNode("A")));
				}
			}
			load(node("A", node + "evidence = 5;\n")); // in a range, or the value of a state, but not the number of one
			assertTrue(node, io.getEvidence().isEmpty());
			assertEquals("[" + LoadWarning.DNE_EVIDENCE_NOT_USED + "]", codes(io.getLoadWarnings()).replaceAll("dne.ranges.leftOut, ", ""));
		}
	}

	/** "evidence" counts, in any order of the two, also if it can't be used. */
	@Test
	public void evidenceBesideAValue() throws Exception {
		for (String both : new String[] { "evidence = #1;\nvalue = 7;\n", "value = 7;\nevidence = #1;\n" }) {
			ProbabilisticNetwork network = load(node("Age", RANGES + both));
			assertEquals(1, io.getEvidence().getState(network.getNode("Age")));
		}
		load(node("Age", RANGES + "value = 7;\nevidence = #9;\n"));
		assertTrue(io.getEvidence().isEmpty());
		assertEquals("[1, Age = #9]", Arrays.toString(io.getLoadWarnings().get(0).getArguments()));
		load(node("Age", RANGES + "value = 11;\n"));
		assertTrue(io.getEvidence().isEmpty());
		assertEquals("[1, Age = 11]", Arrays.toString(io.getLoadWarnings().get(0).getArguments()));
	}

	/** What can't be used is left out and named, never taken for something that looks like it. */
	@Test
	public void notUsed() throws Exception {
		for (String evidence : new String[] { "11", "3", "-1", "11.5", "unknown", "#3", "~young", "\"young\"", "young, old", "(0.5, 0.1)", "(0, 0, 0)",
				"(0.5, -0.1, 0.2)", "(0.5, 0.1, 0.2", "(a, b, c)", "#", "1d" }) {
			ProbabilisticNetwork network = load(node("Age", "states = (young, middle, old);\n" + RANGES + "evidence = " + evidence + ";\n"));
			assertTrue(evidence, io.getEvidence().isEmpty());
			LoadWarning warning = io.getLoadWarnings().get(io.getLoadWarnings().size() - 1);
			assertEquals(evidence, LoadWarning.DNE_EVIDENCE_NOT_USED, warning.getCode());
			assertEquals("[1, Age = " + evidence + "]", Arrays.toString(warning.getArguments()));
			assertEquals("Age", warning.getNodeName());
			assertEquals(10, warning.getLine());
			calculate(network);
		}
		load(diagram("evidence = positive;\n", "evidence = (0.5, 0.1);\n"));
		assertEquals("[Test]", names(io.getEvidence().getNodes()));
		assertEquals("a decision has no likelihoods", 2, io.getLoadWarnings().size());
		assertEquals("UnBBayes cannot use this evidence of the file: Treat = (0.5, 0.1). It is not a state of the node, the number"
				+ " of a state (counted from 0), a measured value in one of its ranges, or a likelihood for each state, so the answers do not"
				+ " count it. Saving the file does not write it.",
				io.getLoadWarnings().get(1).getMessage());
		assertEquals("O UnBBayes não pode usar esta evidência do arquivo: Treat = (0.5, 0.1). Ela não é um estado do nó, o número de um"
				+ " estado (contado a partir de 0), um valor medido em uma das suas faixas nem uma verossimilhança para cada estado, então as"
				+ " respostas não a levam em conta. Salvar o arquivo não a grava.", io.getLoadWarnings().get(1).getMessage(new Locale("pt", "BR")));
	}

	/** The number of a constant is its value. */
	@Test
	public void aConstant() throws Exception {
		load(node("Price", "kind = CONSTANT;\ndiscrete = FALSE;\nchance = DETERMIN;\nevidence = 25;\nvalue = 25;\n") + SICK);
		assertTrue(io.getEvidence().isEmpty());
		assertEquals("[]", io.getLoadWarnings().toString());
	}

	/** The titles take the place of the names after the evidence is read. */
	@Test
	public void namesAndTitles() throws Exception {
		ProbabilisticNetwork network = load(node("A", CHANCE + "evidence = b;\nstates = (a, b);\nstatetitles = (\"First\", \"Second\");\n"
				+ "parents = ();\nprobs = (0.5, 0.5);\n"));
		assertEquals("Second", network.getNode("A").getStateAt(io.getEvidence().getState(network.getNode("A"))));
	}

	/** The reader enters nothing, and says so; only one who enters it says that. */
	@Test
	public void theReaderEntersNothing() throws Exception {
		ProbabilisticNetwork network = load(diagram("evidence = positive;\n", ""));
		assertFalse(((TreeVariable) network.getNode("Test")).hasEvidence());
		assertEquals("[dne.evidence.leftOut]", codes(io.getLoadWarnings()));
		List<LoadWarning> entered = FileEvidence.whenEntered(io.getLoadWarnings());
		assertEquals("[dne.evidence.entered]", codes(entered));
		assertEquals(io.getLoadWarnings().get(0).getLine(), entered.get(0).getLine());
		assertEquals("The file has evidence for node Test. UnBBayes enters it when the network is compiled for the first time, so the answers"
				+ " count it. Saving the file does not write it.", entered.get(0).getMessage());
		assertEquals("O arquivo tem evidência para o nó Test. O UnBBayes a insere quando a rede é compilada pela primeira vez, então as"
				+ " respostas a levam em conta. Salvar o arquivo não a grava.", entered.get(0).getMessage(new Locale("pt", "BR")));
		load(SICK);
		assertTrue("the next file has none", io.getEvidence().isEmpty());
	}

	/** It follows a node with a new name; not one with other states, and not one that is gone. */
	@Test
	public void anEditedNetwork() throws Exception {
		ProbabilisticNetwork network = load(diagram("evidence = positive;\n", "evidence = treat;\n"));
		Node test = network.getNode("Test");
		test.setName("Result");
		assertTrue(io.getEvidence().fits(test, network));
		network.getNode("Treat").setStateAt("cure", 0);
		new JunctionTreeAlgorithm(network).run();
		assertEquals("[Treat]", names(io.getEvidence().enter(network)));
		assertTrue(((TreeVariable) test).hasEvidence());
		network.removeNode(test);
		assertFalse(io.getEvidence().fits(test, network));
	}

	@Test
	public void aFileThatEndsInTheEvidence() throws Exception {
		try {
			load(node("A", CHANCE + "states = (a, b);\nevidence = a"), "");
			fail("opened");
		} catch (LoadException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("the file ends"));
		}
	}

	private ProbabilisticNetwork load(String nodes) throws Exception {
		return load(nodes, "};\n");
	}

	private ProbabilisticNetwork load(String nodes, String end) throws Exception {
		File file = tempFile(".dne");
		String text = network(nodes);
		Files.write(file.toPath(), (end.isEmpty() ? text.substring(0, text.indexOf("evidence = a") + 12) : text)
				.getBytes(StandardCharsets.ISO_8859_1));
		return (ProbabilisticNetwork) io.load(file);
	}

	private static String node(String name, String lines) {
		return "node " + name + " {\n" + lines + "};\n";
	}

	private static String names(List<Node> nodes) {
		return nodes.stream().map(Node::getName).collect(Collectors.toList()).toString();
	}

	private static String codes(List<LoadWarning> warnings) {
		return warnings.stream().map(LoadWarning::getCode).collect(Collectors.toList()).toString();
	}

	private void calculate(ProbabilisticNetwork network) throws Exception {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		assertEquals(Collections.<Node>emptyList(), io.getEvidence().enter(network));
		algorithm.propagate();
	}

	/** For a decision, the values are its expected utilities. */
	private static float[] answer(ProbabilisticNetwork network, String name) {
		Node node = network.getNode(name);
		float[] is = new float[node.getStatesSize()];
		for (int i = 0; i < is.length; i++) {
			is[i] = ((TreeVariable) node).getMarginalAt(i);
		}
		return is;
	}
}
