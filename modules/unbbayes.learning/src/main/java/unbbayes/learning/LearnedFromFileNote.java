package unbbayes.learning;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import unbbayes.prs.Network;

/**
 * The note <i>learned from a file</i> on a network whose arcs or tables come from the user's file (#3409). The
 * Assistant reads it, and asks before an online model sees such a network.
 * <p>
 * It is a property of the network, a text with one JSON object. #3408 fixed its form, which can't change any more:
 *
 * <pre>
 * {"version": 1, "columns": ["Smoking", "Age", "Cancer"], "id": "a0e2c7d8-81b7-47e2-9549-9301d5fb5ce3"}
 * </pre>
 *
 * The columns are those the network was learned from, as the file writes them. The id is new each time, so that a yes
 * for one file is no yes for another file with the same columns. Nothing else goes in: no name of a file or folder, no
 * number of rows, no value.
 * <p>
 * A Core that doesn't know the note keeps it while the network is open and doesn't save it.
 */
public final class LearnedFromFileNote {

	/** The name of the network's property. */
	public static final String PROPERTY = "unbbayes.learnedFromFile";

	private static final int VERSION = 1;

	private LearnedFromFileNote() {
	}

	/**
	 * Writes the note. Call it last, when all nodes, arcs and tables are there: a change of the structure can clear a
	 * network's properties.
	 * <p>
	 * If the network has a note already, the new one has the old columns, then the new ones, and a new id. A note that
	 * can't be read stays as it is, because it already means that the person has to be asked.
	 *
	 * @param network the network; nothing happens if it is null
	 * @param columns the columns it was learned from, as written in the file and in the file's order
	 */
	public static void write(Network network, Collection<String> columns) {
		if (network == null) {
			return;
		}
		Set<String> all = new LinkedHashSet<String>();
		Object old = network.getProperty(PROPERTY);
		if (old != null) {
			all = columnsOf(old);
			if (all == null) {
				return;
			}
		}
		all.addAll(columns);
		network.addProperty(PROPERTY, new JSONObject().put("version", VERSION).put("columns", new JSONArray(all))
				.put("id", UUID.randomUUID().toString()).toString());
	}

	/** @return the columns of a note, or null if it can't be read, by the rules of #3408 */
	private static Set<String> columnsOf(Object text) {
		if (!(text instanceof String)) {
			return null;
		}
		try {
			JSONTokener tokens = new JSONTokener((String) text);
			JSONObject note = new JSONObject(tokens);
			if (tokens.nextClean() != 0 || !(note.opt("version") instanceof Number)
					|| ((Number) note.opt("version")).doubleValue() != VERSION // 1.0 is 1 for Core, too
					|| !(note.opt("id") instanceof String) || note.getString("id").isEmpty()) {
				return null;
			}
			Set<String> columns = new LinkedHashSet<String>();
			JSONArray names = note.getJSONArray("columns");
			for (int i = 0; i < names.length(); i++) {
				if (!(names.get(i) instanceof String)) {
					return null;
				}
				columns.add(names.getString(i));
			}
			return columns.isEmpty() ? null : columns;
		} catch (JSONException e) {
			return null;
		}
	}
}
