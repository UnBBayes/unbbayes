package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ResourceBundle;
import java.util.Locale;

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
		/** a name after {@code any} or {@code all} that is not a variable of the MFrag: a warning in today's scripts, an error in LPD 2 */
		UNKNOWN_VARIABLE,
		/** LPD 2: a name with a letter that needs back-quotes, such as an accented one */
		NAME_NEEDS_QUOTES,
		/** LPD 2: a variable that can stand for several entities, outside a set */
		UNBOUND_VARIABLE,
		/** LPD 2, a warning: no parent has a variable of the set, so the set never has a member (#4192) */
		EMPTY_SET,
		/** LPD 2: the model has no entity type with this name */
		UNKNOWN_TYPE,
		/** LPD 2: the same state, variable or {@code let} twice in one place */
		DUPLICATE_NAME,
		/** LPD 2: a comparison between different types, or an order between values that have none */
		WRONG_TYPE,
		/** LPD 2: a parent used as a condition although it isn't Boolean */
		NOT_BOOLEAN,
		/** LPD 2: a branch that is not a distribution for the node */
		NOT_A_DISTRIBUTION,
		/** LPD 2: a distribution where the value is fixed, after {@code =} */
		NOT_DETERMINED,
		/** LPD 2: the numbers of a row can't add up to 1 */
		WRONG_SUM,
		/** LPD 2: a number outside its limits, such as a probability above 1 */
		OUT_OF_RANGE,
		/** LPD 2, a warning: a parent has the name of a function, and wins */
		SHADOWED_FUNCTION,
		/** LPD 2, a warning: the model has no entity with this name now; whether it matters is decided when the network is built */
		MISSING_ENTITY,
		/** LPD 2: a part of the language that this version can't compile yet */
		NOT_BUILT_YET,
		/** translation: a warning, because the condition can give another answer in LPD 2 when a parent isn't in the network */
		CAN_CHANGE,
		/** translation: a warning, because a name without arguments stands for several parents */
		SEVERAL_PARENTS,
		/** translation: a part of the old script that LPD 2 can't say, or a script that isn't valid */
		NOT_TRANSLATED
	}

	private final Code code;
	private final int start;
	private final int end;
	private final int line;
	private final int column;
	private final String message;
	private final String expected;
	private final boolean inCondition;
	private final String fix;

	private LpdDiagnostic(Code code, int start, int end, int line, int column, String message, String expected,
			boolean inCondition, String fix) {
		this.code = code;
		this.start = start;
		this.end = end;
		this.line = line;
		this.column = column;
		this.message = message;
		this.expected = expected;
		this.inCondition = inCondition;
		this.fix = fix;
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
		return new LpdDiagnostic(code, start, end, line, column, MessageFormat.format(text(pattern), all), null, false, null);
	}

	/** @return the error of a script that needs {@code expected} where {@code found} is */
	static LpdDiagnostic expected(String source, int start, int end, String expected, String found, boolean inCondition) {
		LpdDiagnostic error = at(source, Code.EXPECTED, start, end, "ExpectedButFoundAt", expected, found);
		return new LpdDiagnostic(error.code, start, end, error.line, error.column, error.message, expected, inCondition, null);
	}

	/** @return this diagnostic with a fix; the text it is about must be exactly what the fix replaces */
	LpdDiagnostic withFix(String text) {
		return new LpdDiagnostic(code, start, end, line, column, message, expected, inCondition, text);
	}

	/** @return what to write instead of the text from {@link #getStart()} to {@link #getEnd()}, or null if there is no such simple fix */
	public String getFix() {
		return fix;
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

	/**
	 * @param table   the node whose table it is
	 * @param message a message that starts with its place, as {@link #getMessage()} does
	 * @return the message for somebody who doesn't have the script open
	 */
	public static String inTable(String table, String message) {
		return MessageFormat.format(text("TableHas"), table, message.substring(0, 1).toLowerCase(Locale.ROOT) + message.substring(1));
	}

	/** @return {@link #getMessage()} */
	@Override
	public String toString() {
		return message;
	}
}
