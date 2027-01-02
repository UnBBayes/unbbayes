package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericModelException.Reason;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** What the user reads when a table can't be calculated (#4095), without a window: one test for each reason. */
public class NotCalculatedTest {

	private static final NumericType LOAD = NumericType.real(0, 100);
	private static final NumericType HEAT = NumericType.real(0, 200);
	private static final String USUAL = "truncate(normal(60, 15), 0, 100)";
	private static final String INTERVALS = "bins { 0..50: 0.3, 50..100: 0.7 }";
	private static final String ONLY_ENDS = "Load has only a probability for each interval, so Heat can only compare it with an end"
			+ " of an interval.";

	private Locale before;
	private Reason reason;

	@Before
	public void useEnglishNumbers() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restore() {
		Locale.setDefault(before);
	}

	@Test
	public void aNodeBelowUsesTheValue() {
		assertEquals("Heat uses the value of Load in a formula.\n" + ONLY_ENDS,
				refused(LOAD, INTERVALS, "truncate(normal(40 + 0.5 * Load, 5), 0, 200)"));
		assertEquals(Reason.VALUE_IN_BINS, reason);
	}

	@Test
	public void aNodeBelowHasALimitInsideAnInterval() {
		assertEquals("Heat needs a limit at 60.5 for Load, and that is inside an interval.\n" + ONLY_ENDS,
				refused(LOAD, INTERVALS, "case { Load >= 60.5 -> uniform(90, 100); else -> uniform(30, 40) }"));
		assertEquals(Reason.LIMIT_IN_BIN, reason);
	}

	@Test
	public void intervalsDontAddUp() {
		assertEquals("The probabilities of the intervals of Load must add up to 1.\nNow they add up to 1.2.",
				refused(LOAD, "bins { 0..50: 0.3, 50..100: 0.9 }", "uniform(0, 200)"));
		assertEquals(Reason.BINS_SUM, reason);
	}

	@Test
	public void anIntervalIsOutside() {
		assertEquals("An interval of Load goes below its lowest or above its highest value.\n"
				+ "Change the interval, or the lowest or the highest value.",
				refused(LOAD, "bins { 0..50: 0.3, 50..500: 0.7 }", "uniform(0, 200)"));
		assertEquals(Reason.BINS_OUTSIDE, reason);
	}

	@Test
	public void theNumberIsFarFromItsEnds() {
		String way = "\nCheck the average, and the lowest and the highest value.";
		assertEquals("Load would almost never be between 0 and 100." + way,
				refused(LOAD, "truncate(normal(5000, 5), 0, 100)", "uniform(0, 200)"));
		assertEquals(Reason.FAR_AWAY, reason);
		assertEquals("Load would almost never be above 0." + way, refused(NumericType.real(0, Double.POSITIVE_INFINITY),
				"truncate(normal(-5000, 5), 0, inf)", "uniform(0, 200)"));
		assertEquals("Load would almost never be below 100." + way, refused(NumericType.real(Double.NEGATIVE_INFINITY, 100),
				"truncate(normal(5000, 5), -inf, 100)", "uniform(0, 200)"));
	}

	/** The window says why, as the action does (#3852). */
	@Test
	public void aRangeIsTooWideToCalculate() {
		assertEquals("A uniform range of Heat is too wide to calculate with.\nUse a narrower range.",
				refused(LOAD, USUAL, "uniform(-1.7e308, 1.7e308)"));
		assertEquals(Reason.TOO_WIDE, reason);
	}

	@Test
	public void aFormulaMakesTheDeviationNegative() {
		String text = refused(LOAD, USUAL, "truncate(normal(40, Load - 60), 0, 200)");
		assertEquals("The standard deviation of Heat must always be above 0.", text.split("\n")[0]);
		assertEquals(text, true, text.split("\n")[1].matches("It can be -\\d\\d?(\\.\\d)? here\\."));
		assertEquals(Reason.DEVIATION, reason);
	}

	@Test
	public void aFormulaAloneGivesOneValue() {
		assertEquals("A formula alone gives Heat only one value.\n"
				+ "For values around it, write for example normal(0.5 * Load, 0.01).", refused(LOAD, USUAL, "0.5 * Load"));
		assertEquals(Reason.ONE_VALUE, reason);
	}

	/** A whole number can't be normal, so the advice names what its text can be, and that gives a table. */
	@Test
	public void aFormulaAloneGivesOneWholeValue() {
		NumericType whole = NumericType.whole(0, 200);
		assertEquals("A formula alone gives Heat only one value.\n"
				+ "For values around it, write uniform with the lowest and the highest value that it can have.",
				refused(LOAD, USUAL, whole, "2 * Load"));
		assertEquals(Reason.ONE_VALUE, reason);
		assertEquals("the advice works", null, textFor(NumericType.whole(0, 100), "uniform(0, 100)", NumericType.whole(0, 210),
				"uniform(2 * Load, 2 * Load + 10)"));
	}

