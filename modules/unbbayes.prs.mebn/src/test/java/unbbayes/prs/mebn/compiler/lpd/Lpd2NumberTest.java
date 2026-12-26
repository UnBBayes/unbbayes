package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.exception.MEBNException;

/**
 * Scripts of numbers, and of nodes that read numbers (#2595, part B): which forms are accepted, and what is said about the others. The rules are the
 * core's; the tests hold which of them MEBN passes on, when, and where in the text.
 */
public class Lpd2NumberTest extends ScriptTestModel {

	private static final String BINS = "lpd2 bins { 0..18: 0.2, 18..65: 0.6, 65..inf: 0.2 }";

	/** Heat has no limits, Room has limits, Count is whole, and Age has bins. Alarm reads all of them, and Out and Whole are numbers that do. */
	@Before
	public void numbers() throws Exception {
		ResidentNode[] parents = { number("Heat", "Real", "st"), number("Room", "Real[-50..150]", "st"), number("Count", "Int[0..10]", "st"),
				number("Age", "Int[0..inf]", "st"), number("Weight", "Real[0..inf]", "st") };
		mebn.getDomainResidentNode("Age").setTableFunction(BINS);
		mebn.getDomainResidentNode("Weight").setTableFunction("lpd2 case { any { st2 : A(st2) } -> bins { 0..60: 0.5, 60..inf: 0.5 };"
				+ " else -> bins { 0..60: 0.1, 60..inf: 0.9 } }");
		for (ResidentNode child : new ResidentNode[] { node("Alarm", null, "s"), number("Out", "Real", "s"), number("Limited", "Real[-50..150]", "s"),
				number("Positive", "Real[0..inf]", "s"), number("Whole", "Int[0..100]", "s") }) {
			for (ResidentNode parent : parents) {
				mfrag.addEdge(new Edge(parent, child));
			}
			mfrag.addEdge(new Edge(mebn.getDomainResidentNode("A"), child));
		}
	}

	private ResidentNode number(String name, String type, String... arguments) throws Exception {
		ResidentNode node = new ResidentNode(name, mfrag);
		mfrag.addResidentNode(node);
		for (String argument : arguments) {
			node.addArgument(variables.get(argument), true);
		}
		node.setNumber(new NodeNumber(NumericType.parse(type)));
		return node;
	}

	private String errors(String node, String script) {
		StringBuilder out = new StringBuilder();
		for (LpdDiagnostic error : Lpd2Checker.check("lpd2 " + script, mebn.getDomainResidentNode(node)).getErrors()) {
			out.append(out.length() == 0 ? "" : "\n").append(error.getMessage());
		}
		return out.toString();
	}

	private void accepts(String node, String... scripts) {
		for (String script : scripts) {
			assertEquals(node + ": " + script, "", errors(node, script));
		}
	}

	private void says(String message, String node, String script) {
		assertEquals(node + ": " + script, message, errors(node, script));
	}

	// ---- what is accepted

	@Test
	public void acceptsTheFormsOfANumber() {
		accepts("Out", "normal(20, 5)", "normal(mean: 20, sd: 5)", "uniform(0, 1)", "truncate(normal(mean: 30, sd: 4), -50, 150)",
				"truncate(normal(30, 4), -inf, 150)", "truncate(normal(30, 4), 0, inf)", "truncate(uniform(0, 5), 1, 2)",
				"bins { -inf..0: 0.25, 0..30: 0.5, 30..inf: 0.25 }", "let m = 2 * 3; let sd = m / 2; normal(m, sd)",
				"case { any { st : A(st) } -> normal(30, 4); else -> normal(22, 5) }",
				"case { any { st : A(st) } -> bins { 0..30: 0.7, 30..60: 0.3 }; else -> bins { 0..30: 0.1, 30..60: 0.9 } }");
		accepts("Limited", "truncate(normal(30, 4), -50, 150)", "uniform(-50, 150)", "bins { -50..0: 0.5, 0..150: 0.5 }");
		accepts("Positive", "truncate(normal(30, 4), 0, inf)");
		accepts("Whole", "uniform(0, 100)", "bins { 0..50: 0.5, 50..100: 0.5 }");
	}

