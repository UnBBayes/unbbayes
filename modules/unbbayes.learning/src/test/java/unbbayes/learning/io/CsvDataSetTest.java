package unbbayes.learning.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * The CSV rules of {@link CsvDataSet} (#1084): RFC 4180 fields, and the conversion to the whitespace table the
 * Learning readers parse.
 */
public class CsvDataSetTest {

	private static String table(String csv) throws IOException {
		return CsvDataSet.toTable(new StringReader(csv), "?");
	}

	@Test
	public void plainRowsBecomeSpaceSeparated() throws IOException {
		assertEquals("A B C\nx y z\n1 2 3\n", table("A,B,C\nx,y,z\n1,2,3\n"));
	}

	@Test
	public void windowsAndOldMacLineEndsEndRecords() throws IOException {
		assertEquals("A B\nx y\n1 2\n", table("A,B\r\nx,y\r1,2"));
	}

	@Test
	public void quotedFieldsMayHoldCommasQuotesAndLineBreaks() throws IOException {
		List<List<String>> records = CsvDataSet.parse(new StringReader("A,B\n\"x, y\",\"say \"\"hi\"\"\"\n\"two\nlines\",z\n"));
		assertEquals(Arrays.asList("x, y", "say \"hi\""), records.get(1));
		assertEquals(Arrays.asList("two\nlines", "z"), records.get(2));
	}

	@Test
	public void spacesAndCommasInsideAValueBecomeOneUnderscore() throws IOException {
		// the table is whitespace-separated, so a value must be one word; no comma may survive either, or the
		// table would look like CSV again
		assertEquals("Visit Smoker\nNo_visit a_b\n", table("Visit, Smoker\n  No  visit , \"a, b\"\n"));
	}

	@Test
	public void quotesInsideAValueBecomeUnderscores() throws IOException {
		// StreamTokenizer would read from one quote to the next as a single value (review of #1660)
		assertEquals("A B\nAlzheimer_s say_hi_\n", table("A,B\nAlzheimer's,\"say \"\"hi\"\"\"\n"));
	}

	@Test
	public void emptyFieldsAreMissingValues() throws IOException {
		assertEquals("A B C\n? x ?\n", table("A,B,C\n,x,\n"));
	}

	@Test
	public void blankLinesAreSkipped() throws IOException {
		assertEquals("A B\nx y\n", table("A,B\n\nx,y\n\n"));
	}

	@Test
	public void anUnclosedQuoteIsAnError() {
		try {
			table("A,B\n\"x,y\n");
			fail("an unclosed quote must not be read as data");
		} catch (IOException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("not closed"));
		}
	}

	@Test
	public void theHeaderDecidesTheFormat() {
		assertTrue(CsvDataSet.looksLikeCsv("A,B\nx,y\n"));
		assertTrue(CsvDataSet.looksLikeCsv("% a comment line first\n\nA,B\n"));
		// the plug-in's examples: whitespace, no comma in the header
		assertFalse(CsvDataSet.looksLikeCsv("Asia      Tuberculose  Fumante\nNo_Visit    Absent     Smoker\n"));
		assertFalse(CsvDataSet.looksLikeCsv("Age\tDuration\n5to12\t0to3_days\n"));
		assertFalse(CsvDataSet.looksLikeCsv(""));
	}
}
