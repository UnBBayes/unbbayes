package unbbayes.docs;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A documentation page read as data, so a tutorial test can check the numbers the page shows
 * against what UnBBayes computes (issue #410).
 * <p>
 * The page is the source of truth: a test finds a table by one of its column headers, walks every row,
 * and compares each number with the computed value. Editing a number on the page without rerunning the
 * example then fails the build, and so does a code change that alters a result the page quotes.
 * <p>
 * Only GitHub-style pipe tables are read. Cell text loses Markdown emphasis ({@code **}, {@code `}), and
 * {@code \|} inside a cell stays a literal {@code |}. Percentages may use a decimal point or a decimal
 * comma ({@code 9.24 %} or {@code 9,24 %}), so English and Portuguese pages share one test.
 */
public final class TutorialPage {

	/** Marker a tutorial page carries to name the test that checks it: {@code <!-- tutorial-test: a.b.C -->}. */
	static final Pattern TEST_MARKER = Pattern.compile("<!--\\s*tutorial-test:\\s*([\\w.]+)\\s*-->");

	/** A number such as {@code 9.24}, {@code 9,24} or {@code 50}, optionally followed by {@code %}. */
	private static final Pattern NUMBER = Pattern.compile("(-?\\d+(?:[.,]\\d+)?)\\s*%?");

	private final String path;
	private final List<String> lines;

	private TutorialPage(String path, List<String> lines) {
		this.path = path;
		this.lines = lines;
	}

	/**
	 * Reads a page of the documentation.
	 *
	 * @param relativePath path from the project folder, e.g. {@code docs/get-started/first-network.md}
	 * @return the page
	 * @throws IOException if the file cannot be read
	 */
	public static TutorialPage read(String relativePath) throws IOException {
		File file = projectFile(relativePath);
		assertTrue("Missing page " + file.getAbsolutePath(), file.isFile());
		return new TutorialPage(relativePath, Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
	}

	/**
	 * A part of a page (one step, say) read as a page of its own, so a test can look only at that part's
	 * tables (#2589: the MCP tutorial's step 9).
	 *
	 * @param where a name for messages, e.g. {@code "step 9"}
	 * @param lines the lines of that part
	 * @return the part as a page
	 */
	static TutorialPage ofLines(String where, List<String> lines) {
		return new TutorialPage(where, new ArrayList<String>(lines));
	}

	/**
	 * A file of the repository, so the test works from any folder: from the core, whose folder is the
	 * repository's, and from a plug-in module under {@code modules/}, whose tutorial pages are still in the
	 * repository's {@code docs/} (#443).
	 *
	 * @param relativePath path from the repository folder, e.g. {@code docs/tutorials/learning.md}
	 * @return the file (it may not exist)
	 */
	public static File projectFile(String relativePath) {
		return new File(repositoryFolder(new File(System.getProperty("basedir", "."))), relativePath);
	}

	/**
	 * The repository folder: the nearest folder, from {@code start} upwards, that holds {@code mkdocs.yml}
	 * (the docs site's configuration, at the repository's top level).
	 *
	 * @param start Maven's {@code basedir}: the core's or a module's folder
	 * @return that folder, or {@code start} itself if no folder above it has {@code mkdocs.yml}
	 */
	static File repositoryFolder(File start) {
		for (File dir = start.getAbsoluteFile(); dir != null; dir = dir.getParentFile()) {
			if (new File(dir, "mkdocs.yml").isFile()) {
				return dir;
			}
		}
		return start;
	}

	/** @return the page's path relative to the project folder, for assertion messages */
	public String path() {
		return path;
	}

	/** @return every line of the page, unchanged */
	public List<String> lines() {
		return Collections.unmodifiableList(lines);
	}

	/**
	 * The test class named by the page's {@code <!-- tutorial-test: ... -->} marker, a comment that starts a
	 * line.
	 *
	 * @return the fully qualified class name, or {@code null} if the page has no marker
	 */
	public String testClassName() {
		for (String line : lines) {
			// a real marker starts its line; one quoted in backticks (an example in prose) does not count
			Matcher m = TEST_MARKER.matcher(line.trim());
			if (m.lookingAt()) {
				return m.group(1);
			}
		}
		return null;
	}

	/**
	 * The first table that has a column whose header is exactly {@code header} (after emphasis is
	 * removed and whitespace trimmed).
	 *
	 * @param header the column header to look for, e.g. {@code P(yes | X = yes)}
	 * @return the table
	 * @throws AssertionError if no table has that column
	 */
	public Table tableWithColumn(String header) {
		for (Table table : tables()) {
			if (table.column(header) >= 0) {
				return table;
			}
		}
		throw new AssertionError("No table with a column \"" + header + "\" on " + path);
	}

	/** @return every pipe table on the page, in order */
	public List<Table> tables() {
		List<Table> tables = new ArrayList<Table>();
		int i = 0;
		while (i < lines.size()) {
			// a table is a header row, a delimiter row (|---|---|) and its body rows
			if (isRow(lines.get(i)) && i + 1 < lines.size() && lines.get(i + 1).trim().matches("\\|?\\s*:?-{3,}.*")) {
				List<String> header = cells(lines.get(i));
				List<List<String>> rows = new ArrayList<List<String>>();
				int j = i + 2;
				while (j < lines.size() && isRow(lines.get(j))) {
					rows.add(cells(lines.get(j)));
					j++;
				}
				tables.add(new Table(this, i + 1, header, rows));
				i = j;
			} else {
				i++;
			}
		}
		return tables;
	}

	/**
	 * Lines of fenced code blocks ({@code ```}) that match a pattern, e.g. the output of a command the
	 * page shows.
	 *
	 * @param pattern the pattern each returned line must match in full
	 * @return the matchers of the matching lines, in page order
	 */
	public List<Matcher> codeLinesMatching(Pattern pattern) {
		List<Matcher> found = new ArrayList<Matcher>();
		boolean inCode = false;
		for (String line : lines) {
			if (line.trim().startsWith("```")) {
				inCode = !inCode;
				continue;
			}
			Matcher m = pattern.matcher(line.trim());
			if (inCode && m.matches()) {
				found.add(m);
			}
		}
		return found;
	}

	private static boolean isRow(String line) {
		return line.trim().startsWith("|");
	}

	/** Splits a table row into trimmed cells without emphasis; {@code \|} stays inside its cell. */
	static List<String> cells(String row) {
		String text = row.trim();
		if (text.startsWith("|")) {
			text = text.substring(1);
		}
		if (text.endsWith("|") && !text.endsWith("\\|")) {
			text = text.substring(0, text.length() - 1);
		}
		List<String> cells = new ArrayList<String>();
		for (String cell : text.split("(?<!\\\\)\\|", -1)) {
			cells.add(cell.replace("\\|", "|").replace("**", "").replace("`", "").trim());
		}
		return cells;
	}

	/**
	 * Parses a number shown in a cell: {@code 9.24 %}, {@code **9,24 %**} or {@code 0.05}.
	 *
	 * @param cell the cell text
	 * @return the number as written (a percentage stays in percent)
	 * @throws AssertionError if the cell is not a single number
	 */
	static double number(String cell) {
		Matcher m = NUMBER.matcher(cell.trim());
		if (!m.matches()) {
			throw new AssertionError("Not a number: \"" + cell + "\"");
		}
		return Double.parseDouble(m.group(1).replace(',', '.'));
	}

	/**
	 * One pipe table of a page.
	 */
	public static final class Table {
		private final TutorialPage page;
		private final int line;
		private final List<String> header;
		private final List<List<String>> rows;

		Table(TutorialPage page, int line, List<String> header, List<List<String>> rows) {
			this.page = page;
			this.line = line;
			this.header = header;
			this.rows = rows;
		}

		/** @return the column headers */
		public List<String> header() {
			return Collections.unmodifiableList(header);
		}

		/** @return the body rows, each a list of cells */
		public List<List<String>> rows() {
			return Collections.unmodifiableList(rows);
		}

		/**
		 * @param name a column header
		 * @return its index, or -1 if the table has no such column
		 */
		public int column(String name) {
			return header.indexOf(name);
		}

		/**
		 * The key of a row: the first word of its first cell, e.g. {@code T} for "T Has tuberculosis".
		 *
		 * @param row a body row
		 * @return the key
		 */
		public static String key(List<String> row) {
			String first = row.get(0).trim();
			int space = first.indexOf(' ');
			return space < 0 ? first : first.substring(0, space);
		}

		/**
		 * The number in a column of a row.
		 *
		 * @param row a body row
		 * @param column a column index
		 * @return the number as written
		 */
		public double number(List<String> row, int column) {
			try {
				return TutorialPage.number(row.get(column));
			} catch (AssertionError e) {
				throw new AssertionError(where() + ", row " + key(row) + ", column \"" + header.get(column) + "\": "
						+ e.getMessage());
			}
		}

		/** @return a location for messages, e.g. {@code docs/x.md, table at line 12} */
		public String where() {
			return page.path() + ", table at line " + line;
		}

		@Override
		public String toString() {
			return where() + " " + header;
		}
	}

	/** @return {@code "docs/x.md"} */
	@Override
	public String toString() {
		return path;
	}

}
