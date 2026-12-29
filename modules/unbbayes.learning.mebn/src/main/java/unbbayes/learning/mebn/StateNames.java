package unbbayes.learning.mebn;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * The names of an exported MTheory's states, made from the values in the user's tables (#3013): {@code Tracked}, not
 * {@code Object__ObjectType_s1}.
 * <p>
 * A value is any text, and a state name is not: a table script reads it as ASCII letters, digits and underscores, without looking at
 * upper and lower case, and the file is an ontology where a name stands for one thing. So {@link #written} makes a name from a value,
 * and {@link #plan} makes the names of a column unique and keeps them off every other name of the MTheory. The mapping file has the way
 * back. Two columns can share a state name, as {@code Tracked} in the Vehicle Identification example.
 * <p>
 * The learner knows a state by its number. UnBBayes lists a node's states by name, so the order is kept beside the MTheory
 * ({@link #remember}, {@link #of}); a file that is opened again gets it from the mapping.
 */
final class StateNames {

	/** The format of the mapping file. */
	static final String FORMAT = "mebn-learning-mapping/1";

	/** What the learner itself calls the state of the values it merged, and of the empty cells. */
	static final String OTHER = "other", MISSING = "missing";

	/**
	 * Names that mean something else, in lower case: the words of a table script, the Boolean states, the names PR-OWL defines in the file's
	 * ontology, and the names of PowerLoom, which holds the findings, that it doesn't take as a value (tests compare them with the PR-OWL file and
	 * with every name PowerLoom has).
	 */
	static final Set<String> RESERVED = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
			// the table script
			"if", "else", "all", "any", "have", "default", "cardinality", "min", "max", "uniform",
			// PR-OWL 1
			"absurd", "and", "argrelationship", "boolean", "booleanrvstate", "builtinrv", "categoricalrvstate", "categorylabel", "condrelationship",
			"context", "declarativedist", "domain_mfrag", "domain_res", "entity", "equalto", "exemplar", "exists", "false", "finding_input",
			"finding_mfrag", "finding_res", "forall", "generative_input", "hasargnumber", "hasargterm", "hasargument", "hasconditionant",
			"hascontextinstance", "hascontextnode", "hasdeclaration", "hasexemplar", "hasinnerterm", "hasinputinstance", "hasinputnode", "hasmfrag",
			"hasnode", "hasovariable", "hasparent", "hasparentname", "hasparentstate", "haspossiblevalues", "hasprobassign", "hasprobdist",
			"hasresidentnode", "hasstatename", "hasstateprob", "hastype", "hasuid", "hasverticalposition", "identity", "iff", "implies", "input",
			"isargtermin", "isargumentof", "isconditionantof", "iscontextinstanceof", "iscontextnodein", "isdefault", "isexemplarin",
			"isgloballyexclusive", "isinnertermof", "isinputinstanceof", "isinputnodein", "ismfragof", "isnodefrom", "isovariablein", "isparentof",
			"ispossiblevalueof", "isprobassignin", "isprobdistof", "isrepbyskolem", "isresidentnodein", "issubsby", "istypeof", "metaentity", "mfrag",
			"mtheory", "node", "not", "objectentity", "or", "ovariable", "probassign", "probdist", "representsovar", "resident",
			"simpleargrelationship", "subsovar", "true", "typelabel",
			// PowerLoom: what MEBN writes its commands with (a state called Assert hides the command from then on), then what isn't taken as a value
			"assert", "ask", "defconcept", "deffunction", "defrelation", "deny", "presume", "retrieve",
			"array", "clash", "class", "cons", "demon", "description", "dictionary", "interval", "iterator", "justification", "keyword", "logic", "object", "pli",
			"sequence", "skolem", "slot", "slotref", "stella", "stream", "surrogate", "svseq", "symbol", "table", "ticktock", "timestamp", "type", "unknown",
			"vector", "void", "vseq", "wrapper")));

	/** Goes before a word that can't stand alone: {@code value_3}, {@code value_max}. */
	private static final String PREFIX = "value_";

	private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

	/** A group of numbers, as the import writes it: {@code (-inf, 5]}, {@code (5, 12]}, {@code (12, +inf]}. */
	private static final Pattern GROUP = Pattern.compile("\\((-inf|[-+.0-9e]+), (\\+inf|[-+.0-9e]+)\\]");

	private static final Map<MultiEntityBayesianNetwork, Map<String, List<String>>> ORDER = Collections
			.synchronizedMap(new WeakHashMap<MultiEntityBayesianNetwork, Map<String, List<String>>>());

	private StateNames() {
	}

	/** Keeps the state names of each node of {@code mebn} (by the node's name) in the learner's order. */
	static void remember(MultiEntityBayesianNetwork mebn, Map<String, List<String>> names) {
		ORDER.put(mebn, new TreeMap<String, List<String>>(names));
	}

	/** Adds one node to what {@link #remember} keeps. */
	static void remember(MultiEntityBayesianNetwork mebn, String node, List<String> names) {
		Map<String, List<String>> all = ORDER.get(mebn);
		if (all == null) {
			all = new TreeMap<String, List<String>>();
			ORDER.put(mebn, all);
		}
		all.put(node, names);
	}

	/** The state names of {@code node} in the learner's order, or null when they are not known. */
	static List<String> of(MultiEntityBayesianNetwork mebn, String node) {
		Map<String, List<String>> names = ORDER.get(mebn);
		return names == null ? null : names.get(node);
	}

	/**
	 * A name for a value. One that is a name already stays as it is. In any other, accents go ({@code São Paulo} is {@code Sao_Paulo}), and so does what is not a letter or a digit, with one underscore
	 * for each run of it between two that stay. A minus sign before a digit is written out, and a group of numbers in words
	 * ({@code above_5_up_to_12}). What does not start with a letter gets {@link #PREFIX} in front. A value with nothing left (not one Latin letter or
	 * digit) gives an empty text.
	 */
	static String written(String value) {
		if (NAME.matcher(value).matches()) {
			return value;
		}
		Matcher group = GROUP.matcher(value);
		if (group.matches()) {
			String low = group.group(1).equals("-inf") ? "" : "above_" + plain(group.group(1));
			String high = group.group(2).equals("+inf") ? "" : "up_to_" + plain(group.group(2));
			return low.isEmpty() && high.isEmpty() ? "any_number" : low + (low.isEmpty() || high.isEmpty() ? "" : "_") + high;
		}
		String s = plain(value);
		return s.isEmpty() || isLetter(s.charAt(0)) ? s : PREFIX + s;
	}

	/**
	 * {@code inactive} is {@code Inactive}: the table compiler of the released MEBN plug-ins, up to 1.23.1, takes an entry that starts with a
	 * small i for an {@code if}, unless it is the first of its row.
	 */
	private static String capitalI(String name) {
		return name.startsWith("i") ? "I" + name.substring(1) : name;
	}

	private static String plain(String value) {
		// NFKD also writes a wide or a small form as the plain letter or digit it stands for
		String d = Normalizer.normalize(value, Normalizer.Form.NFKD);
		StringBuilder b = new StringBuilder(d.length());
		boolean gap = false;
		for (int i = 0; i < d.length();) {
			int c = d.codePointAt(i);
			i += Character.charCount(c);
			if (isLetter(c) || (c >= '0' && c <= '9')) {
				if (gap && b.length() > 0) {
					b.append('_');
				}
				gap = false;
				b.append((char) c);
			} else if (Character.getType(c) == Character.NON_SPACING_MARK) {
				continue; // an accent, which the letter before it lost
			} else {
				if ((c == '-' || c == 0x2212) && startsNumber(d, i) && (b.length() == 0 || gap)) {
					b.append(b.length() == 0 ? "minus" : "_minus");
				}
				gap = true;
			}
		}
		return b.toString();
	}

	private static boolean startsNumber(String s, int i) {
		return i < s.length() && (s.charAt(i) >= '0' && s.charAt(i) <= '9' || s.charAt(i) == '.' && startsNumber(s, i + 1));
	}

	private static boolean isLetter(int c) {
		return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
	}

	/**
	 * The state names of every template, in the learner's order.
	 *
	 * @param schema the theory's schema, in the learner's names
	 * @param labels template -> the value each state stands for ({@code labels.json}). When a user's own value has the name of a state that the
	 *            learner added, the learner's is the later one
	 * @param taken every other name in the MTheory
	 * @return template -> its state names
	 * @throws IllegalArgumentException when the labels are not this theory's
	 */
	static Map<String, List<String>> plan(JSONObject schema, JSONObject labels, Set<String> taken) throws JSONException {
		Set<String> not = new HashSet<String>(RESERVED);
		for (String name : taken) {
			not.add(name.toLowerCase(Locale.ROOT));
		}
		Map<String, List<String>> out = new TreeMap<String, List<String>>();
		JSONArray attrs = schema.getJSONArray("attrs");
		List<String> nodes = new ArrayList<String>();
		for (int i = 0; i < attrs.length(); i++) {
			nodes.add(Identifiers.of(attrs.getJSONObject(i).getString("name")).toLowerCase(Locale.ROOT) + "_");
		}
		for (int i = 0; i < attrs.length(); i++) {
			String attr = attrs.getJSONObject(i).getString("name");
			int r = attrs.getJSONObject(i).getInt("r");
			JSONArray values = labels.optJSONArray(attr);
			if (values == null || values.length() != r) {
				throw new IllegalArgumentException("The labels are not of this theory: " + attr + " has " + r + " states and "
						+ (values == null ? "no" : String.valueOf(values.length())) + " labels");
			}
			out.put(attr, column(values, not, nodes));
		}
		return out;
	}

	private static List<String> column(JSONArray values, Set<String> taken, List<String> nodes) throws JSONException {
		int r = values.length();
		String[] names = new String[r];
		Set<String> used = new HashSet<String>();
		// the learner's own "other" and "missing" come last, and keep their names
		for (int k = r - 1; k >= 0; k--) {
			String v = values.getString(k);
			if ((v.equals(OTHER) || v.equals(MISSING)) && !taken.contains(v) && used.add(v)) {
				names[k] = v;
			}
		}
		// a value that needs no change goes before one that would only become the same name
		for (int k = 0; k < r; k++) {
			String v = values.getString(k);
			if (names[k] == null && !v.isEmpty() && v.equals(capitalI(written(v))) && isFree(v, taken, used, nodes)) {
				names[k] = v;
				used.add(v.toLowerCase(Locale.ROOT));
			}
		}
		for (int k = 0; k < r; k++) {
			if (names[k] != null) {
				continue;
			}
			String base = written(values.getString(k));
			if (base.isEmpty()) {
				base = "state_" + (k + 1); // a script with no Latin letters: the mapping says what it is
			}
			String name = capitalI(base);
			if (!isFree(name, taken, used, nodes) && !base.startsWith(PREFIX)) {
				base = PREFIX + base; // value_max, value_other: still the user's word
				name = base;
			}
			for (int n = 2; !isFree(name, taken, used, nodes); n++) {
				name = base + "_" + n;
			}
			names[k] = name;
			used.add(name.toLowerCase(Locale.ROOT));
		}
		return Collections.unmodifiableList(Arrays.asList(names));
	}

	private static boolean isFree(String name, Set<String> taken, Set<String> used, List<String> nodes) {
		String n = name.toLowerCase(Locale.ROOT);
		if (taken.contains(n) || used.contains(n)) {
			return false;
		}
		for (String node : nodes) {
			if (n.startsWith(node)) {
				return false; // the file names a node's arguments and tables after the node (Age_1)
			}
		}
		return true;
	}

	/** The mapping file: how each name of the learner is written in the MTheory, and which value each state stands for. */
	static JSONObject mapping(JSONObject schema, JSONObject labels, Map<String, List<String>> names) throws JSONException {
		JSONObject types = new JSONObject(), relations = new JSONObject(), attributes = new JSONObject();
		for (int i = 0; i < schema.getJSONArray("types").length(); i++) {
			String t = schema.getJSONArray("types").getString(i);
			types.put(t, Identifiers.of(t));
		}
		for (int i = 0; i < schema.getJSONArray("fks").length(); i++) {
			String f = schema.getJSONArray("fks").getJSONObject(i).getString("name");
			relations.put(f, Identifiers.of(f));
		}
		for (Map.Entry<String, List<String>> e : names.entrySet()) {
			JSONArray states = new JSONArray();
			for (int k = 0; k < e.getValue().size(); k++) {
				states.put(new JSONObject().put("written", e.getValue().get(k)).put("value", labels.getJSONArray(e.getKey()).getString(k)));
			}
			attributes.put(e.getKey(), new JSONObject().put("written", Identifiers.of(e.getKey())).put("states", states));
		}
		return new JSONObject().put("schema", FORMAT).put("entity_types", types).put("relations", relations).put("attributes", attributes);
	}

	/**
	 * Takes the learner's order of the states from a mapping, for an MTheory that was opened from its file.
	 *
	 * @throws IllegalArgumentException when the mapping is of another MTheory
	 */
	static void read(MultiEntityBayesianNetwork mebn, JSONObject mapping) throws JSONException {
		if (!FORMAT.equals(mapping.optString("schema"))) {
			throw new IllegalArgumentException("This is not a mapping of an exported MTheory (" + FORMAT + ")");
		}
		JSONObject attributes = mapping.getJSONObject("attributes");
		Map<String, List<String>> names = new TreeMap<String, List<String>>();
		for (Iterator<String> it = attributes.keys(); it.hasNext();) {
			JSONObject a = attributes.getJSONObject(it.next());
			String node = a.getString("written");
			if (mebn.getDomainResidentNode(node) == null) {
				continue; // a family that could not be exported
			}
			List<String> states = new ArrayList<String>();
			for (int k = 0; k < a.getJSONArray("states").length(); k++) {
				states.add(a.getJSONArray("states").getJSONObject(k).getString("written"));
			}
			Set<String> listed = new HashSet<String>();
			unbbayes.prs.mebn.ResidentNode learned = NumberNodes.learned(mebn, node);
			for (unbbayes.prs.mebn.entity.Entity e : learned.getPossibleValueList()) {
				listed.add(e.getName());
			}
			if (listed.size() != states.size() || !listed.equals(new HashSet<String>(states))) {
				throw new IllegalArgumentException("The mapping is of another MTheory: the states of " + node + " are " + listed);
			}
			names.put(learned.getName(), states);
		}
		remember(mebn, names);
	}

	/** The values that the states of {@code node} stand for, in the learner's order; null when the mapping does not have the node. */
	static JSONArray values(JSONObject mapping, String node) throws JSONException {
		JSONObject attributes = mapping.getJSONObject("attributes");
		for (Iterator<String> it = attributes.keys(); it.hasNext();) {
			JSONObject a = attributes.getJSONObject(it.next());
			if (a.getString("written").equals(node)) {
				JSONArray out = new JSONArray();
				for (int k = 0; k < a.getJSONArray("states").length(); k++) {
					out.put(a.getJSONArray("states").getJSONObject(k).getString("value"));
				}
				return out;
			}
		}
		return null;
	}
}
