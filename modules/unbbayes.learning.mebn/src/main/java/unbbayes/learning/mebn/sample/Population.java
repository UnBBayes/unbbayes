package unbbayes.learning.mebn.sample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The known entities of one sampled world and the relations given as data (#1911).
 * <p>
 * A relation "given as data" is a parentless resident node whose value comes from the population, never from the MTheory (plan amendment 2,
 * section 2.6): rule V2, one argument and an entity as value (for example {@code Location(obj) = rgn}), or rule V3, two arguments and a
 * true-or-false value; or a gate, one argument and a true-or-false value (a subclass given as data, which a context reads, such as
 * {@code isProcurementFinished(c1)}). Everything else is sampled by UnBBayes with these relations as findings. A context that reads a variable the
 * population does not give is left unknown, and UnBBayes then fails while grounding, so every variable a context reads must be given.
 * Arguments go in the resident node's argument order (its argument numbers), which the grounding checks against the types.
 * <p>
 * The JSON form is
 * <pre>
 * {"entities": {"Region": ["r1", "r2"], "TimeStep": ["T0", "T1"]},
 *  "relations": [{"node": "Location", "args": ["o1"], "value": "r1"}, {"node": "Linked", "args": ["a", "b"], "value": "true"}]}
 * </pre>
 * The order of a type's names is kept: for an ordered type (such as {@code TimeStep}) it is the order of the instances, first to last.
 * Instances are immutable once built.
 */
public final class Population {

	/** One given relation: a resident node, its argument instances and its value (an entity name, or {@code true}/{@code false}). */
	public static final class Relation {
		private final String node;
		private final List<String> args;
		private final String value;

		/**
		 * @param node  the resident node's name in the MTheory
		 * @param args  the names of its argument instances, in the node's argument order
		 * @param value an entity name (rule V2) or {@code true}/{@code false} (rule V3)
		 */
		public Relation(String node, List<String> args, String value) {
			this.node = node;
			this.args = Collections.unmodifiableList(new ArrayList<String>(args));
			this.value = value;
		}

		/** @return the resident node's name */
		public String getNode() {
			return node;
		}

		/** @return the argument instance names, in argument order */
		public List<String> getArgs() {
			return args;
		}

		/** @return the value: an entity name or {@code true}/{@code false} */
		public String getValue() {
			return value;
		}

		@Override
		public String toString() {
			return node + args + " = " + value;
		}
	}

	private final Map<String, List<String>> entities;
	private final List<Relation> relations;

	/**
	 * @param entities  entity names per type name, in order (the map's iteration order is kept)
	 * @param relations the given relations
	 */
	public Population(Map<String, List<String>> entities, List<Relation> relations) {
		Map<String, List<String>> copy = new LinkedHashMap<String, List<String>>();
		for (Map.Entry<String, List<String>> e : entities.entrySet()) {
			copy.put(e.getKey(), Collections.unmodifiableList(new ArrayList<String>(e.getValue())));
		}
		this.entities = Collections.unmodifiableMap(copy);
		this.relations = Collections.unmodifiableList(new ArrayList<Relation>(relations));
	}

	/**
	 * Reads the JSON form described in the class comment.
	 *
	 * @param json the population object
	 * @return the population it describes
	 * @throws JSONException when a key is missing or has the wrong type
	 */
	public static Population fromJson(JSONObject json) throws JSONException {
		Map<String, List<String>> entities = new LinkedHashMap<String, List<String>>();
		JSONObject types = json.getJSONObject("entities");
		// JSONObject does not keep key order; sort the type names so that a world is built the same way on every run
		List<String> typeNames = new ArrayList<String>(types.keySet());
		Collections.sort(typeNames);
		for (String type : typeNames) {
			JSONArray names = types.getJSONArray(type);
			List<String> list = new ArrayList<String>();
			for (int i = 0; i < names.length(); i++) {
				list.add(names.getString(i));
			}
			entities.put(type, list);
		}
		List<Relation> relations = new ArrayList<Relation>();
		JSONArray rels = json.optJSONArray("relations");
		for (int i = 0; rels != null && i < rels.length(); i++) {
			JSONObject r = rels.getJSONObject(i);
			JSONArray a = r.getJSONArray("args");
			List<String> args = new ArrayList<String>();
			for (int k = 0; k < a.length(); k++) {
				args.add(a.getString(k));
			}
			relations.add(new Relation(r.getString("node"), args, r.getString("value")));
		}
		return new Population(entities, relations);
	}

	/** @return entity names per type, in order; unmodifiable */
	public Map<String, List<String>> getEntities() {
		return entities;
	}

	/** @return the given relations; unmodifiable */
	public List<Relation> getRelations() {
		return relations;
	}
}
