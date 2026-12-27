package unbbayes.actions;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.id.DecisionNode;

/**
 * The learning actions (issue #1088; design {@code docs/design/mcp-learning.md}):
 * <ul>
 * <li>{@code load_data} keeps a data set in the session;</li>
 * <li>{@code learn_network} learns a structure and its tables from a data set, replacing the
 * network, like open_network;</li>
 * <li>{@code fit_cpts} fits the tables of the network open now, its structure kept, using the
 * current tables as a prior when asked (one undo step).</li>
 * </ul>
 * The learning itself is a {@link DataLearner}, which the Learning plug-in provides.
 * {@link ActionRegistry#standard()} registers these actions only when {@link #findLearner()}
 * finds one; a program that has its own learner registers {@link #all(DataLearner)} itself.
 * <p>
 * <b>Time limit (D3).</b> learn_network and fit_cpts run the learner on a worker thread for at
 * most {@link NetworkSession#getLearnTimeoutSeconds()}. Past it the call fails with
 * {@link ActionException#TIMEOUT}, the learner is asked to stop, and the session is left as it
 * was. learn_network also gives the search a deadline inside that limit ({@code time_limit_seconds},
 * issue #1090): a learner that supports it stops there and keeps the best structure so far, so the
 * call returns a network ({@code stopped_early}) instead of a timeout. Until that worker has ended, every other learning call of the same {@link #all} set fails
 * with {@link ActionException#BUSY}; the other actions keep working.
 */
public final class LearningActions {

	private LearningActions() {
	}

	/** The learner the class path provides, or null; looked up once. */
	private static volatile DataLearner found;
	private static volatile boolean looked;

	/**
	 * The first {@link DataLearner} that {@link ServiceLoader} finds, or null if there is none
	 * (the Learning plug-in's jar is not on the class path) or it cannot be loaded.
	 */
	public static DataLearner findLearner() {
		if (!looked) {
			synchronized (LearningActions.class) {
				if (!looked) {
					try {
						Iterator<DataLearner> it = ServiceLoader.load(DataLearner.class).iterator();
						found = it.hasNext() ? it.next() : null;
					} catch (ServiceConfigurationError e) {
						found = null;
					} catch (LinkageError e) {
						found = null;
					}
					looked = true;
				}
			}
		}
		return found;
	}

	/**
	 * load_data, learn_network and fit_cpts over {@code learner}. The three share one worker,
	 * so only one learning call of theirs runs at a time.
	 */
	public static List<Action> all(DataLearner learner) {
		Worker worker = new Worker();
		return Collections.<Action>unmodifiableList(
				Arrays.<Action>asList(new LoadData(), new LearnNetwork(learner, worker), new FitCpts(learner, worker)));
	}

	// ------------------------------------------------------------------------------------
	// the worker

	/** Runs one learner call at a time, each on a daemon thread with a time limit (D3). */
	static final class Worker {
		private Thread running;

		/**
		 * Runs {@code work} and waits for it at most the session's learning time limit.
		 *
		 * @param what for messages, e.g. "learn_network"
		 * @throws ActionException {@link ActionException#BUSY} while an earlier call still runs,
		 *                         {@link ActionException#TIMEOUT} past the limit,
		 *                         {@link ActionException#INVALID_ARGUMENTS} for the learner's
		 *                         {@link IllegalArgumentException}
		 */
		<T> T run(NetworkSession session, String what, final AtomicBoolean cancel, final Callable<T> work)
				throws ActionException {
			return run(session.getLearnTimeoutSeconds(), what, cancel, work);
		}

