package unbbayes.learning.mebn.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Timer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.learning.mebn.gui.AskProgram.Question;
import unbbayes.learning.mebn.gui.AskProgram.Reply;
import unbbayes.learning.mebn.gui.AskResult.Value;
import unbbayes.learning.mebn.gui.AskTables.Matches;
import unbbayes.learning.mebn.gui.AskTables.Table;

/**
 * The question on the Ask page (#3023): the column and the row, what is known near it with the user's changes, and the answer. The page can be built
 * again at any time and shows the same. One question goes on at a time: after each change what is known is listed again, because a value that is left out
 * can bring in others. Swing thread only.
 */
final class AskModel {

	interface Listener {
		/** Something other than the time changed. */
		void changed();

		/** A second passed while the program works. */
		void tick();
	}

	enum Doing {
		NOTHING, LISTING, ASKING
	}

	/** What the user made of a value: another state, or left out, or both. */
	static final class Change {
		/** The state to use, or null for the one in the tables. */
		Integer state;
		/** The number that the user typed, or null. */
		Double number;
		boolean leftOut;
	}

	final AskTables tables;
	private final AskProgram program;
	private final Map<String, Change> changes = new LinkedHashMap<String, Change>();
	private final Timer clock = new Timer(1000, new ActionListener() {
		public void actionPerformed(ActionEvent e) {
			seconds++;
			listener.tick();
		}
	});
	/** The place on the page of each value, by its {@link Value#id}. */
	private final Map<String, Integer> order = new HashMap<String, Integer>();
	private Listener listener;
	private String column;
	private List<String> typed;
	/** What was found for {@link #typed}; null until it is needed. */
	private Matches matching;
	private int row = -1;
	private AskResult known, answer;
	private boolean everLeftOut;
	/** The answer without any known value. No change can alter it, so it is asked for once for a row. */
	private AskResult before;
	private boolean changedSince;
	private Doing doing = Doing.NOTHING;
	private Runnable cancel;
	private int seconds;
	private Reply failed;

	AskModel(AskTables tables, AskProgram program) {
		this.tables = tables;
		this.program = program;
		column = tables.columns.get(0);
		typed = blank();
	}

	void setListener(Listener listener) {
		this.listener = listener;
	}

	// ---- the row and the column

	String getColumn() {
		return column;
	}

	Table table() {
		return tables.tableOf(column);
	}

	/** Asks about another column. Of the same table, the row stays. */
	void setColumn(String wanted) {
		if (wanted.equals(column)) {
			return;
		}
		Table old = table();
		column = wanted;
		int kept = old == table() ? row : -1;
		if (old != table()) {
			typed = blank();
		}
		choose(kept);
	}

	private List<String> blank() {
		return new ArrayList<String>(Collections.nCopies(table().keyColumns.size(), ""));
	}

	/** @return what is in the field of each column of the key */
	List<String> getTyped() {
		return Collections.unmodifiableList(typed);
	}

	/** The user typed in a field. The row that was chosen is no longer meant, unless its key is what the fields say. */
	void type(int part, String text) {
		if (text.equals(typed.get(part))) {
			return;
		}
		matching = null;
		typed.set(part, text);
		int whole = isKeyComplete() ? table().row(typed) : -1;
		if (whole >= 0 && table().key(whole).equals(typed) && matching().count == 1) {
			choose(whole); // nothing longer begins like this key
		} else if (row >= 0) {
			choose(-1);
		} else {
			listener.changed();
		}
	}

	/** @return the rows that match what was typed */
	Matches matching() {
		if (matching == null) {
			matching = table().matching(typed);
		}
		return matching;
	}

	/** @return why the row whose whole key was typed was left out in Data, or null when it wasn't, or a row with this key is there. Other rows can still match a part of what was typed */
	/** @return whether a question had to leave out linked rows since the run was opened */
	boolean hasEverLeftOut() {
		return everLeftOut;
	}

	AskTables.LeftOut leftOut() {
		if (!isKeyComplete()) {
			return null;
		}
		List<String> key = new ArrayList<String>();
		for (String t : typed) {
			key.add(t.trim());
		}
		int same = table().row(key);
		return same >= 0 && table().key(same).equals(key) ? null : tables.leftOut(table(), key);
	}

	/** @return whether every field of the key has something in it */
	boolean isKeyComplete() {
		for (String t : typed) {
			if (t.trim().isEmpty()) {
				return false;
			}
		}
		return true;
	}

