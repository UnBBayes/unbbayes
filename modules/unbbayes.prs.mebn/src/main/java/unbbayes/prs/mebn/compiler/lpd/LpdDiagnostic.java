package unbbayes.prs.mebn.compiler.lpd;

/** One error in an LPD script: where it is, a code that does not change with the language, and a message for the author (#2602). */
public final class LpdDiagnostic {

	/** What is wrong. */
	public enum Code {
		/** the grammar needs something else here */
		EXPECTED,
		/** an {@code if} without its {@code else} */
		MISSING_ELSE
	}

	private final Code code;
	private final int start;
	private final int end;
	private final int line;
	private final int column;
	private final String message;

	LpdDiagnostic(Code code, int start, int end, int line, int column, String message) {
		this.code = code;
		this.start = start;
		this.end = end;
		this.line = line;
		this.column = column;
		this.message = message;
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

	/** @return {@link #getMessage()} */
	@Override
	public String toString() {
		return message;
	}
}
