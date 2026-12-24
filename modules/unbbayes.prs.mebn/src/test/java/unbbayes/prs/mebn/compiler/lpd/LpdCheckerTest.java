package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.exception.InvalidProbabilityRangeException;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.entity.Entity;

/** The names of LPD scripts, looked up in the model (#2602): the messages, and that they agree with {@link Compiler}. */
public class LpdCheckerTest {

	private static final Set<String> NO_PLUGINS = Collections.emptySet();

	/** loaded once: it takes most of a test's time */
	private static ResidentNode danger;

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

	private static ResidentNode node(String name) throws Exception {
		for (ResidentNode node : LpdParserTest.scripts()) {
			if (node.getName().equals(name) && node.getMFrag().getMultiEntityBayesianNetwork().getDomainResidentNode("HarmPotential") != null) {
				return node;
			}
		}
		throw new AssertionError("no " + name);
	}

	/** Checks the messages, and that the compiler refuses the script too. */
	private static void errors(ResidentNode node, String script, String... messages) {
		List<String> actual = new ArrayList<String>();
		for (LpdDiagnostic d : LpdChecker.check(script, node, NO_PLUGINS)) {
			actual.add(d.getMessage());
		}
		assertEquals(script, Arrays.asList(messages), actual);
		assertEquals("the compiler agrees on\n" + script, messages.length == 0, LpdParserTest.compiles(node, script));
	}

	/** StarTrek's DangerToSelf has the parents HarmPotential(st,t) and OperatorSpecies(st), and the states Un, Hi, Medium and Low. */
	private static ResidentNode danger() throws Exception {
		if (danger == null) {
			danger = node("DangerToSelf");
		}
		return danger;
	}

	private static String when(String condition) {
		return "if any st have ( " + condition + " ) [ Un = 1 ] else [ Un = 1 ]";
	}

	@Test
	public void aConditionNamesWhatIsWrong() throws Exception {
		ResidentNode node = danger();
		errors(node, when("OperatorSpecies(st) = Klingon & HarmPotential(st,t) = true & t = t"));
		errors(node, when("operatorspecies = Klingon"),
				"Line 1, column 18: 'operatorspecies' is not a parent of 'DangerToSelf' or a variable of its MFrag. Did you mean 'OperatorSpecies'?");
		errors(node, when("Zone = Klingon"), "Line 1, column 18: 'Zone' is not a parent of 'DangerToSelf' or a variable of its MFrag.");
		errors(node, when("OperatorSpecies = klingon"),
				"Line 1, column 36: 'klingon' is not a value of 'OperatorSpecies', a parent or a variable. Did you mean 'Klingon'?");
		errors(node, when("HarmPotential = maybe"),
				"Line 1, column 34: 'maybe' is not a value of 'HarmPotential', a parent or a variable. Its values are: false, true, absurd.");
		errors(node, when("HarmPotential(t,st) = true"),
				"Line 1, column 18: 'HarmPotential(t,st)' does not have the arguments of a parent. The MFrag has: HarmPotential(st,t).");
		errors(node, when("HarmPotential(st) = true"),
				"Line 1, column 18: 'HarmPotential(st)' does not have the arguments of a parent. The MFrag has: HarmPotential(st,t).");
		errors(node, when("HarmPotential = true(st)"), "Line 1, column 34: 'true' takes no arguments.");
		errors(node, when("st(t) = t"), "Line 1, column 18: 'st' takes no arguments.");
	}

	@Test
	public void anExpressionUsesOnlyWhatHasAValue() throws Exception {
		ResidentNode node = danger();
		errors(node, "[ x = .1, un = x, Hi = 1 - UN ]");
		errors(node, "[ Un = 1 - Hi, Hi = .2 ]", "Line 1, column 12: 'Hi' has no value yet. It must be a state or a variable given a value "
				+ "before this place.");
		errors(node, "[ x = .1, Un = X ]", "Line 1, column 16: 'X' has no value yet. It must be a state or a variable given a value "
				+ "before this place. Did you mean 'x'?");
		errors(node, "[ x = .1, if any st have ( HarmPotential = true ) [ y = x, Un = y ] else [ Un = x ] ]");
		errors(node, "[ if any st have ( HarmPotential = true ) [ y = 1, Un = y ] else [ Un = y ] ]",
				"Line 1, column 73: 'y' has no value yet. It must be a state or a variable given a value before this place.");
		errors(node, "[ Un = \"a\" ]", "Line 1, column 8: a number is needed here, but \"a\" is text.");
		errors(node, "[ x = \"a\", Un = x ]", "Line 1, column 17: a number is needed here, but x is text.");
		errors(node, "[ x = \"a\", Un = 1 - x ]", "Line 1, column 21: a number is needed here, but x is text.");
		errors(node, "[ Un = SQRT(.5) ]", "Line 1, column 8: there is no function 'SQRT'.");
	}

