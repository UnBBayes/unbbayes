package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.resources.Resources;
import unbbayes.prs.mebn.compiler.resources.Resources_pt;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/** The translation of old scripts to LPD 2 (#3164): its text, its warnings, and that both scripts give the same table. */
public class Lpd2TranslatorTest extends ScriptTestModel {

	private static final String[][] NETWORKS = { { "A(ST1)", "A(ST2)", "B(ST1)", "B(ST2)" }, { "A(ST1)", "B(ST1)", "Alert(ST0)" },
			{ "A(ST1)", "A(ST2)", "B(ST1)" }, { "At(ST1)", "At(ST2)", "A(ST2)", "B(ST2)" }, { "Near(ST1, ST2)", "A(ST1)", "A(ST2)", "B(ST1)" },
			{ "Location(ST0)", "Alert(ST0)", "At(ST1)", "A(ST1)", "B(ST1)" }, {} };

	private Lpd2Translator.Result translate(String script) {
		return Lpd2Translator.translate(script, danger());
	}

	private ResidentNode danger() {
		return mebn.getDomainResidentNode("Danger");
	}

	private static List<String> codes(Lpd2Translator.Result result) {
		List<String> out = new ArrayList<String>();
		for (LpdDiagnostic warning : result.getWarnings()) {
			out.add(warning.getCode().name());
		}
		return out;
	}

	/** Checks the text, the warnings' codes and, in each network, the table. */
	private void check(String old, String expected, String... warnings) throws Exception {
		Lpd2Translator.Result result = translate(old);
		assertNull(old + ": " + result.getReason(), result.getReason());
		assertEquals("lpd2\n" + expected + "\n", result.getScript());
		assertEquals(old, Arrays.asList(warnings), codes(result));
		assertTrue(result.getScript(), Lpd2Compiler.check(result.getScript(), danger()).getErrors().isEmpty());
		for (String[] parents : NETWORKS) {
			if (codes(result).contains("CAN_CHANGE")) {
				continue; // where a parent has no instance the table is another, on purpose
			}
			sameTable(old, result.getScript(), parents);
		}
	}

	private void sameTable(String old, String translated, String... parents) throws Exception {
		SSBNNode child = child("Danger", old, parents);
		double[] expected;
		try {
			expected = fill(child);
		} catch (NullPointerException e) {
			return; // the old compiler fails on some conditions that compare a parent with a parent and with a state
		}
		assertArrayEquals(old + "\n" + translated + Arrays.toString(parents), expected, fill(child("Danger", translated, parents)), 1e-6);
	}

	private void refused(String script, String part) {
		Lpd2Translator.Result result = translate(script);
		assertNull(result.getScript());
		assertTrue(result.getReason().getMessage(), result.getReason().getMessage().contains(part));
	}

	// ---- one case for each row of the design page's table

	@Test
	public void anyAndRows() throws Exception {
		check("if any st have ( A = true & B = false ) [ Low = .2, Medium = .3, High = .5 ] else [ High = 1 ]",
				"case {\n  any { st : A(st) and B(st) = false } -> { Low: .2, Medium: .3, High: .5 };\n  else -> High\n}");
	}

	@Test
	public void allIsFalseOverNothing() throws Exception {
		check("if all st have ( A = true ) [ Low = 1 ] else [ High = 1 ]",
				"case {\n  any { st : A(st) } and all { st : A(st) } -> Low;\n  else -> High\n}");
	}

	@Test
	public void aParentCountsIfOneOfItsVariablesDoes() throws Exception {
		check("if any st have ( Near = true ) [ Low = 1 ] else [ High = 1 ]",
				"case {\n  any { st, st2 : Near(st, st2) } -> Low;\n  else -> High\n}");
	}