	@Test
	public void acceptsValuesOfOtherNumbersAlsoOverASet() {
		for (String set : new String[] { "sum", "mean", "min", "max" }) {
			accepts("Out", "normal(mean: " + set + " { st : Heat(st) }, sd: 2)", "normal(mean: " + set + " { st where A(st) : 0.5 * Room(st) + 1 }, sd: 2)");
			accepts("Limited", "truncate(normal(mean: " + set + " { st : Heat(st) }, sd: 2), -50, 150)");
			accepts("Alarm", "case { " + set + " { st : Heat(st) } > 30 -> true; else -> false }", "bernoulli(logistic(" + set + " { st : Heat(st) }))",
					"{ true: logistic(" + set + " { st : Heat(st) }), rest }");
		}
	}

	@Test
	public void acceptsComparisonsWithANumber() {
		accepts("Alarm", "case { any { st : Heat(st) > 30 } -> true; else -> false }", "case { all { st : 30 >= Heat(st) } -> true; else -> false }",
				"case { count { st : Room(st) > 30 } >= 2 -> { true: 0.9, false: 0.1 }; else -> false }",
				"case { any { st where A(st) : not (Heat(st) < 10 or Heat(st) > 30) } -> true; else -> false }",
				"case { any { st : Count(st) = 3 } -> true; else -> false }", "let limit = 30; case { any { st : Heat(st) > limit } -> true; else -> false }",
				"case { any { st : Heat(st) > Room(st) } -> true; else -> false }");
	}

	/** Its value isn't known, but the side of an edge is. Weight has the same bins in both of its distributions. */
	@Test
	public void acceptsAnEdgeOfTheBins() {
		accepts("Alarm", "case { any { st : Age(st) >= 65 } -> true; else -> false }", "case { any { st : Age(st) < 18 } -> true; else -> false }",
				"case { any { st : Age(st) > 64 } -> true; else -> false }", "case { max { st : Age(st) } >= 65 -> true; else -> false }",
				"case { any { st : Weight(st) > 60 } -> true; else -> false }");
	}

	/** A value that isn't known yet can make the distribution wrong or right, so it isn't an error of the script. */
	@Test
	public void doesNotGuessValues() {
		accepts("Out", "normal(0, sd: max { st : Heat(st) })", "normal(0, sd: count { st } - 2)", "uniform(0, count { st })",
				"uniform(min { st : Heat(st) }, max { st : Heat(st) })", "normal(1 / (count { st } - 1), 1)",
				"bins { 0..30: 1 / count { st }, 30..60: 1 - 1 / count { st } }");
		accepts("Limited", "uniform(0, max { st : Heat(st) })", "truncate(normal(max { st : Heat(st) }, 1), 0, count { st })");
		accepts("Whole", "uniform(0, count { st })");
	}

	// ---- what is refused, whatever is observed

	@Test
	public void refusesALimitInsideABin() {
		says("Line 1, column 24: this comparison needs a limit at 66 in the bins of 'Age(st)', and there is none. Compare it with a limit of its bins,"
				+ " or add this one there.", "Alarm", "case { any { st : Age(st) > 65 } -> true; else -> false }");
		says("Line 1, column 24: this comparison needs a limit at 50 in the bins of 'Weight(st)', and there is none. Compare it with a limit of its bins,"
				+ " or add this one there.", "Out", "case { any { st : Weight(st) > 50 } -> normal(0, 1); else -> normal(1, 1) }");
	}

	@Test
	public void refusesTheValueOfANumberWithBins() {
		String message = "the value of 'Age(st)' can't be used here, because its bins only say how probable each range is. Compare it with a limit of its"
				+ " bins instead.";
		says("Line 1, column 31: " + message, "Out", "normal(mean: mean { st : Age(st) }, sd: 1)");
		says("Line 1, column 25: " + message, "Alarm", "case { mean { st : Age(st) } >= 65 -> true; else -> false }");
		says("Line 1, column 24: " + message, "Alarm", "case { any { st : Age(st) > Heat(st) } -> true; else -> false }");
		says("Line 1, column 23: " + message, "Out", "let m = max{st : Age(st)}; normal(m, 1)");
	}

