package unbbayes.learning.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.prs.bn.LearningNode;

/**
 * Declared missing-value markers and per-column missing counts of the CSV reader (#1308), on the fixture
 * {@code src/test/resources/csv/messy-survey.csv} and its data dictionary {@code messy-survey.md}.
 */
public class CsvMissingMarkersTest {

	private static final File CSV = new File("src/test/resources/csv/messy-survey.csv");
	private static final File DICTIONARY = new File("src/test/resources/csv/messy-survey.md");
	private static final Set<String> MINUS_99 = Collections.singleton("-99");

	/** Each column's missing count is the one the data dictionary gives. */
	@Test
	public void theMissingCountsAreTheDictionarys() throws IOException {
		Map<String, Integer> expected = new LinkedHashMap<String, Integer>();
		Map<String, Integer> blanksOnly = new LinkedHashMap<String, Integer>();
		for (List<String> row : dictionary()) {
			blanksOnly.put(row.get(0), Integer.valueOf(row.get(2)));
			expected.put(row.get(0), Integer.valueOf(row.get(4)));
		}
		assertEquals(5, expected.size());
		assertEquals(expected, read(MINUS_99).getMissingCounts());
		// without the declaration only the blanks are missing
		assertEquals(blanksOnly, read(null).getMissingCounts());
	}

	/** Once -99 is declared missing it is never a state; None, a real category, stays one. */
	@Test
	public void aDeclaredMarkerIsNeverAState() throws Exception {
		Map<String, List<String>> states = states(MINUS_99);
		assertEquals(Arrays.asList("No", "Yes"), sorted(states.get("Cough")));
		assertEquals(Arrays.asList("0", "1", "2"), sorted(states.get("Visits")));
		assertTrue(states.get("Pet").contains("None"));
		for (List<String> values : states.values()) {
			assertFalse(values.toString(), values.contains("-99"));
		}
		// undeclared, -99 is just another value: the silent error the declaration prevents
		assertTrue(states(null).get("Cough").contains("-99"));
	}

	/** The reader reads the converted table: nine records (the blank line is skipped), and the quoted comma is one state. */
	@Test
	public void theReaderSeesNineRecords() throws Exception {
		TextModeConstructionController reader = reader(MINUS_99);
		assertEquals(9, reader.getCaseNumber());
		assertTrue(states(MINUS_99).get("Region").contains("West_coast"));
	}

	/** Markers are trimmed and compared case-sensitively; the header row is never a missing value. */
	@Test
	public void markersAreTrimmedAndTheHeaderIsKept() throws IOException {
		CsvDataSet.Reading reading = CsvDataSet.read(new StringReader("NA,b\n NA ,na\nx,NA\n"), "?",
				new HashSet<String>(Arrays.asList(" NA")));
		assertEquals(Arrays.asList("NA", "b"), reading.getColumns());
		assertEquals("NA b\n? na\nx ?\n", reading.getTable());
		assertEquals(1, reading.getMissingCount(0));
		assertEquals(1, reading.getMissingCount(1));
	}

	private static CsvDataSet.Reading read(Set<String> markers) throws IOException {
		try (Reader in = Files.newBufferedReader(CSV.toPath(), StandardCharsets.UTF_8)) {
			return CsvDataSet.read(in, "?", markers);
		}
	}

	private static TextModeConstructionController reader(Set<String> markers) throws Exception {
		// write the converted table where the whitespace reader can open it
		File table = File.createTempFile("messy-survey", ".txt");
		table.deleteOnExit();
		Files.write(table.toPath(), read(markers).getTable().getBytes(StandardCharsets.UTF_8));
		return new TextModeConstructionController(table, null);
	}

	/** @return each variable's states, as the learning reader builds them */
	private static Map<String, List<String>> states(Set<String> markers) throws Exception {
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (LearningNode node : reader(markers).getVariablesList()) {
			List<String> values = new ArrayList<String>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				values.add(node.getStateAt(i));
			}
			states.put(node.getName(), values);
		}
		return states;
	}

	private static List<String> sorted(List<String> values) {
		List<String> copy = new ArrayList<String>(values);
		Collections.sort(copy);
		return copy;
	}

	/** @return the rows of the dictionary's column table: name, values, blank, -99, missing */
	private static List<List<String>> dictionary() throws IOException {
		List<List<String>> rows = new ArrayList<List<String>>();
		for (String line : Files.readAllLines(DICTIONARY.toPath(), StandardCharsets.UTF_8)) {
			if (line.startsWith("| ") && !line.startsWith("| Column")) {
				List<String> cells = new ArrayList<String>();
				for (String cell : line.substring(1, line.length() - 1).split("\\|")) {
					cells.add(cell.trim());
				}
				rows.add(cells);
			}
		}
		return rows;
	}
}
