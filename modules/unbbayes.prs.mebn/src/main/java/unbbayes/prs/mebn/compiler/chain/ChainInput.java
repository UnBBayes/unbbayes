package unbbayes.prs.mebn.compiler.chain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What {@link ChainBuilder} needs to know about a ground node besides its script (#2593): the node's states and its parents. The syntax
 * tree does not say what a name refers to, so the caller, who has looked the names up in the model, says it here.
 */
public final class ChainInput {

	/** the states of the node, in the order of its table */
	public final List<String> states;
	/** the ground parents, in the order of the node's table */
	public final List<Parent> parents;

	/**
	 * @param states the states of the node, in the order of its table
	 * @param parents the ground parents, in the order of the node's table
	 */
	public ChainInput(List<String> states, List<Parent> parents) {
		this.states = Collections.unmodifiableList(new ArrayList<String>(states));
		this.parents = Collections.unmodifiableList(new ArrayList<Parent>(parents));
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

		/**
		 * @param id the name of the ground node, unique among the parents
		 * @param name the name of the parent in a script
		 * @param states the states, in the order of the table
		 * @param instance the entity of each ordinary variable of the parent that is not a variable of the node itself
		 */
		public Parent(String id, String name, List<String> states, Map<String, String> instance) {
			this.id = id;
			this.name = name;
			this.states = Collections.unmodifiableList(new ArrayList<String>(states));
			this.instance = Collections.unmodifiableMap(new LinkedHashMap<String, String>(instance));
		}
	}
}