	@Test
	public void refusesARealThatEqualsANumber() {
		String message = "Line 1, column 24: 'Heat(st)' is a real number, and it is exactly equal to another number with probability 0. Compare it with <, <=,"
				+ " > or >=.";
		says(message, "Alarm", "case { any { st : Heat(st) = 30 } -> true; else -> false }");
		says(message, "Alarm", "case { any { st : Heat(st) != 30 } -> true; else -> false }");
	}

	@Test
	public void refusesWhatLeavesTheRange() {
		says("Line 1, column 6: 'normal(30, 4)' can give a number outside Real[-50..150]. Write truncate(normal(30, 4), -50, 150).", "Limited",
				"normal(30, 4)");
		says("Line 1, column 6: 'normal(max { st : Heat(st) }, 4)' can give a number outside Real[0..inf]. Write truncate(normal(max { st : Heat(st) }, 4),"
				+ " 0, inf).", "Positive", "normal(max { st : Heat(st) }, 4)");
		says("Line 1, column 6: 'uniform(0, 200)' can give a number outside Real[-50..150].", "Limited", "uniform(0, 200)");
		says("Line 1, column 6: a bin is outside the range of 'Limited', which is Real[-50..150].", "Limited", "bins { 0..30: 0.5, 30..200: 0.5 }");
	}

	@Test
	public void refusesOtherDistributionsThatCoreRefuses() {
		says("Line 1, column 6: 'truncate(normal(1000, 1), 0, 1)' has almost no probability between its limits.", "Out", "truncate(normal(1000, 1), 0, 1)");
		says("Line 1, column 6: 'normal(30, 4)' gives real numbers, but 'Whole' is Int[0..100]. Use uniform with whole numbers or bins, or make the number a"
				+ " Real.", "Whole", "normal(30, 4)");
		says("Line 1, column 6: the bins of 'Out' don't fit together. A limit of one distribution can't be inside a bin of another, so give them all the same"
				+ " limits.", "Out", "case { any { st : A(st) } -> bins { 0..30: 0.7, 30..60: 0.3 }; else -> bins { 0..50: 1 } }");
		says("Line 1, column 6: 'max { st : 2 * Heat(st) }' fixes the value of 'Out', so it isn't a distribution. Write the formula in the nodes that use it,"
				+ " or write normal(mean: max { st : 2 * Heat(st) }, sd: 0.01).", "Out", "max { st : 2 * Heat(st) }");
	}

	/** They are found one by one, each at its own place. */
	@Test
	public void tellsAllErrors() {
		assertEquals(3, errors("Limited", "case { any { st : Age(st) > 65 } -> normal(1, 1); else -> normal(2, 1) }").split("\n").length);
		assertEquals("a condition in a set", 1,
				errors("Alarm", "case { max { st where Age(st) > 65 : 2 * Heat(st) } > 3 -> true; else -> false }").split("\n").length);
		assertEquals("a let used twice", 1, errors("Out", "let m = max { st : Age(st) }; normal(m, 1 + m)").split("\n").length);
	}

	// ---- where the number is

	/** The script and the bins of a number in another MFrag count as those in the same one. */
	@Test
	public void readsTheNumberOfAnotherMFrag() throws Exception {
		MFrag other = new MFrag("Other_MFrag", mebn);
		mebn.addDomainMFrag(other);
		OrdinaryVariable ship = new OrdinaryVariable("x", variables.get("st").getValueType(), other);
		other.addOrdinaryVariable(ship);
		ResidentNode far = new ResidentNode("Far", other);
		other.addResidentNode(far);
		far.setTypeOfStates(mebn.getDomainResidentNode("Alarm").getTypeOfStates());
		far.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
		far.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		InputNode input = new InputNode("Far_input", other);
		other.addInputNode(input);
		input.setInputInstanceOf(mebn.getDomainResidentNode("Age"));
		input.getResidentNodePointer().addOrdinaryVariable(ship, 0);
		other.addEdge(new Edge(input, far));
		accepts("Far", "case { any { x : Age(x) >= 65 } -> true; else -> false }");
		assertTrue(errors("Far", "case { any { x : Age(x) > 65 } -> true; else -> false }").contains("needs a limit at 66"));
		assertTrue(errors("Far", "bernoulli(logistic(max { x : Age(x) }))").contains("the value of 'Age(x)' can't be used"));
	}

