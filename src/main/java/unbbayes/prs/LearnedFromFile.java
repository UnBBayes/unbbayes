package unbbayes.prs;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * The note <i>learned from a file</i> of a network (issue #3408): which columns of a file its numbers come from, and a random
 * number. A program that sends a network somewhere can ask first, because such a network shows what was in somebody's file.
 * <p>
 * The note is the network's property {@link #PROPERTY}, a text with one JSON object:
 * <pre>{"version": 1, "columns": ["Smoking", "Cancer"], "id": "a0e2c7d8-81b7-47e2-9549-9301d5fb5ce3"}</pre>
 * <ul>
 * <li><b>Only a network without the property has no note.</b> A text that can't be read still means <i>learned from a file</i>, with
 * unknown columns: {@link #isReadable()} is false, and whoever needs the person's consent asks every time.</li>
 * <li><b>The id is new each time data is added.</b> So two files with the same columns never share one agreement.</li>
 * <li><b>The note never holds</b> the file's name or folder, the number of cases, a value from the data, or what the person agreed
 * to. Its id and its text aren't meant for a language model.</li>
 * </ul>
 * The note stays when nodes, arcs or tables change, and {@link Network#clear()} removes it.
 */
public final class LearnedFromFile {

	/** The name of the network's property that holds the note. */
	public static final String PROPERTY = "unbbayes.learnedFromFile";

	private static final int VERSION = 1;

	private final List<String> columns;
	private final String id;

	private LearnedFromFile(List<String> columns, String id) {
		this.columns = Collections.unmodifiableList(columns);
		this.id = id;
	}

	/** @return the network's note, or null if it has none */
	public static LearnedFromFile of(Graph network) {
		String text = textOf(network);
		return text == null ? null : read(text);
	}

	/** @return false if the note can't be read: the network was learned from a file, but nobody knows from which columns */
	public boolean isReadable() {
		return id != null;
	}

	/** @return the names of the columns, in the file's order; empty if the note can't be read */
	public List<String> getColumns() {
		return columns;
	}

	/** @return the random number to keep an agreement under, or null if the note can't be read */
	public String getId() {
		return id;
	}

	/**
	 * Notes that the network's numbers come from a file. Call it last, when the nodes, arcs and tables are there.
	 * <p>
	 * If the network already has a note, its columns stay and the new ones follow, with a new id, because an agreement for the first
	 * file doesn't cover the second. A note that can't be read stays as it is.
	 * @param columns the names of the columns that were used, as in the file and in its order
	 */
	public static void add(Graph network, Collection<String> columns) {
		LearnedFromFile old = of(network);
		if (old != null && !old.isReadable()) {
			return;
		}
		Set<String> all = new LinkedHashSet<String>();
		if (old != null) {
			all.addAll(old.columns);
		}
		all.addAll(columns);
		setText(network, inAscii(new JSONObject().put("version", VERSION).put("columns", new JSONArray(all))
				.put("id", UUID.randomUUID().toString()).toString()));
	}

	/**
	 * Notes that part of another network came into this one, as when nodes are pasted: their tables bring its numbers along.
	 * <p>
	 * Nothing changes if the other network has no note, or if both have the same one. A note of the other network that can't be read
	 * replaces this network's, because from now on nobody knows all the columns.
	 * @param text the other network's note, from {@link #textOf(Graph)}; null for none
	 */
	public static void addFrom(Graph network, String text) {
		if (text == null || text.equals(textOf(network))) {
			return;
		}
		LearnedFromFile other = read(text);
		LearnedFromFile mine = of(network);
		if (other.isReadable()) {
			add(network, other.columns);
		} else if (mine == null || mine.isReadable()) {
			setText(network, text);
		}
	}

	/** @return the note's text as it is, to store it or to put it back later with {@link #setText(Graph, String)}; null for none */
	public static String textOf(Graph network) {
		Object value = network == null ? null : network.getProperty(PROPERTY);
		return value == null ? null : value.toString();
	}

	/** Puts back a text from {@link #textOf(Graph)}, also one that can't be read. Null removes the note. */
	public static void setText(Graph network, String text) {
		if (text == null) {
			network.removeProperty(PROPERTY);
		} else {
			network.addProperty(PROPERTY, text);
		}
	}

	/**
	 * The text for a file whose encoding isn't known: characters outside ASCII become JSON's backslash, u and four digits, so it
	 * says the same.
	 * @return the text itself if it isn't JSON, because only JSON reads these escapes
	 */
	public static String inAscii(String text) {
		if (parse(text) == null) {
			return text;
		}
		StringBuilder ret = new StringBuilder();
		for (char c : text.toCharArray()) {
			ret.append(c < 0x7f ? String.valueOf(c) : String.format("\\u%04x", (int) c));
		}
		return ret.toString();
	}

	private static LearnedFromFile read(String text) {
		LearnedFromFile unreadable = new LearnedFromFile(Collections.<String>emptyList(), null);
		JSONObject note = parse(text);
		if (note == null) {
			return unreadable;
		}
		Object version = note.opt("version");
		JSONArray names = note.optJSONArray("columns");
		Object id = note.opt("id");
		if (!(version instanceof Number) || ((Number) version).doubleValue() != VERSION || names == null || names.length() == 0
				|| !(id instanceof String) || ((String) id).isEmpty()) {
			return unreadable;
		}
		List<String> columns = new ArrayList<String>();
		for (Object name : names) {
			if (!(name instanceof String)) {
				return unreadable;
			}
			columns.add((String) name);
		}
		return new LearnedFromFile(columns, (String) id);
	}

	/** @return null if the text isn't one JSON object and nothing else */
	private static JSONObject parse(String text) {
		try {
			JSONTokener tokens = new JSONTokener(text);
			JSONObject ret = new JSONObject(tokens);
			return tokens.nextClean() == 0 ? ret : null;
		} catch (JSONException e) {
			return null;
		}
	}
}