	@Test
	public void onlyVariablesBeforeANestedIf() throws Exception {
		ResidentNode node = danger();
		String nested = "if any st have ( HarmPotential = true ) [ Un = 1 ] else [ Un = 1 ] ]";
		errors(node, "[ Un = .1, " + nested, "Line 1, column 3: 'Un' is a state. Before a nested \"if\", only variables can get a value.");
		errors(node, "[ Un = .1 " + nested); // without the comma the compiler does not look
	}

	@Test
	public void separateNamesGiveSeparateErrors() throws Exception {
		List<LpdDiagnostic> e = LpdChecker.check("if any st have ( Zone = a | OperatorSpecies = b )\n [ Un = z ]\nelse [ Un = F() ]", danger(),
				NO_PLUGINS);
		List<String> actual = new ArrayList<String>();
		for (LpdDiagnostic d : e) {
			actual.add(d.getCode() + " " + d.getLine() + ":" + d.getColumn());
		}
		assertEquals(Arrays.asList(Code.UNKNOWN_PARENT + " 1:18", Code.UNKNOWN_STATE + " 1:47", Code.UNDECLARED_VALUE + " 2:9",
				Code.UNKNOWN_FUNCTION + " 3:13"), actual);
		assertEquals("a script that doesn't parse gives the parser's errors", Code.EXPECTED,
				LpdChecker.check("[ Un = ]", danger(), NO_PLUGINS).get(0).getCode());
		assertEquals(Collections.emptyList(), LpdChecker.check(null, danger(), NO_PLUGINS));
	}

	@Test
	public void aPluginsFunctionIsKnownAndCanTakeText() throws Exception {
		assertEquals(Collections.emptyList(), LpdChecker.check("[ Un = normal(\"a\"; .5) ]", danger(), Collections.singleton("Normal")));
	}

	/** The compiler accepts this script, and then can't fill the table: the name without a value is null inside the MIN. */
	@Test
	public void aNameWithoutAValueInMinIsAnError() throws Exception {
		String script = "if any st have ( HarmPotential = true ) [ Un = MIN(CARDINALITY(st); z) ] else [ Un = 1 ]";
		assertTrue(LpdParserTest.compiles(danger(), script));
		assertEquals(Code.UNDECLARED_VALUE, LpdChecker.check(script, danger(), NO_PLUGINS).get(0).getCode());
	}

	private static void warnings(String script, String... messages) throws Exception {
		assertTrue("the compiler accepts\n" + script, LpdParserTest.compiles(danger(), script));
		List<String> actual = new ArrayList<String>();
		for (LpdDiagnostic d : LpdChecker.warnings(script, danger())) {
			actual.add(d.getMessage());
		}
		assertEquals(script, Arrays.asList(messages), actual);
	}

	/** A misspelt state is a variable for the compiler, and the state gets another probability than the author wrote. */
	@Test
	public void aVariableThatNothingUsesIsAWarning() throws Exception {
		String unused = " is not a state of 'DangerToSelf', so it is a variable, and nothing uses it. The states are: Hi, Low, Medium, Un.";
		warnings("[ Un = .5, Hgih = .5 ]", "Line 1, column 12: 'Hgih'" + unused);
		warnings("[ x = .5, Un = x, hi = 1 - x ]");
		warnings("[ x = .5, y = x, Un = 1 ]", "Line 1, column 11: 'y'" + unused);
		String nested = "if any st have ( HarmPotential = true ) [ Un = ";
		warnings("[ x = .5, " + nested + "1 ] else [ Un = x ] ]");
		warnings("[ x = .5, " + nested + "1 ] else [ x = 1, Un = x ] ]", "Line 1, column 3: 'x'" + unused);
	}