	/** Over time, a number is its own parent. The bins are then those of the script that is being checked, not of the one the model has. */
	@Test
	public void aNumberCanReadItself() throws Exception {
		mfrag.addEdge(new Edge(mebn.getDomainResidentNode("Age"), mebn.getDomainResidentNode("Age")));
		accepts("Age", "case { any { st : Age(st) >= 50 } -> bins { 0..50: 0.1, 50..inf: 0.9 }; else -> bins { 0..50: 0.9, 50..inf: 0.1 } }",
				"uniform(0, 1 + max { st : Age(st) })");
		assertTrue(errors("Age", "case { any { st : Age(st) >= 65 } -> bins { 0..50: 0.1, 50..inf: 0.9 }; else -> bins { 0..50: 0.9, 50..inf: 0.1 } }")
				.contains("needs a limit at 65"));
	}

	/** With only the .owl file, a node is a number and its limits aren't known. So nothing is said about them, and nothing about states. */
	@Test
	public void aNumberWithoutItsTypeIsStillANumber() throws Exception {
		for (String name : new String[] { "Heat", "Limited" }) {
			mebn.getDomainResidentNode(name).setNumber(null);
			mebn.getDomainResidentNode(name).setNumberWithoutType(true);
		}
		accepts("Limited", "normal(30, 4)", "normal(mean { st : Heat(st) }, 4)");
		accepts("Alarm", "case { any { st : Heat(st) > 30 } -> true; else -> false }");
		String old = "if any st have ( Heat = true ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]";
		assertTrue(LpdChecker.check(old, mebn.getDomainResidentNode("Alarm"), Arrays.<String>asList()).get(0).getMessage().contains("only a script that starts"));
	}

	/** A model with a wrong script opens, so a parent can have one. Its own check says what is wrong, and that of its children goes on. */
	@Test
	public void aParentWithWrongBinsDoesNotStopTheCheckOfItsChildren() throws Exception {
		ResidentNode heat = mebn.getDomainResidentNode("Heat"), alarm = mebn.getDomainResidentNode("Alarm");
		for (String wrong : new String[] { "5..1: 1", "5..5: 1", "inf..1: 1", "1..5: 1, 9..3: 0" }) {
			heat.setTableFunction("lpd2 bins { " + wrong + " }");
			assertNotEquals(wrong, "", errors("Heat", "bins { " + wrong + " }"));
			for (String script : new String[] { "case { any { st : Heat(st) > 30 } -> true; else -> false }",
					"case { mean { st : Heat(st) } > 30 -> true; else -> false }" }) {
				errors("Alarm", script); // whatever it says, it doesn't throw
				assertEquals("a mistake of its own is still found", 1, Lpd2Checker.check("lpd2 " + script.replace("Heat", "Hat"), alarm).getErrors().size());
				LpdRename.places("lpd2 " + script, alarm, heat, "Warmth");
			}
			errors("Limited", "normal(mean { st : Heat(st) }, 4)");
		}
	}

	/** A copied node shares its number with the original, but not the script that it gets later. */
	@Test
	public void aCopyThatReadsItsOriginalIsCheckedAgainstTheBinsOfTheOriginal() throws Exception {
		ResidentNode age = mebn.getDomainResidentNode("Age"), copy = number("AgeCopy", "Int[0..inf]", "s");
		copy.setNumber(age.getNumber());
		mfrag.addEdge(new Edge(age, copy));
		String own = " -> bins { 0..40: 1, 40..inf: 0 }; else -> bins { 0..40: 0, 40..inf: 1 } }";
		accepts("AgeCopy", "case { any { st : Age(st) >= 65 } " + own);
		String message = errors("AgeCopy", "case { any { st : Age(st) >= 40 } " + own);
		assertTrue(message, message.contains("needs a limit at 40"));
	}

