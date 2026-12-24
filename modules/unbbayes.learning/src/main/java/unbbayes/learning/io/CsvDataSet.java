package unbbayes.learning.io;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Reads comma-separated data sets (CSV with a header row) for the Learning plug-in (#1084).
 *
 * <p>The two readers ({@code ConstructionController} for the dialog and {@code TextModeConstructionController}
 * for the API) parse a whitespace-separated table whose first row names the variables. Rather than teach both
 * tokenizers a second syntax, a CSV file is converted to that table before they see it, so the learners, the
 * compacted-file column and the missing-value handling stay exactly as they are:
 *
 * <ul>
 * <li>fields follow RFC 4180: separated by commas, optionally in double quotes, with {@code ""} for a quote
 *     inside a quoted field; a quoted field may hold commas and line breaks;</li>
 * <li>a leading UTF-8 byte order mark (Excel's "CSV UTF-8") is dropped;</li>
 * <li>surrounding spaces are trimmed, and a run of whitespace, commas or quotes ({@code "}, {@code '}) inside a
 *     (quoted) value becomes one {@code _}, because the table is whitespace-separated ({@code "No visit"} becomes the state
 *     {@code No_visit}); with no comma left, the table is never read as CSV a second time;</li>
 * <li>an empty field is a missing value and becomes the missing-value token ({@code ?}); so does a field equal to
 *     one of the markers the caller declares, such as {@code -99} (#1308). Only declared values are missing: a
 *     category such as {@code None} stays a state unless it is declared;</li>
 * <li>blank lines are skipped.</li>
 * </ul>
 *
 * <p>A file is read as CSV when its name ends in {@code .csv}, or when its first non-blank line has a comma.
 * Whitespace data sets name their variables without commas, so every existing {@code .txt} file is read as
 * before (the golden tests pin this).
 *
 * <p>{@link #read(Reader, String, Set)} also counts the missing values of each column, for a report to the user.
 */
public final class CsvDataSet {

	/** The extension of comma-separated data sets, without the dot. */
	public static final String EXTENSION = "csv";

	private CsvDataSet() {
	}

	/**
	 * Opens a data set file for the readers: the file's own bytes for a whitespace data set, or its CSV
	 * converted to the whitespace table.
	 *
	 * @param file         the data set
	 * @param missingToken the token the readers take as a missing value; an empty CSV field becomes it
	 * @return a stream of the whitespace table, which supports {@code mark} and {@code reset}
	 * @throws IOException if the file can't be read, or a quoted CSV field is not closed
	 */
	public static InputStream open(File file, String missingToken) throws IOException {
		return open(file, missingToken, Collections.<String>emptySet());
	}

	/**
	 * As {@link #open(File, String)}, with declared missing-value markers (#1308).
	 *
	 * @param file           the data set
	 * @param missingToken   the token the readers take as a missing value
	 * @param missingMarkers CSV values that also mean "missing", compared after trimming, e.g. {@code -99}; a
	 *                       blank field is always missing. Not used for a whitespace data set.
	 * @return a stream of the whitespace table
	 * @throws IOException if the file can't be read, or a quoted CSV field is not closed
	 */
	public static InputStream open(File file, String missingToken, Set<String> missingMarkers) throws IOException {
		byte[] bytes = Files.readAllBytes(file.toPath());
		return open(bytes, isCsvFile(file), missingToken, missingMarkers);
	}

	/**
	 * Converts the data if it is CSV; returns it unchanged otherwise.
	 *
	 * @param bytes        the data set, UTF-8
	 * @param forceCsv     true to read it as CSV whatever its first line says (a {@code .csv} file)
	 * @param missingToken the token the readers take as a missing value
	 * @return a stream of the whitespace table
	 * @throws IOException if a quoted CSV field is not closed
	 */
	public static InputStream open(byte[] bytes, boolean forceCsv, String missingToken) throws IOException {
		return open(bytes, forceCsv, missingToken, Collections.<String>emptySet());
	}

	/**
	 * As {@link #open(byte[], boolean, String)}, with declared missing-value markers (#1308).
	 *
	 * @param bytes          the data set, UTF-8
	 * @param forceCsv       true to read it as CSV whatever its first line says
	 * @param missingToken   the token the readers take as a missing value
	 * @param missingMarkers CSV values that also mean "missing", e.g. {@code -99}; blank is always missing
	 * @return a stream of the whitespace table
	 * @throws IOException if a quoted CSV field is not closed
	 */
	public static InputStream open(byte[] bytes, boolean forceCsv, String missingToken, Set<String> missingMarkers)
			throws IOException {
		// Excel's "CSV UTF-8" starts with a byte order mark; left in, it becomes part of the first variable's
		// name (review of #1660). It is dropped for a whitespace table too, which can carry one the same way.
		int start = hasUtf8Bom(bytes) ? 3 : 0;
		String text = new String(bytes, start, bytes.length - start, StandardCharsets.UTF_8);
		if (!forceCsv && !looksLikeCsv(text)) {
			return new ByteArrayInputStream(bytes, start, bytes.length - start);
		}
		return new ByteArrayInputStream(read(new StringReader(text), missingToken, missingMarkers).getTable()
				.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * @param file a data set
	 * @return the column names as the header row of a CSV file gives them (trimmed), before {@link #open} changes
	 *         them to names without spaces, commas and quotes; null for a whitespace data set
	 * @throws IOException if the file can't be read, or a quoted field of its header is not closed
	 */
	public static List<String> readColumns(File file) throws IOException {
		byte[] bytes = Files.readAllBytes(file.toPath());
		int start = hasUtf8Bom(bytes) ? 3 : 0;
		String text = new String(bytes, start, bytes.length - start, StandardCharsets.UTF_8);
		if (!isCsvFile(file) && !looksLikeCsv(text)) {
			return null;
		}
		List<String> columns = new ArrayList<String>();
		for (List<String> record : parse(new StringReader(text), true)) {
			for (String field : record) {
				columns.add(field.trim());
			}
		}
		return columns;
	}

	private static boolean isCsvFile(File file) {
		return file.getName().toLowerCase(Locale.ROOT).endsWith("." + EXTENSION);
	}

	/** @return whether the data starts with the UTF-8 byte order mark (EF BB BF) */
	private static boolean hasUtf8Bom(byte[] bytes) {
		return bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF;
	}

	/**
	 * @param text a data set
	 * @return whether its first non-blank, non-comment line has a comma: the header row of a CSV file
	 */
	public static boolean looksLikeCsv(String text) {
		for (String line : text.split("\r\n|\r|\n", -1)) {
			String trimmed = line.trim();
			// '%' starts a comment line in the whitespace format (setColsConstraints)
			if (trimmed.isEmpty() || trimmed.startsWith("%")) {
				continue;
			}
			return trimmed.indexOf(',') >= 0;
		}
		return false;
	}

	/**
	 * Converts CSV to the whitespace table the readers parse: one line per record, values separated by one
	 * space.
	 *
	 * @param csv          the CSV text, header row first
	 * @param missingToken what an empty field becomes
	 * @return the table, each line ending in {@code \n}
	 * @throws IOException if a quoted field is not closed
	 */
	public static String toTable(Reader csv, String missingToken) throws IOException {
		return read(csv, missingToken, Collections.<String>emptySet()).getTable();
	}

	/**
	 * Converts CSV to the whitespace table and counts each column's missing values (#1308).
	 *
	 * @param csv            the CSV text, header row first
	 * @param missingToken   what a missing value becomes
	 * @param missingMarkers values that also mean "missing", compared after trimming and case-sensitively (e.g.
	 *                       {@code -99}, {@code NA}); a blank field is always missing. The header row is never
	 *                       changed. Null means none.
	 * @return the table, the column names and the missing count of each column
	 * @throws IOException if a quoted field is not closed
	 */
	public static Reading read(Reader csv, String missingToken, Set<String> missingMarkers) throws IOException {
		Set<String> markers = new HashSet<String>();
		if (missingMarkers != null) {
			for (String marker : missingMarkers) {
				markers.add(marker.trim());
			}
		}
		StringBuilder out = new StringBuilder();
		List<String> columns = null;
		List<Integer> missing = new ArrayList<Integer>();
		for (List<String> record : parse(csv)) {
			// a blank line parses as one empty field: skip it rather than read a row of missing values
			if (isBlank(record)) {
				continue;
			}
			boolean header = columns == null;
			if (header) {
				columns = new ArrayList<String>();
			}
			for (int i = 0; i < record.size(); i++) {
				if (i > 0) {
					out.append(' ');
				}
				String field = record.get(i).trim();
				if (header) {
					columns.add(field);
					missing.add(0);
					out.append(value(field, missingToken));
				} else if (field.isEmpty() || markers.contains(field)) {
					if (i < missing.size()) {
						missing.set(i, missing.get(i) + 1);
					}
					out.append(missingToken);
				} else {
					out.append(value(field, missingToken));
				}
			}
			out.append('\n');
		}
		int[] counts = new int[missing.size()];
		for (int i = 0; i < counts.length; i++) {
			counts[i] = missing.get(i);
		}
		return new Reading(out.toString(), columns == null ? Collections.<String>emptyList() : columns, counts);
	}

	/** A CSV data set converted to the whitespace table, with each column's missing-value count (#1308). */
	public static final class Reading {
		private final String table;
		private final List<String> columns;
		private final int[] missing;

		Reading(String table, List<String> columns, int[] missing) {
			this.table = table;
			this.columns = Collections.unmodifiableList(columns);
			this.missing = missing;
		}

		/** @return the whitespace table, header first */
		public String getTable() {
			return table;
		}

		/** @return the column names, as the header row gives them (trimmed) */
		public List<String> getColumns() {
			return columns;
		}

		/**
		 * @param column a column's index
		 * @return how many of its values were blank or a declared marker
		 */
		public int getMissingCount(int column) {
			return missing[column];
		}

		/** @return each column's name and missing count, in column order */
		public Map<String, Integer> getMissingCounts() {
			Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
			for (int i = 0; i < columns.size(); i++) {
				counts.put(columns.get(i), missing[i]);
			}
			return counts;
		}
	}

	private static boolean isBlank(List<String> record) {
		return record.size() == 1 && record.get(0).trim().isEmpty();
	}

	/** One field as a token of the table: trimmed, inner whitespace, commas and quotes as '_', empty as the missing token. */
	private static String value(String field, String missingToken) {
		String trimmed = field.trim();
		if (trimmed.isEmpty()) {
			return missingToken;
		}
		// StreamTokenizer keeps its default quote characters (" and '), so a quote left in a value would start a
		// quoted string that runs on to the next quote, swallowing the values between (review of #1660); a
		// quote becomes '_' with the whitespace and the commas: Alzheimer's is read as Alzheimer_s.
		return trimmed.replaceAll("[\\s,\"']+", "_");
	}

	/**
	 * Splits CSV into records of fields (RFC 4180). A field in double quotes may hold commas, line breaks and
	 * {@code ""} for one quote; {@code \r\n}, {@code \n} and {@code \r} all end a record.
	 */
	static List<List<String>> parse(Reader reader) throws IOException {
		return parse(reader, false);
	}

	/** @param headerOnly whether to stop after the first record that isn't a blank line, and return only that one */
	private static List<List<String>> parse(Reader reader, boolean headerOnly) throws IOException {
		// mark/reset steps back one character after a closing quote or a '\r'
		Reader in = reader.markSupported() ? reader : new java.io.BufferedReader(reader);
		List<List<String>> records = new ArrayList<List<String>>();
		List<String> record = new ArrayList<String>();
		StringBuilder field = new StringBuilder();
		boolean quoted = false;
		boolean any = false; // the current record has started
		int c;
		while ((c = in.read()) != -1) {
			any = true;
			if (quoted) {
				if (c == '"') {
					in.mark(1);
					int next = in.read();
					if (next == '"') {
						field.append('"'); // "" is one quote inside a quoted field
					} else {
						quoted = false;
						if (next != -1) {
							in.reset(); // step back: next belongs to what follows
						}
					}
				} else {
					field.append((char) c);
				}
			} else if (c == '"' && field.toString().trim().isEmpty()) {
				field.setLength(0); // spaces before an opening quote are not part of the value
				quoted = true;
			} else if (c == ',') {
				record.add(field.toString());
				field.setLength(0);
			} else if (c == '\n' || c == '\r') {
				if (c == '\r') {
					in.mark(1);
					int next = in.read();
					if (next != '\n' && next != -1) {
						in.reset(); // step back: next belongs to what follows
					}
				}
				record.add(field.toString());
				if (headerOnly && !isBlank(record)) {
					return Collections.singletonList(record);
				}
				records.add(record);
				record = new ArrayList<String>();
				field.setLength(0);
				any = false;
			} else {
				field.append((char) c);
			}
		}
		if (quoted) {
			throw new IOException("A quoted CSV field is not closed (record " + (records.size() + 1) + ")");
		}
		if (any) {
			record.add(field.toString());
			if (headerOnly && !isBlank(record)) {
				return Collections.singletonList(record);
			}
			records.add(record);
		}
		return headerOnly ? Collections.<List<String>>emptyList() : records;
	}
}
