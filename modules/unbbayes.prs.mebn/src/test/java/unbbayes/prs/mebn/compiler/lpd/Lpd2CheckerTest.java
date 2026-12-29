package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.Parent;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.ValueType;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;

/** LPD 2's checker (#3163): a test for each rule of the design, with the place, the code and the fix of each error. */
public class Lpd2CheckerTest {

	private static final ValueType SHIP = ValueType.entity("Starship", "ST0", "ST1");
	private static final ValueType TIME = ValueType.entity("TimeStep", "T0");
	private static final ValueType BOOLEAN = ValueType.states("false", "true", "absurd");
	private static final Map<String, ValueType> VARIABLES = variables("s", SHIP, "t", TIME, "st", SHIP, "tPrev", TIME);

	private Locale locale;

	/** The messages are checked in English. */
	@Before
	public void english() {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	// ---- helpers

	private static Map<String, ValueType> variables(Object... namesAndTypes) {
		Map<String, ValueType> out = new LinkedHashMap<String, ValueType>();
		for (int i = 0; i < namesAndTypes.length; i += 2) {
			out.put((String) namesAndTypes[i], (ValueType) namesAndTypes[i + 1]);
		}
		return out;
	}

	/** A node N(s, t) with parents of every sort. */
	private static Lpd2Model model(ValueType type) {
		List<Parent> parents = Arrays.asList(new Parent("Harm", BOOLEAN, Arrays.asList("st", "t")),
				new Parent("Species", ValueType.states("Klingon", "Friend", "1"), Arrays.asList("st")),
				new Parent("Class", ValueType.states("Cruiser", "Frigate"), Arrays.asList("st")),
				new Parent("Species2", ValueType.states("Klingon", "Romulan"), Arrays.asList("s")),
				new Parent("Subject", SHIP, Arrays.asList("t")), new Parent("Load", ValueType.NUMBER, Arrays.asList("s")),
				new Parent("Alert", BOOLEAN, Arrays.asList("s")), new Parent("sqrt", ValueType.NUMBER, Arrays.asList("s")));
		return new Lpd2Model("N", type, Arrays.asList("s", "t"), VARIABLES, Arrays.asList(SHIP, TIME), parents);
	}

	private static final Lpd2Model STATES = model(ValueType.states("Low", "Medium", "High"));
	private static final Lpd2Model YES_NO = model(BOOLEAN);
	private static final Lpd2Model NUMBER = model(ValueType.NUMBER);

	private static Lpd2Checker.Result check(Lpd2Model model, boolean determined, String body) {
		return Lpd2Checker.check("lpd2 " + body, model, determined);
	}

	private static void fine(Lpd2Model model, String... bodies) {
		for (String body : bodies) {
			Lpd2Checker.Result result = check(model, false, body);
			assertEquals(body, Collections.emptyList(), result.getErrors());
			assertNotNull(result.getScript());
		}
	}

	/** Checks the errors, each written "CODE the text it is about", and that every fix removes its error. */
	private static List<LpdDiagnostic> errors(Lpd2Model model, boolean determined, String body, String... expected) {
		String script = "lpd2 " + body;
		Lpd2Checker.Result result = Lpd2Checker.check(script, model, determined);
		List<String> found = new ArrayList<String>();
		for (LpdDiagnostic error : result.getErrors()) {
			found.add(error.getCode() + " " + script.substring(error.getStart(), error.getEnd()));
			assertFalse("unfilled: " + error, error.getMessage().matches(".*\\{\\d\\}.*"));
			if (error.getFix() != null) {
				String fixed = script.substring(0, error.getStart()) + error.getFix() + script.substring(error.getEnd());
				for (LpdDiagnostic left : Lpd2Checker.check(fixed, model, determined).getErrors()) {
					assertFalse(fixed + "\n" + left, left.getStart() == error.getStart() && left.getCode() == error.getCode());
				}
			}
		}
		assertEquals(body + "\n" + result.getErrors(), Arrays.asList(expected), found);
		assertNull(result.getScript());
		return result.getErrors();
	}

	private static LpdDiagnostic error(String body, String expected) {
		return errors(STATES, false, body, expected).get(0);
	}

	private static String when(String condition) {
		return "case { " + condition + " -> Low; else -> High }";
	}

	private static LpdDiagnostic condition(String condition, String expected) {
		return error(when(condition), expected);
	}

	// ---- names

	@Test
	public void whatIsRight() {
		for (String condition : new String[] { "any { st : Harm(st, t) }", "Species(s) = Klingon", "Klingon != Species(s)", "Alert(s) = absurd",
				"Harm(s, t) and not Alert(s)", "any { st where st != s : Species(st) = Friend }", "any { x in Starship : Harm(x, t) }",
				"all { st, tPrev : Harm(st, tPrev) }", "any { st } and all { st : Harm(st, t) }", "count { st : Harm(st, t) } >= 2",
				"count { st } < parent_count", "mean { st : Load(st) } + 1 > Load(s)", "Species(s) = Species2(s)", "Subject(t) = s",
				"Subject(t) = ST0", "any { st : st = ST1 }", "mode { st : Species(st) } = Klingon", "Species(s) = `1`", "true",
				"max(Load(s), 1) > abs(-Load(s))", "Alert(s) = Harm(s, t)" }) {
			fine(STATES, when(condition));
		}
		fine(STATES, "Low", "{ Low: 1 }", "{ Low: .2, rest }", "let n = count { st : Harm(st, t) }; let p = min(.9, .1 * n); { Low: p, High: 1 - p }",
				"normalize { Low: 3, High: Load(s) }", "categorical([.2, .3, .5])", "categorical(softmax([Load(s), 1, 0]))",
				"noisy_max { leak: { Low: 1 }, for st : Harm(st, t) -> { High: .3, rest } }", "let s = 1; { Low: s }");
		fine(YES_NO, "bernoulli(.3)", "bernoulli(p: logistic(Load(s) * 2))", "false", "{ true: .02, false: .98 }",
				"noisy_or { leak: 0.001, for st where Alert(st) : Harm(st, t) -> 0.30, Alert(s) -> .1 }");
		fine(NUMBER, "normal(mean: Load(s), sd: 1)", "truncate(normal(85, 10), 0, 200)", "uniform(high: 3, low: 1)", "bins { -inf..0: .5, 0..inf: .5 }");
	}

	@Test
	public void unknownNames() {
		assertEquals("Line 1, column 13: 'harm' is not a parent of 'N' or a function. Did you mean 'Harm'?",
				condition("harm(s, t)", "UNKNOWN_PARENT harm").getMessage());
		assertTrue(condition("Zone(s) = a", "UNKNOWN_PARENT Zone").getMessage().contains("The parents are: Harm(st, t), Species(st)"));
		condition("Foo(1) > 2", "UNKNOWN_FUNCTION Foo");
		assertEquals("Line 1, column 13: 'Zone' is not a parent of 'N' or a variable of its MFrag.", condition("Zone = a", "UNKNOWN_PARENT Zone")
				.getMessage());
		assertEquals("Klingon", condition("Species(s) = klingon", "UNKNOWN_STATE klingon").getFix());
		assertEquals("Line 1, column 26: 'Vulcan' is not a value of 'Species(s)'. Its values are: Klingon, Friend, 1.",
				condition("Species(s) = Vulcan", "UNKNOWN_STATE Vulcan").getMessage());
		Lpd2Checker.Result later = check(STATES, false, when("Subject(t) = ST9"));
		assertEquals("the entity can come later", Collections.emptyList(), later.getErrors());
		assertEquals(LpdDiagnostic.Code.MISSING_ENTITY, later.getWarnings().get(0).getCode());
		assertEquals("Low", error("{ low: 1 }", "UNKNOWN_STATE low").getFix());
		assertEquals("Line 1, column 6: 'Loww' is not a state of 'N'. Its values are: Low, Medium, High.", error("Loww", "UNKNOWN_STATE Loww")
				.getMessage());
		assertEquals("n", error("let n = .5; { Low: N, rest }", "UNDECLARED_VALUE N").getFix());
		error("let a = b; let b = 1; { Low: a, rest }", "UNDECLARED_VALUE b");
		assertEquals("Starship", condition("any { x in starship : Harm(x, t) }", "UNKNOWN_TYPE starship").getFix());
		assertTrue(condition("any { x : Alert(x) }", "UNKNOWN_VARIABLE x").getMessage().contains("A new variable needs its type: x in Type."));
	}

	/** The mistake that authors make most: the arguments of a parent. */
	@Test
	public void wrongInstanceNames() {
		assertEquals("Line 1, column 18: there is no variable 'ship' here. This parent is written Harm(st, t).",
				condition("Harm(ship, t)", "UNKNOWN_VARIABLE ship").getMessage());
		assertEquals("Line 1, column 18: 'st' can stand for several entities here. Use it in a set that starts with it: any { st : … }.",
				condition("Harm(st, t)", "UNBOUND_VARIABLE st").getMessage());
		assertEquals("Line 1, column 18: 'ST1' is an entity, and the arguments of a parent are variables. To ask about one entity, compare a "
				+ "variable with it in a set: any { x where x = ST1 : … }.", condition("Harm(ST1, t)", "UNKNOWN_VARIABLE ST1").getMessage());
		assertEquals("t", condition("Harm(s, T)", "UNKNOWN_VARIABLE T").getFix());
		assertEquals("Line 1, column 13: 'Harm(t, s)' does not have the arguments of this parent. Write Harm(st, t).",
				condition("Harm(t, s)", "WRONG_ARGUMENTS Harm(t, s)").getMessage());
		condition("Harm(s)", "WRONG_ARGUMENTS Harm(s)");
		condition("Load(1) > 2", "WRONG_ARGUMENTS Load(1)");
		assertEquals("Alert(s)", condition("Alert = true", "WRONG_ARGUMENTS Alert").getFix());
		condition("st = ST1", "UNBOUND_VARIABLE st");
		condition("any { st : Harm(st, t) } and Species(st) = Friend", "UNBOUND_VARIABLE st");
		errors(STATES, false, "let n = 1; " + when("Alert(n)"), "UNKNOWN_VARIABLE n");
	}

	/** The node's own arguments have one value each, so in the place of one of them another one is another instance, which is no parent. */
	@Test
	public void swappedArguments() throws Exception {
		Map<String, ValueType> variables = variables("x", SHIP, "y", SHIP, "z", SHIP);
		Lpd2Model near = new Lpd2Model("N", ValueType.states("Low", "High"), Arrays.asList("x", "y"), variables, Arrays.asList(SHIP),
				Arrays.asList(new Parent("Near", BOOLEAN, Arrays.asList("x", "y")), new Parent("Far", BOOLEAN, Arrays.asList("x", "z")),
						new Parent("Both", BOOLEAN, Arrays.asList("x", "y")), new Parent("Both", BOOLEAN, Arrays.asList("y", "x")),
						new Parent("Self", BOOLEAN, Arrays.asList("x", "x"))));
		assertEquals("Line 1, column 13: 'Near(y, x)' does not have the arguments of this parent. Write Near(x, y).",
				errors(near, false, when("Near(y, x)"), "WRONG_ARGUMENTS Near(y, x)").get(0).getMessage());
		errors(near, false, when("Near(x, x)"), "WRONG_ARGUMENTS Near(x, x)");
		errors(near, false, when("Far(y, x)"), "WRONG_ARGUMENTS Far(y, x)");
		errors(near, false, when("any { y : Near(y, x) }"), "WRONG_ARGUMENTS Near(y, x)");
		errors(near, false, when("Self(x, y)"), "WRONG_ARGUMENTS Self(x, y)");
		fine(near, when("Near(x, y)"), when("Far(x, y)"), when("Both(y, x) and Both(x, y)"), when("Self(x, x)"),
				when("any { z : Near(z, y) }"), when("any { y : Near(x, y) }"), when("any { x, y : Near(y, x) }"));

		ResidentNode related = UbfIO.getInstance().loadMebn(new File("examples/mebn/LahoreBombing/LahoreBombing.ubf"))
				.getDomainResidentNode("SNRelated");
		String script = "lpd2 case { SNRival(%s) -> " + related.getPossibleValueList().get(0).getName() + "; else -> "
				+ related.getPossibleValueList().get(1).getName() + " }";
		assertEquals(Collections.emptyList(), Lpd2Checker.check(String.format(script, "agt1, agt2"), related).getErrors());
		assertEquals(Code.WRONG_ARGUMENTS, Lpd2Checker.check(String.format(script, "agt2, agt1"), related).getErrors().get(0).getCode());
	}

	@Test
	public void theMessageSaysWhereAVariableBelongs() {
		assertEquals("Line 1, column 30: 's' is the value that a \"let\" defines, and the arguments of a parent are variables. Give the \"let\" "
				+ "another name.", errors(STATES, false, "let s = 1; " + when("Alert(s)"), "UNKNOWN_VARIABLE s").get(0).getMessage());
		assertTrue(errors(YES_NO, false, "noisy_or { leak: 0, Alert(st) -> .5 }", "UNBOUND_VARIABLE st").get(0).getMessage()
				.endsWith("Declare it at the start of this cause: for st : …"));
	}

	@Test
	public void sameNameTwice() {
		error("{ Low: .5, Low: .5 }", "DUPLICATE_NAME Low");
		error("{ Low: .5, rest, rest }", "DUPLICATE_NAME rest");
		error("let a = 1; let a = 1; { Low: a }", "DUPLICATE_NAME let a = 1;");
		condition("any { st, st : Alert(st) }", "DUPLICATE_NAME st");
	}

	// ---- types

	@Test
	public void differentTypesCannotBeCompared() {
		assertEquals("Line 1, column 13: 'Species(s)' is one of the states Klingon, Friend, 1, but 'Class(s)' is one of the states Cruiser, "
				+ "Frigate, so they can't be compared.", condition("Species(s) = Class(s)", "WRONG_TYPE Species(s) = Class(s)").getMessage());
		condition("Species(s) = 2", "WRONG_TYPE Species(s) = 2");
		assertEquals("`1`", condition("Species(s) = 1", "WRONG_TYPE 1").getFix());
		condition("s = t", "WRONG_TYPE s = t");
		condition("Subject(t) = t", "WRONG_TYPE Subject(t) = t");
		condition("Load(s) = s", "WRONG_TYPE Load(s) = s");
		assertEquals("Line 1, column 13: '<' compares numbers, and each side here is one of the states Klingon, Friend, 1. Use \"=\" or \"!=\".",
				condition("Species(s) < Klingon", "WRONG_TYPE Species(s) < Klingon").getMessage());
	}

	@Test
	public void aNumberIsNeeded() {
		assertEquals("Line 1, column 13: a number is needed here, but 's' is an entity of the type Starship.",
				error("{ Low: s, rest }", "NOT_A_NUMBER s").getMessage());
		error("{ Low: 1 - Alert(s), rest }", "NOT_A_NUMBER Alert(s)");
		condition("sum { st : Species(st) } > 1", "NOT_A_NUMBER Species(st)");
		condition("sum { st } > 1", "NOT_A_NUMBER sum { st }");
		condition("Load(s) > High", "UNDECLARED_VALUE High");
	}

	@Test
	public void aConditionIsTrueOrFalse() {
		assertEquals("Line 1, column 13: 'Species(s)' is not true or false. Compare it with one of its values: Species(s) = Klingon.",
				condition("Species(s)", "NOT_BOOLEAN Species(s)").getMessage());
		condition("Load(s) or true", "NOT_BOOLEAN Load(s)");
	}

	@Test
	public void functions() {
		error("{ Low: min(1), rest }", "WRONG_ARGUMENTS min(1)");
		error("{ Low: exp(1, 2), rest }", "WRONG_ARGUMENTS exp(1, 2)");
		error("{ Low: normal(1, 2), rest }", "DISTRIBUTION_IN_FORMULA normal(1, 2)");
		error("{ Low: softmax(1), rest }", "WRONG_ARGUMENTS softmax(1)");
		error("{ Low: 1 / 0, rest }", "OUT_OF_RANGE 1 / 0");
	}

	// ---- distributions

	@Test
	public void branchesAreDistributions() {
		assertEquals("Line 1, column 6: this is not a distribution for 'N'. Give one of its states, or a row with a number for each. The "
				+ "states are: Low, Medium, High.", error("0.5", "NOT_A_DISTRIBUTION 0.5").getMessage());
		error("Species(s)", "NOT_A_DISTRIBUTION Species(s)");
		error("normal(0, 1)", "NOT_A_DISTRIBUTION normal(0, 1)");
		error("bernoulli(.5)", "NOT_A_DISTRIBUTION bernoulli(.5)");
		error("bins { 0..1: 1 }", "NOT_A_DISTRIBUTION bins { 0..1: 1 }");
		error("noisy_or { leak: .1 }", "NOT_A_DISTRIBUTION noisy_or { leak: .1 }");
		error("noisy_max { leak: { Low: 1 }, Alert(s) -> .5 }", "NOT_A_DISTRIBUTION .5");
		errors(YES_NO, false, "noisy_or { leak: .1, Alert(s) -> { true: 1 } }", "NOT_A_DISTRIBUTION { true: 1 }");
		errors(NUMBER, false, "{ Low: 1 }", "NOT_A_DISTRIBUTION { Low: 1 }");
		errors(NUMBER, false, "Load(s) * 2", "NOT_A_DISTRIBUTION Load(s) * 2");
		errors(NUMBER, false, "truncate(3, 0, 1)", "NOT_A_DISTRIBUTION 3");
		errors(NUMBER, false, "normal(mean: 1)", "WRONG_ARGUMENTS normal(mean: 1)");
		errors(NUMBER, false, "normal(1, mean: 1)", "WRONG_ARGUMENTS normal(1, mean: 1)");
		errors(NUMBER, false, "normal(1, 0)", "OUT_OF_RANGE 0");
		errors(NUMBER, false, "uniform(2, 1)", "OUT_OF_RANGE uniform(2, 1)");
		errors(NUMBER, false, "bins { 0..1: .5, 2..3: .5 }", "OUT_OF_RANGE 2..3: .5");
		error("categorical([.5, .5])", "WRONG_ARGUMENTS [.5, .5]");
		error("categorical(.5)", "WRONG_ARGUMENTS .5");
	}

	/** After "=", every branch fixes the value. */
	@Test
	public void determinedValues() {
		for (String body : new String[] { "Low", "case { Alert(s) -> Low; else -> High }" }) {
			assertTrue(body, check(STATES, true, body).getErrors().isEmpty());
		}
		for (String body : new String[] { "3", "2 * Load(s)", "Load(s)", "let a = 1; case { Alert(s) -> a; else -> Load(s) }" }) {
			assertTrue(body, check(NUMBER, true, body).getErrors().isEmpty());
		}
		errors(STATES, true, "case { Alert(s) -> { Low: 1 }; else -> High }", "NOT_DETERMINED { Low: 1 }");
		errors(STATES, true, "categorical([1, 0, 0])", "NOT_DETERMINED categorical([1, 0, 0])");
		errors(NUMBER, true, "normal(0, 1)", "NOT_DETERMINED normal(0, 1)");
		errors(NUMBER, true, "{ Low: 1 }", "NOT_DETERMINED { Low: 1 }");
		errors(NUMBER, true, "Species(s)", "NOT_A_NUMBER Species(s)");
		errors(YES_NO, true, "noisy_or { leak: 0 }", "NOT_DETERMINED noisy_or { leak: 0 }");
	}

	@Test
	public void rowsAddUpToOne() {
		assertEquals("Line 1, column 6: the numbers add up to 0.9, not to 1. Add \"rest\" to give what is left to the other states, or write "
				+ "\"normalize\" before the row.", error("{ Low: .4, High: .5 }", "WRONG_SUM { Low: .4, High: .5 }").getMessage());
		error("{ Low: .6, High: .5 }", "WRONG_SUM { Low: .6, High: .5 }");
		error("{ Low: .6, High: .5, rest }", "WRONG_SUM { Low: .6, High: .5, rest }");
		error("{ Low: .1, Medium: .1, High: .1, rest }", "WRONG_SUM { Low: .1, Medium: .1, High: .1, rest }");
		error("{ Low: .6, High: .6, Medium: Load(s) }", "WRONG_SUM { Low: .6, High: .6, Medium: Load(s) }");
		error("let a = .3; { Low: a, High: a * 2 }", "WRONG_SUM { Low: a, High: a * 2 }");
		error("{ Low: .999998, High: 0 }", "WRONG_SUM { Low: .999998, High: 0 }");
		fine(STATES, "{ Low: .9999995, High: 0 }", "{ Low: .33333333, Medium: .33333333, High: .33333333 }", "{ Low: Load(s) }",
				"{ Low: 1, rest }", "normalize { Low: .4, High: .5 }", "{ Low: .1, Medium: .2, High: .7, rest }");
		error("{ Low: -.5, High: 1.5 }", "OUT_OF_RANGE -.5", new String[] { "OUT_OF_RANGE 1.5", "WRONG_SUM { Low: -.5, High: 1.5 }" });
		error("normalize { Low: -1, High: 2 }", "OUT_OF_RANGE -1");
		error("normalize { Low: 0 }", "WRONG_SUM normalize { Low: 0 }");
		error("categorical([.5, .1, .1])", "WRONG_SUM [.5, .1, .1]");
	}

	/** The states are entities, and the model has none of the type yet: the rest is all of those that come with the evidence. */
	@Test
	public void theRestCountsBeforeThereAreEntities() {
		fine(model(ValueType.entity("Starship")), "{ rest }", "normalize { rest }", "case { any { st : Harm(st, t) } -> { rest }; else -> { rest } }");
		fine(model(SHIP), "{ rest }", "{ ST0: .5, rest }");
		errors(model(SHIP), false, "{ ST0: .4, ST1: .5, rest }", "WRONG_SUM { ST0: .4, ST1: .5, rest }");
	}

	private static void error(String body, String first, String[] others) {
		List<String> all = new ArrayList<String>(Arrays.asList(others));
		all.add(first);
		Collections.sort(all);
		List<String> found = new ArrayList<String>();
		for (LpdDiagnostic each : check(STATES, false, body).getErrors()) {
			found.add(each.getCode() + " " + ("lpd2 " + body).substring(each.getStart(), each.getEnd()));
		}
		Collections.sort(found);
		assertEquals(all, found);
	}

	// ---- the parser's errors, the warnings, and all at once

	@Test
	public void aMissingElseAndAnAccent() {
		error("case { Alert(s) -> Low }", "MISSING_ELSE case");
		assertEquals("Line 1, column 8: the name 'não' needs back-quotes: `não`. Without them, a name has only the letters a to z, digits and \"_\".",
				errors(model(ValueType.states("não", "sim")), false, "{ não: 1 }", "NAME_NEEDS_QUOTES não").get(0).getMessage());
		errors(STATES, false, "case { Espécie(s) = é -> Low; else -> { Low 1 } }", "NAME_NEEDS_QUOTES Espécie", "NAME_NEEDS_QUOTES é", "EXPECTED 1");
	}

	@Test
	public void everyErrorIsListedInOrder() {
		errors(STATES, false, "let a = b; case { Zone(s) -> { low: 1 }; Species(s) = x -> { Low: .5 }; else -> { Low: a, High: Harm } }",
				"UNDECLARED_VALUE b", "UNKNOWN_PARENT Zone", "UNKNOWN_STATE low", "UNKNOWN_STATE x", "WRONG_SUM { Low: .5 }", "WRONG_ARGUMENTS Harm");
	}

	@Test
	public void warnings() {
		assertEquals(Collections.emptyList(), check(STATES, false, "let a = 1; { Low: a }").getWarnings());
		List<LpdDiagnostic> warnings = check(STATES, false, "let a = 1; { Low: sqrt(s), rest }").getWarnings();
		assertEquals(2, warnings.size());
		assertEquals("Line 1, column 6: nothing uses 'a'.", warnings.get(0).getMessage());
		assertEquals(Code.SHADOWED_FUNCTION, warnings.get(1).getCode());
	}

	/** Every message of the checker exists in Portuguese, with the same parts. */
	@Test
	public void portuguese() {
		Object[][] english = new unbbayes.prs.mebn.compiler.resources.Resources().getContents();
		Map<Object, String> portuguese = new LinkedHashMap<Object, String>();
		for (Object[] each : new unbbayes.prs.mebn.compiler.resources.Resources_pt().getContents()) {
			portuguese.put(each[0], (String) each[1]);
		}
		for (Object[] each : english) {
			String translated = portuguese.get(each[0]);
			assertNotNull(String.valueOf(each[0]), translated);
			for (int i = 0; i < 6; i++) {
				assertEquals(each[0] + " {" + i + "}", ((String) each[1]).contains("{" + i + "}"), translated.contains("{" + i + "}"));
			}
		}
	}

	/** Whatever a script says, the checker ends, and each error and warning has a place inside the text and a complete message. */
	@Test
	public void randomScripts() {
		List<Parent> parents = Arrays.asList(new Parent("x", ValueType.states("rest", "1.5 L"), Arrays.asList("st")),
				new Parent("min", ValueType.NUMBER, Collections.<String>emptyList()), new Parent("leak", BOOLEAN, Arrays.asList("_a1")));
		Map<String, ValueType> variables = variables("st", SHIP, "_a1", null, "case", TIME);
		Map<Code, Integer> seen = new TreeMap<Code, Integer>();
		for (int seed = 0; seed < 3000; seed++) {
			String script = Lpd2Formatter.format(new Lpd2ParserTest.Trees(seed).script());
			ValueType type = seed % 3 == 0 ? BOOLEAN : seed % 3 == 1 ? ValueType.NUMBER : ValueType.states("x", "true", "rest");
			Lpd2Model model = new Lpd2Model("N", type, Arrays.asList("st"), variables, Arrays.asList(SHIP, TIME), parents);
			Lpd2Checker.Result result = Lpd2Checker.check(script, model, seed % 2 == 0);
			assertEquals("a tree or errors", result.getScript() == null, !result.getErrors().isEmpty());
			List<LpdDiagnostic> all = new ArrayList<LpdDiagnostic>(result.getErrors());
			all.addAll(result.getWarnings());
			for (LpdDiagnostic each : all) {
				assertTrue(script + "\n" + each, 0 <= each.getStart() && each.getStart() < each.getEnd() && each.getEnd() <= script.length());
				assertFalse("unfilled: " + each, each.getMessage().matches("(?s).*\\{\\d\\}.*"));
				seen.merge(each.getCode(), 1, Integer::sum);
			}
		}
		assertTrue("the scripts must meet most rules: " + seen, seen.size() >= 14);
	}

	// ---- a real model

	/** The design's first example, against the node of StarTrek.ubf that it is about. */
	@Test
	public void theDesignsExampleOnStarTrek() throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		String script = "lpd2\nlet n = count { st : OperatorSpecies(st) = Cardassian and HarmPotential(st, t) };\n"
				+ "let un = 0.90 + min(0.10, 0.025 * n);\ncase {\n"
				+ "  n >= 1 -> { Un: un, Hi: (1 - un) * 0.8, Medium: (1 - un) * 0.2, Low: 0 };\n"
				+ "  any { st : HarmPotential(st, t) } -> { Un: 0.1, Hi: 0.2, rest };\n  else -> { Low: 1 }\n}";
		Lpd2Checker.Result result = Lpd2Checker.check(script, mebn.getDomainResidentNode("DangerToSelf"));
		assertEquals(Collections.emptyList(), result.getErrors());
		assertEquals(Collections.emptyList(), result.getWarnings());
		assertEquals(Lpd2Parser.parse(script).getScript().toString(), result.getScript().toString());

		Lpd2Model model = Lpd2Model.of(mebn.getDomainResidentNode("DangerToSelf"));
		assertEquals(new HashSet<String>(Arrays.asList("s", "t")), model.arguments.keySet());
		assertTrue(model.variables.keySet().toString(), model.variables.containsKey("st"));
		assertTrue(model.parents.toString(), model.parents.toString().contains("HarmPotential(st, t)"));
		Collection<LpdDiagnostic> errors = Lpd2Checker.check(script.replace("HarmPotential(st, t)", "HarmPotential(st)").replace("st :", "ship in Starship :"),
				mebn.getDomainResidentNode("DangerToSelf")).getErrors();
		assertEquals(errors.toString(), 3, errors.size());
	}
}
