package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * How {@link PowerLoomNames} writes names into PowerLoom commands and reads them back (#342).
 * {@link PowerLoomKBNameEscapingTest} checks the same names against PowerLoom itself.
 */
public class PowerLoomNamesTest {

	/** Plain names, the names every shipped model uses, are written exactly as before. */
	@Test
	public void plainNamesAreUnchanged() {
		for (String name : new String[] { "st0", "ST4", "EX2_label", "st-0", "a.b", "josé", "Starship_Label",
				"1a", "isOwnStarship", "a*b", "x+y" }) {
			assertTrue(name, PowerLoomNames.isPlainSymbol(name));
			assertEquals(name, PowerLoomNames.symbol(name));
		}
	}

	/** A name the STELLA reader would split, cut or read as something else is written between bars. */
	@Test
	public void otherNamesAreBarred() {
		assertEquals("|bob smith|", PowerLoomNames.symbol("bob smith"));
		assertEquals("|x) (EX2_label y|", PowerLoomNames.symbol("x) (EX2_label y"));
		assertEquals("|a#b|", PowerLoomNames.symbol("a#b"));
		assertEquals("|a,b|", PowerLoomNames.symbol("a,b"));
		assertEquals("|a/b|", PowerLoomNames.symbol("a/b"));
		assertEquals("|a;b|", PowerLoomNames.symbol("a;b"));
		assertEquals("|tom\"s|", PowerLoomNames.symbol("tom\"s"));
		assertEquals("|?x|", PowerLoomNames.symbol("?x"));
		assertEquals("|123|", PowerLoomNames.symbol("123"));
		assertEquals("||", PowerLoomNames.symbol(""));
		assertNull(PowerLoomNames.symbol(null));
	}

	/** {@code |} and {@code \} are escaped inside the bars, so a name can't close them early. */
	@Test
	public void barsAndBackslashesAreEscaped() {
		assertEquals("|a\\|b|", PowerLoomNames.symbol("a|b"));
		assertEquals("|a\\\\b|", PowerLoomNames.symbol("a\\b"));
		assertEquals("|x\\| (EX2_label y|", PowerLoomNames.symbol("x| (EX2_label y"));
	}

	/** Numbers are read as numbers, not names, so they are barred. */
	@Test
	public void numbersAreNotPlain() {
		for (String name : new String[] { "123", "-1", "+2", "1.5", ".5", "2e3" }) {
			assertFalse(name, PowerLoomNames.isPlainSymbol(name));
		}
	}

	/** Plain variables keep their name; any other is encoded, the same way every time, without clashes. */
	@Test
	public void variables() {
		assertEquals("?st", PowerLoomNames.variable("st"));
		assertEquals("?arg_0", PowerLoomNames.variable("arg_0"));
		assertEquals("?V-6120", PowerLoomNames.variable("a "));
		assertEquals("?V-612D62", PowerLoomNames.variable("a-b"));
		assertEquals(PowerLoomNames.variable("my var"), PowerLoomNames.variable("my var"));
		assertNotEquals(PowerLoomNames.variable("a-b"), PowerLoomNames.variable("a_b"));
		assertTrue(PowerLoomNames.variable("x) (P ?y").matches("\\?V-[0-9A-F]+"));
	}

	/** A barred name PowerLoom prints, with or without its module path, reads back as the original. */
	@Test
	public void namesReadBack() {
		for (String name : new String[] { "bob smith", "a|b", "a\\b", "x) (EX2_label y", "a/b" }) {
			String barred = PowerLoomNames.symbol(name);
			assertEquals(name, PowerLoomNames.fromPowerLoom(barred));
			assertEquals(name, PowerLoomNames.fromPowerLoom("/PL-KERNEL-KB/PL-USER/G/F/" + barred));
		}
		// plain names come back exactly as PowerLoom printed them, as before
		assertEquals("ST4", PowerLoomNames.fromPowerLoom("ST4"));
		assertEquals("/PL-KERNEL-KB/PL-USER/G/F/ST4", PowerLoomNames.fromPowerLoom("/PL-KERNEL-KB/PL-USER/G/F/ST4"));
		assertNull(PowerLoomNames.fromPowerLoom(null));
	}

	/** PowerLoom reads a whole number with more than 32 bits only with a point (#2595). */
	@Test
	public void longWholeNumbersGetAPoint() {
		assertEquals("(= (F A) 3000000000.0) (= (F B) -2147483649.0)",
				PowerLoomNames.withPoints("(= (F A) 3000000000) (= (F B) -2147483649)"));
		for (String same : new String[] { "", "(= (F A) 2147483647)", "(= (F A) 3000000000.5)", "(= (F A) 1.0E10)", "(= (F X3000000000) 1)",
				"(= (F |A 3000000000 |) \"b \\\" 3000000000 \")", "; 3000000000 (it's a \"comment)" }) {
			assertEquals(same, PowerLoomNames.withPoints(same));
		}
		assertEquals("30", PowerLoomNames.number(30));
		assertEquals("28.4", PowerLoomNames.number(28.4));
		assertEquals("2.147483648E9", PowerLoomNames.number(2147483648L));
		assertEquals("2147483647", PowerLoomNames.number(2147483647));
		assertEquals("it has 32 bits, but PowerLoom loses it", "-2.147483648E9", PowerLoomNames.number(-2147483648));
		assertEquals("-2147483648.0 -2147483647", PowerLoomNames.withPoints("-2147483648 -2147483647"));
		String huge = String.join("", java.util.Collections.nCopies(400, "9"));
		assertEquals(huge + ".0", PowerLoomNames.withPoints(huge));
	}
}