	@Test
	public void anUnknownNameAfterAnyOrAllIsAWarning() throws Exception {
		String unknown = " is not a variable of the MFrag, so it matches no parent that has arguments. The variables are: ";
		String script = "if any st.zz have ( HarmPotential = true ) [ Un = 1 ] else if all z,zz have ( HarmPotential = true ) [ Un = 1 ] else [ Un = 1 ]";
		List<LpdDiagnostic> found = LpdChecker.warnings(script, danger());
		assertEquals("one for each name: " + found, 2, found.size());
		assertTrue(found.get(0).getMessage(), found.get(0).getMessage().startsWith("Line 1, column 11: 'zz'" + unknown));
		assertTrue(found.get(1).getMessage(), found.get(1).getMessage().startsWith("Line 1, column 67: 'z'" + unknown));
		warnings(when("HarmPotential = true"));
	}

	/** A parent without arguments matches any name, so a made-up name is right there: an MFrag without variables has no other. */
	@Test
	public void anyNameMatchesAParentWithoutArguments() throws Exception {
		ResidentNode node = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf")).getDomainResidentNode("DangerToSelf");
		MFrag mfrag = node.getMFrag();
		ResidentNode alert = new ResidentNode("Alert", mfrag);
		alert.addPossibleValueLink(mfrag.getMultiEntityBayesianNetwork().getBooleanStatesEntityContainer().getTrueStateEntity());
		alert.addPossibleValueLink(mfrag.getMultiEntityBayesianNetwork().getBooleanStatesEntityContainer().getFalseStateEntity());
		(mfrag).addResidentNode(alert);
		mfrag.addEdge(new Edge(alert, node));

		String[] right = { "Alert = false", "~ ( Alert = false | Alert = true )" };
		for (String condition : right) {
			String script = "if any x have ( " + condition + " ) [ Un = 1 ] else [ Un = 1 ]";
			assertTrue(script, LpdParserTest.compiles(node, script));
			assertEquals(script, Collections.emptyList(), LpdChecker.warnings(script, node));
		}
		String[] wrong = { "HarmPotential = true", "Alert = false & ~ ( HarmPotential = true )" };
		for (String condition : wrong) {
			String script = "if any x have ( " + condition + " ) [ Un = 1 ] else [ Un = 1 ]";
			assertTrue(script, LpdParserTest.compiles(node, script));
			assertEquals(script, 1, LpdChecker.warnings(script, node).size());
		}
	}

	/** Such a comparison is always false (#3181); {@code UnmatchedParentTableTest} compares this with the tables. */
	@Test
	public void anAnyThatNeverMatchesAParentIsAWarning() throws Exception {
		String species = "OperatorSpecies = Klingon";
		warnings("if any t have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ]",
				"Line 1, column 17: 'OperatorSpecies' needs 'st' after \"any\". Without it, this comparison is always false.");
		warnings("if all s have ( HarmPotential(st,t) = true ) [ Un = 1 ] else [ Un = 1 ]", "Line 1, column 17: 'HarmPotential(st,t)' needs one of "
				+ "these variables after \"all\": st, t. Without one, this comparison is always false.");
		// the parent on the right, one warning for a parent that is there twice, and each "if" on its own
		assertEquals(1, LpdChecker.warnings("if any t have ( HarmPotential = true & " + species + " | " + species + " ) [ Un = 1 ] else [ Un = 1 ]",
				danger()).size());
		assertEquals(2, LpdChecker.warnings("if any t have ( " + species + " ) [ Un = 1 ] else if any s have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ]",
				danger()).size());
		// the nested "if" has the variable, the one around it doesn't, and the other way round
		String nested = "if any %s have ( " + species + " ) [ if any %s have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ] ] else [ Un = 1 ]";
		assertEquals(17, LpdChecker.warnings(String.format(nested, "t", "st"), danger()).get(0).getColumn());
		assertTrue(LpdChecker.warnings(String.format(nested, "st", "t"), danger()).get(0).getColumn() > 40);
		warnings(when("HarmPotential = true & " + species));
		warnings("if any t.st have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ]");
		// a name that is not a variable has its own warning, and is probably the missing one
		assertEquals(Code.UNKNOWN_VARIABLE, LpdChecker.warnings("if any t.ts have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ]", danger()).get(0).getCode());
		assertEquals(1, LpdChecker.warnings("if any t.ts have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ]", danger()).size());
		Locale.setDefault(new Locale("pt", "BR"));
		assertTrue(LpdChecker.warnings("if any t have ( " + species + " ) [ Un = 1 ] else [ Un = 1 ]", danger()).get(0).getMessage()
				.startsWith("Linha 1, coluna 17: 'OperatorSpecies' precisa de 'st' depois de \"any\"."));
	}

