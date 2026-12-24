package unbbayes.learning.api;

import java.io.IOException;

/**
 * A file that can't be read as a table, with the line. {@link #getMessage()} is English, for programs; a window writes
 * its own sentence from the parts.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public class LearningDataException extends IOException {

	private static final long serialVersionUID = 1L;

	/** What is wrong. */
	public enum Kind {
		/** The file has no row of names, or no rows at all. */
		EMPTY,
		/** A row doesn't have as many values as there are columns: {@link #getFound()} and {@link #getExpected()}. */
		WRONG_NUMBER_OF_VALUES,
		/** A quoted value has no closing quote. */
		QUOTE_NOT_CLOSED,
		/** A column has no name: {@link #getFound()} is its position, from 1. */
		COLUMN_WITHOUT_NAME,
		/** Two columns have the same name: {@link #getText()}. */
		REPEATED_NAME,
		/** The count column isn't in the file: {@link #getText()}. */
		NO_SUCH_COUNT_COLUMN,
		/** A count isn't a whole number of at least 0: {@link #getText()}. */
		NOT_A_COUNT
	}

	private final Kind kind;
	private final int line;
	private final int found;
	private final int expected;
	private final String text;

	LearningDataException(Kind kind, int line, int found, int expected, String text, String message) {
		super((line > 0 ? "Line " + line + ": " : "") + message);
		this.kind = kind;
		this.line = line;
		this.found = found;
		this.expected = expected;
		this.text = text;
	}

	/** @return what is wrong */
	public Kind getKind() {
		return kind;
	}

	/** @return the line of the file where the row starts, from 1; 0 if it is about the whole file */
	public int getLine() {
		return line;
	}

	/** @return the number that was found, for the kinds that say so; otherwise 0 */
	public int getFound() {
		return found;
	}

	/** @return the number that was expected, for the kinds that say so; otherwise 0 */
	public int getExpected() {
		return expected;
	}

	/** @return the name or value it is about; empty if there is none */
	public String getText() {
		return text;
	}
}
