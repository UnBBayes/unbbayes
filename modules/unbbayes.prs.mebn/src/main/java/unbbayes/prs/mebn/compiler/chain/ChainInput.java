package unbbayes.prs.mebn.compiler.chain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What {@link ChainBuilder} needs to know about a ground node besides its script (#2593): the node's states and its parents. The syntax
 * tree does not say what a name refers to, so the caller, who has looked the names up in the model, says it here.
 */
public final class ChainInput {

	/** the states of the node, in the order of its table */
	public final List<String> states;
	/** the ground parents, in the order of the node's table */
	public final List<Parent> parents;
	/** the states of each parent that the model gives the node but that has no ground node here, by its name in a script */
	public final Map<String, List<String>> absent;

	/**
	 * @param states the states of the node, in the order of its table
	 * @param parents the ground parents, in the order of the node's table
	 */
	public ChainInput(List<String> states, List<Parent> parents) {
		this(states, parents, Collections.<String, List<String>>emptyMap());
	}

	/**
	 * @param states the states of the node, in the order of its table
	 * @param parents the ground parents, in the order of the node's table
	 * @param absent the states of each parent of the model that has no ground node here, by its name in a script. A condition on it is
	 *        never true, as in the compiler; a script that names any other parent is refused
	 */
	public ChainInput(List<String> states, List<Parent> parents, Map<String, List<String>> absent) {
		this.states = Collections.unmodifiableList(new ArrayList<String>(states));
		this.parents = Collections.unmodifiableList(new ArrayList<Parent>(parents));
		this.absent = Collections.unmodifiableMap(new LinkedHashMap<String, List<String>>(absent));
	}

	/** One ground parent. */
	public static final class Parent {
		/**
		 * the name of the ground node, unique among the parents; the chain's nodes refer to the parent by it, so it cannot be one of
		 * their own names: {@code child}, {@code chain1}, {@code instance1} and so on
		 */
		public final String id;
		/** the name of the parent in a script */
		public final String name;
		/** the states, in the order of the table */
		public final List<String> states;
		/**
		 * which instance the parent belongs to: the entity of each ordinary variable of the parent that is not a variable of the node
		 * itself. {@code {st=ST1}} for a report of starship ST1; empty for a parent that all instances share.
		 */
		public final Map<String, String> instance;
		/** the ordinary variables of the parent that are variables of the node itself too: an arm over one of them reads the parent */
		public final Set<String> own;

		/**
		 * @param id the name of the ground node, unique among the parents
		 * @param name the name of the parent in a script
		 * @param states the states, in the order of the table
		 * @param instance the entity of each ordinary variable of the parent that is not a variable of the node itself
		 */
		public Parent(String id, String name, List<String> states, Map<String, String> instance) {
			this(id, name, states, instance, Collections.<String>emptySet());
		}

		/**
		 * @param id the name of the ground node, unique among the parents
		 * @param name the name of the parent in a script
		 * @param states the states, in the order of the table
		 * @param instance the entity of each ordinary variable of the parent that is not a variable of the node itself
		 * @param own the other ordinary variables of the parent
		 */
		public Parent(String id, String name, List<String> states, Map<String, String> instance, Set<String> own) {
			this.id = id;
			this.name = name;
			this.states = Collections.unmodifiableList(new ArrayList<String>(states));
			this.instance = Collections.unmodifiableMap(new LinkedHashMap<String, String>(instance));
			this.own = Collections.unmodifiableSet(new LinkedHashSet<String>(own));
		}
	}
}
