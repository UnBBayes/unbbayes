package unbbayes.learning.mebn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * Queries an exported MTheory in this JVM (PowerLoom knowledge base, Laskey SSBN generator, no window) and warns about
 * what UnBBayes would otherwise do silently (#1756).
 */
public final class RoundTrip {

	/**
	 * The marginals of the queried node, the warnings, and the context failures of the SSBN: each MFrag instance whose context nodes
	 * failed, so that UnBBayes used the default distribution (the last else of the script) for its nodes without a word (#1756, slice 7).
	 * A failed path context is expected for a helper node of an entity with no related instance (its default is "false"), and is
	 * a wrong answer anywhere else, so the list is there to be read.
	 */
	public static final class Result {
		public final double[] marginals;
		public final List<String> warnings;
		public final List<String> contextFailures;
		/** The cells of the largest clique of the junction tree and of all cliques (-1 when the network has none): what a query costs in memory. */
		public final long largestCliqueCells;
		public final long totalCliqueCells;
		/**
		 * The same posterior in double precision on the engine's own junction tree (R43, {@link DoublePass}), a record beside {@link #marginals}, never
		 * a replacement; {@code null} when it could not be computed, and then {@link #doubleError} says why.
		 */
		public double[] doubleMarginals;
		public String doubleError;
		/** The posterior of the pass in logarithms, in the learner's state order, when the caller asked for it (#3015); else null. */
		public double[] exact;

		Result(double[] marginals, List<String> warnings, List<String> contextFailures, long largestCliqueCells, long totalCliqueCells) {
			this.marginals = marginals;
			this.warnings = warnings;
			this.contextFailures = contextFailures;
			this.largestCliqueCells = largestCliqueCells;
			this.totalCliqueCells = totalCliqueCells;
		}
	}

	private RoundTrip() {
	}

	/**
	 * Runs a query for {@code resident(arguments...)}; the findings are the ones already in the MTheory.
	 *
	 * @param exporter the exporter that wrote the MTheory (for the gates it wrote as context nodes)
	 */
	public static Result query(MultiEntityBayesianNetwork mebn, TheoryExporter exporter, String resident,
			String... arguments) throws Exception {
		currentHubReport = exporter.getHubReport();
		return query(mebn, nativeGates(exporter), resident, arguments);
	}

	/**
	 * Same, for an MTheory that was loaded from a file: {@code gates} maps each family whose gate is a context node to its subclass
	 * (see {@link #nativeGatesOf(MultiEntityBayesianNetwork)}).
	 */
	public static Result query(MultiEntityBayesianNetwork mebn, Map<String, String> gates, String resident,
			String... arguments) throws Exception {
		return query(mebn, gates, false, false, resident, arguments);
	}

	/**
	 * Same, with the MEBN plug-in's default cell budgets in force (#2592): an SSBN with a node table or an estimated junction tree over
	 * them is refused, before any table is built, with its {@code SSBNTableTooLargeException}. For {@code Main query}, which lists such a
	 * query as not built. With findings, its marginals are checked by {@link LogPosterior} (#2712), and {@link Result#doubleMarginals} stays null.
	 * Every other query of this class, H9's and the sizes pass included, runs without the budgets and the check (see
	 * {@link #noEngineBudgets(LaskeySSBNGenerator)}).
	 */
	public static Result queryWithEngineBudgets(MultiEntityBayesianNetwork mebn, Map<String, String> gates, String resident,
			String... arguments) throws Exception {
		return query(mebn, gates, false, true, resident, arguments);
	}

	/**
	 * The same, and the check in logarithms runs for a question without findings too: {@link Result#exact} has its numbers, always (#3015).
	 *
	 * @throws IllegalStateException when the check could not run: then there is no answer
	 */
	public static Result queryChecked(MultiEntityBayesianNetwork mebn, Map<String, String> gates, String resident, String... arguments)
			throws Exception {
		return query(mebn, gates, false, true, true, resident, arguments);
	}

	/**
	 * Turns the MEBN plug-in's cell budgets off on this generator (#2592): its table budget (heap / 2048 bytes a cell, at least 2^20) and its
	 * junction tree budget (100,000,000 cells). H9's queries, the sizes pass and the sample Grounder measure every query whatever its size, as they did before the
	 * budgets existed, so their results do not depend on the heap. By reflection, and a no-op on a plug-in without the setters, because the
	 * Python bridge compiles this module against the released plug-in (build_bridge.py's MEBN_PLUGIN_VERSION).
	 */
	public static void noEngineBudgets(LaskeySSBNGenerator generator) {
		for (String setter : new String[] { "setMaxTableCells", "setMaxJunctionTreeCells" }) {
			try {
				generator.getClass().getMethod(setter, long.class).invoke(generator, 0L);
			} catch (NoSuchMethodException e) {
				// a plug-in before MEBN 1.23.0: no budgets to turn off
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("could not turn off the MEBN plug-in's cell budget (" + setter + ")", e);
			}
		}
	}

	/** Set by the pruner identity check (R31): called with the SSBN just before the d-separation pruner would run; the build then stops with {@link ProbeDone}. */
	static java.util.function.Consumer<SSBN> pruneProbe;

	/** For tests only: called with every query's finished SSBN network, whose nodes hold the tables the LPD compiler filled (#2602). */
	static java.util.function.Consumer<ProbabilisticNetwork> networkProbe;

	/** Thrown after {@link #pruneProbe} ran. */
	static final class ProbeDone extends RuntimeException {
		private static final long serialVersionUID = 1L;

		ProbeDone() {
			super("pruner probe done");
		}
	}

	/** Thrown in place of the compilation by the sizes-only generator; carries the largest clique of the triangulated network. */
	static final class SizesReached extends RuntimeException {
		private static final long serialVersionUID = 1L;
		final long largestCliqueCells;
		/** The network that was sized, still without a junction tree: the proof that no inference ran. */
		final ProbabilisticNetwork network;

		SizesReached(long cells, ProbabilisticNetwork network) {
			super("largest clique " + cells + " cells");
			this.largestCliqueCells = cells;
			this.network = network;
		}
	}

	/**
	 * The cells of the largest clique of the network of the query, triangulated as the engine triangulates it (minimum fill, with the seeded restarts above 2^20 cells) and before any
	 * inference: the SSBN is built, the engine's compilation is replaced by the moral graph and the triangulation, and no table is allocated for
	 * the cliques. Cheap, and it is what the size limit of a query is judged on.
	 */
	public static long largestCliqueBeforeInference(MultiEntityBayesianNetwork mebn, TheoryExporter exporter, String resident,
			String... arguments) throws Exception {
		return sizesOnly(mebn, exporter, resident, arguments).largestCliqueCells;
	}

	static SizesReached sizesOnly(MultiEntityBayesianNetwork mebn, TheoryExporter exporter, String resident, String... arguments)
			throws Exception {
		currentHubReport = exporter.getHubReport();
		try {
			query(mebn, nativeGates(exporter), true, false, resident, arguments);
		} catch (Exception e) {
			for (Throwable t = e; t != null; t = t.getCause()) {
				if (t instanceof SizesReached) {
					return (SizesReached) t;
				}
			}
			throw e;
		}
		throw new IllegalStateException("the generator did not reach the compilation step");
	}

	/**
	 * What the last triangulation of this JVM did (#2109, #2151): the largest clique of the plain deterministic order, of the one kept, the
	 * restarts run and whether the wall-clock safety net fired; null when the core has no restarts. Read by reflection because this module is
	 * compiled against a released core. One query runs at a time in a JVM, so a static is enough.
	 */
	static volatile org.json.JSONObject lastTriangulation = null;
	/** The nodes of the last SSBN that are hub counts (R28, #2175): 0 when the query applied no hub count. */
	static volatile int lastHubCountNodes = 0;

	/** The families whose ANY features read a hub count in the last SSBN. */
	static volatile java.util.Set<String> lastHubFamilies = new java.util.TreeSet<String>();

	/** The exporter's hub report of the query that runs (one query at a time in a JVM): the exact names of its hub counts and of the feature nodes that read them. */
	static volatile org.json.JSONArray currentHubReport = new org.json.JSONArray();

	/** The SSBN nodes that are hub counts, found from the exporter's hub report (an SSBN node is its resident's name, two underscores and the instance), never from a name pattern. */
	static int hubCountNodes(ProbabilisticNetwork net) {
		int n = 0;
		java.util.Set<String> families = new java.util.TreeSet<String>();
		for (unbbayes.prs.Node node : net.getNodes()) {
			boolean isCount = false;
			for (int i = 0; i < currentHubReport.length() && !isCount; i++) {
				isCount = node.getName().startsWith(currentHubReport.getJSONObject(i).getString("hub_count") + "__");
			}
			if (!isCount) {
				continue;
			}
			n++;
			for (unbbayes.prs.INode child : node.getChildNodes()) {
				for (int i = 0; i < currentHubReport.length(); i++) {
					org.json.JSONObject row = currentHubReport.getJSONObject(i);
					if (child.getName().startsWith(row.getString("node") + "__")) {
						families.add(row.getString("family"));
					}
				}
			}
		}
		lastHubFamilies = families;
		return n;
	}

	static org.json.JSONObject triangulationOf(Object algorithm) {
		try {
			Object report = algorithm.getClass().getMethod("getLastTriangulationReport").invoke(algorithm);
			if (report == null) {
				return null;
			}
			Class<?> c = report.getClass();
			return new org.json.JSONObject().put("first_largest_clique_cells", c.getMethod("getFirstLargestCliqueCells").invoke(report))
					.put("chosen_largest_clique_cells", c.getMethod("getChosenLargestCliqueCells").invoke(report))
					.put("restarts_run", c.getMethod("getRestartsRun").invoke(report))
					.put("chosen_restart", c.getMethod("getChosenRestart").invoke(report))
					.put("safety_net_fired", c.getMethod("isSafetyNetFired").invoke(report));
		} catch (NoSuchMethodException e) {
			return null;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** Cells of the largest clique of the elimination: the node and the neighbours that come after it, in the triangulated graph. */
	static long largestClique(ProbabilisticNetwork net) {
		unbbayes.prs.bn.JunctionTreeAlgorithm jta = new unbbayes.prs.bn.JunctionTreeAlgorithm(net);
		jta.moralize(net);
		List<unbbayes.prs.INode> order = jta.triangulate(net);
		lastTriangulation = triangulationOf(jta);
		lastHubCountNodes = hubCountNodes(net);
		Map<unbbayes.prs.INode, Integer> position = new java.util.HashMap<unbbayes.prs.INode, Integer>();
		for (int i = 0; i < order.size(); i++) {
			position.put(order.get(i), i);
		}
		long largest = 0;
		for (unbbayes.prs.INode v : order) {
			long cells = ((unbbayes.prs.Node) v).getStatesSize();
			for (unbbayes.prs.Node u : ((unbbayes.prs.Node) v).getAdjacents()) {
				Integer pu = position.get(u);
				if (pu != null && pu > position.get(v)) {
					cells = (cells > Long.MAX_VALUE / u.getStatesSize()) ? Long.MAX_VALUE : cells * u.getStatesSize();
				}
			}
			largest = Math.max(largest, cells);
		}
		return largest;
	}

	/**
	 * The d-separation pruning this JVM runs, one for every query of a run (#2069), found from the code that will run, never from a flag alone.
	 * <code>bayes-ball</code> when the core's {@code MSeparationUtility} has the reachability search {@code getAllNodesWithRouteTo}, which the plug-in's pruner uses;
	 * otherwise <code>off</code>, because the plug-in's route enumeration does not finish on a network with shared hub counts (R28) and a pruned and an unpruned
	 * network give the same posteriors. {@code -Dh9.pruner=off} or {@code =routes} forces a setting for a development comparison; {@link #query} sets
	 * {@code DO_PRUNE} from this value, so what the engine line says is what ran. The H9 engine report prints it, and a clique size measured on one setting never caps
	 * a run on another.
	 */
	public static String pruner() {
		String forced = System.getProperty("h9.pruner");
		if ("off".equals(forced) || "routes".equals(forced)) {
			return forced;
		}
		try {
			Class.forName("unbbayes.util.dseparation.impl.MSeparationUtility").getMethod("getAllNodesWithRouteTo", java.util.Set.class, Map.class, java.util.Set.class);
			return "bayes-ball";
		} catch (ReflectiveOperationException e) {
			return "off";
		}
	}

	/**
	 * The marginals in the learner's state order, state k first (#2182): UnBBayes lists a node's states sorted by name ({@code A_s10} before {@code A_s2}), so its
	 * position i is not the learner's state i.
	 *
	 * @param order the names of the node's states in the learner's order ({@link TheoryExporter#stateNames})
	 */
	static double[] inLearnerOrder(List<String> order, ProbabilisticNode node, double[] marginals) {
		double[] ordered = new double[marginals.length];
		boolean[] seen = new boolean[marginals.length];
		for (int i = 0; i < marginals.length; i++) {
			int k = order.indexOf(node.getStateAt(i));
			if (k < 0 || k >= ordered.length || seen[k]) {
				return marginals;
			}
			seen[k] = true;
			ordered[k] = marginals[i];
		}
		return ordered;
	}

	static Result query(MultiEntityBayesianNetwork mebn, Map<String, String> gates, boolean sizesOnly, boolean engineBudgets,
			String resident, String... arguments) throws Exception {
		return query(mebn, gates, sizesOnly, engineBudgets, false, resident, arguments);
	}

	private static Result query(MultiEntityBayesianNetwork mebn, Map<String, String> gates, boolean sizesOnly, boolean engineBudgets,
			boolean alwaysCheck, String resident, String... arguments) throws Exception {
		resident = Identifiers.of(resident); // the learner's name or the MTheory's (#2700)
		ResidentNode learned = NumberNodes.learned(mebn, resident);
		resident = learned == null ? resident : learned.getName(); // a column of numbers is asked for its group (#3398)
		List<String> warnings = unobservedGates(mebn, gates);
		warnings.addAll(missingRelations(mebn));
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, usesChain(mebn) || "off".equals(pruner()) ? "false" : "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		// no window here could raise a limit on the number of nodes (#3281)
		parameters.setParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT, String.valueOf(Long.MAX_VALUE));
		LaskeySSBNGenerator generator = pruneProbe != null ? new LaskeySSBNGenerator(parameters) {
			@Override
			public boolean isAnsweringNumbers() {
				return true; // its tables are the engine's own
			}

			@Override
			protected void pruneStruture(SSBN ssbn) {
				unbbayes.prs.mebn.ssbn.pruner.impl.BarrenNodePruner.newInstance().prune(ssbn);
				pruneProbe.accept(ssbn);
				throw new ProbeDone();
			}
		} : sizesOnly ? new LaskeySSBNGenerator(parameters) {
			@Override
			public boolean isAnsweringNumbers() {
				return true; // its tables are the engine's own
			}

			@Override
			protected void compileAndInitializeSSBN(SSBN ssbn) throws Exception {
				throw new SizesReached(largestClique((ProbabilisticNetwork) ssbn.getNetwork()), (ProbabilisticNetwork) ssbn.getNetwork());
			}
		} : new LaskeySSBNGenerator(parameters);
		if (!engineBudgets) {
			noEngineBudgets(generator);
		}
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		MEBNQueryService service = new MEBNQueryService();
		Query query = service.createQuery(mebn, resident, arguments);
		SSBN ssbn;
		// waits for the engine if an editor's window has it (#2959)
		try (EngineUse engine = EngineUse.begin("MEBN Learning")) {
			PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
			try {
				ssbn = service.executeQuery(mebn, kb, generator, Collections.singletonList(query));
			} finally {
				// one knowledge base per query: take its modules out of the PowerLoom engine, or they pile up and slow every later query (#2617)
				destroyQuietly(kb);
			}
		} catch (RuntimeException e) {
			// a relation finding that is missing is an unknown context for UnBBayes' evaluator (open world, #2118); for the key of a hub count
			// the evaluator stops with an UnknownContextNodeException (MEBN 1.23.0, #2480; a NullPointerException before, #2273): say which
			// relation finding is missing instead. The class is matched by name: MEBN 1.22.0, which --classpath can still give,
			// has no UnknownContextNodeException and throws the NullPointerException
			List<String> missing = new ArrayList<String>();
			for (String w : warnings) {
				if (w.startsWith("the relation ")) {
					missing.add(w.substring(0, w.indexOf(" has no finding")).substring("the relation ".length()));
				}
			}
			boolean unknown = false;
			for (Throwable t = e; t != null && !unknown; t = t.getCause()) {
				unknown = t instanceof NullPointerException || "unbbayes.prs.mebn.ssbn.exception.UnknownContextNodeException".equals(t.getClass().getName());
			}
			if (unknown && !missing.isEmpty()) {
				throw new IllegalStateException("The query " + resident + java.util.Arrays.toString(arguments) + " cannot be answered: the relation finding"
						+ (missing.size() > 1 ? "s" : "") + " of " + missing + " " + (missing.size() > 1 ? "are" : "is") + " missing, which UnBBayes reads as unknown, "
						+ "and its context evaluation fails on an unknown context (#2273, #2118); add the missing relation findings", e);
			}
			throw e;
		}
		Network net = ssbn.getNetwork();
		if (networkProbe != null) {
			networkProbe.accept((ProbabilisticNetwork) net);
		}
		StringBuilder name = new StringBuilder(resident).append("_");
		for (int i = 0; i < arguments.length; i++) {
			name.append(i == 0 ? "_" : "_").append(arguments[i]);
		}
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(name.toString());
		if (node == null) {
			throw new IllegalStateException("The SSBN has no node " + name);
		}
		double[] marginals = new double[node.getStatesSize()];
		for (int i = 0; i < marginals.length; i++) {
			marginals[i] = node.getMarginalAt(i);
		}
		List<String> order = TheoryExporter.stateNames(mebn.getDomainResidentNode(resident));
		marginals = inLearnerOrder(order, node, marginals);
		List<String> failures = new ArrayList<String>();
		if (ssbn.getWarningList() != null) {
			for (unbbayes.prs.mebn.ssbn.SSBNWarning w : ssbn.getWarningList()) {
				if (w.getCode() == unbbayes.prs.mebn.ssbn.SSBNWarning.CONTEXT_NODE_FAILURE) {
					failures.add(String.valueOf(w.getExplanation()));
				} else if (w.getCode() == unbbayes.prs.mebn.ssbn.SSBNWarning.LINK_LEFT_OUT) { // the answer can be wrong
					warnings.add(w.getExplanation() + " " + w.getDetalhedExplanation());
				}
			}
		}
		// a node built with the default distribution because the context of its MFrag could not be proved (UnBBayes says nothing about it for
		// a parent node): for a helper of an entity with no related instance this is expected, the default is false, which is the
		// learner's ANY with none, or the state that stands for none (MODE); for any other node it is a wrong answer in waiting
		if (ssbn.getSsbnNodeList() != null) {
			for (unbbayes.prs.mebn.ssbn.SSBNNode n : ssbn.getSsbnNodeList()) {
				if (n.isUsingDefaultCPT()) {
					failures.add(n.getName() + ": the path or context nodes of its MFrag failed, so UnBBayes used its default distribution"
							+ (n.getResident().getName().matches(".*_any\\d+") ? " (an ANY helper with no related instance: false, as the learner reads it)"
									: n.getResident().getName().matches(".*_mode\\d+") ? " (a MODE helper with no related instance: its last state, as the learner reads it)" : ""));
				}
			}
		}
		lastTriangulation = triangulationOf(ssbn.getAlgorithm());
		if (net instanceof unbbayes.prs.bn.ProbabilisticNetwork) {
			lastHubCountNodes = hubCountNodes((unbbayes.prs.bn.ProbabilisticNetwork) net);
		}
		long largest = -1, total = -1;
		if (net instanceof unbbayes.prs.bn.ProbabilisticNetwork && ((unbbayes.prs.bn.ProbabilisticNetwork) net).getJunctionTree() != null) {
			largest = 0;
			total = 0;
			for (unbbayes.prs.bn.Clique c : ((unbbayes.prs.bn.ProbabilisticNetwork) net).getJunctionTree().getCliques()) {
				long cells = c.getProbabilityFunction().tableSize();
				largest = Math.max(largest, cells);
				total += cells;
			}
		}
		if (engineBudgets) {
			String question = resident + "(" + String.join(", ", arguments) + ")";
			double[] exact = exact(question, order, (ProbabilisticNetwork) net, node, alwaysCheck);
			Result checked = new Result(exact == null ? marginals : choose(question, marginals, exact, null, warnings), warnings, failures, largest, total);
			checked.exact = alwaysCheck ? exact : null;
			return checked;
		}
		Result result = new Result(marginals, warnings, failures, largest, total);
		try {
			result.doubleMarginals = inLearnerOrder(order, node, DoublePass.marginal((ProbabilisticNetwork) net, node));
		} catch (OutOfMemoryError e) {
			result.doubleError = "out_of_memory";
		} catch (Exception | StackOverflowError e) {
			result.doubleError = e.getClass().getSimpleName() + ": " + e.getMessage();
		}
		return result;
	}

	/** How far the engine's float marginals may be from the pass in logarithms before the pass answers. */
	static final double FLOAT_TOLERANCE = 1e-5;

	/**
	 * The check of the posterior that {@code Main query} answers with (#2712). The junction tree keeps floats. Findings that are too improbable for them, or
	 * that many related instances pull opposite ways, leave marginals that are all zero, or that lost a state and still sum to one. So the sum
	 * proves nothing: with findings, {@link LogPosterior} always checks the floats, and answers when the two differ.
	 *
	 * @param always check a question without findings too
	 * @return the posterior of {@link LogPosterior}; null for a question without findings, unless {@code always}
	 * @throws IllegalStateException when the check could not run
	 */
	private static double[] exact(String question, List<String> order, ProbabilisticNetwork net, ProbabilisticNode node, boolean always) {
		List<String> findings = new ArrayList<String>();
		for (unbbayes.prs.Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode && ((ProbabilisticNode) n).hasEvidence()) {
				findings.add(n.getName() + " = " + n.getStateAt(((ProbabilisticNode) n).getEvidence()));
			}
		}
		if (findings.isEmpty() && !always) {
			return null;
		}
		try {
			LogPosterior pass = LogPosterior.of(net, node);
			if (pass.logWeight == Double.NEGATIVE_INFINITY) {
				int shown = Math.min(10, findings.size());
				throw new ImpossibleFindings("the findings have probability zero under the model, so " + question + " has no posterior. The model rules out "
						+ "these findings, alone or together: " + String.join("; ", findings.subList(0, shown))
						+ (findings.size() > shown ? "; and " + (findings.size() - shown) + " more" : "") + ". (An exported MTheory writes "
						+ LpdScript.DECIMALS + " decimals, so a smaller probability is zero in it.)");
			}
			return inLearnerOrder(order, node, pass.posterior);
		} catch (ImpossibleFindings e) {
			throw e;
		} catch (OutOfMemoryError | RuntimeException e) {
			throw unchecked(question, whyUnchecked(net, e));
		}
	}

	private static IllegalStateException unchecked(String question, String why) {
		return new IllegalStateException("can't answer " + question + " safely: UnBBayes' single-precision tables can give a wrong answer, "
				+ "and the check in double precision could not run: " + why);
	}

	/**
	 * The engine's floats, or the exact posterior when they differ from it, with a warning that says so. Floats that nothing could check are
	 * refused: they may sum to one and be wrong, and the engine's own probability of the findings can't vouch for them, since in core 4.50.0 it can
	 * come out far too large (#2916).
	 *
	 * @param exact the posterior of {@link LogPosterior}; null when the pass could not run, and {@code why} says why
	 * @throws IllegalStateException when the pass could not run
	 */
	static double[] choose(String question, double[] floats, double[] exact, String why, List<String> warnings) {
		if (exact == null) {
			throw unchecked(question, why);
		}
		for (int i = 0; i < floats.length; i++) {
			if (!(Math.abs(floats[i] - exact[i]) <= FLOAT_TOLERANCE)) { // true for a NaN too
				warnings.add("answered in double precision: the findings are too improbable for UnBBayes' single-precision tables");
				return exact;
			}
		}
		return floats;
	}

	/** Why {@link LogPosterior} could not run, and what the user can do about it. */
	static String whyUnchecked(ProbabilisticNetwork net, Throwable e) {
		String message = String.valueOf(e.getMessage());
		if (e instanceof OutOfMemoryError || message.startsWith("a clique with at least")) {
			return "the network is too big for it (" + (e instanceof OutOfMemoryError ? "out of memory" : message) + "). Ask with fewer entities or fewer "
					+ "observed attributes" + (e instanceof OutOfMemoryError ? ", or give Java more memory: set JAVA_TOOL_OPTIONS=-Xmx8g, for example." : ".");
		}
		for (unbbayes.prs.Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode && ((ProbabilisticNode) n).hasLikelihood()) {
				return "it can't use soft evidence (a likelihood), which " + n.getName() + " has. Give that finding as one observed state, or leave it out.";
			}
		}
		return e.getClass().getSimpleName() + ": " + message + ". This is a defect: please report it at https://github.com/UnBBayes/unbbayes/issues.";
	}

	/** Findings that the model gives probability zero. */
	static final class ImpossibleFindings extends IllegalStateException {
		private static final long serialVersionUID = 1L;

		ImpossibleFindings(String message) {
			super(message);
		}
	}

	/**
	 * Whether a resident node of the MTheory has the chain option (an ANY helper exported with {@code --any-as chain}). UnBBayes' pruning
	 * of the SSBN enumerates the routes between nodes and takes for ever on the chains of such a model (measured: more than 20 minutes on
	 * a case that takes 0.1 s without chains), so a query on it runs with pruning off, which gives the same posteriors.
	 */
	static boolean usesChain(MultiEntityBayesianNetwork mebn) {
		for (unbbayes.prs.mebn.MFrag mfrag : mebn.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.isToLimitQuantityOfParentsInstances()) {
					return true;
				}
			}
		}
		return false;
	}

	/** The families whose gate the exporter wrote as a context node, with the subclass of each. */
	static Map<String, String> nativeGates(TheoryExporter exporter) {
		Map<String, String> gates = new LinkedHashMap<String, String>();
		for (Map.Entry<String, String> e : exporter.getGateAs().entrySet()) {
			if (TheoryExporter.GATE_AS_CONTEXT_NODE.equals(e.getValue())) {
				gates.put(e.getKey(), exporter.getGateSubclass().get(e.getKey()));
			}
		}
		return gates;
	}

	/**
	 * The same, read from a loaded MTheory: a context node named {@code <family>_gate} whose formula is {@code Sub(oX)} or
	 * {@code not(Sub(oX))} (what the exporter writes).
	 */
	public static Map<String, String> nativeGatesOf(MultiEntityBayesianNetwork mebn) {
		Map<String, String> gates = new LinkedHashMap<String, String>();
		for (unbbayes.prs.mebn.MFrag mfrag : mebn.getDomainMFragList()) {
			for (unbbayes.prs.mebn.ContextNode c : mfrag.getContextNodeList()) {
				if (!c.getName().endsWith("_gate")) {
					continue;
				}
				java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\w+)\\(").matcher(c.toString().replace("not(", ""));
				if (m.find()) {
					gates.put(c.getName().substring(0, c.getName().length() - "_gate".length()), m.group(1));
				}
			}
		}
		return gates;
	}

	/**
	 * For every family whose gate was written as a context node: each entity of the subclass's type for which the
	 * subclass has no finding. For such an entity UnBBayes cannot prove the context and silently uses the gate-false row.
	 */
	static List<String> unobservedGates(MultiEntityBayesianNetwork mebn, Map<String, String> gates) {
		List<String> warnings = new ArrayList<String>();
		for (Map.Entry<String, String> e : gates.entrySet()) {
			String sub = e.getValue();
			ResidentNode node = mebn.getDomainResidentNode(sub);
			for (ObjectEntityInstance instance : mebn.getObjectEntityContainer().getListEntityInstances()) {
				if (!instance.getInstanceOf().getType().equals(node.getOrdinaryVariableList().get(0).getValueType())) {
					continue;
				}
				boolean seen = false;
				for (RandomVariableFinding f : node.getRandomVariableFindingList()) {
					for (ObjectEntityInstance a : f.getArguments()) {
						seen |= a.getName().equals(instance.getName());
					}
				}
				if (!seen) {
					warnings.add(sub + "(" + instance.getName() + ") is not observed: " + e.getKey() + "(" + instance.getName()
							+ ") silently uses the gate-false row (gate_as: context_node)");
				}
			}
		}
		return warnings;
	}

	/**
	 * Every relation (foreign key) of the MTheory and each entity of its source type for which the relation has no finding. Nobody knows such a
	 * link: UnBBayes counts every entity that it could be, each as much as it explains the other findings (#4173, #4190). It doesn't mean that there is no link; the
	 * learner never saw an entity without one (a key is never null in its data, #2118). The query still runs.
	 */
	static final int MAX_RELATION_WARNINGS = 10;

	static List<String> missingRelations(MultiEntityBayesianNetwork mebn) {
		List<String> warnings = new ArrayList<String>();
		int missing = 0;
		List<ResidentNode> relations = new ArrayList<ResidentNode>();
		for (unbbayes.prs.mebn.MFrag m : mebn.getDomainMFragList()) {
			for (ResidentNode r : m.getResidentNodeList()) {
				if (r.getTypeOfStates() == unbbayes.prs.mebn.IResidentNode.OBJECT_ENTITY) {
					relations.add(r);
				}
			}
		}
		for (ResidentNode node : relations) {
			for (ObjectEntityInstance instance : mebn.getObjectEntityContainer().getListEntityInstances()) {
				if (!instance.getInstanceOf().getType().equals(node.getOrdinaryVariableList().get(0).getValueType())) {
					continue;
				}
				boolean seen = false;
				for (RandomVariableFinding f : node.getRandomVariableFindingList()) {
					for (ObjectEntityInstance a : f.getArguments()) {
						seen |= a.getName().equals(instance.getName());
					}
				}
				if (!seen && ++missing <= MAX_RELATION_WARNINGS) {
					warnings.add("the relation " + node.getName() + "(" + instance.getName() + ") has no finding, so nobody knows this link. Where the "
							+ "question needs it, every entity that it could be counts, as much as it explains the other findings. If there is really no link, "
							+ "the model has no answer: it was learned from data where every link is known");
				}
			}
		}
		if (missing > MAX_RELATION_WARNINGS) {
			warnings.add("... and " + (missing - MAX_RELATION_WARNINGS) + " more relations with no finding (only the first " + MAX_RELATION_WARNINGS + " are listed)");
		}
		return warnings;
	}

	/**
	 * Takes a knowledge base that is done out of the PowerLoom engine: {@code PowerLoomKB.destroy()} where the MEBN plug-in has it
	 * (1.23.0 on), and {@code clearKnowledgeBase()} otherwise. PowerLoom is one engine for the whole program and each knowledge base adds
	 * two modules to it; one knowledge base per query, never removed, slowed every later query of a long run (#2617).
	 *
	 * <p>The method is found by name: the Python bridge compiles this module against the released MEBN plug-in, which may not have it.
	 * A failure here is not the query's failure, so it is swallowed.</p>
	 *
	 * @param kb the knowledge base, or null
	 */
	public static void destroyQuietly(unbbayes.prs.mebn.kb.KnowledgeBase kb) {
		if (kb == null) {
			return;
		}
		try {
			java.lang.reflect.Method destroy;
			try {
				destroy = kb.getClass().getMethod("destroy");
			} catch (NoSuchMethodException e) {
				kb.clearKnowledgeBase();
				return;
			}
			destroy.invoke(kb);
		} catch (Exception e) {
			// said in the debug log so a slow run can be traced to it; the modules stay, so empty them at least: what a query
			// left in the one PowerLoom engine can break a later query (UnBBayes#1771)
			unbbayes.util.Debug.println(RoundTrip.class, "Could not remove a knowledge base's PowerLoom modules", e);
			try {
				kb.clearKnowledgeBase();
			} catch (RuntimeException e2) {
				unbbayes.util.Debug.println(RoundTrip.class, "Could not empty a knowledge base's PowerLoom modules either", e2);
			}
		}
	}
}
