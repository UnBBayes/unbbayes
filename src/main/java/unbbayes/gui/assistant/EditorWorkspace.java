package unbbayes.gui.assistant;

import java.awt.Cursor;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import javax.swing.SwingUtilities;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.Finding;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.NumericNodes;
import unbbayes.actions.StepUndo;
import unbbayes.prs.Node;
import unbbayes.assistant.SessionWorkspace;
import unbbayes.assistant.Workspace;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.controller.Observation;
import unbbayes.controller.SENController;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.DistributionRefusedException;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.MissingUtilities;

/**
 * The assistant's tools on the network open in an editor window (issue #489).
 * <ul>
 * <li><b>Reads</b> run on a copy of the network, made on the Swing thread, so a query never
 * compiles, resets or clears evidence in the user's window.</li>
 * <li><b>Edits</b> the user applied run on the Swing thread, on the window's network, and go
 * into the canvas's own undo history as one step; the canvas is redrawn after each change and
 * after each undo or redo of it.</li>
 * </ul>
 */
public class EditorWorkspace implements Workspace {

	private static final String SHOW = Workspace.SHOW;

	private final NetworkWindow window;
	private final ActionRegistry registry;
	private UndoableEdit lastApplied;
	/**
	 * Tables still at the default add_node or add_edge made (principle 4: ask, don't invent), by
	 * node name, with the values they had then. Each call runs on a new {@link NetworkSession},
	 * which forgets its marks, so they are kept here and given to the next session for the nodes
	 * whose table still has those values: a table the user then filled in by hand, or set
	 * through the assistant, no longer matches, and one put back by Undo matches again.
	 */
	private final Map<String, List<Float>> defaultTables = new LinkedHashMap<String, List<Float>>();

	/**
	 * @param window   the editor window; its network must be a {@link ProbabilisticNetwork}
	 *                 (see {@link #supports})
	 * @param registry the actions
	 */
	public EditorWorkspace(NetworkWindow window, ActionRegistry registry) {
		this.window = window;
		this.registry = registry;
	}

	/** True if the assistant can work on this window's network (BNs and influence diagrams). */
	public static boolean supports(NetworkWindow window) {
		return window != null && window.getNet() instanceof ProbabilisticNetwork;
	}

	/** The window. */
	public NetworkWindow getWindow() {
		return window;
	}

	/**
	 * True: changes are always allowed. In run mode, an edit or an undo first switches the window
	 * back to edit mode (issue #711).
	 */
	@Override
	public boolean isEditable() {
		return true;
	}

	/** The read that explains a change (issue #722): it sees the window's evidence and selects its path. */
	static final String EVIDENCE_IMPACT = "evidence_impact";

