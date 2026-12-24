package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ResourceBundle;

/** One error or warning in an LPD script: where it is, a code that does not change with the language, and a message for the author (#2602). */
public final class LpdDiagnostic {

	/** What is wrong. */
	public enum Code {
		/** the grammar needs something else here */
		EXPECTED,
		/** an {@code if} without its {@code else} */
		MISSING_ELSE,
		/** LPD 2: a named distribution where a number is needed, as a part of a formula or in a {@code let} */
		DISTRIBUTION_IN_FORMULA,
		/** a condition is on a name that is not a parent or a variable of the MFrag */
		UNKNOWN_PARENT,
		/** the parent has no such state, or the variable no such entity, and it is not something to compare with either */
		UNKNOWN_STATE,
		/** the arguments are not those of a parent, or the name takes none */
		WRONG_ARGUMENTS,
		/** a name in an expression that is not a state or a variable given a value before */
		UNDECLARED_VALUE,
		/** a warning: a parent that has none of the variables after the {@code any} or {@code all} of its condition */
		UNMATCHED_PARENT,
		/** text where a number is needed */
		NOT_A_NUMBER,
		/** a state gets a probability before a nested {@code if} */
		STATE_BEFORE_IF,
		/** neither the language nor a plug-in has this function */
		UNKNOWN_FUNCTION,
		/** a warning: a variable of the script that nothing uses, which is often a misspelt state */
		UNUSED_VARIABLE,
		/** a warning: a name after {@code any} or {@code all} that is not a variable of the MFrag */
		UNKNOWN_VARIABLE
	}

	private final Code code;
	private final int start;
	private final int end;
	private final int line;
	private final int column;
	private final String message;
	private final String expected;
	private final boolean inCondition;

	private LpdDiagnostic(Code code, int start, int end, int line, int column, String message, String expected,
			boolean inCondition) {
		this.code = code;
		this.start = start;
		this.end = end;
		this.line = line;
		this.column = column;
		this.message = message;
		this.expected = expected;
		this.inCondition = inCondition;
	}

	/** @return the text of the compiler's resources, in the user's language */
	static String text(String key) {
		return ResourceBundle.getBundle(unbbayes.prs.mebn.compiler.resources.Resources.class.getName()).getString(key);
	}

	/**
	 * @param source  the script
	 * @param pattern the message's key; {0} is the line and {1} the column
	 * @param args    from {2} on
	 * @return the error, with its line and column worked out
	 */
	static LpdDiagnostic at(String source, Code code, int start, int end, String pattern, String... args) {
		int line = 1;
		int lineStart = 0;
		for (int i = 0; i < start; i++) {
			if (source.charAt(i) == '\n') {
				line++;
				lineStart = i + 1;
			}
		}
		int column = start - lineStart + 1;
		Object[] all = new Object[args.length + 2];
		all[0] = String.valueOf(line);
		all[1] = String.valueOf(column);
		System.arraycopy(args, 0, all, 2, args.length);
		return new LpdDiagnostic(code, start, end, line, column, MessageFormat.format(text(pattern), all), null, false);
	}

	/** @return the error of a script that needs {@code expected} where {@code found} is */
	static LpdDiagnostic expected(String source, int start, int end, String expected, String found, boolean inCondition) {
		LpdDiagnostic error = at(source, Code.EXPECTED, start, end, "ExpectedButFoundAt", expected, found);
		return new LpdDiagnostic(error.code, start, end, error.line, error.column, error.message, expected, inCondition);
	}

	/** @return what is wrong */
	public Code getCode() {
		return code;
	}

	/** @return the offset in the script of the first character it is about; the script's length if the script ends too soon */
	public int getStart() {
		return start;
	}

	/** @return the offset just after the last character it is about */
	public int getEnd() {
		return end;
	}

	/** @return the line, from 1 */
	public int getLine() {
		return line;
	}

	/** @return the column, from 1 */
	public int getColumn() {
		return column;
	}

	/** @return the message, in the user's language, with the line and column */
	public String getMessage() {
		return message;
	}

	/** @return for {@link Code#EXPECTED}, what was expected, as the message shows it; else null */
	public String getExpected() {
		return expected;
	}

	/** @return for {@link Code#EXPECTED}, whether the place is in the condition of an {@code if}; else false */
	public boolean isInCondition() {
		return inCondition;
	}

	/** @return {@link #getMessage()} */
	@Override
	public String toString() {
		return message;
	}
}
