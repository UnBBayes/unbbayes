package unbbayes.actions;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * {@code check_network} (issue #720): a read-only health check of the session's network. It
 * lists the problems a user (or the assistant) should fix before trusting the numbers, each
 * with the node, a kind, a plain-words description and a suggested fix that names the edit
 * action to use. It never changes the network, its evidence or its undo history: whether the
 * network compiles is tried on a copy.
 * <p>
 * The kinds, in {@link #KINDS}:
 * <ul>
 * <li>{@code default_table}: a node with parents whose table is still the default from
 * {@code add_node} or {@code add_edge} ({@link NetworkSession#hasDefaultTable}).</li>
 * <li>{@code uniform_table}: a node with parents whose every row is uniform, so its parents
 * have no effect on it (a table loaded with the network, or set that way).</li>
 * <li>{@code rows_not_summing}: rows with a negative value or that don't sum to 1.</li>
 * <li>{@code unnamed_state}: a state with an empty name or a placeholder such as "State 0".</li>
 * <li>{@code isolated_node}: a node with no parents and no children, in a network with other
 * nodes.</li>
 * <li>{@code large_table}: a node with {@link #MANY_PARENTS} or more parents, or a table of
 * more than {@link #MANY_ROWS} rows, hard to fill in and slow to compile.</li>
 * <li>{@code does_not_compile}: compiling a copy of the network fails (a cycle, no nodes, too
 * large), for a reason the other kinds don't already explain.</li>
 * </ul>
 */
public final class CheckActions {

	/** Kind: a node with parents whose table nobody has set yet. */
	public static final String DEFAULT_TABLE = "default_table";
	/** Kind: a node with parents whose table is uniform in every row. */
	public static final String UNIFORM_TABLE = "uniform_table";
	/** Kind: rows that are not distributions. */
	public static final String ROWS_NOT_SUMMING = "rows_not_summing";
	/** Kind: states with no real name. */
	public static final String UNNAMED_STATE = "unnamed_state";
	/** Kind: a node with no arcs. */
	public static final String ISOLATED_NODE = "isolated_node";
	/** Kind: a table too large to fill in by hand. */
	public static final String LARGE_TABLE = "large_table";
	/** Kind: the network does not compile. */
	public static final String DOES_NOT_COMPILE = "does_not_compile";
	/** Every kind, in the order problems of one node are listed. */
	public static final List<String> KINDS = java.util.Collections.unmodifiableList(java.util.Arrays.asList(
			DEFAULT_TABLE, UNIFORM_TABLE, ROWS_NOT_SUMMING, UNNAMED_STATE, ISOLATED_NODE, LARGE_TABLE,
			DOES_NOT_COMPILE));

	/** A node with this many parents or more has a {@code large_table}. */
	public static final int MANY_PARENTS = 5;
	/** A table with more rows (parent configurations) than this is a {@code large_table}. */
	public static final int MANY_ROWS = 64;
	/** The most problems listed; the count of the others is given. Keeps a model's context small. */
	static final int MAX_LISTED = 50;

	/**
	 * Placeholder state names: what the editor names new states ("State 0", "Estado 1") and
	 * what users often leave ("state1", "state_2").
	 */
	private static final Pattern PLACEHOLDER_STATE = Pattern.compile("(?i)(state|estado)\\s*_?\\d+");

	private CheckActions() {
	}

	/** Every action of this class. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new CheckNetwork());
		return ret;
	}

	/** True if {@code state} is empty or a placeholder rather than a name. */
	static boolean isPlaceholderState(String state) {
		return state == null || state.trim().isEmpty() || PLACEHOLDER_STATE.matcher(state.trim()).matches();
	}

	/** {@code check_network}. */
	static final class CheckNetwork extends AbstractAction {
		CheckNetwork() {
			super("check_network",
					"Checks the network for problems and suggests a fix for each, without changing "
							+ "anything: tables still at their default or uniform for nodes with parents, "
							+ "rows that don't sum to 1, states without names, isolated nodes, very large "
							+ "tables, and whether it compiles. Use it when the user asks to check or fix "
							+ "their network, then fix one problem at a time with the edit tools.",
					Schema.object(), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			List<JSONObject> problems = new ArrayList<JSONObject>();
			boolean invalidRows = false;
			for (Node node : net.getNodes()) {
				invalidRows |= checkNode(session, net, node, problems);
			}
			Boolean compiles = compiles(session, net, invalidRows, problems);

			JSONArray listed = new JSONArray();
			for (int i = 0; i < problems.size() && i < MAX_LISTED; i++) {
				listed.put(problems.get(i));
			}
			JSONObject data = new JSONObject().put("problems", listed).put("count", problems.size())
					.put("compiles", compiles == null ? JSONObject.NULL : (Object) compiles);
			if (problems.size() > MAX_LISTED) {
				data.put("notListed", problems.size() - MAX_LISTED);
			}
			return ok(summary(problems), data, false);
		}

		/**
		 * Adds the problems of one node.
		 *
		 * @return true if the node has a row that is not a distribution
		 */
		private static boolean checkNode(NetworkSession session, ProbabilisticNetwork net, Node node,
				List<JSONObject> problems) {
			String name = node.getName();
			boolean hasParents = !node.getParents().isEmpty();
			boolean invalid = false;
			if (node instanceof ProbabilisticNode) {
				CptLayout layout;
				try {
					layout = new CptLayout(node);
				} catch (ActionException e) {
					layout = null; // a table in a form the action layer can't read: compile will say
				}
				if (layout != null) {
					List<Integer> bad = invalidRows(layout);
					invalid = !bad.isEmpty();
					if (hasParents && session.hasDefaultTable(node)) {
						problems.add(problem(name, DEFAULT_TABLE,
								"The table of " + name + " was never filled in: it is still the default, so "
										+ "its parents " + NetworkSession.names(node.getParents())
										+ " have no real effect on it.",
								"Ask the user for P(" + name + " | " + parentList(node) + ") and set it with "
										+ "set_cpt, one row per combination of the parents' states."));
					} else if (hasParents && !invalid && isUniform(layout)) {
						problems.add(problem(name, UNIFORM_TABLE,
								"Every row of the table of " + name + " is uniform, so its parents "
										+ NetworkSession.names(node.getParents()) + " don't change it.",
								"Ask the user how each parent changes " + name + " and set the rows with "
										+ "set_cpt; if it really doesn't depend on them, remove the arcs with "
										+ "remove_edge."));
					}
					if (invalid) {
						problems.add(problem(name, ROWS_NOT_SUMMING,
								bad.size() + " of the " + layout.getRowCount() + " rows of the table of " + name
										+ " are not distributions (negative values or a sum other than 1), the "
										+ "first in " + layout.describeRow(bad.get(0)) + ".",
								"Ask the user for those rows and set them with set_cpt; every row must sum to "
										+ "1. The network can't compile until then."));
					}
					if (layout.getRowCount() > MANY_ROWS && node.getParents().size() < MANY_PARENTS) {
						problems.add(problem(name, LARGE_TABLE,
								"The table of " + name + " has " + layout.getRowCount() + " rows, one per "
										+ "combination of its parents' states: hard to fill in and slow to compile.",
								"Remove the weakest parents with remove_edge, or give the parents fewer "
										+ "states with set_states."));
					}
				}
			}
			List<String> unnamed = new ArrayList<String>();
			for (int s = 0; s < node.getStatesSize(); s++) {
				if (isPlaceholderState(node.getStateAt(s))) {
					unnamed.add("\"" + node.getStateAt(s) + "\"");
				}
			}
			if (!unnamed.isEmpty()) {
				problems.add(problem(name, UNNAMED_STATE,
						name + " has states without real names: " + String.join(", ", unnamed) + ".",
						"Rename them with set_states, same number of states and in the same order, so the "
								+ "table is kept: when the node's label makes the meaning clear (\"Smoker?\" has "
								+ "yes and no), use those names; otherwise ask the user what each state means."));
			}
			if (!hasParents && node.getChildren().isEmpty() && net.getNodeCount() > 1) {
				problems.add(problem(name, ISOLATED_NODE,
						name + " has no arcs: nothing affects it and it affects nothing, so evidence on it "
								+ "tells nothing about the rest of the network.",
						"Ask the user which node it influences or depends on and add that arc with add_edge "
								+ "(then fill in the child's table), or remove it with remove_node if it "
								+ "doesn't belong."));
			}
			if (node.getParents().size() >= MANY_PARENTS) {
				problems.add(problem(name, LARGE_TABLE,
						name + " has " + node.getParents().size() + " parents, so its table has a row for "
								+ "every combination of their states: hard to fill in and slow to compile.",
						"Keep the parents that matter most and remove the others with remove_edge, or add "
								+ "an intermediate node that summarises some of them."));
			}
			return invalid;
		}

		/**
		 * Whether a copy of the network compiles, adding a {@code does_not_compile} problem when
		 * it doesn't for a reason not already listed (rows that aren't distributions are).
		 *
		 * @return true or false, or null if the copy could not be made
		 */
		private static Boolean compiles(NetworkSession session, ProbabilisticNetwork net, boolean invalidRows,
				List<JSONObject> problems) {
			if (session.isCompiled()) {
				return Boolean.TRUE;
			}
			NetworkSession copy;
			try {
				copy = new NetworkSession(copyOf(net), new UndoManager(), null);
			} catch (Exception e) {
				return null; // a network NetIO can't write (e.g. continuous nodes): no verdict
			}
			copy.setMaxNodes(session.getMaxNodes());
			copy.setMaxStates(session.getMaxStates());
			copy.setMaxCliqueEntries(session.getMaxCliqueEntries());
			try {
				copy.compile();
				return Boolean.TRUE;
			} catch (ActionException e) {
				if (!(invalidRows && ActionException.INVALID_TABLE.equals(e.getCode()))) {
					String hint = e.getHint() != null ? e.getHint()
							: "Look for the cause in the message, fix it with the edit tools and check again.";
					problems.add(problem(null, DOES_NOT_COMPILE, "The network does not compile: " + e.getMessage() + ".",
							hint));
				}
				return Boolean.FALSE;
			}
		}

		/** A copy of {@code net}, written to a temporary .net file and read back. */
		static ProbabilisticNetwork copyOf(ProbabilisticNetwork net) throws IOException {
			File file = File.createTempFile("unbbayes-check-", ".net");
			try {
				NetIO io = new NetIO();
				io.save(file, net);
				return (ProbabilisticNetwork) io.load(file);
			} finally {
				if (!file.delete()) {
					file.deleteOnExit();
				}
			}
		}

		/** The rows of {@code layout} that are not distributions. */
		private static List<Integer> invalidRows(CptLayout layout) {
			List<Integer> ret = new ArrayList<Integer>();
			for (int r = 0; r < layout.getRowCount(); r++) {
				boolean bad = Math.abs(layout.rowSum(r) - 1) > CptLayout.SUM_TOLERANCE;
				for (int s = 0; !bad && s < layout.getStateCount(); s++) {
					bad = !(layout.get(r, s) >= 0);
				}
				if (bad) {
					ret.add(r);
				}
			}
			return ret;
		}

		/** True if every row of {@code layout} has the same value in every state. */
		private static boolean isUniform(CptLayout layout) {
			for (int r = 0; r < layout.getRowCount(); r++) {
				for (int s = 1; s < layout.getStateCount(); s++) {
					if (Math.abs(layout.get(r, s) - layout.get(r, 0)) > 1e-6) {
						return false;
					}
				}
			}
			return true;
		}

		/** "A, B" for P(X | A, B). */
		private static String parentList(Node node) {
			return String.join(", ", NetworkSession.names(node.getParents()));
		}

		/** One problem; {@code node} is null for the whole network. */
		private static JSONObject problem(String node, String kind, String problem, String fix) {
			return new JSONObject().put("node", node == null ? JSONObject.NULL : (Object) node).put("kind", kind)
					.put("problem", problem).put("fix", fix);
		}

		/** "No problems found." or "Found 2 problems: default_table (Fever), isolated_node (Noise)." */
		private static String summary(List<JSONObject> problems) {
			if (problems.isEmpty()) {
				return "No problems found.";
			}
			StringBuilder ret = new StringBuilder("Found ").append(problems.size())
					.append(problems.size() == 1 ? " problem: " : " problems: ");
			for (int i = 0; i < problems.size() && i < MAX_LISTED; i++) {
				JSONObject p = problems.get(i);
				ret.append(i == 0 ? "" : ", ").append(p.getString("kind"));
				if (!p.isNull("node")) {
					ret.append(" (").append(p.getString("node")).append(')');
				}
			}
			if (problems.size() > MAX_LISTED) {
				ret.append(" and ").append(problems.size() - MAX_LISTED).append(" more");
			}
			return ret.append('.').toString();
		}
	}
}
