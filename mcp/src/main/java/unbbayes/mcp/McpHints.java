package unbbayes.mcp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The "when to use it" sentence that opens every tool's description (#1495). A model chooses a tool from its
 * description, and the core's descriptions say what a tool does, not when to reach for UnBBayes instead of working
 * a probability out in its head (Claude Desktop made 0 tool calls on the mammogram question in the 1.0 test). The
 * cue comes first, in the user's terms; the action's own description follows.
 * <p>
 * Kept here, not in the core's actions, so it is one place for the stdio server and the web server's {@code /mcp},
 * and a test fails when a tool has no cue.
 */
public final class McpHints {

	private static final Map<String, String> WHEN = new LinkedHashMap<String, String>();

	static {
		// start a network
		put("new_network", "Use to start a Bayesian network for any question with uncertainty, base rates or evidence.");
		put("create_network", "Use first for a base-rate, screening, diagnosis or risk question: build it in one call, then query.");
		put("open_network", "Use when the user names a saved network file (.net, .xml, .ubf) to ask about.");
		put("save_network", "Use when the user wants to keep the network, or reuse it later.");
		// look
		put("describe_network", "Use to see what the open network holds before changing or querying it.");
		put("get_cpt", "Use to read the numbers behind a node, for example to explain or check them.");
		put("check_network", "Use before trusting a network's answers: lists default tables, extreme probabilities and other problems.");
		put("junction_tree", "Use only to explain how the exact inference was done.");
		// build
		put("add_node", "Use when building a network step by step: one variable (chance, decision or utility).");
		put("remove_node", "Use to take a variable out of the network.");
		put("rename_node", "Use to change a variable's name or label.");
		put("set_states", "Use to change the values a variable can take.");
		put("add_edge", "Use to say one variable influences (causes) another.");
		put("remove_edge", "Use to drop an influence between two variables.");
		put("move_node", "Use only to place a node on the drawing.");
		put("layout_network", "Use once after building or adding several nodes, to arrange the drawing: causes above effects.");
		put("set_explanation", "Use to attach an explanation text to a node.");
		put("set_hierarchy", "Use to group nodes into folders in a large network.");
		put("set_node_color", "Use only to colour a node on the drawing.");
		put("rename_network", "Use to give the network a title.");
		put("set_cpt", "Use to enter the probabilities of a variable given its causes, from numbers the user gave (never invented).");
		put("suggest_cpt", "Use to check proposed probabilities before writing them, or to offer numbers to the user first.");
		put("set_cpt_noisy_or", "Use for a yes/no effect with several independent causes: one number per cause plus a leak.");
		put("set_distribution", "Use when a variable is a number, such as a temperature, a price or an age, or depends on one: from numbers the user gave.");
		put("set_cpt_from_counts", "Use when the numbers come from data counts, such as a SQL GROUP BY.");
		// learn from data; served only with the Learning plug-in (#736)
		put("load_data", "Use when the user has data (a CSV file, or rows) to learn a network or its probabilities from.");
		put("learn_network", "Use when the user has data but no network: finds which variables depend on which, and the probabilities.");
		put("fit_cpts", "Use to learn the numbers of the network you have from data. A high prior_weight on a wrong model makes the"
				+ " numbers worse: leave it at 0 unless the user trusts the current tables.");
		// ask
		put("compile", "Use after building or changing a network, before querying (query also does it when needed).");
		put("set_evidence", "Use when the user reports a finding: a positive test, a symptom, an observation.");
		put("clear_evidence", "Use to forget the findings and go back to the prior probabilities.");
		put("query", "Use for any probability question: how likely is X given what we know, base rates, a test result, updating a belief on new evidence, explaining away. Do not work it out by hand.");
		put("bounds", "Use when the tables' numbers came with ranges (\"between 0.85 and 0.95\") and the user asks how sure an answer is: lower and upper probability.");
		put("bayes_update", "Use for a base-rate question with one or more test results: prior, sensitivity and false-positive rate in, posterior out, in one call.");
		put("d_separated", "Use to ask whether learning one thing tells you anything about another, given what else is known.");
		put("evidence_impact", "Use to explain why a probability changed: which finding moved it, and by how much.");
		put("query_scenarios", "Use to compare several what-if situations (evidence sets) one after another.");
		put("expected_utilities", "Use for a decision under uncertainty: which option is best, given the probabilities and the payoffs.");
		put("evaluate", "Use to measure how well some variables identify a target, for example the accuracy of a diagnosis.");
		// undo
		put("undo", "Use when the last change was wrong.");
		put("redo", "Use to bring back a change that was just undone.");
		put("batch", "Use to make several edits as one step that one undo reverts.");
	}

	private McpHints() {
	}

	private static void put(String tool, String sentence) {
		WHEN.put(tool, sentence);
	}

	/** The tools that have a cue, with their sentences (read-only). */
	public static Map<String, String> all() {
		return Collections.unmodifiableMap(WHEN);
	}

	/**
	 * The description a client sees: the cue, then the action's own description.
	 *
	 * @param tool        the tool's name
	 * @param description the action's description
	 */
	public static String describe(String tool, String description) {
		String when = WHEN.get(tool);
		return when == null ? description : when + " " + description;
	}
}