	@Test
	public void theTrialNetworkIsNotInTheMessage() throws Exception {
		for (String script : new String[] { "normal(sqrt(-1), 1)", "truncate(uniform(0, 5), 10, 20)" }) {
			String message = errors("Out", script);
			assertNotEquals(script, "", message);
			assertFalse(message, message.contains("#") || message.contains("This is for"));
		}
	}

	/** Its parser refuses a number before anything knows what Heat is. */
	@Test
	public void theOldLanguageSaysItForAScriptThatItCannotReadToo() throws Exception {
		stops("Line 1, column 18: 'Heat' stands for a number, and only a script that starts with lpd2 can use numbers.", mebn.getDomainResidentNode("Alarm"),
				"if any st have ( Heat = 30 ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]");
		stops("Line 1, column 1: 'Out' stands for a number, and only a script that starts with lpd2 can use numbers.", mebn.getDomainResidentNode("Out"),
				"normal(30, 4)");
	}

	/** With 70 in place of Age, 70 > 65 would be right, and the model would work with the finding and fail without it. */
	@Test
	public void aFindingDoesNotMakeAWrongScriptRight() throws Exception {
		String script = "case { any { st : Age(st) > 65 } -> true; else -> false }";
		ResidentNode age = mebn.getDomainResidentNode("Age"), alarm = mebn.getDomainResidentNode("Alarm");
		String before = errors("Alarm", script);
		assertTrue(before, before.contains("needs a limit at 66"));
		for (String ship : new String[] { "ST0", "ST1", "ST2", "ST3" }) {
			age.addRandomVariableFinding(new RandomVariableFinding(age,
					new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName(ship) },
					NumberEntity.of(70), mebn));
		}
		assertEquals(4, age.getRandomVariableFindingList().size());
		assertEquals(before, errors("Alarm", script));
		assertEquals("a question", before, Lpd2Compiler.check("lpd2 " + script, alarm).getErrors().get(0).getMessage());
		try {
			Compiler.getInstance(alarm).parse("lpd2 " + script);
			fail("the compiler took it");
		} catch (MEBNException e) {
			assertEquals(before, e.getMessage());
		}
	}

	// ---- until numbers are calculated

	@Test
	public void aQuestionStillStops() {
		for (String[] each : new String[][] { { "Alarm", "case { any { st : Heat(st) > 30 } -> true; else -> false }", "Heat" }, { "Out", "normal(0, 1)", "normal" },
				{ "Out", "bins { 0..1: 1 }", "bins" } }) {
			List<LpdDiagnostic> errors = Lpd2Compiler.check("lpd2 " + each[1], mebn.getDomainResidentNode(each[0])).getErrors();
			assertEquals(each[1], "'" + each[2] + "' doesn't work in this version yet.", errors.get(0).getMessage().replaceFirst("^.*?: ", ""));
		}
	}

	@Test
	public void theOldLanguageHasNoNumbers() throws Exception {
		String reads = "if any st have ( Heat = true ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]";
		String message = "Line 1, column 18: 'Heat' stands for a number, and only a script that starts with lpd2 can use numbers.";
		ResidentNode alarm = mebn.getDomainResidentNode("Alarm");
		assertEquals(message, LpdChecker.check(reads, alarm, Arrays.<String>asList()).get(0).getMessage());
		stops(message, alarm, reads);
		stops("Line 1, column 1: 'Out' stands for a number, and only a script that starts with lpd2 can use numbers.", mebn.getDomainResidentNode("Out"),
				"[ true = 1, false = 0 ]");
		Compiler.getInstance(alarm).parse("if any st have ( A = true ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]");
	}

	private static void stops(String message, ResidentNode node, String script) {
		try {
			Compiler.getInstance(node).parse(script);
		} catch (MEBNException e) {
			assertEquals(message, e.getMessage());
			return;
		}
		fail("it was accepted: " + script);
	}

	@Test
	public void saysItInPortuguese() {
		Locale.setDefault(new Locale("pt", "BR"));
		says("Linha 1, coluna 24: 'Heat(st)' é um número real, e a probabilidade de ser exatamente igual a outro número é 0. Compare com <, <=, > ou >=.",
				"Alarm", "case { any { st : Heat(st) = 30 } -> true; else -> false }");
	}
}