	boolean isAnythingTyped() {
		for (String t : typed) {
			if (!t.trim().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** @return the chosen row, or -1 */
	int getRow() {
		return row;
	}

	/** Chooses a row, or none with -1, and lists what is known near it. */
	void choose(int wanted) {
		stop();
		matching = null;
		row = wanted;
		known = null;
		answer = null;
		before = null;
		failed = null;
		changedSince = false;
		changes.clear();
		order.clear();
		if (row >= 0) {
			typed = new ArrayList<String>(table().key(row));
			list();
		} else {
			listener.changed();
		}
	}

	// ---- what is known

	/** @return what is known near the row, or null before it was listed */
	AskResult getKnown() {
		return known;
	}

	/** @return what the user made of a value; nothing when it is as in the tables */
	Change changeOf(Value value) {
		Change c = changes.get(value.id());
		return c == null ? new Change() : c;
	}

	/** @return the number of the state that the answer is given, also while the value is left out */
	int stateOf(Value value) {
		Change c = changeOf(value);
		return c.state == null ? value.inTables.state : c.state;
	}

	boolean isUsed(Value value) {
		return !changeOf(value).leftOut;
	}

	boolean isAnythingChanged() {
		return !changes.isEmpty();
	}

	void use(Value value, boolean use) {
		Change c = changeOf(value);
		if (c.leftOut == !use) {
			return;
		}
		c.leftOut = !use;
		keep(value, c);
	}

	/** Gives the model another value than the tables'. @param number what the user typed, or null for a state that was picked */
	void set(Value value, int state, Double number) {
		Change c = changeOf(value);
		if (stateOf(value) == state && (number == null ? c.number == null : number.equals(c.number))) {
			return;
		}
		c.state = state == value.inTables.state && number == null ? null : Integer.valueOf(state);
		c.number = number;
		keep(value, c);
	}

	private void keep(Value value, Change c) {
		if (c.leftOut || c.state != null) {
			changes.put(value.id(), c);
		} else {
			changes.remove(value.id());
		}
		change();
	}

	/** Takes every value from the tables again. */
	void reset() {
		changes.clear();
		change();
	}

	private void change() {
		stop();
		changedSince |= answer != null;
		answer = null;
		failed = null;
		list();
	}

	/** The file of {@code --known}: a value whose state is the tables' own isn't in it. */
	private JSONArray changes() {
		JSONArray all = new JSONArray();
		for (Map.Entry<String, Change> e : changes.entrySet()) {
			int at = e.getKey().lastIndexOf('#');
			Change c = e.getValue();
			all.put(new JSONObject().put("node", e.getKey().substring(0, at)).put("row", Integer.parseInt(e.getKey().substring(at + 1)))
					.put("state_number", c.leftOut ? JSONObject.NULL : c.state));
		}
		return all;
	}

	// ---- the program

	private void list() {
		start(Doing.LISTING, new Question(column, row, changes(), true, false));
	}

	/** @return whether there is a row to ask about, and nothing going on */
	boolean canAsk() {
		return known != null && doing == Doing.NOTHING;
	}

	void ask() {
		if (canAsk()) {
			answer = null;
			failed = null;
			start(Doing.ASKING, new Question(column, row, changes(), false, before == null));
		}
	}

	private void start(final Doing what, final Question question) {
		doing = what;
		seconds = 0;
		clock.restart();
		cancel = program.ask(question, new AskProgram.Asker() {
			public void answered(Reply reply) {
				end();
				AskResult said = null;
				try {
					said = reply.written == null ? null : new AskResult(reply.written);
				} catch (JSONException e) {
					reply = new Reply(null, String.valueOf(e.getMessage()));
				}
				if (said == null) {
					failed = reply;
				} else if (what == Doing.LISTING) {
					arrange(said.known);
					known = said;
				} else {
					answer = said;
					everLeftOut |= said.leftOut > 0;
					changedSince = false;
					before = question.before ? said : before;
				}
				listener.changed();
			}
		});
		listener.changed();
	}

	/**
	 * Values that can change the answer come first, and among them those of the asked row. This is decided when a value is first listed: no change moves
	 * it to another place.
	 */
	private void arrange(List<Value> values) {
		final Table mine = table();
		for (int rank = 0; rank < 4; rank++) {
			for (Value v : values) {
				boolean own = tables.tableOf(v.column) == mine && v.row == row;
				if (rank == (v.used ? 0 : 2) + (own ? 0 : 1) && !order.containsKey(v.id())) {
					order.put(v.id(), order.size());
				}
			}
		}
		Collections.sort(values, new Comparator<Value>() {
			public int compare(Value a, Value b) {
				return order.get(a.id()) - order.get(b.id());
			}
		});
	}

	private void end() {
		doing = Doing.NOTHING;
		cancel = null;
		clock.stop();
	}

	/** Stops the program, if it works. Nothing else changes. */
	private void stop() {
		if (cancel != null) {
			Runnable c = cancel;
			end();
			c.run();
		}
	}

	/** The user doesn't want to wait. A row whose list was stopped has nothing to show, so it isn't chosen any more. */
	void cancel() {
		boolean noList = doing == Doing.LISTING;
		stop();
		if (noList) {
			known = null;
			row = -1;
			changes.clear();
			changedSince = false;
		}
		listener.changed();
	}

	/** The page goes away for good. */
	void close() {
		stop();
	}

	Doing getDoing() {
		return doing;
	}

	/** @return how long the program has worked on this */
	int getSeconds() {
		return seconds;
	}

	/** @return the answer to what the page shows now, or null */
	AskResult getAnswer() {
		return answer;
	}

	/** @return an answer whose {@link AskResult#before} is for this row, or null */
	AskResult getBefore() {
		return before;
	}

	/** @return why the last question has no answer, or null */
	Reply getFailed() {
		return failed;
	}

	/** @return whether there was an answer, and the user has changed what is known since */
	boolean isChangedSince() {
		return changedSince;
	}
}
