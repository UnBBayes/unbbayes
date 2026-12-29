package unbbayes.prs.mebn.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell;
import unbbayes.prs.mebn.compiler.Compiler.TempTableProbabilityCell;
import unbbayes.prs.mebn.compiler.exception.TableFunctionMalformedException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.util.Debug;

/**
 * Arithmetic in LPD scripts (#2012): chains of + - * / with the usual precedence and left associativity, MIN and MAX of two
 * or more arguments, and error messages that name the token and its line and column instead of a misleading "the sum must be
 * 1".
 *
 * <p>Each script declares only the state {@code Un} of StarTrek's {@code DangerToSelf}; the compiler gives the other three
 * states the rest of the probability. The value of {@code Un} is read back from the parsed table.</p>
 */
public class CompilerExpressionTest {

	private static MultiEntityBayesianNetwork mebn;

	/** Loads StarTrek once: its node DangerToSelf has the states Un, Hi, Medium and Low. */
	@BeforeClass
	public static void load() throws Exception {
		Debug.setDebug(false);
		mebn = UbfIO.getInstance().loadMebn(new File("src/test/resources/mebn/StarTrek.ubf"));
	}

	private static Compiler compiler() {
		return (Compiler) Compiler.getInstance((ResidentNode) mebn.getNode("DangerToSelf"));
	}

	/** @return the value the script {@code [ Un = <expression> ]} gives the state Un */
	private static float un(String expression) throws Exception {
		Compiler c = compiler();
		c.parse("[ Un = " + expression + " ]");
		TempTableHeaderCell clause = c.getTempTable().getDefaultClause();
		for (TempTableProbabilityCell cell : clause.getCellList()) {
			if (cell.getPossibleValue().getName().equals("Un")) {
				return cell.getProbabilityValue();
			}
		}
		throw new AssertionError("no cell for Un in " + expression);
	}

	/** @return the message of the error the script raises */
	private static String error(String script) {
		try {
			compiler().parse(script);
		} catch (MEBNException e) {
			return e.getMessage();
		}
		fail("no error for " + script);
		return null;
	}

	private static void assertUn(float expected, String expression) throws Exception {
		assertEquals(expression, expected, un(expression), 1e-6f);
	}

	/** The repro of #2012, and the same for every operator: a chain of three or more operands compiles. */
	@Test
	public void chainsOfEachOperator() throws Exception {
		assertUn(0.6f, "0.1 + 0.2 + 0.3");
		assertUn(0.7f, "0.1 + 0.2 + 0.3 + 0.1");
		assertUn(0.5f, "0.9 - 0.3 - 0.1");
		assertUn(0.12f, "0.2 * 0.6 * 1");
		assertUn(0.024f, "0.2 * 0.3 * 0.4");
		assertUn(0.25f, "1 / 2 / 2");
	}

	/** Parentheses on either side give the same value as the chain, where the operator is associative. */
	@Test
	public void parenthesesEitherWay() throws Exception {
		assertUn(0.6f, "0.1 + (0.2 + 0.3)");
		assertUn(0.6f, "(0.1 + 0.2) + 0.3");
		assertUn(0.024f, "0.2 * (0.3 * 0.4)");
		assertUn(0.024f, "(0.2 * 0.3) * 0.4");
	}

	/** - and / are left associative: a - b - c is (a - b) - c, and a / b / c is (a / b) / c. */
	@Test
	public void leftAssociativity() throws Exception {
		assertUn(0.5f, "(0.9 - 0.3) - 0.1");
		assertUn(0.7f, "0.9 - (0.3 - 0.1)");
		assertUn(0.25f, "(1 / 2) / 2");
		assertUn(1f, "1 / (2 / 2)");
	}

