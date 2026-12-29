package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Locale;

import org.junit.After;
import org.junit.Test;

/** The rules of "Large numbers" in docs/design/core-5.md, row by row (issue #4426). */
public class TableNumberTest {

	private static final Locale PT = new Locale("pt", "BR");
	private final Locale before = Locale.getDefault();

	@After
	public void restoreLanguage() {
		Locale.setDefault(before);
	}

	private static void reads(double expected, String text, Locale locale) {
		TableNumber number = TableNumber.read(text, locale);
		assertEquals(text + " in " + locale, null, number.getProblem());
		assertEquals(text + " in " + locale, (float) expected, number.getValue(), 0);
	}

	private static void refuses(String sentence, String text, Locale locale) {
		Locale.setDefault(locale);
		assertEquals(sentence, TableNumber.read(text, locale).getProblem());
	}

	@Test
	public void readsTheSameInBothLanguages() {
		for (Locale locale : new Locale[] { Locale.US, PT }) {
			reads(1234.5, "1,234.50", locale);
			reads(1234.5, "1.234,50", locale);
			reads(1234567.8, "1,234,567.8", locale);
			reads(1250000, "1,250,000", locale);
			reads(1250000, "1.250.000", locale);
			reads(-1250000, "-1.250.000", locale);
			reads(0.25, "0,250", locale);
			reads(0.25, "0.250", locale);
			reads(12.5, "12,5", locale);
			reads(1234.5, "1234,500", locale);
			reads(1234.5, "1234.500", locale);
			reads(250000, " 250000 ", locale);
			reads(-250000, "-250000", locale);
			reads(1e-5, "1E-05", locale);
			reads(1.5e-5, "1,5e-5", locale);
			reads(0.5, ".5", locale);
			reads(5, "5.", locale);
			reads(5, "+5", locale);
		}
	}

	@Test
	public void theLanguagesOwnSignAlwaysCounts() {
		reads(250, "250.000", Locale.US);
		reads(12.345, "12.345", Locale.US);
		reads(-250, "-250.000", Locale.US);
		reads(250, "250,000", PT);
		reads(-12.345, "-12,345", PT);
	}

	@Test
	public void theOtherSignBeforeThreeDigitsIsRefusedWithBothReadings() {
		refuses("“250,000” can mean 250000 or 250.", "250,000", Locale.US);
		refuses("“-250,000” can mean -250000 or -250.", "-250,000", Locale.US);
		refuses("“1,234” can mean 1234 or 1.234.", "1,234", Locale.US);
		refuses("“250.000” pode significar 250000 ou 250.", "250.000", PT);
		refuses("“1.234” pode significar 1234 ou 1,234.", "1.234", PT);
	}

	@Test
	public void refusesWhatIsNotANumber() {
		for (String text : new String[] { "abc", "50%", "1,23,4", "0,250,000", "1,234.5.6", "1.234,567,890.1", "", ",", ".", "-", "1f", "0x10",
				"NaN", "Infinity", "1e99", "1 000", "--1", "1E" }) {
			for (Locale locale : new Locale[] { Locale.US, PT }) {
				assertFalse(text, TableNumber.read(text, locale).isNumber());
			}
		}
		refuses("“50%” isn't a number.", "50%", Locale.US);
		refuses("“50%” não é um número.", "50%", PT);
	}

	@Test
	public void showsFourDecimalsWithoutGroups() {
		assertEquals("250000", TableNumber.show(250000f, Locale.US));
		assertEquals("1234.5", TableNumber.show(1234.5f, Locale.US));
		assertEquals("1234,5", TableNumber.show(1234.5f, PT));
		assertEquals("-1000000", TableNumber.show(-1000000f, Locale.US));
		assertEquals("0.1235", TableNumber.show(0.123456f, Locale.US));
		assertEquals("0", TableNumber.show(0f, Locale.US));
		assertEquals("0", TableNumber.show(-0f, Locale.US));
		assertEquals("1", TableNumber.show(1.0000001f, Locale.US));
	}

	/** It would look like 0, which is another number. */
	@Test
	public void aVerySmallNumberIsNotShownAsZero() {
		assertEquals("1E-5", TableNumber.show(1e-5f, Locale.US));
		assertEquals("-1,23E-7", TableNumber.show(-1.2345e-7f, PT));
		assertEquals("1E-5", TableNumber.show(9.9999e-6f, Locale.US));
	}

	/** Every float comes back digit for digit, in each language of the JDK. */
	@Test
	public void whatIsWrittenIsReadBack() {
		float[] numbers = { 0, 1, 0.25f, 0.123456f, 12.345f, 1234.5f, 1.234f, 999999, 1000000, -250000, 1e-5f, 1.234567e-9f, 0.1f, 1f / 3,
				16777217f, 1.5e20f, Float.MIN_VALUE, -Float.MAX_VALUE };
		for (Locale locale : Locale.getAvailableLocales()) {
			for (float number : numbers) {
				reads(number, TableNumber.exact(number, locale), locale);
				assertEquals(number, TableNumber.read(TableNumber.show(number, locale), locale).getValue(), Math.max(6e-5, Math.abs(number) * 1e-6));
			}
		}
	}
}