	@Test
	public void aNameThatMatchesNoParentMakesOnlyItsComparisonFalse() throws Exception {
		check("if any st have ( A = true & ~ Watched = true ) [ Low = 1 ] else [ High = 1 ]",
				"case {\n  any { st : A(st) and not false } -> Low;\n  else -> High\n}", "CAN_CHANGE", "UNMATCHED_PARENT");
		check("if any st have ( A = true & Watched = true ) [ Low = 1 ] else [ High = 1 ]",
				"case {\n  any { st : A(st) and false } -> Low;\n  else -> High\n}", "UNMATCHED_PARENT");
	}

	@Test
	public void cardinality() throws Exception {
		check("if any st have ( A = true ) [ Low = CARDINALITY(st) / 10, High = 1 - CARDINALITY(st) / 10 ] else [ High = 1 ]",
				"case {\n  any { st : A(st) } ->\n    let n = count { st : A(st) };\n    { Low: n / 10, High: 1 - n / 10 };\n  else -> High\n}");
		check("if any st have ( A = true ) [ if any st have ( B = true ) [ Low = CARDINALITY(st) / 10 ] else [ Low = CARDINALITY(st) / 20 ] ]"
				+ " else [ Low = CARDINALITY(st) ]",
				"case {\n  any { st : A(st) } ->\n    let n = count { st : A(st) };\n    case {\n"
						+ "      any { st : B(st) } ->\n        let n = count { st : B(st) };\n        normalize { Low: n / 10, rest };\n"
						+ "      else -> normalize { Low: n / 20, rest }\n    };\n  else -> { Low: 0, rest }\n}");
		check("if any s have ( Alert = true ) [ Low = CARDINALITY(s) / 2, High = CARDINALITY(s) / 2 ] else [ High = 1 ]",
				"case {\n  Alert(s) -> { Low: 1 / 2, High: 1 / 2 };\n  else -> High\n}");
	}

	@Test
	public void theNumberOfParents() throws Exception {
		check("[ Low = CARDINALITY() / 10, High = 1 - CARDINALITY() / 10 ]", "{ Low: parent_count / 10, High: 1 - parent_count / 10 }");
	}

	@Test
	public void undeclaredStatesAndNormalizing() throws Exception {
		check("[ Low = .4 ]", "{ Low: .4, rest }");
		check("[ Low = .8, High = .8 ]", "normalize { Low: .8, High: .8 }");
		check("[ Low = 1, Medium = 1, High = 2 ]", "normalize { Low: 1, Medium: 1, High: 2 }");
		check("[ Low = UNIFORM(), Medium = UNIFORM(), High = UNIFORM() ]", "{ rest }");
		check("[ Low = UNIFORM(), High = 1 - UNIFORM() ]", "{ Low: 1 / 3, High: 1 - 1 / 3 }");
		check("[ Low = 0 * CARDINALITY() ]", "{ Low: 0 * parent_count, rest }");
	}

	@Test
	public void aStateUsesAnothersValue() throws Exception {
		check("[ Low = MIN(.1 * CARDINALITY(); .9), High = (1 - Low) * .8, Medium = (1 - Low) * .2 ]",
				"let p_Low = min(.1 * parent_count, .9);\n{ Low: p_Low, High: (1 - p_Low) * .8, Medium: (1 - p_Low) * .2 }");
	}

	/** A variable is known in the nested ifs; one with a name that LPD 2 gives another meaning gets a number, and so does one set twice. */
	@Test
	public void variables() throws Exception {
		check("if any st have ( A = true ) [ x = .1, st = .2, x = x + .1, if any st have ( B = true ) [ Low = x, High = 1 - x ] else [ Low = st ] ]"
				+ " else [ x = .5, Low = x, High = x ]",
				"case {\n  any { st : A(st) } ->\n    let x = .1;\n    let st3 = .2;\n    let x2 = x + .1;\n    case {\n"
						+ "      any { st : B(st) } -> { Low: x2, High: 1 - x2 };\n      else -> { Low: st3, rest }\n    };\n"
						+ "  else ->\n    let x = .5;\n    { Low: x, High: x }\n}");
	}

