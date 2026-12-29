package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.id.DecisionNode;

/**
 * Checks the guide page on numeric nodes and its Portuguese version (#3600): the table of exact and approximate answers is
 * calculated again, its exact values without the engine, and each message that the page quotes is caused here. The program of the
 * tutorial is run by tools/plugin-check/run-api-tutorials.sh.
 */
public class NumericNodesPageTest {

	private static final String ENGLISH = "docs/user-guide/numeric-nodes.md";
	private static final String PORTUGUESE = "docs/pt/nos-numericos.md";
	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final int[] STEPS = { 4, 32, 128 };

	private ProbabilisticNetwork network = new ProbabilisticNetwork("page");

	private <T extends Node> T add(T node, String name, List<String> states, Node... parents) throws Exception {
		node.setName(name);
		states.forEach(node::appendState);
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
		}
		network.addNode(node);
		for (Node parent : parents) {
			network.addEdge(new Edge(parent, node));
		}
		return node;
	}

	/** The numbers and the nodes with states among the parents, for the parser. */
	private static ParentTypes types(ProbabilisticNode... parents) {
		Map<String, NumericType> numbers = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (ProbabilisticNode parent : parents) {
			if (parent.getNumericPart() == null) {
				states.put(parent.getName(), YES_NO);
			} else {
				numbers.put(parent.getName(), parent.getNumericPart().getType());
			}
		}
		return ParentTypes.of(numbers, states);
	}

	private ProbabilisticNode number(String name, String type, String text, int steps, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, Arrays.asList("not calculated yet"), parents);
		NumericType parsed = NumericType.parse(type);
		node.setNumericPart(NumericPart.numeric(parsed, NumericParser.numeric(text, parsed, types(parents)),
				Collections.<Double>emptyList(), steps));
		return node;
	}

	private ProbabilisticNode yesNo(String name, String text, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, YES_NO, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		return node;
	}

	private ProbabilisticNode faulty;
	private ProbabilisticNode temperature;
	private ProbabilisticNode alarm;
	private ProbabilisticNode smoke;

	/** The oven of the page and of the tutorial. */
	private void oven(int steps) throws Exception {
		network = new ProbabilisticNetwork("oven");
		faulty = add(new ProbabilisticNode(), "Faulty", YES_NO);
		faulty.getProbabilityFunction().setValue(0, 0.05f);
		faulty.getProbabilityFunction().setValue(1, 0.95f);
		temperature = number("Temperature", "Real", "case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }", steps, faulty);
		alarm = yesNo("Alarm", "case { Temperature >= 80 -> true; else -> false }", temperature);
		smoke = yesNo("Smoke", "bernoulli(logistic(0.2 * Temperature - 18))", temperature);
		NumericTables.compute(network);
	}

	/** @return the question, answered; seen is a node that was seen to be true, or null */
	private NumericEvidence ask(Map<ProbabilisticNode, NumericFinding> numbers, ProbabilisticNode seen) throws Exception {
		NumericEvidence question = NumericEvidence.of(network, numbers);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(question.getNetwork());
		algorithm.run();
		question.enter();
		if (seen != null) {
			((ProbabilisticNode) question.copyOf(seen)).addFinding(0);
		}
		algorithm.propagate();
		question.check(algorithm);
		return question;
	}

	private static double density(double x, double mean, double sd) {
		double z = (x - mean) / sd;
		return Math.exp(-z * z / 2) / (sd * Math.sqrt(2 * Math.PI));
	}

	/** The probability of a finding whose chance at each temperature is given, by the midpoint rule from 0 to 200. */
	private static double integral(DoubleUnaryOperator chance, double mean, double sd) {
		double width = 0.001;
		double sum = 0;
		for (double x = width / 2; x < 200; x += width) {
			sum += chance.applyAsDouble(x) * density(x, mean, sd) * width;
		}
		return sum;
	}

	/** Bayes' rule for a faulty oven. */
	private static double posterior(double ifFaulty, double ifNot) {
		return 0.05 * ifFaulty / (0.05 * ifFaulty + 0.95 * ifNot);
	}

	private static double exactly(DoubleUnaryOperator chance) {
		return posterior(integral(chance, 85, 10), integral(chance, 60, 5));
	}

	@Test
	public void theTableOfExactAndApproximateAnswers() throws Exception {
		double[] exact = { exactly(x -> x >= 80 ? 1 : 0), posterior(density(75, 85, 10), density(75, 60, 5)),
				exactly(x -> 1 / (1 + Math.exp(18 - 0.2 * x))) };
		String[][] cells = new String[3][STEPS.length + 1];
		boolean[] isExact = new boolean[3];
		for (int i = 0; i < STEPS.length; i++) {
			oven(STEPS[i]);
			Map<ProbabilisticNode, NumericFinding> nothing = Collections.emptyMap();
			NumericEvidence[] questions = { ask(nothing, alarm),
					ask(Collections.singletonMap(temperature, NumericFinding.value(75)), null), ask(nothing, smoke) };
			for (int row = 0; row < questions.length; row++) {
				cells[row][i] = percent(questions[row].beliefs(faulty)[0]);
				isExact[row] = questions[row].precision(faulty).isExact();
			}
		}
		for (int row = 0; row < exact.length; row++) {
			cells[row][STEPS.length] = percent(exact[row]);
		}
		assertRows(ENGLISH, cells, isExact, "exact", "approximate");
		assertRows(PORTUGUESE, cells, isExact, "exata", "aproximada");
	}

	private static String percent(double probability) {
		return String.format(Locale.ROOT, "%.2f %%", 100 * probability);
	}

	private static void assertRows(String path, String[][] cells, boolean[] isExact, String exact, String approximate)
			throws IOException {
		List<String> expected = new ArrayList<String>();
		for (int row = 0; row < cells.length; row++) {
			expected.add("| " + (isExact[row] ? exact : approximate) + " | " + String.join(" | ", cells[row]) + " |");
		}
		List<String> found = new ArrayList<String>();
		for (String line : TutorialPage.read(path).lines()) {
			if (line.startsWith("|") && line.endsWith(" % |")) {
				found.add(line.substring(line.indexOf('|', 1)).replaceAll("(\\d),(\\d)", "$1.$2"));
			}
		}
		assertEquals(path, expected, found);
	}

	private interface Step {
		void run() throws Exception;
	}

	/** Both pages must quote the message; where the page shortens it, only its start. */
	private static void assertQuoted(Step step, int length) throws Exception {
		String message = null;
		try {
			step.run();
		} catch (NumericModelException e) {
			message = e.getMessage();
		}
		if (message == null) {
			fail("it wasn't refused");
		}
		String quote = length == 0 ? "`" + message + "`" : "`" + message.substring(0, length) + " …`";
		for (String path : new String[] { ENGLISH, PORTUGUESE }) {
			assertTrue(path + " must quote " + quote, String.join("\n", TutorialPage.read(path).lines()).contains(quote));
		}
	}

	@Test
	public void theMessagesThatThePageQuotes() throws Exception {
		assertQuoted(() -> {
			number("Temperature", "Real[0..200]", "normal(85, 10)", 32);
			NumericTables.compute(network);
		}, 0);
		network = new ProbabilisticNetwork("fixed");
		assertQuoted(() -> {
			number("X", "Real", "2 * W", 32, number("W", "Real", "normal(0, 1)", 32));
			NumericTables.compute(network);
		}, "X: The value 2 * W is fixed by the parents, so it has no density.".length());
		network = new ProbabilisticNetwork("decision");
		assertQuoted(() -> {
			add(new DecisionNode(), "Stop", YES_NO, number("Temperature", "Real", "normal(85, 10)", 32));
			NumericTables.compute(network);
		}, 0);
		network = new ProbabilisticNetwork("bins");
		assertQuoted(() -> {
			yesNo("Old", "case { Age >= 40 -> true; else -> false }",
					number("Age", "Real", "bins { 0..30: 0.5, 30..60: 0.5 }", 32));
			NumericTables.compute(network);
		}, 0);
		network = new ProbabilisticNetwork("large"); // with a normal Sum, choosing its steps before the refusal takes a minute
		assertQuoted(() -> {
			number("Sum", "Real", "uniform(A + B + C, A + B + C + 1)", 64, number("A", "Real", "normal(0, 1)", 64),
					number("B", "Real", "normal(0, 1)", 64), number("C", "Real", "normal(0, 1)", 64));
			NumericTables.compute(network);
		}, "Sum: its table would have 16,777,216 cells: 64 (Sum) x 64 (A) x 64 (B) x 64 (C).".length());
		network = new ProbabilisticNetwork("outside");
		ProbabilisticNode node = number("Temperature", "Real[0..200]", "truncate(normal(85, 10), 0, 200)", 32);
		NumericTables.compute(network);
		assertQuoted(() -> NumericEvidence.of(network, Collections.singletonMap(node, NumericFinding.value(250))), 0);
	}
}
