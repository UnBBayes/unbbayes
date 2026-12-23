package unbbayes.learning.mebn;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The names a learned theory gives its entity types, relations and templates, as identifiers UnBBayes accepts (#2700).
 * <p>
 * {@code mebn-learning import} names a template after its table and column, {@code Table.Column}. UnBBayes' table compiler
 * reads a node name as letters, digits and underscores only, so a dot in a resident's name breaks every table that names it
 * ({@code TableFunctionMalformedException: ... : = : Unexpected token}): the MTheory opens but no question about it can be
 * answered. The exporter therefore writes each name as {@link #of(String)} and keeps the way back ({@link #plan}), which the
 * export report carries as {@code names}.
 * <p>
 * The rule leaves a valid name as it is and is idempotent ({@code of(of(x)).equals(of(x))}), so a command that takes a node
 * name ({@code query}, a findings file) can accept the learner's name and the written one alike. The Python package applies
 * the same rule ({@code mebn_learning.mtheory.identifier}).
 */
public final class Identifiers {

	private Identifiers() {
	}

	/**
	 * The identifier of {@code name}: each dot becomes two underscores ({@code Object.ObjectType} -> {@code Object__ObjectType}),
	 * each other character that is not an ASCII letter, digit or underscore becomes one underscore, and a name that does not
	 * start with a letter gets the prefix {@code x}. A name that is already an identifier is returned as it is.
	 * <p>
	 * The name is read by Unicode code point, not by UTF-16 unit, so a character outside the Basic Multilingual Plane (an
	 * emoji, which Java stores as two units) gives one underscore, as in the Python side's {@code mtheory.identifier}, which
	 * reads code points (#2709). A combining mark is a code point of its own and gives one underscore on both sides.
	 *
	 * @param name a name of the theory (not null)
	 * @return the name as UnBBayes reads it
	 */
	public static String of(String name) {
		StringBuilder b = new StringBuilder(name.length() + 4);
		for (int i = 0; i < name.length();) {
			int c = name.codePointAt(i);
			i += Character.charCount(c); // two UTF-16 units outside the BMP: still one character (#2709)
			if (c == '.') {
				b.append("__");
			} else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') {
				b.append((char) c);
			} else {
				b.append('_');
			}
		}
		if (b.length() == 0 || !isAsciiLetter(b.charAt(0))) {
			b.insert(0, 'x');
		}
		return b.toString();
	}

	/**
	 * The names of a theory's schema (its entity types, relations and templates) that {@link #of} changes, each with its
	 * identifier, in name order. Two names that would get the same identifier, or a name whose identifier is another name of
	 * the schema, are refused: the export could not tell them apart.
	 *
	 * @param schema the theory's {@code schema} ({@code types}, {@code fks}, {@code attrs})
	 * @return original name -> identifier, only for the names that change
	 * @throws IllegalArgumentException naming both names, on a collision
	 */
	public static Map<String, String> plan(JSONObject schema) throws JSONException {
		Map<String, String> all = new TreeMap<String, String>();
		JSONArray types = schema.getJSONArray("types");
		for (int i = 0; i < types.length(); i++) {
			all.put(types.getString(i), of(types.getString(i)));
		}
		JSONArray fks = schema.getJSONArray("fks");
		for (int i = 0; i < fks.length(); i++) {
			String n = fks.getJSONObject(i).getString("name");
			all.put(n, of(n));
		}
		JSONArray attrs = schema.getJSONArray("attrs");
		for (int i = 0; i < attrs.length(); i++) {
			String n = attrs.getJSONObject(i).getString("name");
			all.put(n, of(n));
		}
		Map<String, String> byIdentifier = new TreeMap<String, String>();
		for (Map.Entry<String, String> e : all.entrySet()) {
			String other = byIdentifier.put(e.getValue(), e.getKey());
			if (other != null) {
				throw new IllegalArgumentException("The names '" + other + "' and '" + e.getKey()
						+ "' would both be written as '" + e.getValue() + "' in UnBBayes; rename one of them");
			}
		}
		Map<String, String> changed = new LinkedHashMap<String, String>();
		for (Map.Entry<String, String> e : all.entrySet()) {
			if (!e.getKey().equals(e.getValue())) {
				changed.put(e.getKey(), e.getValue());
			}
		}
		return changed;
	}

	/**
	 * A copy of {@code json} in which every object key and every string value equal to a key of {@code names} is replaced by
	 * its value; other strings, numbers and booleans are kept, wherever they are. The exporter uses {@link #renameTheory} and
	 * {@link #renameReport}, which replace names in their positions only, so a data value spelled like a name is kept (#2711).
	 *
	 * @param json a JSONObject, JSONArray or a leaf value
	 * @param names the replacements (exact matches only)
	 * @return the renamed copy (a leaf that is not renamed is returned as it is)
	 */
	public static Object rename(Object json, Map<String, String> names) throws JSONException {
		if (json instanceof JSONObject) {
			JSONObject in = (JSONObject) json;
			JSONObject out = new JSONObject();
			for (Iterator<String> it = in.keys(); it.hasNext();) {
				String k = it.next();
				out.put(renamed(k, names), rename(in.get(k), names));
			}
			return out;
		}
		if (json instanceof JSONArray) {
			JSONArray in = (JSONArray) json;
			JSONArray out = new JSONArray();
			for (int i = 0; i < in.length(); i++) {
				out.put(rename(in.get(i), names));
			}
			return out;
		}
		if (json instanceof String) {
			return renamed((String) json, names);
		}
		return json;
	}

	/** The keys of a theory whose string value is a name of the schema: a type, relation or template. */
	private static final Set<String> THEORY_NAME_KEYS = new HashSet<String>(
			Arrays.asList("name", "src", "dst", "etype", "entity_type", "attr", "fk"));
	/** The keys of a theory whose array holds names of the schema. */
	private static final Set<String> THEORY_NAME_LISTS = new HashSet<String>(Arrays.asList("types", "order"));
	/** The keys of a theory whose object is keyed by names of the schema (templates, and types for the subclasses). */
	private static final Set<String> THEORY_NAME_MAPS = new HashSet<String>(Arrays.asList("families", "subs"));

	/**
	 * A copy of a theory ({@code mebn-learning-theory/1}) with the schema's names replaced in the schema's positions only (#2711):
	 * the keys of {@code families} and {@code schema.subs}, the arrays {@code schema.types} and {@code schema.order}, and the
	 * string values under {@code name}, {@code src}, {@code dst}, {@code etype}, {@code entity_type}, {@code attr} and {@code fk},
	 * wherever they are (an arc's path, a feature, a related slot). Every other string is kept as it is, even one spelled like a
	 * name: a description or a row label, a source, an aggregator, the format, a subclass name (in {@code schema.subs},
	 * {@code subclass_shares} and a gate's {@code sub}). {@link #rename} replaces any string equal to a name, wherever it is.
	 * <p>
	 * A theory holds no data values: no entity instance names and no state names (a state is a number of states), so an instance
	 * spelled like a name ({@code Region.TerrainType}) can only be in a findings file, whose values {@link Findings#written} never
	 * renames (it changes the keys of its sections only).
	 *
	 * @param theory the learner's theory (not changed)
	 * @param names the replacements (exact matches only), from {@link #plan}
	 * @return the renamed copy
	 */
	public static JSONObject renameTheory(JSONObject theory, Map<String, String> names) throws JSONException {
		return (JSONObject) renameAt(theory, names, THEORY_NAME_KEYS, THEORY_NAME_LISTS, THEORY_NAME_MAPS, null);
	}

	/**
	 * A copy of an export report with the names replaced in their positions only (#2711): the keys of {@code families} and the
	 * {@code family} of each {@code hub_counts} entry. The report's own words are kept, even when a name's identifier is spelled
	 * the same: a template named {@code not exported} is written {@code not_exported}, which is also a {@code fidelity}.
	 *
	 * @param report the export report (not changed)
	 * @param names the replacements, here identifier -> the learner's name ({@link #inverse} of the plan)
	 * @return the renamed copy
	 */
	public static JSONObject renameReport(JSONObject report, Map<String, String> names) throws JSONException {
		return (JSONObject) renameAt(report, names, Collections.singleton("family"), Collections.<String> emptySet(),
				Collections.singleton("families"), null);
	}

	private static Object renameAt(Object json, Map<String, String> names, Set<String> nameKeys, Set<String> nameLists,
			Set<String> nameMaps, String key) throws JSONException {
		if (json instanceof JSONObject) {
			JSONObject in = (JSONObject) json;
			JSONObject out = new JSONObject();
			boolean keyedByName = key != null && nameMaps.contains(key);
			for (Iterator<String> it = in.keys(); it.hasNext();) {
				String k = it.next();
				Object v = in.get(k);
				Object renamedValue;
				if (v instanceof String && nameKeys.contains(k)) {
					renamedValue = renamed((String) v, names);
				} else if (v instanceof JSONArray && nameLists.contains(k)) {
					JSONArray a = (JSONArray) v;
					JSONArray b = new JSONArray();
					for (int i = 0; i < a.length(); i++) {
						Object e = a.get(i);
						b.put(e instanceof String ? renamed((String) e, names) : e);
					}
					renamedValue = b;
				} else {
					renamedValue = renameAt(v, names, nameKeys, nameLists, nameMaps, k);
				}
				out.put(keyedByName ? renamed(k, names) : k, renamedValue);
			}
			return out;
		}
		if (json instanceof JSONArray) {
			JSONArray in = (JSONArray) json;
			JSONArray out = new JSONArray();
			for (int i = 0; i < in.length(); i++) {
				out.put(renameAt(in.get(i), names, nameKeys, nameLists, nameMaps, key));
			}
			return out;
		}
		return json;
	}

	/** The inverse of a plan: identifier -> original name. */
	public static Map<String, String> inverse(Map<String, String> plan) {
		Map<String, String> out = new TreeMap<String, String>();
		for (Map.Entry<String, String> e : plan.entrySet()) {
			out.put(e.getValue(), e.getKey());
		}
		return out;
	}

	private static boolean isAsciiLetter(char c) {
		return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
	}

	private static String renamed(String s, Map<String, String> names) {
		String r = names.get(s);
		return r == null ? s : r;
	}
}
