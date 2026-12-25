package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;

import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.LineCurves.Curve;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** What the picture beside the lines shows (#2804). */
public class LineCurvesTest {

	private static final NumericType KW = NumericType.real(0, 100).withUnit("kW");
	private static final List<Parent> PARENTS = Arrays.asList(Parent.withStates("Type", null, Arrays.asList("press", "drill")),
			Parent.number("Load", null, KW));

	private static CaseLines lines(String type, String text) {
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		states.put("Type", PARENTS.get(0).getStates());
		NumericType numbers = NumericType.parse(type);
		return CaseLines.from(NumericPart.numeric(numbers, NumericParser.numeric(text, numbers,
				ParentTypes.of(Collections.singletonMap("Load", KW), states)), Collections.<Double>emptyList(), 8), PARENTS, Locale.ENGLISH);
	}

	private static LineCurves curves(String type, String text) {
		return LineCurves.of(lines(type, text), name -> 60);
	}

	@Test
	public void aFormulaIsCalculatedAtTheAverage() {
		LineCurves curves = curves("Real[0..200]", "case { Type = press -> truncate(normal(95, 10), 0, 200); "
				+ "else -> truncate(normal(40 + 0.5 * Load, 5), 0, 200) }");
		assertEquals(2, curves.getCurves().size());
		assertEquals(95, curves.getCurves().get(0).getAverage(), 1e-6);
		assertEquals(70, curves.getCurves().get(1).getAverage(), 1e-6);
		assertEquals("{Load=60.0}", curves.getValues().toString());
		assertEquals("0.1 % is below 54.5", 50, curves.getLow(), 0);
		assertEquals("0.1 % is above 125.9", 130, curves.getHigh(), 0);
		assertFalse(curves.isEverything());
		double[][] points = curves.getPoints(curves.getCurves().get(1), 100);
		assertEquals("the highest one fills the picture", 1, Arrays.stream(points[1]).max().getAsDouble(), 1e-9);
		points = curves.getPoints(curves.getCurves().get(0), 100);
		assertEquals("twice as wide, half as high", 0.5, Arrays.stream(points[1]).max().getAsDouble(), 1e-3);
	}

	@Test
	public void aLineWithAConditionOnTheNumberHasAValueThatFits() {
		LineCurves curves = curves("Real", "case { Load < 50 -> normal(Load, 5); else -> normal(2 * Load, 5) }");
		Curve below = curves.getCurves().get(0);
		assertEquals("{Load=50.0}", below.getOtherValues().toString());
		assertEquals(50, below.getAverage(), 1e-9);
		assertEquals(120, curves.getCurves().get(1).getAverage(), 1e-9);
		assertEquals(Collections.emptyMap(), curves.getCurves().get(1).getOtherValues());
	}

	@Test
	public void onlyLinesThatAreUsedAndHaveValues() {
		LineCurves curves = curves("Real", "case { Type = press -> normal(1, 1); Type = press -> normal(2, 1); "
				+ "Type = drill -> normal(3, Load - 80); else -> normal(4, 1) }");
		assertEquals("one isn't used, one has a standard deviation of -20, the last one isn't used", 1, curves.getCurves().size());
		assertEquals(0, curves.getCurves().get(0).getLine());
		StringBuilder many = new StringBuilder("case { ");
		for (int i = 1; i < 7; i++) {
			many.append("Load < ").append(10 * i).append(" -> normal(").append(i).append(", 1); ");
		}
		assertEquals(LineCurves.MOST, curves("Real", many + "else -> normal(9, 1) }").getCurves().size());
		assertNull("nothing to see", LineCurves.of(lines("Real", "normal(1, 1)").with(Field.SECOND, "x"), name -> 60));
	}

	@Test
	public void aUniformGoesStraightUpAndDown() {
		LineCurves curves = curves("Real[0..10]", "uniform(2, 4)");
		double[][] points = curves.getPoints(curves.getCurves().get(0), 7);
		for (int i = 0; i < points[0].length; i++) {
			assertEquals("at " + points[0][i], points[0][i] >= 2 && points[0][i] <= 4 ? 1 : 0, points[1][i], 1e-9);
		}
		curves = curves("Real[0..10]", "uniform(0, 10)");
		assertTrue(curves.isEverything());
		assertEquals("[1.0, 1.0]", Arrays.toString(new double[] { curves.getPoints(curves.getCurves().get(0), 7)[1][0], 1 }));
	}

	/** Load is around 60, and Temperature follows it, before anything is compiled. */
	@Test
	public void theAverageComesFromTheTablesAbove() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("averages");
		ProbabilisticNode load = number(net, "Load", KW, "truncate(normal(60, 15), 0, 100)", null);
		ProbabilisticNode heat = number(net, "Heat", NumericType.REAL, "normal(40 + 0.5 * Load, 5)", load);
		ProbabilisticNode count = number(net, "Count", NumericType.parse("Int[0..5]"), "uniform(0, 5)", null);
		NumericTables.compute(net);
		assertEquals(60, PriorAverages.of(load), 0);
		assertEquals(70, PriorAverages.of(heat), 1);
		assertEquals("a whole number", Math.rint(PriorAverages.of(count)), PriorAverages.of(count), 0);
	}

	private static ProbabilisticNode number(ProbabilisticNetwork net, String name, NumericType type, String text, ProbabilisticNode parent)
			throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("a");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		if (parent != null) {
			net.addEdge(new Edge(parent, node));
		}
		ParentTypes above = ParentTypes.of(Collections.singletonMap("Load", KW), Collections.<String, List<String>>emptyMap());
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, above), Collections.<Double>emptyList(), 32));
		return node;
	}
}