		/**
		 * Runs {@code work} and waits for it at most {@code seconds}.
		 *
		 * @param seconds the time limit, above 0; learn_network's {@code time_limit_seconds} (#1090)
		 * @see #run(NetworkSession, String, AtomicBoolean, Callable)
		 */
		<T> T run(double seconds, String what, final AtomicBoolean cancel, final Callable<T> work)
				throws ActionException {
			final Object[] result = new Object[1];
			final Throwable[] failure = new Throwable[1];
			Thread thread;
			synchronized (this) {
				if (running != null && running.isAlive()) {
					throw new ActionException(ActionException.BUSY,
							"another learning call is still running, or is still stopping after its time limit",
							"Try again in a moment; the other actions work meanwhile.");
				}
				thread = new Thread(new Runnable() {
					public void run() {
						try {
							result[0] = work.call();
						} catch (Throwable e) {
							failure[0] = e;
						}
					}
				}, "unbbayes-" + what);
				thread.setDaemon(true);
				running = thread;
			}
			thread.start();
			try {
				thread.join(Math.max(1L, Math.round(seconds * 1000)));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			if (thread.isAlive()) {
				cancel.set(true);
				thread.interrupt();
				throw new ActionException(ActionException.TIMEOUT,
						what + " did not finish within " + exact(seconds) + " s and was stopped; nothing was changed",
						"Use fewer variables or rows, give an order or required arcs, or try another algorithm.");
			}
			Throwable e = failure[0];
			if (e instanceof IllegalArgumentException) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, what + ": " + e.getMessage());
			}
			if (e instanceof Error) {
				throw (Error) e;
			}
			if (e != null) {
				throw new ActionException(ActionException.INTERNAL,
						what + " failed: " + e.getClass().getSimpleName() + ": " + NetworkSession.describe(e), null, e);
			}
			@SuppressWarnings("unchecked")
			T ret = (T) result[0];
			return ret;
		}
	}

	/** A number for a sentence: "10", not "10.0"; rounded as {@link NetworkSession#round(double)}. */
	static String plain(double value) {
		double rounded = NetworkSession.round(value);
		return rounded == Math.rint(rounded) && Math.abs(rounded) < 1e15 ? String.valueOf((long) rounded)
				: String.valueOf(rounded);
	}

	/**
	 * A number for a sentence without rounding or exponent: "0.000001", "1", "2.5". For values
	 * such as a pseudocount, which {@link #plain(double)} would round to 0 or print as "1.0E-6".
	 */
	static String exact(double value) {
		return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
	}

	/** A {@link BooleanSupplier} over a flag. */
	private static BooleanSupplier reader(final AtomicBoolean flag) {
		return new BooleanSupplier() {
			public boolean getAsBoolean() {
				return flag.get();
			}
		};
	}

	/** The data set named {@code name}, or the last one loaded when null. */
	static DataTable dataset(NetworkSession session, String name) throws ActionException {
		Map<String, DataTable> all = session.getDatasets();
		if (name == null) {
			DataTable last = null;
			for (DataTable data : all.values()) {
				last = data;
			}
			if (last == null) {
				throw new ActionException(ActionException.UNKNOWN_DATA, "no data set is loaded",
						"Call load_data first.");
			}
			return last;
		}
		DataTable ret = all.get(name);
		if (ret == null) {
			throw new ActionException(ActionException.UNKNOWN_DATA, "no data set is named " + name,
					all.isEmpty() ? "Call load_data first." : "The data sets are " + all.keySet() + ".");
		}
		return ret;
	}

	/** The schema of the {@code data} argument. */
	private static JSONObject dataArgument() {
		return Schema.string("The data set's name, as load_data gave it; the last one loaded if omitted");
	}

	// ------------------------------------------------------------------------------------
	// load_data

	/**
	 * load_data: keeps a data set in the session, from inline rows or from a file in the allowed
	 * folders (#1089).
	 */
	static final class LoadData extends AbstractAction {
		LoadData() {
			super("load_data",
					"Keeps a data set in this session for learn_network and fit_cpts, from inline rows (columns and "
							+ "rows) or from a file in the allowed folders (path): a .csv file with a header row, or "
							+ "UnBBayes' learning text format (a first line of names, then one case per line, values "
							+ "separated by tabs or spaces). Give rows or path, not both. Each column is a variable "
							+ "and its values are the states, as text (numbers are read as text: discretize them "
							+ "first). null, \"\" and \"?\" are missing values, and so is every value listed in "
							+ "missing. A data set with the same name is replaced. The network is not changed. "
							+ "Returns each column's states and how many values are missing.",
					Schema.object()
							.optional("columns", Schema.strings("The variables' names, one per column; with rows only "
									+ "(a file's first line names its columns)"))
							.optional("rows", Schema.list("The cases: one array per case, one value per column",
									new JSONObject().put("type", "array")))
							.optional("path", Schema.string("A data file in the allowed folders: .csv, or UnBBayes' "
									+ "learning text format"))
							.optional("missing", Schema.strings("More values that mean missing, such as -99 or NA"))
							.optional("name", Schema.string("The data set's name; \"data\" if omitted")),
					true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			String name = args.optString("name");
			name = name == null ? "data" : name.trim();
			if (name.isEmpty()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "'name' is empty");
			}
			JSONArray rows = args.optArray("rows");
			String path = args.optString("path");
			if ((rows == null) == (path == null)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						rows == null ? "load_data needs 'rows' (with 'columns') or 'path'"
								: "give 'rows' or 'path', not both");
			}
			List<String> columns;
			List<String[]> values;
			String source;
			if (rows != null) {
				if (!args.has("columns")) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, "'rows' needs 'columns'");
				}
				columns = args.strings("columns");
				checkColumns(session, columns);
				values = inlineRows(session, rows);
				source = null;
			} else {
				if (args.has("columns")) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							"'columns' goes with 'rows': a file's first line names its columns");
				}
				File file = session.getFileAccess().resolve(path, true);
				DataFiles.Read read = DataFiles.read(file, session.getMaxDataRows(), session.getMaxDataFileBytes());
				columns = read.columns;
				checkColumns(session, columns);
				values = read.rows;
				source = file.getPath();
			}
			if (args.has("missing")) {
				Set<String> markers = new HashSet<String>(args.strings("missing"));
				for (String[] row : values) {
					for (int c = 0; c < row.length; c++) {
						if (row[c] != null && markers.contains(row[c])) {
							row[c] = null;
						}
					}
				}
			}
			DataTable data;
			try {
				data = new DataTable(name, columns, values);
			} catch (IllegalArgumentException e) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, e.getMessage());
			}
			// all data sets together stay under the cell limit; one of the same name is replaced
			long cells = (long) data.size() * columns.size();
			long others = 0;
			for (DataTable kept : session.getDatasets().values()) {
				if (!kept.getName().equals(name)) {
					others += (long) kept.size() * kept.getColumns().size();
				}
			}
			if (others + cells > session.getMaxDataCells()) {
				throw new ActionException(ActionException.TOO_LARGE, "the data sets would hold " + (others + cells)
						+ " cells together; the limit here is " + session.getMaxDataCells(),
						"Load it under the name of a data set you no longer need, which replaces it, or use fewer rows.");
			}
			JSONArray described = new JSONArray();
			int[] missing = new int[columns.size()];
			for (String[] row : data.getRows()) {
				for (int c = 0; c < row.length; c++) {
					missing[c] += row[c] == null ? 1 : 0;
				}
			}
			StringBuilder fewStates = new StringBuilder();
			for (int c = 0; c < columns.size(); c++) {
				List<String> states = data.getStates(c);
				described.put(new JSONObject().put("name", columns.get(c)).put("states", new JSONArray(states))
						.put("missing", missing[c]));
				if (states.size() < 2) {
					fewStates.append(fewStates.length() == 0 ? "" : ", ").append(columns.get(c));
				}
				if (states.size() > session.getMaxStates()) {
					throw new ActionException(ActionException.TOO_LARGE, "column " + columns.get(c) + " has "
							+ states.size() + " different values; the limit here is " + session.getMaxStates(),
							"Group the values into fewer states, or discretize a numeric column.");
				}
			}
			session.putDataset(data);
			String summary = "Loaded " + name + ": " + data.size() + " row" + (data.size() == 1 ? "" : "s") + " of "
					+ columns.size() + " variable" + (columns.size() == 1 ? "" : "s")
					+ (data.getMissingCount() > 0 ? ", " + data.getMissingCount() + " missing values" : "") + ".";
			if (fewStates.length() > 0) {
				summary += " Fewer than two states seen in: " + fewStates
						+ "; learn_network needs two, fit_cpts fits the network's states.";
			}
			if (source != null) {
				// the file's name, so a summary reads the same on every machine; the data holds the full path
				summary = summary.replace("Loaded " + name + ":",
						"Loaded " + name + " from " + new File(source).getName() + ":");
			}
			return ok(summary, new JSONObject().put("name", name).put("rows", data.size()).putOpt("path", source)
					.put("missing", data.getMissingCount()).put("columns", described), false);
		}
	}

	private static void checkColumns(NetworkSession session, List<String> columns) throws ActionException {
		if (columns.isEmpty()) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "'columns' is empty");
		}
		if (columns.size() > session.getMaxDataVariables()) {
			throw new ActionException(ActionException.TOO_LARGE, "the data has " + columns.size()
					+ " columns; the limit here is " + session.getMaxDataVariables());
		}
	}

	private static List<String[]> inlineRows(NetworkSession session, JSONArray rows) throws ActionException {
		if (rows.length() > session.getMaxDataRows()) {
			throw new ActionException(ActionException.TOO_LARGE, "the data has " + rows.length()
					+ " rows; the limit here is " + session.getMaxDataRows());
		}
		List<String[]> values = new ArrayList<String[]>(rows.length());
		for (int r = 0; r < rows.length(); r++) {
			JSONArray row = rows.optJSONArray(r);
			if (row == null) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "rows[" + r + "] is not an array");
			}
			String[] cells = new String[row.length()];
			for (int c = 0; c < cells.length; c++) {
				Object value = row.opt(c);
				if (value instanceof JSONArray || value instanceof JSONObject) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							"rows[" + r + "][" + c + "] must be text, a number, true, false or null");
				}
				cells[c] = value == null || value == JSONObject.NULL ? null : String.valueOf(value);
			}
			values.add(cells);
		}
		return values;
	}

	// ------------------------------------------------------------------------------------
	// learn_network

	/** learn_network: learns a structure and its tables, replacing the network. */
	static final class LearnNetwork extends AbstractAction {
		private final DataLearner learner;
		private final Worker worker;

		LearnNetwork(DataLearner learner, Worker worker) {
			super("learn_network",
					"Learns a Bayesian network from a data set that load_data kept: the structure (which variables "
							+ "depend on which) and every table, and opens it in place of the current network, as "
							+ "open_network does (undo history included). Background knowledge narrows the search: "
							+ "arcs that must or must not be there, and an order of variables (causes first). Use "
							+ "fit_cpts instead to keep a structure you or the user built and learn only its numbers. "
							+ "The search has a time limit (time_limit_seconds, the session's learning limit if "
							+ "omitted): when it runs out, the best network found so far is kept and the result says "
							+ "stopped_early. Stops with 'timeout' only if the whole call (the search, then the "
							+ "tables) does not finish within time_limit_seconds.",
					Schema.object().optional("data", dataArgument())
							.optional("algorithm", Schema.choice("The search; " + learner.getAlgorithms().get(0)
									+ " if omitted", learner.getAlgorithms().toArray(new String[0])))
							.optional("required_arcs", arcs("Arcs the network must have"))
							.optional("forbidden_arcs", arcs("Arcs the network must not have"))
							.optional("order", Schema.strings("Variables in causal order: no arc goes from a later one "
									+ "to an earlier one"))
							.optional("name", Schema.string("The network's name; the data set's if omitted"))
							.optional("time_limit_seconds", Schema.number("Seconds for the whole call, above 0 and "
									+ "at most the session's learning time limit (its default). The search gets "
									+ (int) Math.round(SEARCH_SHARE * 100) + "% of it and then keeps the best "
									+ "network so far; the rest is for the tables")),
					false);
			this.learner = learner;
			this.worker = worker;
		}

		/** The share of the time limit the structure search gets; the rest fits the tables (#1090). */
		static final double SEARCH_SHARE = 0.8;

		private static JSONObject arcs(String description) {
			return Schema.list(description + ", each [from, to]", new JSONObject().put("type", "array")
					.put("items", new JSONObject().put("type", "string")).put("minItems", 2).put("maxItems", 2));
		}

		private static List<String[]> arcs(Args args, String key, DataTable data) throws ActionException {
			JSONArray given = args.optArray(key);
			List<String[]> ret = new ArrayList<String[]>();
			if (given == null) {
				return ret;
			}
			for (int i = 0; i < given.length(); i++) {
				JSONArray pair = given.optJSONArray(i);
				if (pair == null || pair.length() != 2 || !(pair.opt(0) instanceof String)
						|| !(pair.opt(1) instanceof String)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							key + "[" + i + "] must be [from, to], two variable names");
				}
				String[] arc = { pair.getString(0), pair.getString(1) };
				for (String end : arc) {
					checkColumn(data, end, key + "[" + i + "]");
				}
				ret.add(arc);
			}
			return ret;
		}

		private static void checkColumn(DataTable data, String name, String where) throws ActionException {
			if (!data.getColumns().contains(name)) {
				throw new ActionException(ActionException.UNKNOWN_NODE,
						where + ": " + name + " is not a column of " + data.getName(),
						"The columns are " + data.getColumns() + ".");
			}
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			if (session.isGroupOpen()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "learn_network cannot run inside a batch",
						"Call it on its own.");
			}
			final DataTable data = dataset(session, args.optString("data"));
			String algorithm = args.optString("algorithm");
			if (algorithm != null && !learner.getAlgorithms().contains(algorithm)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "no algorithm named " + algorithm,
						"Use one of " + learner.getAlgorithms() + ".");
			}
			List<String> order = args.optStrings("order");
			if (order != null) {
				for (String name : order) {
					checkColumn(data, name, "order");
				}
			}
			int sessionLimit = session.getLearnTimeoutSeconds();
			final double limit = args.optNumber("time_limit_seconds", sessionLimit);
			if (!(limit > 0) || limit > sessionLimit) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"time_limit_seconds must be above 0 and at most " + sessionLimit + ", not " + exact(limit),
						"The session's learning time limit is " + sessionLimit + " s.");
			}
			final DataLearner.Request request = new DataLearner.Request(algorithm, arcs(args, "required_arcs", data),
					arcs(args, "forbidden_arcs", data), order, limit * SEARCH_SHARE);
			String name = args.optString("name");
			name = NetworkActions.checkNetworkName(name == null ? data.getName() : name);
			if (data.getColumns().size() > session.getMaxNodes()) {
				throw new ActionException(ActionException.TOO_LARGE, data.getName() + " has "
						+ data.getColumns().size() + " columns; the limit here is " + session.getMaxNodes() + " nodes");
			}
			for (int c = 0; c < data.getColumns().size(); c++) {
				if (data.getStates(c).size() < 2) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, "column " + data.getColumns().get(c)
							+ " has " + data.getStates(c).size() + " state" + (data.getStates(c).size() == 1 ? "" : "s")
							+ " in the data; a variable needs at least two",
							"Leave the column out with load_data, or use fit_cpts on a network that names its states.");
				}
			}
			if (data.completeRows().isEmpty()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						data.getName() + " has no row without a missing value; the structure search needs some");
			}
			final AtomicBoolean cancel = new AtomicBoolean();
			long start = System.nanoTime();
			DataLearner.Learned learned = worker.run(limit, "learn_network", cancel,
					new Callable<DataLearner.Learned>() {
						public DataLearner.Learned call() throws Exception {
							return learner.learn(data, request, reader(cancel));
						}
					});
			double seconds = (System.nanoTime() - start) / 1e9;
			ProbabilisticNetwork net = learned.getNetwork();
			net.setName(name);
			Map<Node, double[]> positions = LayeredLayout.positions(net.getNodes());
			for (Map.Entry<Node, double[]> entry : positions.entrySet()) {
				entry.getKey().setPosition(entry.getValue()[0], entry.getValue()[1]);
			}
			session.replaceNetwork(net, null);
			// every table came from the data (#735)
			JSONObject source = new JSONObject().put("source", Provenance.DATA)
					.put("reference", "learn_network from " + data.getName() + " (" + data.size() + " rows)");
			for (Node node : net.getNodes()) {
				if (node instanceof ProbabilisticNode && !(node instanceof DecisionNode)) {
					session.putProvenance(node, new Provenance(new CptLayout(node), source, null));
				}
			}
			session.refresh();
			JSONObject described = NetworkActions.describe(session);
			JSONArray arcs = new JSONArray();
			for (Edge edge : net.getEdges()) {
				arcs.put(new JSONArray().put(edge.getOriginNode().getName()).put(edge.getDestinationNode().getName()));
			}
			boolean stoppedEarly = learned.getReport().optBoolean("stoppedEarly", false);
			described.put("arcs", arcs).put("data", data.getName()).put("seconds", NetworkSession.round(seconds))
					.put("stopped_early", stoppedEarly).put("report", learned.getReport());
			return ok("Learned " + name + " from " + data.getName() + ": " + net.getNodeCount() + " nodes and "
					+ net.getEdges().size() + " arcs."
					+ (stoppedEarly ? " The search ran out of time and kept the best network it had found; a longer "
							+ "time_limit_seconds, an order or required arcs may find a better one." : "")
					+ " Check the arcs with the user: data shows association, and an "
					+ "arc's direction may not be the causal one.", described, false);
		}
	}

	// ------------------------------------------------------------------------------------
	// fit_cpts

	/** fit_cpts: learns the numbers of the current structure from a data set. */
	static final class FitCpts extends AbstractAction {
		private final DataLearner learner;
		private final Worker worker;

		FitCpts(DataLearner learner, Worker worker) {
			super("fit_cpts",
					"Learns the tables of the network open now from a data set that load_data kept, keeping its "
							+ "structure: every chance node with a column of the same name, by counting (with EM "
							+ "when values are missing). The data's values must be the nodes' states. "
							+ "'prior_weight' keeps the current tables as a prior worth that many cases per row, so "
							+ "a model you or the user built moves only as far as the data says. With no prior, "
							+ "'pseudocount' sets the smoothing: cases added to every cell (1, add-one, by default). "
							+ "Records source "
							+ "data; one undo takes every table back. Stops with 'timeout' past the session's "
							+ "learning time limit.",
					Schema.object().optional("data", dataArgument())
							.optional("prior_weight", Schema.number(
									"Pseudo-cases per row from the current table; 0 (the default) uses the data, with one "
											+ "case per cell of smoothing so no probability is 0 for want of a case"))
							.optional("pseudocount", Schema.number(
									"With prior_weight 0 only: cases added to every cell, above 0; 1 (the default) is "
											+ "add-one smoothing, a tiny value such as 1e-6 is near maximum likelihood"))
							.optional("reference", Schema.string("Where the data came from, recorded with the tables")),
					false);
			this.learner = learner;
			this.worker = worker;
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			final DataTable data = dataset(session, args.optString("data"));
			final double weight = args.optNumber("prior_weight", 0);
			if (!(weight >= 0) || Double.isInfinite(weight)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"'prior_weight' must be a number of at least 0, not " + weight);
			}
			final double pseudocount = pseudocount(args, weight);
			for (Node node : net.getNodes()) {
				if (!(node instanceof ProbabilisticNode) || node instanceof DecisionNode) {
					throw new ActionException(ActionException.UNSUPPORTED_NODE, "fit_cpts takes a Bayesian network "
							+ "of discrete chance nodes; " + node.getName() + " is not one");
				}
				NumericNodes.requireTableByHand(node); // now, not after a fit that can take minutes
			}
			List<String> matched = new ArrayList<String>();
			for (String column : data.getColumns()) {
				if (net.getNode(column) != null) {
					matched.add(column);
				}
			}
			if (matched.isEmpty()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"no column of " + data.getName() + " names a node of the network",
						"The columns are " + data.getColumns() + "; the nodes are "
								+ NetworkSession.names(net.getNodes()) + ".");
			}
			final Map<Node, Node> copyOf = new IdentityHashMap<Node, Node>();
			final ProbabilisticNetwork copy = copy(net, copyOf);
			final AtomicBoolean cancel = new AtomicBoolean();
			// in a batch, soft evidence after this action still has its time, however long the learner takes (#3886)
			JSONObject report = session.outsideSoftEvidenceLimit(() -> worker.run(session, "fit_cpts", cancel,
					() -> learner.fit(copy, data, weight, pseudocount, reader(cancel))));
			JSONArray fittedNames = report.optJSONArray("fitted");
			if (fittedNames == null) {
				fittedNames = new JSONArray();
			}
			String reference = args.optString("reference");
			JSONObject entry = new JSONObject().put("source", Provenance.DATA).put("reference",
					reference != null ? reference
							: "fit_cpts from " + data.getName() + " (" + data.size() + " rows"
									+ (weight > 0 ? ", prior weight " + plain(weight)
											: pseudocount != 1 ? ", pseudocount " + exact(pseudocount) : "")
									+ ")");
			boolean ownGroup = !session.isGroupOpen();
			if (ownGroup) {
				session.beginGroup(StructureActions.RESOURCES.getString("setTableEdit"));
			}
			boolean changed = false;
			try {
				for (int i = 0; i < fittedNames.length(); i++) {
					Node node = net.getNode(fittedNames.getString(i));
					if (node == null) {
						continue;
					}
					CptLayout target = new CptLayout(node);
					CptLayout fitted = new CptLayout(copyOf.get(node));
					double[][] values = new double[target.getRowCount()][target.getStateCount()];
					for (int r = 0; r < values.length; r++) {
						for (int s = 0; s < values[r].length; s++) {
							values[r][s] = fitted.get(r, s);
						}
					}
					changed |= TableActions.write(session, target, values, new Provenance(target, entry, null));
				}
			} catch (ActionException e) {
				if (ownGroup) {
					session.cancelGroup();
				}
				throw e;
			} catch (RuntimeException e) {
				if (ownGroup) {
					session.cancelGroup();
				}
				throw e;
			}
			if (ownGroup) {
				session.endGroup();
			}
			session.refresh();
			report.put("data", data.getName());
			List<String> ignored = new ArrayList<String>(data.getColumns());
			ignored.removeAll(matched);
			report.put("ignoredColumns", new JSONArray(ignored));
			if (weight == 0) {
				// the value used, named in the result whether the caller gave it or not (#2451)
				report.put("pseudocount", pseudocount);
			}
			return ok("Fitted " + fittedNames.length() + " table" + (fittedNames.length() == 1 ? "" : "s") + " from "
					+ data.getName() + " (" + data.size() + " rows"
					+ (weight > 0 ? ", the current tables worth " + plain(weight) + " cases per row"
							: ", " + exact(pseudocount) + (pseudocount == 1 ? " case" : " cases") + " per cell of smoothing")
					+ ")" + (ignored.isEmpty() ? "." : "; columns that name no node were ignored: " + ignored + "."),
					report, changed);
		}
	}

	/**
	 * fit_cpts' {@code pseudocount} (#2451): cases per cell when there is no prior, 1 when the
	 * caller gives none. It must be a finite number above 0 (0 would leave a parent configuration
	 * the data never shows with no numbers), and is refused alongside a prior, which it would not
	 * change.
	 */
	static double pseudocount(Args args, double priorWeight) throws ActionException {
		if (!args.has("pseudocount")) {
			return 1;
		}
		double value = args.optNumber("pseudocount", 1);
		if (!(value > 0) || Double.isInfinite(value)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"'pseudocount' must be a number above 0, not " + value,
					"0 would leave the rows the data never shows undefined; use a tiny value such as 1e-6 "
							+ "for a fit near maximum likelihood.");
		}
		if (priorWeight > 0) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"'pseudocount' applies only with prior_weight 0",
					"With a prior, the current tables keep every row defined; leave pseudocount out.");
		}
		return value;
	}

	/**
	 * A copy of a network of discrete chance nodes: the same names, states, arcs and numbers,
	 * with every table's variables in the same order, so a table's cells line up with the
	 * original's.
	 *
	 * @param copyOf filled with each original node's copy
	 */
	static ProbabilisticNetwork copy(ProbabilisticNetwork net, Map<Node, Node> copyOf) {
		ProbabilisticNetwork ret = new ProbabilisticNetwork(net.getName());
		for (Node node : net.getNodes()) {
			ProbabilisticNode twin = new ProbabilisticNode();
			twin.setName(node.getName());
			for (int s = 0; s < node.getStatesSize(); s++) {
				twin.appendState(node.getStateAt(s));
			}
			twin.getProbabilityFunction().addVariable(twin);
			ret.addNode(twin);
			copyOf.put(node, twin);
		}
		for (Node node : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			Node child = copyOf.get(node);
			// the table's first variable is the node; then its parents, in the table's order
			for (int v = 1; v < table.variableCount(); v++) {
				try {
					ret.addEdge(new Edge(copyOf.get((Node) table.getVariableAt(v)), child));
				} catch (InvalidParentException e) {
					// the original network has this arc, so its copy can too
					throw new IllegalStateException(e);
				}
			}
			PotentialTable twinTable = ((ProbabilisticNode) child).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				twinTable.setValue(i, table.getValue(i));
			}
		}
		return ret;
	}
}