	/** * and / bind tighter than + and -, in any position of the chain. */
	@Test
	public void mixedPrecedence() throws Exception {
		assertUn(0.7f, "0.1 + 0.2 * 3");
		assertUn(0.5f, "0.2 * 3 - 0.1");
		assertUn(0.35f, "0.1 + 0.2 * 3 / 2 - 0.05");
		assertUn(0.9f, "(0.1 + 0.2) * 3");
		assertUn(0.4f, "1 - 0.3 * 2");
		assertUn(0.3f, "-0.1 + 0.4");
	}

	/** MIN and MAX take two or more arguments, separated by ";" or ","; two arguments work as before. */
	@Test
	public void minAndMaxOfSeveralArguments() throws Exception {
		assertUn(0.1f, "MIN(0.3; 0.1)");
		assertUn(0.1f, "MIN(0.3; 0.1; 0.2)");
		assertUn(0.05f, "MIN(0.3, 0.1, 0.2, 0.05)");
		assertUn(0.3f, "MAX(0.1; 0.3; 0.2)");
		assertUn(0.4f, "MAX(0.1, 0.2, 0.3, 0.4)");
		assertUn(0.6f, "0.5 + MIN(0.3; 0.1; 0.2)");
	}

	/** A parse error names the token found and its position, not "the sum must be 1". */
	@Test
	public void aParseErrorNamesTheTokenAndItsPosition() {
		String message = error("[ Un = 0.1 0.2 , Hi = 0.2, Medium = 0.1, Low = 0.6 ]");
		assertTrue(message, message.contains("found '0' at line 1, column 12"));
		assertTrue(message, !message.contains("sum must be 1"));
	}

	/** Positions are those of the script as written: a script on several lines gives the right line and column. */
	@Test
	public void positionsCountLinesOfTheScriptAsWritten() {
		String message = error("[\n  Un = 0.1,\n  Hi = 0.2 0.3\n]");
		assertTrue(message, message.contains("found '0' at line 3, column 12"));
	}

	/** A script that stops in the middle says so. */
	@Test
	public void aScriptThatStopsEarlySaysTheEnd() {
		String message = error("[ Un = 0.1 + 0.2");
		assertTrue(message, message.contains("found the end of the script at the end of the script"));
	}

	/** An operand that is not declared was dropped without a word before #2012 (or broke with a NullPointerException). */
	@Test
	public void anUndeclaredOperandIsAnErrorWithItsPosition() {
		String message = error("[ Un = 0.1 + foo , Hi = 0.2, Medium = 0.1, Low = 0.6 ]");
		assertTrue(message, message.contains("The operand of '+' at line 1, column 14 is not a number"));
		message = error("[ Un = foo * 0.1 , Hi = 0.2, Medium = 0.1, Low = 0.6 ]");
		assertTrue(message, message.contains("The operand of '*' at line 1, column 8 is not a number"));
		message = error("[ Un = - foo , Hi = 0.2, Medium = 0.1, Low = 0.6 ]");
		assertTrue(message, message.contains("The operand of '-' at line 1, column 10 is not a number"));
	}

	/** A quoted string in arithmetic was accepted and dropped before #2012. */
	@Test
	public void aStringOperandIsAnError() {
		String message = error("[ Un = 0.1 + \"x\" , Hi = 0.2, Medium = 0.1, Low = 0.6 ]");
		assertTrue(message, message.contains("The operand of '+' at line 1, column 14 is not a number"));
	}

	/** The errors are TableFunctionMalformedException, the type a parse error always had. */
	@Test
	public void theErrorTypeIsUnchanged() throws Exception {
		try {
			compiler().parse("[ Un = 0.1 + foo ]");
			fail("no error");
		} catch (TableFunctionMalformedException expected) {
			// the type callers already catch
		}
	}

	/** A state declared before can be an operand, and the chain still evaluates. */
	@Test
	public void anEarlierStateIsAnOperand() throws Exception {
		Compiler c = compiler();
		c.parse("[ Hi = 0.1 , Un = Hi + Hi + 0.1 , Medium = 0.2 , Low = 0.4 ]");
		for (TempTableProbabilityCell cell : c.getTempTable().getDefaultClause().getCellList()) {
			if (cell.getPossibleValue().getName().equals("Un")) {
				assertEquals(0.3f, cell.getProbabilityValue(), 1e-6f);
				return;
			}
		}
		fail("no cell for Un");
	}