	/**
	 * The window's network as .net text (#1724), written on the Swing thread, which owns it;
	 * null if it cannot be written.
	 */
	@Override
	public String networkText() {
		try {
			return onSwingThread(() -> unbbayes.assistant.ConversationExport
					.netText((ProbabilisticNetwork) window.getNet()));
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * Runs a read-only action on a copy of the window's network. The copy has no evidence, so
	 * {@code evidence_impact} gets the evidence shown in the window (hard findings, in run mode)
	 * added to its {@code evidence} argument, which wins for the same node; when it succeeds, the
	 * nodes on the paths of the biggest mover are selected on the canvas ({@link #highlight}).
	 */
	public ActionResult read(String action, JSONObject args) {
		final boolean impact = EVIDENCE_IMPACT.equals(action);
		final ProbabilisticNetwork copy;
		final JSONObject shown;
		try {
			copy = onSwingThread(new Callable<ProbabilisticNetwork>() {
				public ProbabilisticNetwork call() throws Exception {
					return copy((ProbabilisticNetwork) window.getNet());
				}
			});
			shown = impact ? onSwingThread(() -> windowEvidence()) : null;
		} catch (Exception e) {
			return ActionResult.failed(action, new ActionException(ActionException.INTERNAL,
					"could not copy the network to read it: " + e.getMessage(), null, e));
		}
		if (impact && shown.length() > 0) {
			JSONObject merged = new JSONObject(shown.toString());
			JSONObject given = args == null ? null : args.optJSONObject("evidence");
			if (given != null) {
				for (String key : given.keySet()) {
					merged.put(key, given.get(key));
				}
			}
			args = new JSONObject(args == null ? "{}" : args.toString()).put("evidence", merged);
		}
		NetworkSession reading = new NetworkSession(copy, new UndoManager(), null);
		reading.setNamedRowsOnly(true); // suggest_cpt, as in the edits (#4387)
		markDefaults(reading);
		ActionResult result = registry.run(reading, action, args);
		List<Node> waiting = window.getNetworkController().getSENController() == null ? new ArrayList<Node>()
				: window.getNetworkController().getSENController().getFileEvidence().getNodes();
		if (result.isOk() && !waiting.isEmpty() && result.getData().has("algorithm")) { // a calculation
			result.getData().put("fileEvidenceNotCounted", "The file was saved with evidence on "
					+ waiting.stream().map(Node::getName).collect(Collectors.joining(", "))
					+ ". The window enters it with its first Compile, which wasn't yet, so these numbers don't count it.");
		}
		if (impact && result.isOk() && !skippedEvidence.isEmpty()) {
			result.getData().put("windowEvidenceLeftOut", new JSONArray(skippedEvidence));
		}
		if (impact && result.isOk()) {
			JSONArray nodes = result.getData().optJSONArray("pathNodes");
			Set<String> names = new LinkedHashSet<String>();
			for (int i = 0; nodes != null && i < nodes.length(); i++) {
				names.add(nodes.getString(i));
			}
			highlight(names);
		}
		return result;
	}

	/**
	 * The findings in the window; empty in edit mode. Must run on the Swing thread. A hard
	 * finding is {@code "Node": "state"}; "not this state" (#3775) and the value or range of a number are as in {@link Finding};
	 * soft evidence is {@code "Node": {"likelihood": [...]}}, so
	 * evidence_impact's numbers match the window's (review of #784). A likelihood that depends on
	 * other nodes' states can't be given that way: it is left out, and its node named in
	 * {@link #skippedEvidence}.
	 */
	JSONObject windowEvidence() {
		JSONObject ret = new JSONObject();
		skippedEvidence.clear();
		if (!window.isCompiled()) {
			return ret;
		}
		for (Node node : window.getNet().getNodes()) {
			if (!(node instanceof TreeVariable)) {
				continue;
			}
			TreeVariable variable = (TreeVariable) node;
			if (variable.hasLikelihood()) {
				float[] weights = variable.getLikelihood();
				if ((variable.getLikelihoodParents() != null && !variable.getLikelihoodParents().isEmpty())
						|| weights.length != node.getStatesSize()) {
					skippedEvidence.add(node.getName());
					continue;
				}
				JSONArray likelihood = new JSONArray();
				for (float w : weights) {
					likelihood.put((double) w);
				}
				ret.put(node.getName(), new JSONObject().put("likelihood", likelihood));
			} else if (variable.hasEvidence()) {
				String state = node.getStateAt(variable.getEvidence());
				ret.put(node.getName(), (variable.isNegativeFinding() ? Finding.notState(state) : Finding.state(state)).toJSON());
			}
		}
		// the value or range of a number, which its node doesn't know (#4031)
		window.getNetworkController().getSENController().getAnswer().getObserved()
				.forEach((number, finding) -> ret.put(number.getName(), Finding.numeric(finding).toJSON()));
		return ret;
	}

	/**
	 * Whether the window is compiled and the evidence it shows (#914), read on the Swing thread.
	 * The network is copied to be read, so describe_network can't see either.
	 */
	@Override
	public JSONObject windowState() {
		try {
			return onSwingThread(() -> new JSONObject().put("compiled", window.isCompiled())
					.put("evidence", windowEvidence()));
		} catch (Exception e) {
			return new JSONObject().put("compiled", false).put("evidence", new JSONObject());
		}
	}

	/** Nodes whose window evidence the last {@link #windowEvidence()} could not pass on. */
	private final List<String> skippedEvidence = new ArrayList<String>();

	/**
	 * Marks, in a new session on the window's network or a copy of it, the tables that are still
	 * the defaults {@link #rememberDefaults} saw (same node name, same values).
	 */
	void markDefaults(NetworkSession session) {
		for (Map.Entry<String, List<Float>> e : defaultTables.entrySet()) {
			Node node = session.getNetwork().getNode(e.getKey());
			if (node != null && e.getValue().equals(tableValues(node))) {
				session.markDefaultTable(node);
			}
		}
	}

	/** Saves the default tables of a session that just applied edits, with their values now. */
	void rememberDefaults(NetworkSession session) {
		for (String name : session.nodesWithDefaultTables()) {
			defaultTables.put(name, tableValues(session.getNetwork().getNode(name)));
		}
	}

	/** A chance node's table values, or null for other nodes. */
	static List<Float> tableValues(Node node) {
		if (!(node instanceof unbbayes.prs.bn.ProbabilisticNode)) {
			return null;
		}
		unbbayes.prs.bn.PotentialTable table = ((unbbayes.prs.bn.ProbabilisticNode) node).getProbabilityFunction();
		List<Float> ret = new ArrayList<Float>(table.tableSize());
		for (int i = 0; i < table.tableSize(); i++) {
			ret.add(table.getValue(i));
		}
		return ret;
	}

	/**
	 * Selects exactly the named nodes on the canvas, so the user sees a path the assistant is
	 * explaining (issue #722): the selection is cleared first, so with no names (no finding moved
	 * the target) an earlier explanation's path doesn't stay selected. It uses the canvas's own
	 * selection, in edit or run mode, and leaves the network and its evidence alone.
	 */
	public void highlight(final Set<String> names) {
		try {
			onSwingThread(() -> {
				window.getNetworkController().unselectAll();
				select(names);
				return null;
			});
		} catch (Exception e) {
			// a selection is only a hint; the explanation stands without it
		}
	}

	public ActionResult apply(final JSONArray calls, final String stepName) {
		try {
			return onSwingThread(new Callable<ActionResult>() {
				public ActionResult call() {
					// hands-on (#711): an edit after a walkthrough takes the window back to edit mode
					editMode();
					final GraphPane canvas = window.getGraphPane();
					Runnable redraw = new Runnable() {
						public void run() {
							window.getNetworkController().unselectAll();
							canvas.update();
							canvas.repaint();
						}
					};
					NetworkSession session = new NetworkSession((ProbabilisticNetwork) window.getNet(),
							canvas.getUndoManager(), redraw);
					session.setNamedRowsOnly(true); // a language model wrote the calls (#4387)
					markDefaults(session);
					JSONObject args = new JSONObject().put("actions", calls);
					if (stepName != null) {
						args.put("name", stepName);
					}
					ActionResult result = registry.run(session, "batch", args);
					if (result.isOk()) {
						rememberDefaults(session);
					}
					lastApplied = result.isOk() ? session.getLastStep() : null;
					if (result.isOk()) {
						select(touchedNodes(result));
						showTable(tableNode(result));
					}
					return result;
				}
			});
		} catch (Exception e) {
			return ActionResult.failed("batch",
					new ActionException(ActionException.INTERNAL, "could not apply: " + e.getMessage(), null, e));
		}
	}

	/**
	 * Shows evidence and its effect in the user's window (issue #711): compiles the window if it
	 * is in edit mode (as its Compile button does, without the error dialog: a failure is the
	 * result), then rebuilds the evidence (what was there, minus what is cleared, plus the new
	 * findings), propagates, and redraws the evidence tree and the canvas. Hard evidence only;
	 * soft evidence already in the window is dropped when the evidence is rebuilt.
	 */
	public ActionResult show(final JSONObject args) {
		final SENController sen = window.getNetworkController().getSENController();
		if (sen == null) {
			return ActionResult.failed(SHOW, new ActionException(ActionException.INVALID_ARGUMENTS,
					"this window cannot run inference"));
		}
		try {
			DistributionRefusedException.check(window.getNet(), sen.getInferenceAlgorithm());
			boolean compiledNow = false;
			if (!onSwingThread(() -> window.isCompiled())) {
				ActionResult failed = compile(sen);
				if (failed != null) {
					return failed;
				}
				compiledNow = true;
			}
			final boolean compiled = compiledNow;
			return onSwingThread(() -> evidence(sen, args, compiled));
		} catch (ActionException e) {
			return ActionResult.failed(SHOW, e);
		} catch (DistributionRefusedException e) {
			return ActionResult.failed(SHOW, new ActionException(ActionException.UNSUPPORTED_NODE, e.getMessage(), null, e));
		} catch (Exception e) {
			return ActionResult.failed(SHOW,
					new ActionException(ActionException.INTERNAL, "could not show it: " + e.getMessage(), null, e));
		}
	}

	/**
	 * Compiles the window's network and switches it to run mode: the steps of the Compile
	 * button's {@link unbbayes.controller.CompilationThread}, with the junction tree built on
	 * the calling thread and Swing work on the Swing thread.
	 *
	 * @return null if it worked, else the failure
	 */
	private ActionResult compile(final SENController sen) throws Exception {
		boolean busy = onSwingThread(() -> {
			if (window.isCompiling()) {
				return true;
			}
			window.setCompiling(true);
			sen.prepareCompilation();
			return false;
		});
		if (busy) {
			return ActionResult.failed(SHOW, new ActionException(ActionException.INVALID_ARGUMENTS,
					"the window is already compiling; try again when it is done"));
		}
		final long start = System.currentTimeMillis();
		try {
			sen.runCompilation();
		} catch (final Exception e) {
			onSwingThread(() -> {
				window.setCursor(Cursor.getDefaultCursor());
				window.setCompiling(false);
				return null;
			});
			return ActionResult.failed(SHOW, new ActionException(ActionException.INVALID_ARGUMENTS,
					"the network does not compile: " + e.getMessage(),
					"Fix the network first (for example a cycle or a table that does not sum to 1).", e));
		}
		onSwingThread(() -> {
			sen.compilationSucceeded(start);
			window.changeToPNCompilationPane();
			window.setCompiling(false);
			return null;
		});
		return null;
	}

	/** The evidence step of {@link #show}, on the Swing thread, in run mode. */
	private ActionResult evidence(SENController sen, JSONObject args, boolean compiledNow) throws ActionException {
		ProbabilisticNetwork net = (ProbabilisticNetwork) window.getNet();
		NetworkSession names = new NetworkSession(net, new UndoManager(), null); // label and case resolution
		Map<Node, Observation> findings = new LinkedHashMap<Node, Observation>(); // a node is in a state, or not in it (#3775)
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasEvidence()
					&& !((TreeVariable) node).hasLikelihood()) {
				TreeVariable variable = (TreeVariable) node;
				findings.put(node, variable.isNegativeFinding() ? Observation.isNot(variable.getEvidence())
						: Observation.is(variable.getEvidence()));
			}
		}
		Map<ProbabilisticNode, NumericFinding> numbers = new LinkedHashMap<ProbabilisticNode, NumericFinding>(sen.getAnswer().getObserved());
		List<String> cleared = new ArrayList<String>();
		if (args.optBoolean("clear_all")) {
			for (Node node : findings.keySet()) {
				cleared.add(node.getName());
			}
			numbers.keySet().forEach(number -> cleared.add(number.getName()));
			findings.clear();
			numbers.clear();
		}
		JSONArray clear = args.optJSONArray("clear");
		for (int i = 0; clear != null && i < clear.length(); i++) {
			Node node = names.node(clear.getString(i));
			boolean number = numbers.remove(node) != null;
			if (findings.remove(node) != null || number) {
				cleared.add(node.getName());
			}
		}
		JSONObject evidence = args.optJSONObject("evidence");
		if (evidence != null) {
			for (String key : evidence.keySet()) {
				Node node = names.node(key);
				if (!(node instanceof TreeVariable)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, node.getName() + " cannot take evidence");
				}
				NumericFinding number = NumericNodes.isNumber(node) ? number(node, evidence.get(key)) : null;
				findings.remove(node);
				numbers.remove(node);
				if (number != null) {
					numbers.put((ProbabilisticNode) node, number);
				} else {
					findings.put(node, observation(node, evidence.get(key)));
				}
			}
		}
		// rebuild: back to the priors, then every finding, then one propagation
		try {
			sen.showObserved(findings, numbers);
		} catch (Exception e) {
			if (e instanceof NumericModelException) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "this evidence can't be used: " + e.getMessage(),
						"The window shows the evidence from before.", e);
			}
			if (e instanceof ImpossibleEvidenceException && ((ImpossibleEvidenceException) e).isTooImprobable()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"this evidence is too improbable to compute an answer",
						"It may be possible, but its probability is too small for the engine. Use fewer findings.", e);
			}
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"this evidence is impossible in the network: " + e.getMessage(),
					"Its probability is 0; choose other states.", e);
		}
		window.getGraphPane().repaint();

		JSONObject shown = new JSONObject();
		StringBuilder summary = new StringBuilder();
		for (Map.Entry<Node, Observation> finding : findings.entrySet()) {
			String state = finding.getKey().getStateAt(finding.getValue().getState());
			boolean not = finding.getValue().isNot();
			shown.put(finding.getKey().getName(), (not ? Finding.notState(state) : Finding.state(state)).toJSON());
			summary.append(summary.length() == 0 ? "" : ", ").append(finding.getKey().getName()).append(not ? " is not " : " = ").append(state);
		}
		numbers.forEach((number, finding) -> {
			shown.put(number.getName(), Finding.numeric(finding).toJSON());
			summary.append(summary.length() == 0 ? "" : ", ").append(number.getName()).append(" = ").append(finding);
		});
		JSONArray posteriors = new JSONArray();
		StringBuilder notes = new StringBuilder();
		Map<DecisionNode, Set<Integer>> impossible = sen.getAnswer().getImpossibleOptions(net);
		Map<DecisionNode, MissingUtilities> missing = MissingUtilities.of(net);
		JSONArray targets = args.optJSONArray("targets");
		List<Node> nodes = new ArrayList<Node>();
		if (targets != null && targets.length() > 0) {
			for (int i = 0; i < targets.length(); i++) {
				nodes.add(names.node(targets.getString(i)));
			}
		} else {
			nodes.addAll(net.getNodes());
		}
		for (Node node : nodes) {
			if (!(node instanceof TreeVariable)) {
				continue;
			}
			JSONArray p = new JSONArray();
			Set<Integer> without = impossible.getOrDefault(node, Collections.<Integer>emptySet());
			for (int i = 0; i < node.getStatesSize(); i++) {
				boolean noNumber = without.contains(i) || missing.containsKey(node) // #3490, #3528
						|| ((TreeVariable) node).isWithoutAnswer(); // #4153
				p.put(noNumber ? JSONObject.NULL : (Object) ((TreeVariable) node).getMarginalAt(i));
			}
			posteriors.put(new JSONObject().put("node", node.getName())
					.put("states", new JSONArray(NetworkSession.states(node))).put("probabilities", p));
			if (node instanceof DecisionNode) {
				List<Node> below = MissingUtilities.findingsBelow((DecisionNode) node);
				if (missing.containsKey(node)) {
					notes.append(' ').append(missing.get(node).getText((DecisionNode) node, Node::getName, Locale.ROOT));
				} else if (!below.isEmpty() && without.size() < node.getStatesSize() - 1) {
					notes.append(' ').append(MissingUtilities.getNoBestText((DecisionNode) node, below, Node::getName, Locale.ROOT));
				}
			}
		}
		return ActionResult.ok(SHOW,
				(summary.length() == 0 ? "No evidence" : "Evidence " + summary) + " shown in the window, propagated." + notes,
				new JSONObject().put("evidence", shown).put("cleared", new JSONArray(cleared))
						.putOpt("units", SessionWorkspace.units(net, shown))
						.put("posteriors", posteriors).put("compiledNow", compiledNow),
				false);
	}

	/** @return what was observed of a number: 88, or one of the forms in {@link Finding}; null if it is about one of its steps: its name, or {@code {"not": name}} */
	private static NumericFinding number(Node node, Object given) throws ActionException {
		if (given instanceof Number) {
			given = new JSONObject().put("value", given);
		}
		if (!(given instanceof JSONObject)) {
			return null;
		}
		Finding finding = Finding.parse(node.getName(), given);
		if (finding.getKind() == Finding.Kind.NOT_STATE) { // one of its steps is ruled out (#3775)
			return null;
		}
		if (finding.getNumeric() == null) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, node.getName() + " is a number and can't have this evidence",
					"Give {\"value\": 85} or {\"range\": [80, 92]}.");
		}
		return finding.getNumeric();
	}

	/** @return what was observed of a node with states: a state's name, or {@code {"not": name}} (#3775) */
	private static Observation observation(Node node, Object given) throws ActionException {
		if (given instanceof JSONObject && ((JSONObject) given).length() == 1 && ((JSONObject) given).opt("not") instanceof String) {
			return Observation.isNot(state(node, ((JSONObject) given).getString("not")));
		}
		return Observation.is(state(node, String.valueOf(given)));
	}

	/** The index of a state by name, ignoring case if no state matches exactly. */
	private static int state(Node node, String state) throws ActionException {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equalsIgnoreCase(state.trim())) {
				return i;
			}
		}
		return NetworkSession.stateIndex(node, state); // throws, listing the states
	}

	public UndoableEdit lastApplied() {
		return lastApplied;
	}

	public boolean undo(final UndoableEdit step) {
		return history(step, true);
	}

	public boolean redo(final UndoableEdit step) {
		return history(step, false);
	}

	/** Undoes or redoes {@code step} in the canvas's history, on the Swing thread, and redraws. */
	private boolean history(final UndoableEdit step, final boolean undo) {
		try {
			return onSwingThread(new Callable<Boolean>() {
				public Boolean call() {
					editMode(); // the canvas's history belongs to edit mode
					GraphPane canvas = window.getGraphPane();
					boolean ret = undo ? StepUndo.undo(canvas.getUndoManager(), step)
							: StepUndo.redo(canvas.getUndoManager(), step);
					canvas.update();
					canvas.repaint();
					return ret;
				}
			});
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * Switches the window to edit mode if it is compiled, as its Edit button does; the evidence
	 * shown in run mode goes with it. Must run on the Swing thread.
	 */
	private void editMode() {
		if (window.isCompiled()) {
			window.changeToPNEditionPane();
		}
	}

	/**
	 * The nodes a batch created or changed, by their real names, from its results: a node's
	 * {@code name}, an edge's {@code from} and {@code to}, a table's {@code node}. Removed nodes
	 * are gone, so they are left out by {@link #select}.
	 */
	static Set<String> touchedNodes(ActionResult batch) {
		Set<String> ret = new LinkedHashSet<String>();
		JSONArray results = batch.getData() == null ? null : batch.getData().optJSONArray("results");
		for (int i = 0; results != null && i < results.length(); i++) {
			JSONObject data = results.getJSONObject(i).optJSONObject("data");
			if (data == null) {
				continue;
			}
			for (String key : new String[] { "name", "from", "to", "node" }) {
				Object value = data.opt(key);
				if (value instanceof String) {
					ret.add((String) value);
				}
			}
		}
		return ret;
	}

	/**
	 * The node whose table a batch changed or reshaped, by its real name, from its results (issue
	 * #1175): the last result's table {@code node}, else its edge's {@code to} (a new parent
	 * reshapes the child's table), else its new node's {@code name}. {@code null} when no result
	 * names one, for example after a removal.
	 */
	static String tableNode(ActionResult batch) {
		JSONArray results = batch.getData() == null ? null : batch.getData().optJSONArray("results");
		String ret = null;
		for (int i = 0; results != null && i < results.length(); i++) {
			JSONObject data = results.getJSONObject(i).optJSONObject("data");
			if (data == null) {
				continue;
			}
			for (String key : new String[] { "node", "to", "name" }) {
				if (data.opt(key) instanceof String) {
					ret = data.getString(key);
					break;
				}
			}
		}
		return ret;
	}

	/**
	 * Shows the named node's name and table in the editor, as a click on it does (issue #1175), so
	 * "check the table" has a table to check. Only in edit mode, where the table pane exists. Must
	 * run on the Swing thread, after the canvas has its shapes.
	 */
	private void showTable(String name) {
		Node node = name == null ? null : window.getNet().getNode(name);
		GraphPane canvas = window.getGraphPane();
		if (node != null && !window.isCompiled() && canvas.getNodeUShape(node) != null) {
			canvas.showCPT(node);
		}
	}

	/**
	 * Selects the named nodes on the canvas, so the user sees what the assistant changed (issue
	 * #702). Must run on the Swing thread, after the canvas has its shapes.
	 */
	private void select(Set<String> names) {
		GraphPane canvas = window.getGraphPane();
		for (String name : names) {
			Node node = window.getNet().getNode(name);
			if (node != null && canvas.getNodeUShape(node) != null) {
				canvas.selectNode(node);
			}
		}
		canvas.repaint();
	}

	/** A copy of {@code network}, through a temporary Hugin .net file (names, states, tables). */
	static ProbabilisticNetwork copy(ProbabilisticNetwork network) throws IOException {
		File file = File.createTempFile("unbbayes-assistant-", ".net");
		try {
			NetIO io = new NetIO();
			io.setToSaveEvidenceNodes(true); // or evidence_impact would leave the likelihood evidence out
			io.save(file, network);
			return (ProbabilisticNetwork) io.load(file);
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException(e.getMessage(), e);
		} finally {
			if (!file.delete()) {
				file.deleteOnExit();
			}
		}
	}

	/** Runs {@code work} on the Swing thread and waits for it. */
	static <T> T onSwingThread(final Callable<T> work) throws Exception {
		if (SwingUtilities.isEventDispatchThread()) {
			return work.call();
		}
		final AtomicReference<T> result = new AtomicReference<T>();
		final AtomicReference<Exception> failure = new AtomicReference<Exception>();
		try {
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					try {
						result.set(work.call());
					} catch (Exception e) {
						failure.set(e);
					}
				}
			});
		} catch (InvocationTargetException e) {
			throw new IOException(e.getCause());
		}
		if (failure.get() != null) {
			throw failure.get();
		}
		return result.get();
	}
}
