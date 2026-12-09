package unbbayes.actions;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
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
 * <li>{@code duplicate_rows} (#734): a parent that makes no difference to its child (the rows
 * for each of its states are the same), as {@code add_edge} leaves them when the copied rows
 * are never changed.</li>
 * <li>{@code extreme_probability} (#734): entries near 0 or 1 but not exactly 0 or 1 (within
 * {@link #EXTREME} of them), which make the answers very sensitive to a guess. Exact 0s and 1s
 * are taken as deliberate (logical nodes such as asia's "either").</li>
 * <li>{@code unreachable_nodes} (#734): a group of two or more connected nodes cut off from the
 * largest part of the network, so evidence on one side never changes a query on the other
 * (single nodes are {@code isolated_node}).</li>
 * <li>{@code large_clique} (#734): the compiled junction tree has a clique of more than
 * {@link #LARGE_CLIQUE_ENTRIES} entries, which makes every query slow.</li>
 * </ul>
 * Issue #720 wrote the first seven kinds for the Assistant; #734 added the last four for
 * {@code create_network} and the MCP server, so both use this one class.
 * <p>
 * The result also has {@code provenance} (#735) when some table has one: for each such node,
 * how many rows have each source ({@link NetworkSession#provenanceSummary}). It is not a
 * problem kind, since a network without any provenance (every file made before) is fine.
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
	/** Kind: a parent with no effect: its rows are copies of each other. */
	public static final String DUPLICATE_ROWS = "duplicate_rows";
	/** Kind: entries close to, but not exactly, 0 or 1. */
	public static final String EXTREME_PROBABILITY = "extreme_probability";
	/** Kind: nodes cut off from the main part of the network. */
	public static final String UNREACHABLE_NODES = "unreachable_nodes";
	/** Kind: a clique so large that queries are slow. */
	public static final String LARGE_CLIQUE = "large_clique";
	/** Every kind, in the order problems of one node are listed. */
	public static final List<String> KINDS = Collections.unmodifiableList(Arrays.asList(
			DEFAULT_TABLE, UNIFORM_TABLE, ROWS_NOT_SUMMING, DUPLICATE_ROWS, EXTREME_PROBABILITY, UNNAMED_STATE,
			ISOLATED_NODE, LARGE_TABLE, UNREACHABLE_NODES, DOES_NOT_COMPILE, LARGE_CLIQUE));

	/**
	 * An entry within this of 0 or 1 (but not exactly 0 or 1) is an {@code extreme_probability}:
	 * 0.001 is "one in a thousand", rarer than most guesses can tell apart.
	 */
	public static final double EXTREME = 0.001;
	/** A clique with more entries than this (product of its nodes' state counts) is a {@code large_clique}. */
	public static final long LARGE_CLIQUE_ENTRIES = 100000L;
	/** How far a float may be from the double it stands for, when comparing with {@link #EXTREME}. */
	private static final double FLOAT_SLACK = 1e-7;
	/** Two values closer than this are the same, when comparing rows. */
	private static final double SAME = 1e-6;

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
							+ "rows that don't sum to 1, parents that make no difference (duplicate rows), "
							+ "probabilities very close to 0 or 1, states without names, isolated nodes and "
							+ "parts cut off from the rest, very large tables or cliques, and whether it "
							+ "compiles. Also counts, per node, the table rows by source (data, literature, llm, "
							+ "user, none) where set_cpt recorded one. Use it after building a network and when the user asks to check or "
							+ "fix it, then fix one problem at a time with the edit tools.",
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
			checkConnected(net, problems);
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
			// where the numbers came from (#735): rows per source, for the tables that have any
			JSONObject provenance = new JSONObject();
			for (Node node : net.getNodes()) {
				JSONObject sources = session.provenanceSummary(node);
				if (sources != null) {
					provenance.put(node.getName(), sources);
				}
			}
			if (provenance.length() > 0) {
				data.put("provenance", provenance);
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
								"The table of " + name + " was never filled in (or only in part): it is still the default, so "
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
					boolean flagged = hasParents && (session.hasDefaultTable(node) || isUniform(layout));
					// a default table's rows are copies by design; its given rows (create_network
					// sets some) may still be extreme
					if (!invalid && !flagged && !session.hasDefaultTable(node)) {
						JSONObject duplicate = duplicateRows(layout);
						if (duplicate != null) {
							problems.add(duplicate);
						}
					}
					JSONObject extreme = invalid ? null : extremeEntries(layout);
					if (extreme != null) {
						problems.add(extreme);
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
				checkCliques(net, problems);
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
				checkCliques(copy.getNetwork(), problems);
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

		/**
		 * Adds a {@code large_clique} problem if the largest clique of {@code compiled}'s junction
		 * tree has more than {@link #LARGE_CLIQUE_ENTRIES} entries.
		 */
		private static void checkCliques(ProbabilisticNetwork compiled, List<JSONObject> problems) {
			if (compiled.getJunctionTree() == null) {
				return;
			}
			Clique largest = null;
			for (Clique clique : compiled.getJunctionTree().getCliques()) {
				if (largest == null || clique.getProbabilityFunction().tableSize() > largest.getProbabilityFunction()
						.tableSize()) {
					largest = clique;
				}
			}
			if (largest == null || largest.getProbabilityFunction().tableSize() <= LARGE_CLIQUE_ENTRIES) {
				return;
			}
			List<String> members = NetworkSession.names(largest.getNodesList());
			problems.add(problem(null, LARGE_CLIQUE,
					"The compiled network has a clique of " + members.size() + " nodes and "
							+ largest.getProbabilityFunction().tableSize() + " entries (" + members
							+ "), so every query is slow.",
					"Remove arcs between these nodes with remove_edge, give some of them fewer states with "
							+ "set_states, or add an intermediate node that summarises several parents."));
		}

		/**
		 * A {@code duplicate_rows} problem for a node with parents, or null: the first parent that
		 * makes no difference (for every state of the other parents, its states give the same
		 * row), as add_edge leaves a table whose copied rows were never changed. Two equal rows
		 * alone are not flagged: two tests with the same accuracy (car_buyer.net) are legitimate.
		 */
		static JSONObject duplicateRows(CptLayout layout) {
			List<Node> parents = layout.getParents();
			if (parents.isEmpty()) {
				return null;
			}
			String name = layout.getNode().getName();
			// the stride of parent i in the row index: the last listed parent varies fastest
			int stride = 1;
			for (int i = parents.size() - 1; i >= 0; i--) {
				Node parent = parents.get(i);
				int size = parent.getStatesSize();
				boolean noEffect = true;
				for (int r = 0; noEffect && r < layout.getRowCount(); r++) {
					int state = (r / stride) % size;
					if (state != 0) {
						noEffect = sameRow(layout, r, r - state * stride);
					}
				}
				if (noEffect) {
					return problem(name, DUPLICATE_ROWS,
							"In the table of " + name + ", the rows for every state of " + parent.getName()
									+ " are the same, so " + parent.getName() + " makes no difference to " + name
									+ ".",
							"Ask the user how " + parent.getName() + " changes " + name + " and set those rows "
									+ "with set_cpt; if it really doesn't, remove the arc with remove_edge.");
				}
				stride *= size;
			}
			return null;
		}

		/** True if rows {@code a} and {@code b} hold the same values. */
		private static boolean sameRow(CptLayout layout, int a, int b) {
			for (int s = 0; s < layout.getStateCount(); s++) {
				if (Math.abs(layout.get(a, s) - layout.get(b, s)) > SAME) {
					return false;
				}
			}
			return true;
		}

		/**
		 * An {@code extreme_probability} problem, or null: entries within {@link #EXTREME} of 0 or
		 * 1 that are not exactly 0 or 1, with how many and where the first one is.
		 */
		static JSONObject extremeEntries(CptLayout layout) {
			int count = 0;
			int firstRow = -1;
			int firstState = -1;
			for (int r = 0; r < layout.getRowCount(); r++) {
				for (int s = 0; s < layout.getStateCount(); s++) {
					if (isExtreme(layout.get(r, s))) {
						if (count++ == 0) {
							firstRow = r;
							firstState = s;
						}
					}
				}
			}
			if (count == 0) {
				return null;
			}
			Node node = layout.getNode();
			String name = node.getName();
			return problem(name, EXTREME_PROBABILITY,
					"The table of " + name + " has " + count + " probabilit" + (count == 1 ? "y" : "ies")
							+ " within " + EXTREME + " of 0 or 1, the first "
							+ NetworkSession.decimal(layout.get(firstRow, firstState)) + " for " + name + "="
							+ node.getStateAt(firstState) + " in " + layout.describeRow(firstRow)
							+ ". Answers are very sensitive to numbers this small, and they are hard to guess.",
					"Ask the user whether the number is known that precisely; if it is a guess, use a less "
							+ "extreme value with set_cpt, or 0 or 1 if the event is really impossible or certain.");
		}

		/**
		 * True if {@code value} is within {@link #EXTREME} of 0 or 1 but not 0 or 1. Tables hold
		 * floats and 0.001f is a little above 0.001, so the bounds allow {@link #FLOAT_SLACK}
		 * (#881).
		 */
		static boolean isExtreme(float value) {
			double v = value;
			return v != 0 && v != 1 && (v <= EXTREME + FLOAT_SLACK || v >= 1 - EXTREME - FLOAT_SLACK);
		}

		/**
		 * Adds an {@code unreachable_nodes} problem for each group of two or more nodes that is
		 * not connected (ignoring arc directions) to the largest group. Single nodes are left to
		 * {@code isolated_node}.
		 */
		private static void checkConnected(ProbabilisticNetwork net, List<JSONObject> problems) {
			List<List<Node>> parts = new ArrayList<List<Node>>();
			Set<Node> seen = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
			for (Node start : net.getNodes()) {
				if (!seen.add(start)) {
					continue;
				}
				List<Node> part = new ArrayList<Node>();
				Deque<Node> todo = new ArrayDeque<Node>();
				todo.add(start);
				while (!todo.isEmpty()) {
					Node node = todo.pop();
					part.add(node);
					for (Node next : neighbours(node)) {
						if (seen.add(next)) {
							todo.add(next);
						}
					}
				}
				parts.add(part);
			}
			if (parts.size() < 2) {
				return;
			}
			List<Node> main = parts.get(0);
			for (List<Node> part : parts) {
				if (part.size() > main.size()) {
					main = part;
				}
			}
			for (List<Node> part : parts) {
				if (part == main || part.size() < 2) {
					continue;
				}
				List<String> names = NetworkSession.names(part);
				problems.add(problem(part.get(0).getName(), UNREACHABLE_NODES,
						"The nodes " + names + " are not connected to the rest of the network (which includes "
								+ main.get(0).getName() + "), so evidence on them never changes a query on the "
								+ "rest, and the other way round.",
						"Ask the user how these nodes relate to the rest and add that arc with add_edge, or "
								+ "remove them with remove_node if they don't belong."));
			}
		}

		/** The parents and children of a node. */
		private static List<Node> neighbours(Node node) {
			List<Node> ret = new ArrayList<Node>(node.getParents());
			ret.addAll(node.getChildren());
			return ret;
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
