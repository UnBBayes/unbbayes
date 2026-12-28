package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the user should know about how the LPD 2 table of one node of the network was filled. A network can have hundreds of nodes with
 * the same script, so {@link #texts} says the same thing about several nodes only once (#3786).
 */
public final class LpdTableWarning {

	/** What a warning says; each has a text with this name, and one with "Many" at the end for several nodes. */
	enum Kind {
		/** a condition names an entity that the model doesn't have; its text has no node, so it has no "Many" */
		BuiltWithoutEntity,
		/** a condition names a parent that isn't in the network */
		BuiltWithoutParent,
		/** an "all" is true because there is nothing to check */
		AllOverNothing,
		/** a set leaves out the instances that don't have all the parents it names */
		LeftOut
	}

	/** a list with more names says how many more there are */
	private static final int LISTED = 6;

	private final Kind kind;
	private final String resident;
	private final String node;
	private final List<String> place;
	private final Set<String> entities;

	/**
	 * @param kind     what it says
	 * @param resident the node of the model that has the script
	 * @param node     the node of the network, with its entities
	 * @param entities the instances that a set leaves out; else empty
	 * @param place    the line and the texts of the script that it is about: the same for each node of the network
	 */
	LpdTableWarning(Kind kind, String resident, String node, Collection<String> entities, String... place) {
		this.kind = kind;
		this.resident = resident;
		this.node = node;
		this.entities = Collections.unmodifiableSet(new LinkedHashSet<String>(entities));
		this.place = Collections.unmodifiableList(Arrays.asList(place));
	}

	Kind getKind() {
		return kind;
	}

	/**
	 * @param warnings the warnings of any number of nodes
	 * @return one text for each place of a script, in the user's language: first those about an entity that the model doesn't have,
	 *         because a name may be wrong
	 */
	public static List<String> texts(Collection<LpdTableWarning> warnings) {
		Map<List<Object>, Map<String, Set<String>>> nodesOfPlace = new LinkedHashMap<List<Object>, Map<String, Set<String>>>();
		for (LpdTableWarning each : warnings) {
			nodesOfPlace.computeIfAbsent(Arrays.<Object>asList(each.kind, each.resident, each.place), key -> new LinkedHashMap<String, Set<String>>())
					.computeIfAbsent(each.node, key -> new LinkedHashSet<String>()).addAll(each.entities);
		}
		List<String> first = new ArrayList<String>();
		List<String> others = new ArrayList<String>();
		for (Map.Entry<List<Object>, Map<String, Set<String>>> each : nodesOfPlace.entrySet()) {
			Kind kind = (Kind) each.getKey().get(0);
			@SuppressWarnings("unchecked")
			List<String> place = (List<String>) each.getKey().get(2);
			(kind == Kind.BuiltWithoutEntity ? first : others).add(text(kind, (String) each.getKey().get(1), place, each.getValue()));
		}
		first.addAll(others);
		return first;
	}

	/** The arguments of a text: the node, the place, then the entities; with "Many", the nodes come after the place. */
	private static String text(Kind kind, String resident, List<String> place, Map<String, Set<String>> nodes) {
		Map.Entry<String, Set<String>> one = nodes.entrySet().iterator().next();
		boolean many = nodes.size() > 1 && kind != Kind.BuiltWithoutEntity;
		List<String> arguments = new ArrayList<String>();
		arguments.add(many || kind == Kind.BuiltWithoutEntity ? resident : one.getKey());
		arguments.addAll(place);
		if (many) {
			arguments.add(listed(nodes.keySet()));
		}
		if (kind == Kind.LeftOut) {
			arguments.add(listed(one.getValue()));
			if (many) {
				arguments.add(one.getKey());
			}
		}
		return MessageFormat.format(LpdDiagnostic.text(kind + (many ? "Many" : "")), arguments.toArray());
	}

	/** @return all names, or the first ones and how many more there are */
	private static String listed(Collection<String> names) {
		List<String> all = new ArrayList<String>(names);
		int last = all.size() - 1;
		if (all.size() > LISTED) {
			return MessageFormat.format(LpdDiagnostic.text("NamesAndMore"), String.join(", ", all.subList(0, LISTED - 1)),
					String.valueOf(all.size() - LISTED + 1));
		}
		return last == 0 ? all.get(0) : MessageFormat.format(LpdDiagnostic.text("NamesAnd"), String.join(", ", all.subList(0, last)), all.get(last));
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof LpdTableWarning && key().equals(((LpdTableWarning) other).key());
	}

	@Override
	public int hashCode() {
		return key().hashCode();
	}

	private List<Object> key() {
		return Arrays.<Object>asList(kind, resident, node, place, entities);
	}

	/** @return its text alone, in the user's language */
	@Override
	public String toString() {
		return texts(Collections.singleton(this)).get(0);
	}
}
