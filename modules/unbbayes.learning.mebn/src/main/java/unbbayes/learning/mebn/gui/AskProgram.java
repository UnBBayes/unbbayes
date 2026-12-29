package unbbayes.learning.mebn.gui;

import org.json.JSONArray;
import org.json.JSONObject;

/** Answers the questions of the Ask page (#3023). {@link AskCommand} is the real one. */
interface AskProgram {

	/** A question about one column of one row. */
	final class Question {
		final String column;
		final int row;
		/** What the user left out or changed, as the file of {@code --known} has it. */
		final JSONArray changes;
		/** Whether it only lists what is known near the row. */
		final boolean list;
		/** Whether it also asks for the answer when only the links are known. */
		final boolean before;

		Question(String column, int row, JSONArray changes, boolean list, boolean before) {
			this.column = column;
			this.row = row;
			this.changes = changes;
			this.list = list;
			this.before = before;
		}
	}

	/** What became of a question. */
	final class Reply {
		/** The program isn't there. */
		static final Reply NO_PROGRAM = new Reply(null, null);
		/** What the program wrote, or null when there is no answer. */
		final JSONObject written;
		/** Why there is no answer, in the program's words. */
		final String error;
		/** The file it made, for a question that asks for one, or null (#4121). */
		final byte[] file;

		Reply(JSONObject written, String error) {
			this(written, error, null);
		}

		Reply(JSONObject written, String error, byte[] file) {
			this.written = written;
			this.error = error;
			this.file = file;
		}
	}

	/** Called once on the Swing thread, and not at all after the question was cancelled. */
	interface Asker {
		void answered(Reply reply);
	}

	/**
	 * Asks, and returns at once.
	 *
	 * @return what cancels the question
	 */
	Runnable ask(Question question, Asker asker);
}