	// ---- rare shapes

	@Test
	public void namesOnBothSides() throws Exception {
		check("if any s.st have ( Location = At ) [ Low = 1 ] else [ High = 1 ]",
				"case {\n  any { st : Location(s) = At(st) } -> Low;\n  else -> High\n}");
	}

	@Test
	public void keywordsAndStatesInAnyCase() throws Exception {
		check("IF ANY st HAVE ( A = true ) [ low = 1 ] ELSE [ HIGH = 1 ]", "case {\n  any { st : A(st) } -> Low;\n  else -> High\n}");
	}

	// ---- the warning that a script can change

	@Test
	public void whatCanChange() throws Exception {
		String rest = " ) [ Low = 1 ] else [ High = 1 ]";
		for (String can : new String[] { "if any st have ( ~ A = true", "if any st have ( A = true | B = true", "if any s have ( ~ Alert = true",
				"if all st have ( A = true & ( B = true | At = L2 )", "if any st.p have ( A = true | A = false & Watched = true" }) {
			assertEquals(can, Arrays.asList("CAN_CHANGE"), codes(translate(can + rest)));
		}
		for (String cannot : new String[] { "if any st have ( A = true", "if all st have ( At = L2 | At = L3", "if any st have ( A = true & B = true" }) {
			assertEquals(cannot, new ArrayList<String>(), codes(translate(cannot + rest)));
		}
		Lpd2Translator.Result result = translate("if any st have ( A = true | B = true" + rest);
		assertEquals("Line 1, column 4: this condition can give a different answer in LPD 2 when a parent that it names is not in the network: A(st), B(st).",
				result.getWarnings().get(0).getMessage());
		sameTable("if any st have ( A = true | B = true" + rest, result.getScript(), NETWORKS[0]);
	}

	// ---- what stays

	@Test
	public void refusals() throws Exception {
		refused("lpd2\nLow", "already in LPD 2");
		refused("  ", "no script");
		refused(null, "no script");
		refused("[ Low = .5, Low = .5 ]", "'Low' gets a probability twice");
		refused("[ Low = .5 ", "']'");
		refused("[ Low = .1, Medium = .1, High = .1 ]", "has an error");
		refused("if any st have ( At = L9 ) [ Low = 1 ] else [ High = 1 ]", "L9");
		refused("[ Low = SOMETHING(1) ]", "function of a plug-in");
		refused("[ x = \"a\", Low = 1 ]", "text in quotes");
	}

	/** The number of entities can change, so no script may keep today's. */
	@Test
	public void uniformOverEntities() throws Exception {
		ResidentNode next = mebn.getDomainResidentNode("Next");
		for (String script : new String[] { "[ x = UNIFORM(), if any st have ( A = true ) [ L2 = x ] else [ L3 = x ] ]", "[ x = UNIFORM(), L2 = x, L3 = 1 - x ]",
				"[ L2 = UNIFORM(), L3 = 1 - UNIFORM() ]", "[ L2 = MAX(UNIFORM(); .5), L3 = .5 ]" }) {
			Lpd2Translator.Result result = Lpd2Translator.translate(script, next);
			assertNull(script + ": " + result.getScript(), result.getScript());
			assertTrue(result.getReason().getMessage(), result.getReason().getMessage().contains("here \"UNIFORM\" is 1 divided by"));
		}
		assertEquals("lpd2\n{ rest }", Lpd2Translator.translate("[ L2 = UNIFORM(), L3 = UNIFORM() ]", next).getScript().trim());
	}