	/** In Turkish, the lowercase of "I" is not "i", so a state written in another case must not depend on the computer's language. */
	@Test
	public void statesDoNotDependOnTheComputersLanguage() throws Exception {
		Locale.setDefault(new Locale("tr", "TR"));
		String script = "[ Hi = .2, Un = 1 - HI ]";
		assertTrue(LpdParserTest.compiles(danger(), script));
		assertEquals(Collections.emptyList(), LpdChecker.check(script, danger(), NO_PLUGINS));
	}

	@Test
	public void aPluginsFunctionNeedsArgumentsWithAValue() throws Exception {
		assertEquals(Code.UNDECLARED_VALUE,
				LpdChecker.check("[ Un = normal(z; .5) ]", danger(), Collections.singleton("normal")).get(0).getCode());
	}

	@Test
	public void messagesInPortuguese() throws Exception {
		Locale.setDefault(new Locale("pt", "BR"));
		assertEquals("Linha 1, coluna 18: 'harmPotential' não é pai de 'DangerToSelf' nem uma variável da sua MFrag. Você quis dizer 'HarmPotential'?",
				LpdChecker.check(when("harmPotential = true"), danger(), NO_PLUGINS).get(0).getMessage());
	}

	/**
	 * On the shipped examples' scripts, as they are and with one name changed for another of the model or of the script, or in another
	 * case, the checker finds errors exactly when the compiler refuses the script. One refusal of the compiler is left out: a sum of
	 * probabilities that is not 1, because the checker does not look at values.
	 */
	@Test
	public void agreesWithTheCompiler() throws Exception {
		Random random = new Random(2602);
		int accepted = 0;
		int refused = 0;
		for (ResidentNode node : LpdParserTest.scripts()) {
			String text = node.getTableFunction();
			String[] tokens = text.trim().split("(?<=\\W)|(?=\\W)");
			List<Integer> names = new ArrayList<Integer>();
			for (int i = 0; i < tokens.length; i++) {
				if (tokens[i].matches("[A-Za-z_]\\w*") && !tokens[i].matches("(?i)if|else|any|all|have")) {
					names.add(i);
				}
			}
			List<String> others = names(node);
			for (int i = 0; i < 60; i++) {
				String[] changed = tokens.clone();
				if (i > 0 && !names.isEmpty()) {
					int at = names.get(random.nextInt(names.size()));
					int how = random.nextInt(4);
					changed[at] = how == 0 ? changed[at].toUpperCase() : how == 1 ? changed[at].toLowerCase()
							: how == 2 ? tokens[names.get(random.nextInt(names.size()))] : others.get(random.nextInt(others.size()));
				}
				String script = String.join("", changed);
				boolean noErrors = LpdChecker.check(script, node, NO_PLUGINS).isEmpty();
				try {
					((Compiler) Compiler.getInstance(node)).parse(script);
					accepted++;
					assertTrue(node + ": the compiler accepts\n" + script, noErrors);
				} catch (InvalidProbabilityRangeException e) {
					continue;
				} catch (Exception e) {
					refused++;
					assertFalse(node + ": the compiler refuses (" + e + ")\n" + script, noErrors);
				}
			}
		}
		assertTrue("the check must see many scripts of each sort: " + accepted + ", " + refused, accepted > 8000 && refused > 2000);
	}

	private static List<String> names(ResidentNode node) {
		Set<String> out = new LinkedHashSet<String>(Arrays.asList("x", "MIN", "nosuchname"));
		MultiEntityBayesianNetwork mebn = node.getMFrag().getMultiEntityBayesianNetwork();
		for (OrdinaryVariable v : node.getMFrag().getOrdinaryVariableList()) {
			out.add(v.getName());
		}
		for (ResidentNode other : node.getMFrag().getResidentNodeList()) {
			out.add(other.getName());
		}
		for (InputNode other : node.getParentInputNodesList()) {
			if (other.getResidentNodePointer() != null) {
				out.add(other.getResidentNodePointer().getResidentNode().getName());
			}
		}
		for (Entity state : node.getPossibleValueListIncludingEntityInstances()) {
			out.add(state.getName());
		}
		return new ArrayList<String>(out);
	}
}
