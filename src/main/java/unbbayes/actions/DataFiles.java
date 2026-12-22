package unbbayes.actions;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/**
 * Reads load_data's data files (#1089): the variables' names from the first line, then one case
 * per line. A {@code .csv} file is RFC 4180 (commas, quotes for values with commas or line breaks);
 * any other file is UnBBayes' learning text format, values separated by tabs or spaces, with
 * {@code %} starting a comment. Files are UTF-8 (a byte-order mark is skipped).
 * <p>
 * The limits are checked while reading, so a file too large is refused before it fills the
 * memory: its size in bytes first, then its number of rows. Errors name the line, never a value.
 */
final class DataFiles {

	private DataFiles() {
	}

	/** The columns and the rows of a file, values as text; empty values stay "" for DataTable. */
	static final class Read {
		final List<String> columns;
		final List<String[]> rows;

		Read(List<String> columns, List<String[]> rows) {
			this.columns = columns;
			this.rows = rows;
		}
	}

	/** @return true if the file is read as CSV, by its extension. */
	static boolean isCsv(File file) {
		return file.getName().toLowerCase(Locale.ROOT).endsWith(".csv");
	}

	/**
	 * @param file     the file, already resolved inside the allowed folders
	 * @param maxRows  the most cases accepted
	 * @param maxBytes the largest file accepted
	 * @return its columns and rows
	 * @throws ActionException {@link ActionException#TOO_LARGE} past a limit,
	 *                         {@link ActionException#INVALID_ARGUMENTS} if the file is not UTF-8 text in
	 *                         its format or a line has the wrong number of values,
	 *                         {@link ActionException#IO_ERROR} if it cannot be read
	 */
	static Read read(File file, int maxRows, long maxBytes) throws ActionException {
		if (file.length() > maxBytes) {
			throw new ActionException(ActionException.TOO_LARGE, file.getName() + " has " + file.length()
					+ " bytes; the limit here is " + maxBytes, "Use fewer rows or columns, or a sample of the data.");
		}
		byte[] bytes;
		try {
			bytes = Files.readAllBytes(file.toPath());
		} catch (IOException e) {
			throw new ActionException(ActionException.IO_ERROR, "cannot read " + file.getName() + ": " + e.getMessage());
		}
		if (bytes.length > maxBytes) { // it grew since length()
			throw new ActionException(ActionException.TOO_LARGE, file.getName() + " has more than " + maxBytes
					+ " bytes; the limit here is " + maxBytes);
		}
		String text;
		try {
			text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(bytes)).toString();
		} catch (CharacterCodingException e) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, file.getName() + " is not UTF-8 text",
					"Save it as UTF-8 (plain text or CSV).");
		}
		if (text.startsWith("﻿")) {
			text = text.substring(1);
		}
		return isCsv(file) ? csv(file.getName(), text, maxRows) : whitespace(file.getName(), text, maxRows);
	}

	private static Read csv(String name, String text, int maxRows) throws ActionException {
		List<String> columns = null;
		List<String[]> rows = new ArrayList<String[]>();
		try (Reader reader = new StringReader(text);
				CSVParser parser = CSVFormat.RFC4180.withIgnoreEmptyLines(true).withIgnoreSurroundingSpaces(true)
						.parse(reader)) {
			for (CSVRecord record : parser) {
				String[] values = new String[record.size()];
				for (int i = 0; i < values.length; i++) {
					values[i] = record.get(i);
				}
				if (columns == null) {
					columns = Arrays.asList(values);
					continue;
				}
				add(name, rows, values, columns.size(), parser.getCurrentLineNumber(), maxRows);
			}
		} catch (IOException | IllegalStateException e) {
			// commons-csv reports a quote left open as an IOException (wrapped in an
			// IllegalStateException by the iterator), with the line where it gave up
			throw new ActionException(ActionException.INVALID_ARGUMENTS, name + " is not valid CSV: "
					+ (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()),
					"Check its quotes: a value with a comma, a quote or a line break is written \"like, this\".");
		}
		return result(name, columns, rows);
	}

	private static Read whitespace(String name, String text, int maxRows) throws ActionException {
		List<String> columns = null;
		List<String[]> rows = new ArrayList<String[]>();
		String[] lines = text.split("\r\n|\r|\n", -1);
		for (int l = 0; l < lines.length; l++) {
			String line = lines[l];
			int comment = line.indexOf('%');
			if (comment >= 0) {
				line = line.substring(0, comment);
			}
			line = line.trim();
			if (line.isEmpty()) {
				continue;
			}
			String[] values = line.split("[ \t]+");
			if (columns == null) {
				columns = Arrays.asList(values);
			} else {
				add(name, rows, values, columns.size(), l + 1, maxRows);
			}
		}
		return result(name, columns, rows);
	}

	private static void add(String name, List<String[]> rows, String[] values, int columns, long line, int maxRows)
			throws ActionException {
		if (values.length != columns) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, name + ", line " + line + ": " + values.length
					+ " value" + (values.length == 1 ? "" : "s") + "; the first line names " + columns + " column"
					+ (columns == 1 ? "" : "s"));
		}
		if (rows.size() == maxRows) {
			throw new ActionException(ActionException.TOO_LARGE, name + " has more than " + maxRows
					+ " rows; the limit here is " + maxRows, "Use a sample of the rows.");
		}
		rows.add(values);
	}

	private static Read result(String name, List<String> columns, List<String[]> rows) throws ActionException {
		if (columns == null) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, name + " is empty",
					"Its first line names the columns, then one case per line.");
		}
		return new Read(columns, rows);
	}
}
