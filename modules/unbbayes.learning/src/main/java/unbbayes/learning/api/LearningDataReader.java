package unbbayes.learning.api;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import unbbayes.learning.api.LearningDataException.Kind;

/**
 * The choices for reading a file. Each method returns a new reader with that choice, so one that was used can't change.
 *
 * <pre>
 * LearningData data = LearningData.from(file).missing("-99").countColumn("count").read();
 * </pre>
 *
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningDataReader {

	private final File file;
	private final Set<String> missing;
	private final String countColumn;
	private final Character separator;
	private final boolean firstRowHasNames;

	LearningDataReader(File file) {
		this(file, Collections.<String>emptySet(), null, null, true);
		if (file == null) {
			throw new IllegalArgumentException("There is no file");
		}
	}

	private LearningDataReader(File file, Set<String> missing, String countColumn, Character separator,
			boolean firstRowHasNames) {
		this.file = file;
		this.missing = missing;
		this.countColumn = countColumn;
		this.separator = separator;
		this.firstRowHasNames = firstRowHasNames;
	}

	/** @param codes the values that also mean that a value is missing, besides {@code ?} and an empty cell */
	public LearningDataReader missing(String... codes) {
		Set<String> trimmed = new LinkedHashSet<String>();
		for (String code : codes) {
			trimmed.add(code.trim());
		}
		return new LearningDataReader(file, Collections.unmodifiableSet(trimmed), countColumn, separator, firstRowHasNames);
	}

	/** @param name the column that says how often each row occurs; null for none */
	public LearningDataReader countColumn(String name) {
		return new LearningDataReader(file, missing, name, separator, firstRowHasNames);
	}

	/** @param character what separates the values, such as {@code ';'}; a blank means any blanks and tabs */
	public LearningDataReader separator(char character) {
		if (character == '"' || character == '\n' || character == '\r') {
			throw new IllegalArgumentException("A quote or the end of a line can't separate the values");
		}
		return new LearningDataReader(file, missing, countColumn, character, firstRowHasNames);
	}

	/** @param yes false if the first row is a case too; the variables are then named V1, V2 and so on */
	public LearningDataReader firstRowHasNames(boolean yes) {
		return new LearningDataReader(file, missing, countColumn, separator, yes);
	}

	/** @return the file */
	public File getFile() {
		return file;
	}

	/** @return the values that mean missing, besides {@code ?} and an empty cell */
	public Set<String> getMissing() {
		return missing;
	}

	/** @return the column that says how often each row occurs, if one was chosen */
	public Optional<String> getCountColumn() {
		return Optional.ofNullable(countColumn);
	}

	/** @return the chosen separator; empty if the first row decides it, see {@link LearningData#getSeparator()} */
	public Optional<Character> getSeparator() {
		return Optional.ofNullable(separator);
	}

	/**
	 * @return what {@link #read()} separates the values with: the chosen character, or what the first row decides; also
	 *         when the file then can't be read as a table
	 * @throws IOException if the file can't be read
	 */
	public char findSeparator() throws IOException {
		return separator != null ? separator : decideSeparator(firstLines(text()));
	}

	/** @return whether the first row has the names */
	public boolean hasNamesInFirstRow() {
		return firstRowHasNames;
	}

	/**
	 * Reads the file, as UTF-8. In a file separated by blanks, {@code %} starts a comment, as in today's data files. In
	 * other files, a line before the names that starts with {@code %} and doesn't have the separator is a comment.
	 *
	 * @throws LearningDataException if the file isn't such a table; it names the line
	 * @throws IOException           if the file can't be read
	 */
	public LearningData read() throws IOException {
		String text = text();
		char by = separator != null ? separator : decideSeparator(firstLines(text));
		List<Row> rows = by == ' ' ? splitAtBlanks(text) : splitAt(text, by);
		if (rows.isEmpty()) {
			throw new LearningDataException(Kind.EMPTY, 0, 0, 0, "", "The file is empty");
		}
		List<String> namesInFile = names(rows);
		if (firstRowHasNames) {
			rows = rows.subList(1, rows.size());
		}
		return table(namesInFile, rows, by);
	}

	private String text() throws IOException {
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		// without the mark that Excel puts before a CSV file
		return text.startsWith("\uFEFF") ? text.substring(1) : text;
	}

	/**
	 * A comma, else a semicolon, as spreadsheets write in some languages, else any blanks. A semicolon after a {@code %}
	 * in a row with blanks is in a comment of a file separated by blanks, unless the next row has one too, as after a name
	 * such as {@code rate (%)}.
	 */
	private static char decideSeparator(List<String> lines) {
		String first = lines.isEmpty() ? "" : lines.get(0);
		if (first.indexOf(',') >= 0) {
			return ',';
		}
		int comment = first.indexOf('%');
		boolean noBlanks = first.trim().split("\\s+").length == 1;
		// the next row has a semicolon of its own, not one in a comment
		boolean asNext = lines.size() > 1 && lines.get(1).split("%", 2)[0].indexOf(';') >= 0;
		return first.indexOf(';') >= 0
				&& (noBlanks || asNext || comment < 0 || first.substring(0, comment).indexOf(';') >= 0) ? ';' : ' ';
	}

	/** One row of the file, with the line where it starts. */
	private static final class Row {
		private final int line;
		private final List<String> values;

		Row(int line, List<String> values) {
			this.line = line;
			this.values = values;
		}
	}

	/** @return the first two lines that have something and aren't comments */
	private static List<String> firstLines(String text) {
		List<String> lines = new ArrayList<String>();
		for (String line : text.split("\r\n|\r|\n", -1)) {
			if (!line.trim().isEmpty() && !line.trim().startsWith("%")) {
				lines.add(line);
				if (lines.size() == 2) {
					break;
				}
			}
		}
		return lines;
	}

	private static List<Row> splitAtBlanks(String text) {
		List<Row> rows = new ArrayList<Row>();
		int number = 0;
		for (String line : text.split("\r\n|\r|\n", -1)) {
			number++;
			int comment = line.indexOf('%');
			String values = (comment < 0 ? line : line.substring(0, comment)).trim();
			if (!values.isEmpty()) {
				rows.add(new Row(number, Arrays.asList(values.split("\\s+"))));
			}
		}
		return rows;
	}

	/** As RFC 4180: a value in double quotes can have the separator, the end of a line, and "" for one quote. */
	private static List<Row> splitAt(String text, char by) throws LearningDataException {
		List<Row> rows = new ArrayList<Row>();
		List<String> values = new ArrayList<String>();
		StringBuilder value = new StringBuilder();
		int line = 1, start = 1;
		boolean quoted = false;
		for (int i = 0; i <= text.length(); i++) {
			char c = i < text.length() ? text.charAt(i) : '\n';
			boolean newLine = c == '\n' || c == '\r';
			if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
				i++;
			}
			if (c == '%' && rows.isEmpty() && values.isEmpty() && value.toString().trim().isEmpty() && !quoted
					&& isComment(text, i, by)) {
				while (i + 1 < text.length() && text.charAt(i + 1) != '\n' && text.charAt(i + 1) != '\r') {
					i++;
				}
				continue; // the end of the line then ends an empty row, which is passed over
			}
			if (quoted) {
				if (i >= text.length()) {
					throw new LearningDataException(Kind.QUOTE_NOT_CLOSED, start, 0, 0, "", "a quoted value isn't closed");
				}
				if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
					value.append('"');
					i++;
				} else if (c == '"') {
					quoted = false;
				} else {
					value.append(newLine ? '\n' : c);
				}
			} else if (c == '"' && value.toString().trim().isEmpty()) {
				value.setLength(0);
				quoted = true;
			} else if (c == by || newLine) {
				values.add(value.toString().trim());
				value.setLength(0);
				if (newLine) {
					if (values.size() > 1 || !values.get(0).isEmpty()) { // not an empty line
						rows.add(new Row(start, values));
					}
					values = new ArrayList<String>();
				}
			} else {
				value.append(c);
			}
			if (newLine) {
				line++;
				start = quoted ? start : line;
			}
		}
		return rows;
	}

	/**
	 * @return whether the line that starts here, before the names, is a comment: it doesn't have the separator. In
	 *         {@code % body fat,age} the {@code %} belongs to a name
	 */
	private static boolean isComment(String text, int start, char by) {
		for (int i = start + 1; i < text.length() && text.charAt(i) != '\n' && text.charAt(i) != '\r'; i++) {
			if (text.charAt(i) == by) {
				return false;
			}
		}
		return true;
	}

	private List<String> names(List<Row> rows) throws LearningDataException {
		Row first = rows.get(0);
		List<String> names = new ArrayList<String>();
		for (int c = 1; c <= first.values.size(); c++) {
			String name = firstRowHasNames ? first.values.get(c - 1) : "V" + c;
			if (name.isEmpty()) {
				throw new LearningDataException(Kind.COLUMN_WITHOUT_NAME, first.line, c, 0, "", "column " + c + " has no name");
			}
			names.add(name);
		}
		return names;
	}

	/** A name or a state as today's learners read it from a CSV file: no blanks, commas or quotes. */
	private static String word(String value) {
		return value.replaceAll("[\\s,\"']+", "_");
	}

	private LearningData table(List<String> namesInFile, List<Row> rows, char by) throws LearningDataException {
		int columns = namesInFile.size();
		int countAt = -1;
		Set<String> seen = new HashSet<String>();
		List<String> used = new ArrayList<String>(), usedInFile = new ArrayList<String>();
		for (int c = 0; c < columns; c++) {
			String inFile = namesInFile.get(c), name = word(inFile);
			if (!seen.add(name)) {
				throw new LearningDataException(Kind.REPEATED_NAME, 0, 0, 0, name, "two columns are named " + name);
			}
			if (countColumn != null && (inFile.equals(countColumn) || name.equals(countColumn))) {
				countAt = c;
			} else {
				used.add(name);
				usedInFile.add(inFile);
			}
		}
		if (countColumn != null && countAt < 0) {
			throw new LearningDataException(Kind.NO_SUCH_COUNT_COLUMN, 0, 0, 0, countColumn,
					"no column is named " + countColumn);
		}
		if (rows.isEmpty()) {
			throw new LearningDataException(Kind.EMPTY, 0, 0, 0, "", "The file has no rows");
		}
		List<List<String>> states = new ArrayList<List<String>>();
		List<Map<String, Integer>> positions = new ArrayList<Map<String, Integer>>();
		for (int c = 0; c < used.size(); c++) {
			states.add(new ArrayList<String>());
			positions.add(new HashMap<String, Integer>());
		}
		int[][] table = new int[rows.size()][used.size()];
		int[] counts = countAt < 0 ? null : new int[rows.size()];
		for (int r = 0; r < table.length; r++) {
			Row row = rows.get(r);
			if (row.values.size() != columns) {
				throw new LearningDataException(Kind.WRONG_NUMBER_OF_VALUES, row.line, row.values.size(), columns, "",
						"it has " + row.values.size() + " values, but there are " + columns + " columns");
			}
			for (int c = 0, u = 0; c < columns; c++) {
				String value = row.values.get(c);
				if (c == countAt) {
					counts[r] = countOf(value);
					if (counts[r] < 0) {
						throw new LearningDataException(Kind.NOT_A_COUNT, row.line, 0, 0, value,
								"the count \"" + value + "\" isn't a whole number");
					}
					continue;
				}
				table[r][u] = value.isEmpty() || value.equals("?") || missing.contains(value) ? -1
						: position(word(value), states.get(u), positions.get(u));
				u++;
			}
		}
		return new LearningData(used, usedInFile, states, table, counts, true, this, by);
	}

	/** Today's learners take "Yes" and "yes" as one state, with the first spelling. */
	private static int position(String state, List<String> states, Map<String, Integer> positions) {
		String key = state.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
		Integer position = positions.get(key);
		if (position == null) {
			position = states.size();
			positions.put(key, position);
			states.add(state);
		}
		return position;
	}

	/** @return a whole number of at least 0, also when written as 3.0; -1 for anything else */
	static int countOf(String value) {
		return value.matches("[0-9]{1,9}(\\.0+)?") ? Integer.parseInt(value.replaceAll("\\..*", "")) : -1;
	}
}