	/** Each text of the translator with its values, in both languages: a lost quote would lose a value or an apostrophe. */
	@Test
	public void texts() {
		int texts = 0;
		for (Object[][] contents : new Object[][][] { new Resources().getContents(), new Resources_pt().getContents() }) {
			for (Object[] each : contents) {
				if (((String) each[0]).startsWith("Translate")) {
					String text = (String) each[1];
					String shown = MessageFormat.format(text, "<0>", "<1>", "<2>", "<3>");
					for (int i = 0; i < 4; i++) {
						assertEquals(shown, text.contains("{" + i + "}"), shown.contains("<" + i + ">"));
					}
					assertEquals(shown, each[0].equals("TranslateUniform"), shown.contains("\"{ rest }\""));
					texts++;
				}
			}
		}
		assertEquals(26, texts);
	}

	/** Random scripts give the same table, unless the translation says that they can change. */
	@Test
	public void randomScripts() throws Exception {
		Random random = new Random(3164);
		int compared = 0;
		for (int i = 0; i < 600; i++) {
			String old = cases(random, 0);
			Lpd2Translator.Result result = translate(old);
			assertNull(old + ": " + result.getReason(), result.getReason());
			if (!codes(result).contains("CAN_CHANGE")) {
				sameTable(old, result.getScript(), NETWORKS[random.nextInt(NETWORKS.length)]);
				compared++;
			}
			sameTable(old, result.getScript(), "Alert(ST0)", "Location(ST0)", "A(ST1)", "B(ST1)", "At(ST1)", "Near(ST1, ST2)", "Watched(L2)");
		}
		assertTrue("compared in networks without some parents: " + compared, compared > 150);
	}

	private static <T> T one(Random random, List<T> of) {
		return of.get(random.nextInt(of.size()));
	}

	private static String cases(Random random, int depth) {
		String set = one(random, Arrays.asList("st", "s", "st.st2", "s.st", "p", "st.p", "st2"));
		return "if " + one(random, Arrays.asList("any ", "all ")) + set + " have ( " + condition(random, 0) + " ) [ " + inside(random, depth) + " ] else [ "
				+ inside(random, depth) + " ]";
	}

	private static String inside(Random random, int depth) {
		if (depth < 2 && random.nextInt(4) == 0) {
			return cases(random, depth + 1);
		}
		String count = one(random, Arrays.asList("CARDINALITY(st)", "CARDINALITY(s.st)", "CARDINALITY()", "CARDINALITY(st2)", "2"));
		return one(random, Arrays.asList("Low = 1", "Low = .3, High = .2", "Low = " + count + " / 100, High = .5", "x = " + count
				+ " / 100, Low = x, Medium = .3, High = .7 - x", "Medium = MIN(.1 * " + count + "; .4), High = (1 - Medium) / 2", "Low = .9, High = .9"));
	}

	private static String condition(Random random, int depth) {
		if (depth < 2 && random.nextInt(3) == 0) {
			return "( " + condition(random, depth + 1) + one(random, Arrays.asList(" & ", " | ")) + condition(random, depth + 1) + " )";
		}
		return one(random, Arrays.asList("", "", "", "~ ")) + one(random, Arrays.asList("A = true", "B = false", "A(st) = B(st)", "Alert = true",
				"At = L2", "Location = At", "Near = true", "Near(st,st2) = false", "Watched = true", "At = Location", "B = true"));
	}

	// ---- the formatter keeps comments

	@Test
	public void formattingKeepsTheComments() {
		String formatted = "// what it is for\nlpd2\n// the ships\nlet n = count { st : A(st) }; // all of them\ncase { // first\n  // two or more\n"
				+ "  n >= 2 -> Low;\n  // the others\n  else -> { Low: .2, rest } // the end\n}\n// after it\n";
		assertEquals(formatted, Lpd2Formatter.format(formatted));
		assertEquals("lpd2\n// a\n{ Low: .2, High: .8 } // b // c\n",
				Lpd2Formatter.format("lpd2 {\r\n  // a\r\n  Low: (.2), // b\r\n High: .8 } // c"));
		assertEquals("lpd2\nLow\n", Lpd2Formatter.format("lpd2 Low"));
	}
}