	/** A rounded number would contradict the sentence around it: "must add up to 1. Now they add up to 1." */
	@Test
	public void numbersAreAsTyped() {
		String[][] sums = { { "0.3333", "0.6666", "0.9999" }, { "0.3", "0.701", "1.001" }, { "0.3", "0.7049", "1.0049" },
				{ "0.1", "0.90001", "1.00001" }, { "0.1", "0.2", "0.3" } };
		for (String[] sum : sums) {
			assertEquals("The probabilities of the intervals of Load must add up to 1.\nNow they add up to " + sum[2] + ".",
					refused(LOAD, "bins { 0..50: " + sum[0] + ", 50..100: " + sum[1] + " }", "uniform(0, 200)"));
		}
		String case37 = "case { Load >= 37.25 -> uniform(90, 100); else -> uniform(30, 40) }";
		assertEquals("Heat needs a limit at 37.25 for Load, and that is inside an interval.",
				refused(LOAD, INTERVALS, case37).split("\n")[0]);
		NumericType high = NumericType.real(0, 2000);
		String intervals = "bins { 0..1000: 0.3, 1000..2000: 0.7 }";
		assertEquals("Heat needs a limit at 1000.4 for Load, and that is inside an interval.",
				refused(high, intervals, case37.replace("37.25", "1000.4")).split("\n")[0]);
		assertEquals("Heat needs a limit at 1013.25 for Load, and that is inside an interval.",
				refused(high, intervals, case37.replace("37.25", "1013.25")).split("\n")[0]);
		assertEquals("Load would almost never be between 35.25 and 42.75.", refused(NumericType.real(35.25, 42.75),
				"truncate(normal(5000, 5), 35.25, 42.75)", "uniform(0, 200)").split("\n")[0]);
	}

	/** Rare reasons still say only which table it is. */
	@Test
	public void anotherReasonNamesTheNode() {
		assertEquals("With this change, the table of Heat couldn't be calculated.",
				refused(LOAD, USUAL, "truncate(normal(sqrt(Load - 60), 5), 0, 200)"));
		assertEquals(null, reason);
	}

	/** Every reason has its words in Portuguese too, with the same names and numbers in them. */
	@Test
	public void portugueseSaysTheSame() {
		GuiResources_pt texts = new GuiResources_pt();
		assertEquals("Heat usa o valor de Load em uma fórmula.",
				MessageFormat.format(texts.getString("notCalculated.VALUE_IN_BINS"), "Heat", "Load"));
		Set<Reason> all = EnumSet.allOf(Reason.class);
		for (Reason each : all) {
			String key = "notCalculated." + each;
			assertEquals(key, places(new GuiResources().getString(key)), places(texts.getString(key)));
		}
	}

	private static String places(String text) {
		return Arrays.toString(text.chars().filter(Character::isDigit).sorted().toArray());
	}

	/** @return what the user reads for these distributions of <i>Load</i> and of <i>Heat</i> below it */
	private String refused(NumericType type, String load, String heat) {
		return refused(type, load, HEAT, heat);
	}

	private String refused(NumericType type, String load, NumericType heatType, String heat) {
		String text = textFor(type, load, heatType, heat);
		assertNotNull("not refused", text);
		return text;
	}

	/** @return what the user reads, or null if the tables could be calculated */
	private String textFor(NumericType type, String load, NumericType heatType, String heat) {
		ProbabilisticNetwork network = new ProbabilisticNetwork("numbers");
		ProbabilisticNode above = number(network, "Load", type, load, Collections.<String, NumericType>emptyMap());
		ProbabilisticNode below = add(network, "Heat");
		try {
			network.addEdge(new Edge(above, below));
		} catch (Exception e) {
			throw new AssertionError(e);
		}
		Map<String, NumericType> types = new HashMap<String, NumericType>();
		types.put("Load", type);
		setPart(below, heatType, heat, types);
		try {
			NumericTables.compute(network);
		} catch (NumericModelException e) {
			reason = e.getReason();
			return NotCalculated.text(e, network.getNodes());
		}
		return null;
	}

	private static ProbabilisticNode number(ProbabilisticNetwork network, String name, NumericType type, String text,
			Map<String, NumericType> parents) {
		ProbabilisticNode node = add(network, name);
		setPart(node, type, text, parents);
		return node;
	}

	private static ProbabilisticNode add(ProbabilisticNetwork network, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("a");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	private static void setPart(ProbabilisticNode node, NumericType type, String text, Map<String, NumericType> parents) {
		ParentTypes types = ParentTypes.of(parents, Collections.<String, List<String>>emptyMap());
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types), Collections.<Double>emptyList(), 8));
	}
}
