package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * Checks the tutorial on a number in the network window and its Portuguese version (#3600): Temperature gets the distribution that the
 * page shows as text, each number of the tables in section 8 is calculated again, and the exact values beside it are calculated without
 * the engine. The steps in the window are done by tools/docs-screenshots/NumericNodesTutorial.java, which also paints the pictures.
 */
public class NumericTutorialPageTest {

	private static final int STEPS = 32;

	private final ProbabilisticNetwork network = new ProbabilisticNetwork("machine");
	private ProbabilisticNode faulty;
	private ProbabilisticNode load;
	private ProbabilisticNode temperature;
	private ProbabilisticNode alarm;

	private ProbabilisticNode add(String name, List<String> states, Node... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		states.forEach(node::appendState);
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		for (Node parent : parents) {
			network.addEdge(new Edge(parent, node));
		}
		return node;
	}

	private ProbabilisticNode number(String name, NumericType type, String text, ParentTypes above, Node... parents) throws Exception {
		ProbabilisticNode node = add(name, Collections.singletonList("not calculated yet"), parents);
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, above), Collections.<Double>emptyList(), STEPS));
		return node;
	}

	/** The text of Temperature's distribution, from the code block that starts with "case {". */
	private static String distribution(TutorialPage page) {
		StringBuilder text = new StringBuilder();
		for (String line : page.lines()) {
			if (line.startsWith("case {") || text.length() > 0) {
				if (line.startsWith("```")) {
					return text.toString();
				}
				text.append(line).append('\n');
			}
		}
		throw new AssertionError(page + " has no distribution");
	}

	private void machine(TutorialPage page, String faultyName, String yes, String no, String loadName) throws Exception {
		List<String> states = Arrays.asList(yes, no);
		ParentTypes nothing = ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap());
		faulty = add(faultyName, states);
		faulty.getProbabilityFunction().setValue(0, 0.1f);
		faulty.getProbabilityFunction().setValue(1, 0.9f);
		NumericType power = NumericType.real(0, 100);
		load = number(loadName, power, "truncate(normal(60, 15), 0, 100)", nothing);
		NumericType degrees = NumericType.real(0, 200);
		temperature = number("Temperature", degrees, distribution(page), ParentTypes.of(Collections.singletonMap(loadName, power),
				Collections.singletonMap(faultyName, states)), faulty, load);
		alarm = add("Alarm", Arrays.asList("on", "off"), temperature);
		alarm.setNumericPart(NumericPart.discrete(NumericParser.discrete("case { Temperature < 90 -> categorical([0, 1]); else -> categorical([1, 0]) }",
				Arrays.asList("on", "off"), ParentTypes.of(Collections.singletonMap("Temperature", degrees),
						Collections.<String, List<String>>emptyMap()))));
		NumericTables.compute(network);
	}

	private NumericEvidence ask(boolean isAlarmOn, Map<ProbabilisticNode, NumericFinding> observed) throws Exception {
		NumericEvidence question = NumericEvidence.of(network, observed);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(question.getNetwork());
		algorithm.run();
		question.enter();
		if (isAlarmOn) {
			((ProbabilisticNode) question.copyOf(alarm)).addFinding(0);
		}
		algorithm.propagate();
		question.check(algorithm);
		return question;
	}

	private static String close(NumericEvidence question, Node node) {
		return question.precision(node).isExact() ? "" : "\u2248 ";
	}

	private static String chance(NumericEvidence question, Node node, Locale locale) {
		return close(question, node) + percent(question.beliefs(node)[0], locale);
	}

	private static String percent(double chance, Locale locale) {
		return String.format(locale, "%.2f", 100 * chance).replaceFirst("[.,]?0+$", "") + " %";
	}

	private static String average(NumericEvidence question, ProbabilisticNode node, String unit, Locale locale) {
		return close(question, node) + String.format(locale, "%.1f", question.summary(node).average()) + unit;
	}

	private static String nineOfTen(NumericEvidence question, ProbabilisticNode node, String to) {
		NumericSummary.End[] ends = question.summary(node).between(0.9);
		return close(question, node) + Math.round(ends[0].getValue()) + to + Math.round(ends[1].getValue()) + " \u00b0C";
	}

	private void assertTable(TutorialPage page, String column, String to, Locale locale) throws Exception {
		Map<ProbabilisticNode, NumericFinding> nothing = Collections.emptyMap();
		NumericEvidence before = ask(false, nothing);
		NumericEvidence after = ask(true, nothing);
		List<List<String>> expected = new ArrayList<List<String>>();
		expected.add(Arrays.asList(chance(before, faulty, locale), chance(after, faulty, locale)));
		expected.add(Arrays.asList(average(before, load, " kW", locale), average(after, load, " kW", locale)));
		expected.add(Arrays.asList(average(before, temperature, " \u00b0C", locale), average(after, temperature, " \u00b0C", locale)));
		expected.add(Arrays.asList(nineOfTen(before, temperature, to), nineOfTen(after, temperature, to)));
		expected.add(Arrays.asList(chance(before, alarm, locale), chance(after, alarm, locale)));
		assertRows(expected, page, column);
	}

	/** The second table: 88 °C, and then 60 kW too. */
	private void assertObserved(TutorialPage page, String column, Locale locale) throws Exception {
		Map<ProbabilisticNode, NumericFinding> observed = new HashMap<ProbabilisticNode, NumericFinding>();
		observed.put(temperature, NumericFinding.value(88));
		NumericEvidence hot = ask(false, observed);
		observed.put(load, NumericFinding.value(60));
		NumericEvidence both = ask(false, observed);
		List<List<String>> expected = new ArrayList<List<String>>();
		expected.add(Arrays.asList(chance(hot, faulty, locale), chance(both, faulty, locale)));
		expected.add(Arrays.asList(average(hot, load, " kW", locale), "60 kW"));
		assertRows(expected, page, column);

		double fault = 0.1 * density(88, 95, 10);
		double none = 0.9 * density(88, 70, 5);
		assertEquals("by hand", percent(fault / (fault + none), locale), chance(both, faulty, locale));
		String text = String.join(" ", page.lines());
		for (String each : Arrays.asList(String.format(locale, "%.6f", fault * 10), String.format(locale, "%.7f", fault),
				String.format(locale, "%.8f", none / 0.9), String.format(locale, "%.8f", none))) {
			assertTrue(page + " must say " + each, text.contains(" " + each));
		}
	}

	private static void assertRows(List<List<String>> expected, TutorialPage page, String column) {
		List<List<String>> found = new ArrayList<List<String>>();
		for (List<String> row : page.tableWithColumn(column).rows()) {
			found.add(row.subList(1, row.size()));
		}
		assertEquals(page.path(), expected, found);
	}

	private static double density(double x, double mean, double sd) {
		double z = (x - mean) / sd;
		return Math.exp(-z * z / 2) / (sd * Math.sqrt(2 * Math.PI));
	}

	/** How often a normal value from 0 to 200 is 90 or more, by the midpoint rule. */
	private static double from90(double mean, double sd) {
		double width = 0.02;
		double all = 0;
		double above = 0;
		for (double x = width / 2; x < 200; x += width) {
			double here = density(x, mean, sd);
			all += here;
			above += x > 90 ? here : 0;
		}
		return above / all;
	}

	/** @return how often the alarm is on, and how often the machine is faulty then */
	private static double[] exactly() {
		double width = 0.1;
		double all = 0;
		double above = 0;
		for (double kw = width / 2; kw < 100; kw += width) {
			double here = density(kw, 60, 15);
			all += here;
			above += here * from90(40 + 0.5 * kw, 5);
		}
		double ifFaulty = 0.1 * from90(95, 10);
		double on = ifFaulty + 0.9 * above / all;
		return new double[] { on, ifFaulty / on };
	}

	private static void assertExactValues(TutorialPage page, Locale locale) throws IOException {
		String text = String.join(" ", page.lines());
		for (double each : exactly()) {
			assertTrue(page + " must say " + percent(each, locale), text.contains(" " + percent(each, locale)));
		}
	}

	@Test
	public void theEnglishPage() throws Exception {
		TutorialPage page = TutorialPage.read("docs/tutorials/numeric-nodes.md");
		machine(page, "Faulty", "yes", "no", "Load");
		assertTable(page, "The alarm is on", " to ", Locale.ENGLISH);
		assertObserved(page, "Temperature is 88 \u00b0C", Locale.ENGLISH);
		assertExactValues(page, Locale.ENGLISH);
	}

	@Test
	public void thePortuguesePage() throws Exception {
		Locale portuguese = new Locale("pt", "BR");
		TutorialPage page = TutorialPage.read("docs/pt/nos-numericos-na-janela.md");
		machine(page, "Defeito", "sim", "n\u00e3o", "Carga");
		assertTable(page, "O alarme est\u00e1 ligado", " a ", portuguese);
		assertObserved(page, "A temperatura \u00e9 88 \u00b0C", portuguese);
		assertExactValues(page, portuguese);
	}
}