	/** After a comma, any name that starts with a lowercase "i" was taken for an "if", and an "IF" in capitals was not (#2951). */
	@Test
	public void onlyTheWordIfAfterACommaIsAnIf() throws Exception {
		assertUn(0.4f, "0.4, i = 0.1, Hi = i, Medium = 0.1, Low = 0.4");
		assertUn(0.4f, "0.4, iffy = 0.1, Hi = iffy, Medium = 0.1, Low = 0.4");
		String nested = " any st have ( HarmPotential = true ) [ Un = x ] else [ Un = 1 ] ]";
		compiler().parse("[ x = 1, if" + nested);
		compiler().parse("[ x = 1, IF" + nested);
	}

	/**
	 * The block of the last "else" is used to extend a script when a context is uncertain. When it was inside another block, it came with
	 * the bracket of that block too, and the extended script could not be read (#2602).
	 */
	@Test
	public void theDefaultBlockEndsAtItsOwnBracket() {
		String condition = " any st have ( HarmPotential = true ) [ Hi = 1 ] else ";
		assertEquals("[ Un = 1 ]", compiler().getDefaultScriptBlock("if" + condition + "[ Un = 1 ]"));
		assertEquals("[ Un = 1 ]", compiler().getDefaultScriptBlock("if" + condition + "[ if" + condition + "[ Un = 1 ]]"));
	}

	/** After an error, the index is just after the first character that is wrong, in the script as written. */
	@Test
	public void theIndexOfAnErrorIsItsPlace() throws Exception {
		String script = "[\n\n   Un = 0.1 0.2 ]";
		Compiler c = compiler();
		try {
			c.parse(script);
			fail("no error");
		} catch (TableFunctionMalformedException expected) {
			assertEquals(script.indexOf("0.2") + 1, c.getIndex());
		}
	}

	/**
	 * A cell's number comes straight from the terms, not through strings (#2684), and is bit for bit the float that writing
	 * each term as a string and reading it back gives.
	 */
	@Test
	public void theNumberOfATermIsTheOneItsStringGives() throws Exception {
		String[] operators = { " + ", " - ", " * ", " / " };
		Random random = new Random(2684);
		for (int round = 0; round < 300; round++) {
			String expression = "" + random.nextInt(1000) / 1000f;
			for (int i = random.nextInt(4); i >= 0; i--) {
				String operand = "0." + (1 + random.nextInt(99999));
				switch (random.nextInt(4)) {
				case 0: operand = "MIN(" + operand + "; 0." + random.nextInt(9999) + ")"; break;
				case 1: operand = "MAX(" + operand + "; 0." + random.nextInt(9999) + ")"; break;
				default: break;
				}
				expression = "(" + expression + operators[random.nextInt(operators.length)] + operand + ")";
			}
			// kept in 0..1, so that every script compiles
			sameNumber("[ Un = MAX(0; MIN(1; " + expression + ")) ]");
		}
		sameNumber("[ Un = 0 / 0.0 ]");	// not a number
		sameNumber("[ Un = MAX(0 / 0.0; 0.5) ]");
		sameNumber("[ Un = CARDINALITY() / 10 ]");
	}

	private static void sameNumber(String script) throws Exception {
		Compiler c = compiler();
		c.parse(script);
		for (TempTableProbabilityCell cell : c.getTempTable().getDefaultClause().getCellList()) {
			String text = cell.getProbability().getValue();
			float expected = text.isEmpty() ? Float.NaN : Float.parseFloat(text);
			assertEquals(script + ": " + cell.getPossibleValue().getName() + " is " + text, Float.floatToIntBits(expected),
					Float.floatToIntBits(cell.getProbabilityValue()));
		}
	}
}
