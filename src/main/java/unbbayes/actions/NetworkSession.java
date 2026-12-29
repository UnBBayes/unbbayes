package unbbayes.actions;

import java.io.File;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;

import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

import org.json.JSONObject;

import unbbayes.io.FileEvidence;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.NewProbabilitiesException;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SoftEvidenceFit;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.TableTooLargeException;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.DecisionOrder;
import unbbayes.prs.id.UtilityNode;

/**
 * The state that actions work on (issue #486): one network, its file, its undo history, the
 * evidence entered, and the compiled junction tree, which is a cache.
 * <p>
 * <b>Evidence</b> is kept here by node name, not in the nodes. Each query resets the network,
 * enters the session's findings (and any extra ones given to that query), propagates, reads
 * the numbers and resets again. So editing the network never leaves stale findings in it, and
 * a query always sees the network as it is now.
 * <p>
 * <b>Compilation</b> is cached: {@link #ensureCompiled()} compiles again only if the network
 * changed since the last compile, which it detects with a fingerprint of the structure and
 * tables. Edits made outside the actions (in the editor) are therefore noticed too.
 * <p>
 * <b>Undo</b>: editing actions record the same undoable edits the editor records
 * ({@link unbbayes.prs.undo.NodeEdit}, {@link unbbayes.prs.undo.NodeGroupEdit}; ADR-002) in
 * the session's {@link UndoManager}. In the editor, pass the editor's undo manager, so Edit →
 * Undo takes back an action like any other edit. {@link #beginGroup(String)} makes several
 * actions one undo step.
 * <p>
 * The session is not thread-safe by itself; {@link ActionRegistry#run} synchronises on it.
 * In the editor, run actions on the event dispatch thread.
 */
public class NetworkSession {

	/** Default for {@link #getMaxNodes()}: small networks first (decision 6 of the LLM plan). */
	public static final int DEFAULT_MAX_NODES = 200;
	/** Default for {@link #getMaxStates()}. */
	public static final int DEFAULT_MAX_STATES = 50;
	/** Default for {@link #getMaxCliqueEntries()}: keeps compile and query fast. */
	public static final long DEFAULT_MAX_CLIQUE_ENTRIES = 2000000L;
	/** The most rows a data set may have unless {@link #setMaxDataRows} says otherwise (#1088). */
	public static final int DEFAULT_MAX_DATA_ROWS = 100000;
	/** The most columns a data set may have unless {@link #setMaxDataVariables} says otherwise (#1088). */
	public static final int DEFAULT_MAX_DATA_VARIABLES = 200;
	/**
	 * The most cells (rows times columns) all of a session's data sets may hold together unless
	 * {@link #setMaxDataCells} says otherwise: one data set of the largest size (#1088).
	 */
	public static final long DEFAULT_MAX_DATA_CELLS = (long) DEFAULT_MAX_DATA_ROWS * DEFAULT_MAX_DATA_VARIABLES;
	/**
	 * The largest data file load_data reads unless {@link #setMaxDataFileBytes} says otherwise: 64 MiB,
	 * room for the largest data set of short values, and a bound on what one long line can take (#1089).
	 */
	public static final long DEFAULT_MAX_DATA_FILE_BYTES = 64L * 1024 * 1024;
	/** How long learn_network and fit_cpts may run unless {@link #setLearnTimeoutSeconds} says otherwise. */
	public static final int DEFAULT_LEARN_TIMEOUT_SECONDS = 120;
	/**
	 * How long a call may run while it fits soft evidence on several nodes, unless {@link #setSoftEvidenceLimit} says otherwise
	 * (#3886). It is below the time that the servers wait for an answer, 30 s in the local MCP server and 60 s in the web server:
	 * they can't stop a calculation themselves.
	 */
	public static final Duration DEFAULT_SOFT_EVIDENCE_LIMIT = Duration.ofSeconds(20);

	private ProbabilisticNetwork network;
	private File file;
	private final UndoManager undoManager;
	/** The step the last group recorded; see {@link #getLastStep()}. */
	private UndoableEdit lastStep;
	private Runnable refresh;
	private FileAccess files = FileAccess.unrestricted();
	private int maxNodes = DEFAULT_MAX_NODES;
	private int maxStates = DEFAULT_MAX_STATES;
	private long maxCliqueEntries = DEFAULT_MAX_CLIQUE_ENTRIES;
	/** See {@link #setMaxEstimatedCells(long)}; 0 for no pre-check. */
	private long maxEstimatedCells;
	private boolean exactNodeNames;
	/** The data sets load_data read, by name, in the order they were loaded (#1088). */
	private final LinkedHashMap<String, DataTable> datasets = new LinkedHashMap<String, DataTable>();
	private int maxDataRows = DEFAULT_MAX_DATA_ROWS;
	private int maxDataVariables = DEFAULT_MAX_DATA_VARIABLES;
	private long maxDataCells = DEFAULT_MAX_DATA_CELLS;
	private long maxDataFileBytes = DEFAULT_MAX_DATA_FILE_BYTES;
	private int learnTimeoutSeconds = DEFAULT_LEARN_TIMEOUT_SECONDS;
	/** See {@link #setSoftEvidenceLimit(Duration)}; zero for no limit. */
	private Duration softEvidenceLimit = DEFAULT_SOFT_EVIDENCE_LIMIT;
	/** The time in nanoseconds, from any origin; a test has its own. */
	private LongSupplier clock = System::nanoTime;
	/** When the outermost call that runs now began, by {@link #clock}. */
	private long callStart;

	private final LinkedHashMap<String, Finding> evidence = new LinkedHashMap<String, Finding>();
	/** Those of {@link #evidence} that came with the file and were in no calculation yet (#4119). */
	private final List<Finding> fromFile = new ArrayList<Finding>();
	/** see {@link #takeNotes()} */
	private final List<String> notes = new ArrayList<String>();
	/** Chance nodes whose table is still the default made by add_node or a resize. */
	private final Set<Node> defaultTables = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** Where the numbers of each chance node's table came from (#735); kept by node identity. */
	private final Map<Node, Provenance> provenance = new IdentityHashMap<Node, Provenance>();

	private JunctionTreeAlgorithm algorithm;
	/** The copy with the evidence, while an answer is read in a network with numbers (#2803); null otherwise. */
	private NumericEvidence numeric;
	/** How the soft evidence of the last propagation was fitted (#3494); null if it had none. */
	private SoftEvidenceFit softFit;
	private String compiledFingerprint;
	private long cliqueEntries;
	private int cliqueCount;
	/** Notes on findings dropped by the last compiles, until {@link #takeCompileNotes()}. */
	private final List<String> compileNotes = new ArrayList<String>();
	/** The evidence of the file that was found possible since the last {@link #takeCompileNotes()}, which says that it counts. */
	private final Map<String, Finding> checkedFromFile = new LinkedHashMap<String, Finding>();

	private CompoundEdit group;
	private String groupName;

	/** The calls running now, innermost first: a batch runs its actions as calls inside its own. */
	private final java.util.Deque<Call> calls = new java.util.ArrayDeque<Call>();

	/** A session with no network yet and its own undo history. */
	public NetworkSession() {
		this(null, new SessionUndoManager(), null);
	}

	/**
	 * A session on an existing network, e.g. the one open in the editor.
	 *
	 * @param network     the network; null for none yet
	 * @param undoManager where edits are recorded, e.g. the editor's; not null
	 * @param refresh     run after each edit and after each undo or redo of one, e.g. to
	 *                    redraw the canvas; may be null
	 */
	public NetworkSession(ProbabilisticNetwork network, UndoManager undoManager, Runnable refresh) {
		if (undoManager == null) {
			throw new IllegalArgumentException("undoManager");
		}
		this.network = network;
		this.undoManager = undoManager;
		this.refresh = refresh;
	}

	// ------------------------------------------------------------------------------------
	// configuration

	/** The network, or null before new_network or open_network. */
	public ProbabilisticNetwork getNetwork() {
		return network;
	}

	/** The file the network was opened from or last saved to; null if none. */
	public File getFile() {
		return file;
	}

	/** Where edits are recorded. */
	public UndoManager getUndoManager() {
		return undoManager;
	}

	/**
	 * The name of the edit undo would take back ("Add Node"), or null. In the editor's undo
	 * manager this is its presentation name ("Undo Add Node").
	 */
	public String getUndoName() {
		if (undoManager instanceof SessionUndoManager) {
			return ((SessionUndoManager) undoManager).getUndoName();
		}
		return undoManager.canUndo() ? undoManager.getUndoPresentationName() : null;
	}

	/** The name of the edit redo would do again, or null; see {@link #getUndoName()}. */
	public String getRedoName() {
		if (undoManager instanceof SessionUndoManager) {
			return ((SessionUndoManager) undoManager).getRedoName();
		}
		return undoManager.canRedo() ? undoManager.getRedoPresentationName() : null;
	}

	/** Which files open_network and save_network may use; unrestricted by default. */
	public FileAccess getFileAccess() {
		return files;
	}

	/** Sets which files open_network and save_network may use. */
	public void setFileAccess(FileAccess files) {
		this.files = files == null ? FileAccess.unrestricted() : files;
	}

	/** The most nodes a network may have here. */
	public int getMaxNodes() {
		return maxNodes;
	}

	/** Sets the most nodes a network may have here. */
	public void setMaxNodes(int maxNodes) {
		this.maxNodes = maxNodes;
	}

	/** The most states a node may have here. */
	public int getMaxStates() {
		return maxStates;
	}

	/** Sets the most states a node may have here. */
	public void setMaxStates(int maxStates) {
		this.maxStates = maxStates;
	}

	/** The largest junction tree allowed, in clique table entries. */
	public long getMaxCliqueEntries() {
		return maxCliqueEntries;
	}

	/** Sets the largest junction tree allowed, in clique table entries. */
	public void setMaxCliqueEntries(long maxCliqueEntries) {
		this.maxCliqueEntries = maxCliqueEntries;
	}

	/**
	 * True if actions find nodes by their exact name only. A session whose calls are logged
	 * and replayed later (the web service, #749) sets it, so a replay under newer code finds
	 * the same nodes: any looser lookup, such as by label, must not apply when this is true.
	 */
	public boolean isExactNodeNames() {
		return exactNodeNames;
	}

	/** @see #isExactNodeNames() */
	public void setExactNodeNames(boolean exactNodeNames) {
		this.exactNodeNames = exactNodeNames;
	}

	/** The most rows load_data accepts (#1088). */
	public int getMaxDataRows() {
		return maxDataRows;
	}

	/** Sets the most rows load_data accepts; at least 1. */
	public void setMaxDataRows(int maxDataRows) {
		this.maxDataRows = Math.max(1, maxDataRows);
	}

	/** The most columns (variables) load_data accepts (#1088). */
	public int getMaxDataVariables() {
		return maxDataVariables;
	}

	/** Sets the most columns load_data accepts; at least 1. */
	public void setMaxDataVariables(int maxDataVariables) {
		this.maxDataVariables = Math.max(1, maxDataVariables);
	}

	/**
	 * The most cells (rows times columns) the session's data sets may hold together; load_data
	 * refuses a data set that would pass it with {@link ActionException#TOO_LARGE}, so a client
	 * that loads data under new names cannot fill the memory (#1088).
	 */
	public long getMaxDataCells() {
		return maxDataCells;
	}

	/** Sets the most cells all data sets may hold together; at least 1. */
	public void setMaxDataCells(long maxDataCells) {
		this.maxDataCells = Math.max(1, maxDataCells);
	}

	/** The largest file, in bytes, load_data reads from a path (#1089). */
	public long getMaxDataFileBytes() {
		return maxDataFileBytes;
	}

	/** Sets the largest data file load_data reads, in bytes; at least 1. */
	public void setMaxDataFileBytes(long maxDataFileBytes) {
		this.maxDataFileBytes = Math.max(1, maxDataFileBytes);
	}

	/**
	 * How many seconds learn_network and fit_cpts may run before they are stopped with
	 * {@link ActionException#TIMEOUT} (#1088; {@code --learn-timeout-seconds} in the MCP server).
	 */
	public int getLearnTimeoutSeconds() {
		return learnTimeoutSeconds;
	}

	/** Sets the learning time limit in seconds; at least 1. */
	public void setLearnTimeoutSeconds(int seconds) {
		this.learnTimeoutSeconds = Math.max(1, seconds);
	}

	/**
	 * Sets how long an action may run while soft evidence is fitted. After that, the fit stops before its next propagation, and
	 * the action fails with {@link ActionException#TIMEOUT} and changes nothing. The time counts from the start of the action, so
	 * a batch, or an action that answers several questions, has it once. The time that fit_cpts learns doesn't count: it has
	 * {@link #setLearnTimeoutSeconds a limit of its own} (#3886).
	 *
	 * @param limit zero for no limit, for example when actions that were accepted before run again to rebuild a network
	 */
	public void setSoftEvidenceLimit(Duration limit) {
		if (limit.isNegative()) {
			throw new IllegalArgumentException("The limit can't be negative: " + limit);
		}
		this.softEvidenceLimit = limit;
	}

	/** For tests: the clock that {@link #setSoftEvidenceLimit} goes by, in nanoseconds. */
	void setClock(LongSupplier clock) {
		this.clock = clock;
	}

	/** Runs work that has a time limit of its own, so its time doesn't count for {@link #setSoftEvidenceLimit}. */
	<T> T outsideSoftEvidenceLimit(Work<T> work) throws ActionException {
		long before = clock.getAsLong();
		try {
			return work.call();
		} finally {
			callStart += clock.getAsLong() - before;
		}
	}

	/**
	 * The data sets load_data read, by name, oldest first (#1088). They belong to the session,
	 * not to the network: opening another network keeps them, and undo does not touch them.
	 */
	public Map<String, DataTable> getDatasets() {
		return Collections.unmodifiableMap(datasets);
	}

	/** Keeps {@code data} under its name, replacing a data set of the same name. */
	void putDataset(DataTable data) {
		datasets.remove(data.getName());
		datasets.put(data.getName(), data);
	}

	/** Sets what runs after each edit and undo/redo; may be null. */
	public void setRefresh(Runnable refresh) {
		this.refresh = refresh;
	}

	/**
	 * Runs the refresh hook, if any. Edits hold a hook that calls this, so a hook set later
	 * (e.g. when the editor opens) still runs on undo of an earlier edit.
	 */
	void refresh() {
		if (refresh != null) {
			refresh.run();
		}
	}

	/** What edits run after undo and redo: {@link #refresh()} as it is then. */
	Runnable refreshHook() {
		return new Runnable() {
			public void run() {
				refresh();
			}
		};
	}

	// ------------------------------------------------------------------------------------
	// the network

	/**
	 * Replaces the network (new_network, open_network): forgets the evidence, the compiled
	 * tree and the undo history, which belonged to the old network.
	 */
	void replaceNetwork(ProbabilisticNetwork network, File file) {
		switchNetwork(network, file);
		undoManager.discardAllEdits();
		group = null;
		groupName = null;
	}

	/**
	 * Puts {@code network} in place of the current one and forgets the evidence, default-table
	 * marks and compiled tree, but keeps the undo history, so that a replacement that fails
	 * can be taken back with {@link #restore(Saved)} (create_network, #881).
	 */
	void switchNetwork(ProbabilisticNetwork network, File file) {
		this.network = network;
		this.file = file;
		evidence.clear();
		fromFile.clear();
		defaultTables.clear();
		provenance.clear();
		invalidate();
	}

	/** The network, file, evidence and default-table marks, as {@link #save()} took them. */
	static final class Saved {
		private final ProbabilisticNetwork network;
		private final File file;
		private final LinkedHashMap<String, Finding> evidence;
		private final List<Finding> fromFile;
		private final List<Node> defaultTables;

		private Saved(NetworkSession session) {
			network = session.network;
			file = session.file;
			evidence = new LinkedHashMap<String, Finding>(session.evidence);
			fromFile = new ArrayList<Finding>(session.fromFile);
			defaultTables = new ArrayList<Node>(session.defaultTables);
		}
	}

	/** What {@link #switchNetwork} would forget, to put back with {@link #restore(Saved)}. */
	Saved save() {
		return new Saved(this);
	}

	/**
	 * Puts back the network, file, evidence and default-table marks of {@code saved}, drops the
	 * compiled tree and runs the refresh hook. The undo history is not touched.
	 */
	void restore(Saved saved) {
		network = saved.network;
		file = saved.file;
		evidence.clear();
		evidence.putAll(saved.evidence);
		fromFile.clear();
		fromFile.addAll(saved.fromFile);
		defaultTables.clear();
		defaultTables.addAll(saved.defaultTables);
		invalidate();
		refresh();
	}

	/** Sets the file the network was saved to. */
	void setFile(File file) {
		this.file = file;
	}

	/** The network; fails with {@link ActionException#NO_NETWORK} if there is none. */
	public ProbabilisticNetwork requireNetwork() throws ActionException {
		if (network == null) {
			throw new ActionException(ActionException.NO_NETWORK, "no network is open",
					"Call new_network or open_network first.");
		}
		return network;
	}

	/**
	 * The node {@code name} refers to. Models and people often say a node's description, which
	 * .net files call its label ("Has bronchitis", "bronchitis", "lung_cancer"), where they mean
	 * its name ("B", "L"), so after the
	 * exact name this tries, in order, and takes a match only when it is the only one:
	 * <ol>
	 * <li>the name, ignoring case;</li>
	 * <li>the description, ignoring case, spaces, '_' and '-' (see {@link #normalized(String)});</li>
	 * <li>the description's last words ("lung cancer" for "Has lung cancer").</li>
	 * </ol>
	 * Results and summaries then use the node's real name, so the caller learns it. With
	 * {@link #isExactNodeNames()} on, only the exact name is tried (#749).
	 *
	 * @throws ActionException {@link ActionException#UNKNOWN_NODE}, with the node names in the
	 *                         hint, or the candidates if {@code name} fits several nodes
	 */
	public Node node(String name) throws ActionException {
		ProbabilisticNetwork net = requireNetwork();
		Node node = name == null ? null : net.getNode(name);
		if (node != null && net.getNodes().contains(node)) {
			return node;
		}
		List<Node> candidates = name == null || exactNodeNames ? Collections.<Node>emptyList()
				: resolve(net.getNodes(), name);
		if (candidates.size() == 1) {
			return candidates.get(0);
		}
		if (candidates.size() > 1) {
			List<String> which = new ArrayList<String>();
			for (Node candidate : candidates) {
				which.add(candidate.getName() + " (" + candidate.getDescription() + ")");
			}
			throw new ActionException(ActionException.UNKNOWN_NODE, "no node named " + name,
					"'" + name + "' fits " + which + "; use the node's name.");
		}
		List<String> names = names(net.getNodes());
		throw new ActionException(ActionException.UNKNOWN_NODE, "no node named " + name,
				names.isEmpty() ? "The network has no nodes yet; add one with add_node."
						: "The nodes are " + abbreviate(names) + ".");
	}

	/**
	 * The nodes {@code name} may mean when it is not a node's exact name: the first of the rules
	 * of {@link #node(String)} that matches anything gives the candidates.
	 */
	static List<Node> resolve(List<Node> nodes, String name) {
		List<Node> ret = new ArrayList<Node>();
		for (Node node : nodes) {
			if (node.getName().equalsIgnoreCase(name)) {
				ret.add(node);
			}
		}
		String wanted = normalized(name);
		if (!ret.isEmpty() || wanted.isEmpty()) {
			return ret;
		}
		for (Node node : nodes) {
			if (wanted.equals(normalized(node.getDescription()))) {
				ret.add(node);
			}
		}
		if (!ret.isEmpty()) {
			return ret;
		}
		for (Node node : nodes) {
			String label = normalized(node.getDescription());
			if (label.endsWith(" " + wanted)) {
				ret.add(node);
			}
		}
		return ret;
	}

	/** Lower case, '_' and '-' as spaces, no punctuation, single spaces: "Positive X-ray?" is "positive x ray". */
	static String normalized(String text) {
		if (text == null) {
			return "";
		}
		return text.toLowerCase(java.util.Locale.ROOT).replaceAll("[_\\-]", " ").replaceAll("[^\\p{L}\\p{N} ]", "")
				.replaceAll("\\s+", " ").trim();
	}

	/** The index of {@code state} in {@code node}, or {@link ActionException#UNKNOWN_STATE}. */
	public static int stateIndex(Node node, String state) throws ActionException {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new ActionException(ActionException.UNKNOWN_STATE, node.getName() + " has no state " + state,
				"Its states are " + states(node) + ".");
	}

	/** The node's state names, in order. */
	public static List<String> states(Node node) {
		List<String> ret = new ArrayList<String>(node.getStatesSize());
		for (int i = 0; i < node.getStatesSize(); i++) {
			ret.add(node.getStateAt(i));
		}
		return ret;
	}

	/** The nodes' names, in order. */
	public static List<String> names(Collection<? extends Node> nodes) {
		List<String> ret = new ArrayList<String>(nodes.size());
		for (Node node : nodes) {
			ret.add(node.getName());
		}
		return ret;
	}

	/**
	 * The colour a node of this kind is drawn in until someone picks another (issue #964):
	 * the desktop's colour for its type, and for an explanation node the explanation colour.
	 */
	public static int defaultColorOf(Node node) {
		return node.getDefaultColorRGB();
	}

	/** The node's colour as #rrggbb if someone picked one, or null while it has its default colour. */
	public static String customColorOf(Node node) {
		Integer color = node.getColorRGB();
		if (color == null || color.intValue() == defaultColorOf(node)) {
			return null;
		}
		return String.format("#%06x", color.intValue() & 0xffffff);
	}

	/** {@code chance}, {@code decision}, {@code utility}, {@code continuous} (hybrid networks) or {@code other}. */
	public static String typeOf(Node node) {
		if (node instanceof DecisionNode) {
			return "decision";
		}
		if (node instanceof UtilityNode) {
			return "utility";
		}
		if (node instanceof ProbabilisticNode) {
			return "chance";
		}
		if (node instanceof unbbayes.prs.hybridbn.ContinuousNode) {
			return "continuous";
		}
		return "other";
	}

	/** The first 30 names, and how many more. */
	static String abbreviate(List<String> names) {
		if (names.size() <= 30) {
			return names.toString();
		}
		return names.subList(0, 30) + " and " + (names.size() - 30) + " more";
	}

	// ------------------------------------------------------------------------------------
	// default tables (principle 4 of the plan: ask, don't invent)

	/**
	 * Marks a node's table as a default nobody has set yet. Public so a workspace that builds a
	 * new session for each call (the editor's) can carry the marks over from the last one.
	 */
	public void markDefaultTable(Node node) {
		defaultTables.add(node);
	}

	/**
	 * Whether tables must name their rows (#4387). A language model that gives rows without names can have their order wrong, and
	 * then the user's numbers land in the wrong rows without a message. Code that knows the order doesn't need this, so it is off
	 * at first. Not yet public API.
	 */
	public void setNamedRowsOnly(boolean namedRowsOnly) {
		this.namedRowsOnly = namedRowsOnly;
	}

	/** @return see {@link #setNamedRowsOnly} */
	public boolean isNamedRowsOnly() {
		return namedRowsOnly;
	}

	private boolean namedRowsOnly;

	/** Marks a node's table as set by the user. */
	void markTableSet(Node node) {
		defaultTables.remove(node);
	}

	/** True if the node's table is still a default from add_node or a resize. */
	public boolean hasDefaultTable(Node node) {
		return defaultTables.contains(node);
	}

	/** The names of the nodes in the network whose tables are still defaults, in network order. */
	public List<String> nodesWithDefaultTables() {
		List<String> ret = new ArrayList<String>();
		if (network != null) {
			for (Node node : network.getNodes()) {
				if (defaultTables.contains(node)) {
					ret.add(node.getName());
				}
			}
		}
		return ret;
	}

	// ------------------------------------------------------------------------------------
	// provenance (#735)

	/** The provenance kept for a node, whether or not it fits its table now; null if none. */
	Provenance getProvenance(Node node) {
		return provenance.get(node);
	}

	/**
	 * The provenance of a table as it is laid out now; null if it has none, or if it was
	 * recorded for another layout (an arc or a state was added or removed since).
	 */
	Provenance provenance(CptLayout layout) {
		Provenance ret = provenance.get(layout.getNode());
		return ret != null && ret.fits(layout) ? ret : null;
	}

	/**
	 * Sets a node's provenance; null removes it. Actions record a {@link Provenance.Edit} so
	 * undo restores the earlier one.
	 *
	 * @return the provenance it had before, or null
	 */
	Provenance putProvenance(Node node, Provenance value) {
		return value == null ? provenance.remove(node) : provenance.put(node, value);
	}

	/**
	 * The provenance summary of a node, as describe_network shows it: how many rows have each
	 * source ({@code {"data": 3, "none": 1}}); null if its table has no provenance.
	 */
	public JSONObject provenanceSummary(Node node) {
		CptLayout layout = Provenance.layoutOrNull(node);
		Provenance kept = layout == null ? null : provenance(layout);
		return kept == null ? null : kept.summary();
	}

	// ------------------------------------------------------------------------------------
	// undo

	/**
	 * Records an edit: in the open group if there is one, else in the undo manager. Also
	 * drops the compiled tree and runs the refresh hook (for a layout-only edit see
	 * {@link #recordLayout(UndoableEdit)}). Tables that are calculated from a distribution follow
	 * the edit, in the same step (#2803).
	 *
	 * @param edit the edit; null records nothing (the action changed nothing)
	 * @throws ActionException if such a table can't follow; the edit is then undone and not recorded
	 */
	void record(UndoableEdit edit) throws ActionException {
		record(edit, Collections.<ProbabilisticNode, NumericPart>emptyMap());
	}

	/** {@link #record(UndoableEdit)}, for an edit that also changes distributions, such as a parent's new name. */
	void record(UndoableEdit edit, Map<ProbabilisticNode, NumericPart> parts) throws ActionException {
		invalidate();
		UndoableEdit step = NumericNodes.follow(this, edit, parts);
		if (step != edit) {
			notes.addAll(pruneEvidence()); // a finding on bins that are gone
		}
		recordKeepingTree(step);
	}

	/** Records an edit that no table depends on: a colour, an explanation, a folder, the network's name. */
	void recordLabel(UndoableEdit edit) {
		invalidate();
		recordKeepingTree(edit);
	}

	/** Adds something that the result of the action in progress has to tell. */
	void addNote(String note) {
		notes.add(note);
	}

	/** @return what {@link #record} had to tell since the last call, such as evidence that was removed */
	List<String> takeNotes() {
		List<String> taken = new ArrayList<String>(notes);
		notes.clear();
		return taken;
	}

	/**
	 * Records an edit that changes only where nodes are drawn (move_node, layout_network): the same as
	 * {@link #record(UndoableEdit)}, but the compiled tree is kept. Positions are not part of
	 * {@link #fingerprint()} and the junction tree does not depend on them, so a layout must not cost a
	 * recompile on the next query (issue #633). Use it only for edits that touch positions and nothing else.
	 *
	 * @param edit the edit; null records nothing
	 */
	void recordLayout(UndoableEdit edit) {
		recordKeepingTree(edit);
	}

	private void recordKeepingTree(UndoableEdit edit) {
		if (edit != null) {
			if (!calls.isEmpty()) {
				// endCall() tells this wrapper what the call did to the flags and evidence
				BookkeepingEdit wrapped = new BookkeepingEdit(edit, this);
				calls.peek().edits.add(wrapped);
				edit = wrapped;
			}
			if (group != null) {
				group.addEdit(edit);
			} else {
				undoManager.addEdit(edit);
			}
		}
		refresh();
	}

	/**
	 * Starts recording edits as one undo step named {@code name}, until {@link #endGroup()}.
	 * The assistant uses this to apply a group of proposed changes as one step (section 4.4 of
	 * the plan). Groups do not nest.
	 *
	 * @throws IllegalStateException if a group is already open
	 */
	public void beginGroup(String name) {
		if (group != null) {
			throw new IllegalStateException("a group is already open: " + groupName);
		}
		group = new Step(name);
		groupName = name;
	}

	/**
	 * Ends the group and records it as one undo step, if it holds any edit.
	 *
	 * @return true if a step was recorded
	 */
	public boolean endGroup() {
		CompoundEdit done = group;
		group = null;
		groupName = null;
		if (done == null) {
			return false;
		}
		done.end();
		if (!done.isSignificant()) {
			return false;
		}
		undoManager.addEdit(done);
		lastStep = done;
		return true;
	}

	/**
	 * A group of edits recorded as one undo step. It remembers whether it was undone when the
	 * history dropped it ({@link #die()}), so the assistant's change card still knows the change
	 * is gone after an edit made since cleared the redo list (issue #702).
	 */
	public static final class Step extends CompoundEdit {
		private static final long serialVersionUID = 1L;
		private final String name;
		private boolean diedUndone;

		Step(String name) {
			this.name = name;
		}

		@Override
		public String getPresentationName() {
			return name;
		}

		@Override
		public void die() {
			diedUndone = canRedo();
			super.die();
		}

		/** True if the step is undone, or was undone when the history dropped it. */
		public boolean isUndone() {
			return canRedo() || diedUndone;
		}
	}

	/**
	 * The undo step the last {@link #endGroup()} recorded, or null if none. The assistant keeps
	 * it so its "Undo" button takes back exactly this step (issue #702).
	 */
	public UndoableEdit getLastStep() {
		return lastStep;
	}

	/**
	 * Undoes {@code step} if it is the next edit this session's history would undo
	 * ({@link StepUndo#undo}); the compiled tree is dropped if it was.
	 *
	 * @return true if the step is now undone
	 */
	public boolean undoStep(UndoableEdit step) {
		boolean ret = StepUndo.undo(undoManager, step);
		if (ret) {
			invalidate();
		}
		return ret;
	}

	/**
	 * Redoes {@code step} if it is the next edit this session's history would redo.
	 *
	 * @return true if the step is done again
	 */
	public boolean redoStep(UndoableEdit step) {
		boolean ret = StepUndo.redo(undoManager, step);
		if (ret) {
			invalidate();
		}
		return ret;
	}

	/**
	 * Ends the group and takes back every edit in it, e.g. when one action of a batch failed.
	 * Nothing is recorded.
	 */
	public void cancelGroup() {
		CompoundEdit done = group;
		group = null;
		groupName = null;
		if (done != null) {
			done.end();
			if (done.canUndo()) {
				done.undo();
			}
			invalidate();
			refresh();
		}
	}

	/** True while a group is open. */
	public boolean isGroupOpen() {
		return group != null;
	}

	// ------------------------------------------------------------------------------------
	// calls: flags and evidence follow undo, redo and failures (issue #810)

	/** One action call running now; see {@link #beginCall()}. */
	private static final class Call {
		/** The flags and evidence when the call began. */
		final Bookkeeping before;
		/** The network when the call began, to tell new_network or open_network replaced it. */
		final ProbabilisticNetwork network;
		/** The edits this call recorded itself (not those of calls inside it), in order. */
		final List<BookkeepingEdit> edits = new ArrayList<BookkeepingEdit>();

		Call(Bookkeeping before, ProbabilisticNetwork network) {
			this.before = before;
			this.network = network;
		}
	}

	/**
	 * Marks the start of an action call; {@link ActionRegistry#run} calls it around every action.
	 * The default-table flags and the evidence are kept here beside the network, outside the undo
	 * records, so the session remembers them as they were when the call began, to give them back
	 * on failure or on undo (see {@link #endCall(boolean)}). Calls nest: a batch runs each of its
	 * actions as a call inside its own.
	 */
	void beginCall() {
		if (calls.isEmpty()) {
			callStart = clock.getAsLong();
		}
		calls.push(new Call(new Bookkeeping(defaultTables, evidence), network));
	}

	/**
	 * Marks the end of the call {@link #beginCall()} began.
	 * <ul>
	 * <li>If it failed, the flags and evidence are put back as they were when it began (a failed
	 * call changes nothing; the network itself was already restored by the action, or by
	 * {@link #cancelGroup()} for a batch).</li>
	 * <li>If it succeeded and recorded edits itself, what it changed in the flags and evidence
	 * (e.g. the finding remove_node dropped, the key rename_node moved, the flag add_edge set) is
	 * attached to the last of them, so undo takes it back and redo does it again, also when the
	 * edit is undone as part of a group. Each call inside a batch keeps its own change: undoing
	 * the batch takes them back one by one, in reverse, so a flag that changed several times
	 * inside the batch comes back as it was before it (#861).</li>
	 * </ul>
	 * Nothing is restored if the call replaced the network (new_network, open_network,
	 * create_network): the old flags and evidence belong to the old network.
	 *
	 * @param succeeded true if the call returned a successful result
	 */
	void endCall(boolean succeeded) {
		Call call = calls.poll();
		if (call == null || network != call.network) {
			return;
		}
		if (!succeeded) {
			call.before.restore(this);
		} else if (!call.edits.isEmpty()) {
			Bookkeeping.Delta delta = call.before.deltaTo(new Bookkeeping(defaultTables, evidence));
			if (!delta.isEmpty()) {
				call.edits.get(call.edits.size() - 1).setDelta(delta);
			}
		}
	}

	/** The default-table flags and the evidence at one moment. */
	static final class Bookkeeping {
		private final Set<Node> flags;
		private final LinkedHashMap<String, Finding> findings;

		Bookkeeping(Set<Node> flags, Map<String, Finding> findings) {
			this.flags = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
			this.flags.addAll(flags);
			this.findings = new LinkedHashMap<String, Finding>(findings);
		}

		/** Puts these flags and this evidence back into the session, replacing what is there. */
		void restore(NetworkSession session) {
			session.defaultTables.clear();
			session.defaultTables.addAll(flags);
			session.evidence.clear();
			session.evidence.putAll(findings);
		}

		/** What changed from this moment to {@code after}. */
		Delta deltaTo(Bookkeeping after) {
			Delta ret = new Delta();
			for (Node node : after.flags) {
				if (!flags.contains(node)) {
					ret.flagged.add(node);
				}
			}
			for (Node node : flags) {
				if (!after.flags.contains(node)) {
					ret.unflagged.add(node);
				}
			}
			// findings are compared by identity: rename and prune move or drop the same object
			for (Map.Entry<String, Finding> entry : after.findings.entrySet()) {
				if (findings.get(entry.getKey()) != entry.getValue()) {
					ret.added.put(entry.getKey(), entry.getValue());
				}
			}
			for (Map.Entry<String, Finding> entry : findings.entrySet()) {
				if (after.findings.get(entry.getKey()) != entry.getValue()) {
					ret.removed.put(entry.getKey(), entry.getValue());
				}
			}
			return ret;
		}

		/**
		 * The flags and findings one call added and removed. It is applied as a change, not as a
		 * snapshot, so undo leaves alone evidence entered after the edit (undo takes back edits to
		 * the network, not later evidence).
		 */
		static final class Delta {
			final List<Node> flagged = new ArrayList<Node>();
			final List<Node> unflagged = new ArrayList<Node>();
			final LinkedHashMap<String, Finding> added = new LinkedHashMap<String, Finding>();
			final LinkedHashMap<String, Finding> removed = new LinkedHashMap<String, Finding>();

			boolean isEmpty() {
				return flagged.isEmpty() && unflagged.isEmpty() && added.isEmpty() && removed.isEmpty();
			}

			/** Takes the change back ({@code forward} false) or does it again (true). */
			void apply(NetworkSession session, boolean forward) {
				for (Node node : forward ? unflagged : flagged) {
					session.defaultTables.remove(node);
				}
				for (Node node : forward ? flagged : unflagged) {
					session.defaultTables.add(node);
				}
				for (Map.Entry<String, Finding> entry : (forward ? removed : added).entrySet()) {
					// only if it is still the same finding: one entered since is the user's
					if (session.evidence.get(entry.getKey()) == entry.getValue()) {
						session.evidence.remove(entry.getKey());
					}
				}
				for (Map.Entry<String, Finding> entry : (forward ? added : removed).entrySet()) {
					if (!session.evidence.containsKey(entry.getKey())) {
						session.evidence.put(entry.getKey(), entry.getValue());
					}
				}
			}
		}
	}

	/**
	 * An edit recorded by an action, with what the action did to the session's flags and
	 * evidence: undo takes back both, redo does both again. The name and significance are the
	 * wrapped edit's, so the Edit menu and the assistant see no difference.
	 */
	static final class BookkeepingEdit extends javax.swing.undo.AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;
		private final UndoableEdit edit;
		private final transient NetworkSession session;
		private transient Bookkeeping.Delta delta;

		BookkeepingEdit(UndoableEdit edit, NetworkSession session) {
			this.edit = edit;
			this.session = session;
		}

		void setDelta(Bookkeeping.Delta delta) {
			this.delta = delta;
		}

		/** The edit wrapped. */
		UndoableEdit getEdit() {
			return edit;
		}

		@Override
		public void undo() {
			super.undo();
			edit.undo();
			if (delta != null) {
				delta.apply(session, false);
			}
		}

		@Override
		public void redo() {
			super.redo();
			edit.redo();
			if (delta != null) {
				delta.apply(session, true);
			}
		}

		@Override
		public void die() {
			edit.die();
			super.die();
		}

		@Override
		public boolean isSignificant() {
			return edit.isSignificant();
		}

		@Override
		public String getPresentationName() {
			return edit.getPresentationName();
		}

		@Override
		public String getUndoPresentationName() {
			return edit.getUndoPresentationName();
		}

		@Override
		public String getRedoPresentationName() {
			return edit.getRedoPresentationName();
		}
	}

	// ------------------------------------------------------------------------------------
	// evidence

	/** The session's findings, by node name, in the order entered. */
	public Map<String, Finding> getEvidence() {
		return Collections.unmodifiableMap(evidence);
	}

	/** Sets the finding on a node, replacing any earlier one; the caller has checked it. */
	void putEvidence(String node, Finding finding) {
		Node on = network == null ? null : network.getNode(node);
		evidence.put(node, on == null ? finding : finding.on(on));
	}

	/** Enters the evidence that a file was saved with, right after its network was opened (#4119). */
	void enterFileEvidence(FileEvidence found) {
		for (Node node : found.getNodes()) {
			int state = found.getState(node);
			float[] likelihoods = found.getLikelihoods(node);
			putEvidence(node.getName(), state >= 0 ? Finding.state(node.getStateAt(state))
					: Finding.likelihood(IntStream.range(0, likelihoods.length).mapToDouble(i -> decimal(likelihoods[i])).toArray()));
		}
		fromFile.addAll(evidence.values());
	}

	/**
	 * Before the first calculation: checks the evidence that came with the file, or what is left of it. If its findings are
	 * impossible together, none stays. {@link #takeCompileNotes()} then says that, or what the answers count.
	 */
	private void checkFileEvidence() throws ActionException {
		Map<String, Finding> left = new LinkedHashMap<String, Finding>(evidence);
		left.values().removeIf(finding -> fromFile.stream().noneMatch(each -> each == finding));
		List<Finding> all = new ArrayList<Finding>(fromFile);
		fromFile.clear(); // the calculation below comes here too
		if (left.isEmpty()) {
			return;
		}
		String text = InferenceActions.describeEvidence(left);
		try {
			withFindings(left, () -> null);
			checkedFromFile.putAll(left);
		} catch (ActionException e) {
			if (!ActionException.IMPOSSIBLE_EVIDENCE.equals(e.getCode())) {
				fromFile.addAll(all);
				throw e;
			}
			evidence.keySet().removeAll(left.keySet());
			compileNotes.add("The evidence of the file was not entered (" + text + "): " + e.getMessage() + ".");
		}
	}

	/** @return puts back the evidence as it is now, and what of the file's evidence wasn't checked yet */
	Runnable rememberEvidence() {
		Map<String, Finding> before = new LinkedHashMap<String, Finding>(evidence);
		List<Finding> fromFileBefore = new ArrayList<Finding>(fromFile);
		return () -> {
			clearEvidence();
			before.forEach(this::putEvidence);
			fromFile.clear();
			fromFile.addAll(fromFileBefore);
		};
	}

	/** Removes the finding on a node; true if there was one. */
	boolean removeEvidence(String node) {
		return evidence.remove(node) != null;
	}

	/** Removes every finding. */
	void clearEvidence() {
		evidence.clear();
	}

	/**
	 * Drops findings that no longer fit the network (the node was removed or renamed, or the
	 * state is gone), e.g. after an edit or an undo.
	 *
	 * @return one sentence per finding dropped
	 */
	List<String> pruneEvidence() {
		List<String> notes = new ArrayList<String>();
		if (network == null) {
			return notes;
		}
		for (Iterator<Map.Entry<String, Finding>> it = evidence.entrySet().iterator(); it.hasNext();) {
			Map.Entry<String, Finding> entry = it.next();
			Node node = network.getNode(entry.getKey());
			String why = null;
			if (node == null) {
				why = "the node is gone";
			} else {
				try {
					entry.getValue().check(node);
					if (entry.getValue().getKind() == Finding.Kind.CONDITIONAL) {
						entry.getValue().conditionalTable(node, givenNodes(node, entry.getValue()));
					}
				} catch (ActionException e) {
					why = e.getMessage();
				}
			}
			if (why != null) {
				it.remove();
				notes.add("Removed the evidence on " + entry.getKey() + " (" + why + ").");
			}
		}
		return notes;
	}

	/** Renames the key of a finding after a node was renamed. */
	void renameEvidence(String from, String to) {
		LinkedHashMap<String, Finding> copy = new LinkedHashMap<String, Finding>();
		for (Map.Entry<String, Finding> entry : evidence.entrySet()) {
			// a conditional likelihood names its given nodes too (#966)
			copy.put(entry.getKey().equals(from) ? to : entry.getKey(), entry.getValue().renameGiven(from, to));
		}
		evidence.clear();
		evidence.putAll(copy);
	}

	// ------------------------------------------------------------------------------------
	// compilation and inference

	/**
	 * Forgets the compiled tree; the next query compiles again. The tree is also taken off the
	 * network: {@link ProbabilisticNetwork#removeNode(Node)} purges a removed node from the
	 * network's junction tree, and a tree left from before an edit no longer matches the
	 * nodes (issue #789: remove_node after set_states failed with an index out of bounds).
	 */
	void invalidate() {
		algorithm = null;
		compiledFingerprint = null;
		if (network != null) {
			network.setJunctionTree(null);
		}
	}

	/** True if the network is compiled and unchanged since. */
	public boolean isCompiled() {
		return algorithm != null && network != null && fingerprint().equals(compiledFingerprint);
	}

	/** The number of cliques of the last compile. */
	public int getCliqueCount() {
		return cliqueCount;
	}

	/** The clique table entries of the last compile (its size). */
	public long getCliqueEntries() {
		return cliqueEntries;
	}

	/**
	 * A string that changes whenever the structure, a state or a table value changes, to tell
	 * whether the compiled tree is still the network's.
	 */
	String fingerprint() {
		StringBuilder ret = new StringBuilder();
		for (Node node : network.getNodes()) {
			ret.append(System.identityHashCode(node)).append(node.getName()).append(states(node))
					.append(names(node.getParents()));
			if (node instanceof ProbabilisticNode) {
				unbbayes.prs.bn.PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				ret.append('#').append(table.getVariablesSize());
				int hash = 1;
				for (int i = 0; i < table.tableSize(); i++) {
					hash = 31 * hash + Float.floatToIntBits(table.getValue(i));
				}
				ret.append(':').append(hash);
			}
			ret.append('|');
		}
		return ret.toString();
	}

	/**
	 * Compiles the network into a junction tree if it is not compiled or changed since.
	 *
	 * @return true if it compiled now, false if the cached tree was still good
	 * @throws ActionException {@link ActionException#COMPILE_FAILED},
	 *                         {@link ActionException#INVALID_TABLE} or
	 *                         {@link ActionException#TOO_LARGE}
	 */
	public boolean ensureCompiled() throws ActionException {
		boolean compiles = !isCompiled();
		if (compiles) {
			compile();
		}
		if (!fromFile.isEmpty()) {
			checkFileEvidence();
		}
		return compiles;
	}

	/**
	 * Compiles with the network's compilation log on, as the desktop does when its "create log"
	 * option is set (issue #965), and returns the log. The option is put back afterwards.
	 */
	public String compileWithLog() throws ActionException {
		ProbabilisticNetwork net = requireNetwork();
		boolean before = net.isCreateLog();
		boolean toDisk = net.isWriteLogToDisk();
		net.setCreateLog(true);
		// the desktop also writes "<network>.txt" to the working folder; a server must not
		net.setWriteLogToDisk(false);
		try {
			compile();
			net.finishLog();
			return net.getLog();
		} finally {
			net.setCreateLog(before);
			net.setWriteLogToDisk(toDisk);
		}
	}

	/**
	 * Compiles the network into a junction tree now, after checking it can be: at least one
	 * node, no cycle, every chance node's table valid, within the limits.
	 */
	public void compile() throws ActionException {
		ProbabilisticNetwork net = requireNetwork();
		invalidate();
		if (net.getNodeCount() == 0) {
			throw new ActionException(ActionException.COMPILE_FAILED, "the network has no nodes",
					"Add nodes with add_node first.");
		}
		if (net.getNodeCount() > maxNodes) {
			throw new ActionException(ActionException.TOO_LARGE,
					"the network has " + net.getNodeCount() + " nodes; the limit here is " + maxNodes);
		}
		if (net.hasCycle()) {
			throw new ActionException(ActionException.COMPILE_FAILED, "the network has a directed cycle",
					"Remove one of the arcs of the cycle with remove_edge.");
		}
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode && !(node instanceof DecisionNode)) {
				CptLayout layout = new CptLayout(node);
				int row = layout.firstInvalidRow();
				if (row >= 0) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"the table of " + node.getName() + " is not a distribution in "
									+ layout.describeRow(row) + " (" + layout.describeProblem(row) + ")",
							"Set the table with set_cpt; every row must sum to 1.");
				}
			}
		}
		// as the desktop does on compile: otherwise the first reset puts back the marginals
		// saved by the previous compile, which are the wrong size after set_states (#789)
		net.setFirstInitialization(true);
		checkDecisionOrder(net);
		JunctionTreeAlgorithm jta = compileTree(net);
		algorithm = jta;
		cliqueEntries = entriesOf(net);
		cliqueCount = net.getJunctionTree() == null ? 0 : net.getJunctionTree().getCliques().size();
		compiledFingerprint = fingerprint();
		dropUnshareableConditionals();
	}

	private static long entriesOf(ProbabilisticNetwork net) {
		long entries = 0;
		if (net.getJunctionTree() != null) {
			for (Clique clique : net.getJunctionTree().getCliques()) {
				entries += clique.getProbabilityFunction().tableSize();
			}
		}
		return entries;
	}

	/** Makes the junction tree of the network, or of a copy of it, within the limits. */
	private JunctionTreeAlgorithm compileTree(ProbabilisticNetwork net) throws ActionException {
		checkEstimatedCost(net);
		JunctionTreeAlgorithm jta = new JunctionTreeAlgorithm(net);
		try {
			jta.run();
		} catch (RuntimeException e) {
			throw new ActionException(ActionException.COMPILE_FAILED, "could not compile: " + describe(e), null, e);
		}
		long entries = entriesOf(net);
		if (entries > maxCliqueEntries) {
			throw new ActionException(ActionException.TOO_LARGE, "the junction tree has " + entries
					+ " clique table entries; the limit here is " + maxCliqueEntries,
					"Use fewer parents per node or fewer states.");
		}
		return jta;
	}

	/**
	 * Makes compile refuse, before it allocates any table, a network whose estimated junction tree
	 * (see {@link CompileCost}) has more than this many table cells, naming the largest clique
	 * (issue #1263). The exact check on the compiled tree, {@link #getMaxCliqueEntries()}, stays.
	 *
	 * @param cells the limit; 0 or less turns the estimate off
	 */
	public void setMaxEstimatedCells(long cells) {
		this.maxEstimatedCells = cells;
	}

	/** The limit set with {@link #setMaxEstimatedCells(long)}; 0 for none. */
	public long getMaxEstimatedCells() {
		return maxEstimatedCells;
	}

	/** Refuses the compile if the cheap estimate already passes the limit. */
	private void checkEstimatedCost(ProbabilisticNetwork net) throws ActionException {
		if (maxEstimatedCells <= 0) {
			return;
		}
		CompileCost cost = CompileCost.of(net, maxEstimatedCells);
		if (cost.isOverLimit()) {
			throw new ActionException(ActionException.TOO_LARGE,
					"the junction tree would need more than " + maxEstimatedCells + " table cells; its largest clique, "
							+ cost.getLargestClique() + ", alone has " + cost.getLargestCells(),
					"Use fewer parents per node or fewer states, or remove arcs among " + cost.getLargestClique() + ".");
		}
	}

	/**
	 * Drops the session's conditional findings whose node and given nodes no longer share a
	 * clique of the tree just compiled (e.g. after {@code remove_edge Disease -> Test}), so they
	 * do not fail every later query with {@code invalid_evidence} (issue #992). A note for each
	 * goes to {@link #takeCompileNotes()}.
	 */
	private void dropUnshareableConditionals() {
		for (Iterator<Map.Entry<String, Finding>> it = evidence.entrySet().iterator(); it.hasNext();) {
			Map.Entry<String, Finding> entry = it.next();
			if (entry.getValue().getKind() != Finding.Kind.CONDITIONAL) {
				continue;
			}
			Node node = network.getNode(entry.getKey());
			try {
				List<INode> all = new ArrayList<INode>();
				all.add(node);
				all.addAll(givenNodes(node, entry.getValue()));
				if (network.getJunctionTree() != null
						&& !network.getJunctionTree().getCliquesContainingAllNodes(all, 1).isEmpty()) {
					continue;
				}
			} catch (ActionException e) {
				// a given node that is gone is pruneEvidence's business; leave it to report
				continue;
			}
			it.remove();
			compileNotes.add("Removed the conditional evidence on " + entry.getKey()
					+ " (its given nodes " + entry.getValue().getGiven() + " no longer share a clique with it).");
		}
	}

	/** The notes about findings dropped by compiles since the last call, and about the evidence of the file; the list is then emptied. */
	List<String> takeCompileNotes() {
		return takeCompileNotes(Collections.<String>emptySet());
	}

	/** @param replaced the nodes for which this answer counts another finding than {@link #getEvidence()} */
	List<String> takeCompileNotes(Set<String> replaced) {
		List<String> ret = new ArrayList<String>(compileNotes);
		compileNotes.clear();
		checkedFromFile.entrySet().removeIf(each -> evidence.get(each.getKey()) != each.getValue());
		Map<String, Finding> counted = new LinkedHashMap<String, Finding>(checkedFromFile);
		counted.keySet().removeAll(replaced); // the first answer that counts them names them
		if (!counted.isEmpty()) {
			ret.add("The evidence of the file counts in the answers: " + InferenceActions.describeEvidence(counted)
					+ ". clear_evidence removes it.");
			checkedFromFile.keySet().removeAll(counted.keySet());
		}
		return ret;
	}

	/** Work done on the network with evidence entered; see {@link #withEvidence}. */
	interface Work<T> extends Callable<T> {
		@Override
		T call() throws ActionException;
	}

	/**
	 * Compiles if needed, resets the network, enters the session's findings and then
	 * {@code extra} (which win for the same node), propagates, runs {@code read} and resets
	 * again, so the network is left with no evidence in it.
	 * <p>
	 * In a network with a number, all of this happens on a copy (#2803). So {@code read} must not take a belief from a node of the
	 * network: {@link #beliefs(Node)}, {@link #answered()} and {@link #answered(Node)} are right in every network.
	 *
	 * @param extra findings for this call only; may be empty
	 * @throws ActionException {@link ActionException#IMPOSSIBLE_EVIDENCE} if the evidence has
	 *                         probability 0
	 */
	<T> T withEvidence(Map<String, Finding> extra, Work<T> read) throws ActionException {
		Map<String, Finding> all = new LinkedHashMap<String, Finding>(evidence);
		all.putAll(extra);
		return withFindings(all, read);
	}

	/**
	 * As {@link #withEvidence}, but with exactly the findings in {@code all}: the session's own
	 * evidence is not added. {@code evidence_impact} (issue #722) uses it to leave one finding
	 * out. The session's evidence is not changed.
	 *
	 * @param all every finding to enter, by node name; may be empty
	 */
	<T> T withFindings(Map<String, Finding> all, Work<T> read) throws ActionException {
		Map<String, Finding> before = new LinkedHashMap<String, Finding>(evidence);
		ensureCompiled();
		// a compile may have dropped session findings that no longer fit (#992); leave them out here too
		all = new LinkedHashMap<String, Finding>(all);
		for (Map.Entry<String, Finding> entry : before.entrySet()) {
			if (evidence.get(entry.getKey()) != entry.getValue() && all.get(entry.getKey()) == entry.getValue()) {
				all.remove(entry.getKey());
			}
		}
		// check everything before touching the network
		Map<Node, Finding> apply = new LinkedHashMap<Node, Finding>();
		for (Map.Entry<String, Finding> entry : all.entrySet()) {
			Node node = node(entry.getKey());
			entry.getValue().check(node);
			apply.put(node, entry.getValue());
		}
		for (Node node : network.getNodes()) {
			if (NumericNodes.isNumber(node)) {
				return withNumbers(apply, read);
			}
		}
		try {
			algorithm.reset();
			propagate(algorithm, apply);
			return read.call();
		} finally {
			try {
				// likelihood evidence leaves virtual nodes behind; the editor removes them
				// when it goes back to edit mode, and so do we
				algorithm.clearVirtualNodes();
				algorithm.reset();
			} catch (RuntimeException e) {
				// the next query compiles again rather than use a tree in an unknown state
				invalidate();
			}
		}
	}

	/** Enters all findings and propagates them. */
	private void propagate(JunctionTreeAlgorithm algorithm, Map<Node, Finding> apply) throws ActionException {
		softFit = null;
		Map<Node, float[]> soft = softEvidenceRatios(algorithm, apply);
		if (numeric != null) {
			numeric.enter();
		}
		for (Map.Entry<Node, Finding> entry : apply.entrySet()) {
			if (soft.containsKey(entry.getKey())) {
				((TreeVariable) answered(entry.getKey())).addLikeliHood(soft.get(entry.getKey()));
			} else {
				enter(entry.getKey(), entry.getValue());
			}
		}
		try {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
		} catch (RuntimeException e) {
			if (numeric != null && e instanceof ImpossibleEvidenceException && ((ImpossibleEvidenceException) e).isTooImprobable()
					&& hasOpenDecision(apply)) {
				throw tooImprobableWhileOpen("The evidence is too improbable to compute an answer while a decision is open.", e);
			}
			throw impossible(e);
		}
		if (!apply.isEmpty() && !evidenceIsPossible()) {
			throw impossible(null);
		}
	}

	/** Enters a finding that isn't soft evidence; a value or a range is entered already, by {@link NumericEvidence#enter()}. */
	private void enter(Node node, Finding finding) throws ActionException {
		if (finding.getKind() == Finding.Kind.CONDITIONAL) {
			applyConditional(node, finding);
		} else if (finding.getNumeric() == null) {
			finding.apply(answered(node));
		}
	}

	/**
	 * {@link #withFindings} for a network with a number. The answer comes from a copy that is thrown away, so a value that was
	 * observed, or the end of a range, changes no table of the network itself.
	 */
	private <T> T withNumbers(Map<Node, Finding> apply, Work<T> read) throws ActionException {
		Map<ProbabilisticNode, NumericFinding> observed = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		for (Map.Entry<Node, Finding> entry : apply.entrySet()) {
			if (entry.getValue().getNumeric() != null) {
				observed.put((ProbabilisticNode) entry.getKey(), entry.getValue().getNumeric());
			}
		}
		NumericEvidence before = numeric;
		try {
			numeric = NumericEvidence.of(network, observed);
			JunctionTreeAlgorithm onCopy = compileTree(numeric.getNetwork());
			propagate(onCopy, apply);
			try {
				numeric.check(onCopy);
			} catch (ImpossibleEvidenceException e) {
				// possible as a whole, but not computable under one option of an open decision
				throw tooImprobableWhileOpen(e.getMessage(), e);
			}
			return read.call();
		} catch (TableTooLargeException e) {
			throw new ActionException(ActionException.TOO_LARGE, e.getMessage(), null, e);
		} catch (NumericModelException e) {
			throw new ActionException(ActionException.INVALID_EVIDENCE, e.getMessage(), null, e);
		} catch (ImpossibleEvidenceException e) {
			// before anything was propagated: the message names the node whose distribution never gives the value
			throw new ActionException(ActionException.IMPOSSIBLE_EVIDENCE, e.getMessage(), "Remove a finding with clear_evidence.", e);
		} finally {
			numeric = before;
		}
	}

	private static ActionException tooImprobableWhileOpen(String message, RuntimeException cause) {
		return new ActionException(ActionException.IMPOSSIBLE_EVIDENCE, message,
				"Choose an option with set_evidence, or remove a finding with clear_evidence.", cause);
	}

	private boolean hasOpenDecision(Map<Node, Finding> apply) {
		for (Node node : network.getNodes()) {
			if (node instanceof DecisionNode && !apply.containsKey(node)) {
				return true;
			}
		}
		return false;
	}

	/** While an answer is read: the network that has the findings and the beliefs. */
	ProbabilisticNetwork answered() {
		return numeric == null ? network : numeric.getNetwork();
	}

	/** While an answer is read: the node in {@link #answered()} for a node of the network. */
	Node answered(Node node) {
		return numeric == null ? node : numeric.copyOf(node);
	}

	/** While an answer is read: what {@link NumericEvidence} says about it; null in a network without a number. */
	NumericEvidence numericAnswer() {
		return numeric;
	}

	/**
	 * While an answer is read: the probability of each state, as written in decimal.
	 * @throws ActionException if there is none, because the evidence is impossible
	 */
	double[] beliefs(Node node) throws ActionException {
		double[] beliefs = numeric != null ? numeric.beliefs(node) : new double[node.getStatesSize()];
		for (int i = 0; i < beliefs.length; i++) {
			float belief = numeric != null ? (float) beliefs[i] : ((TreeVariable) node).getMarginalAt(i);
			if (Float.isNaN(belief)) {
				throw impossible(null);
			}
			beliefs[i] = decimal(belief);
		}
		return beliefs;
	}

	/** The given nodes of a conditional likelihood, in its order; fails if one is missing or takes no evidence. */
	List<Node> givenNodes(Node node, Finding finding) throws ActionException {
		List<Node> ret = new ArrayList<Node>();
		for (String name : finding.getGiven()) {
			Node given = node(name);
			if (!(given instanceof TreeVariable) || given instanceof UtilityNode) {
				throw new ActionException(ActionException.UNSUPPORTED_NODE,
						"the conditional likelihood of " + node.getName() + " is given " + name
								+ ", which is not a chance or decision node");
			}
			ret.add(given);
		}
		return ret;
	}

	/**
	 * Enters a conditional likelihood (issue #966) as the desktop's dialog does: the flat table
	 * and the given nodes go to {@link TreeVariable#addLikeliHood(float[], List)}, and the
	 * propagation adds a virtual node whose parents are the node and the given nodes. Those must
	 * share a clique of the junction tree, as the desktop requires too.
	 */
	private void applyConditional(Node node, Finding finding) throws ActionException {
		List<Node> given = givenNodes(node, finding);
		float[] table = finding.conditionalTable(node, given);
		List<INode> givenThere = new ArrayList<INode>();
		for (Node each : given) {
			givenThere.add(answered(each));
		}
		List<INode> all = new ArrayList<INode>(givenThere);
		all.add(0, answered(node));
		if (answered().getJunctionTree() == null
				|| answered().getJunctionTree().getCliquesContainingAllNodes(all, 1).isEmpty()) {
			throw new ActionException(ActionException.INVALID_EVIDENCE,
					"the conditional likelihood of " + node.getName() + " is given " + finding.getGiven()
							+ ", but those nodes and " + node.getName() + " are not in one clique of the junction tree",
					"Condition on nodes close to it, such as its parents.");
		}
		((TreeVariable) answered(node)).addLikeliHood(numeric == null ? table : numeric.tableForCopy(table, node, given), givenThere);
	}

	/**
	 * Soft evidence by Jeffrey's rule (issue #967): the other findings go in first, then {@link SoftEvidenceFit} finds a
	 * likelihood for each node with soft evidence, so that all of them end up with their targets (#3494). The desktop's junction
	 * tree uses the same class. Leaves the algorithm reset, with no findings.
	 *
	 * @return the likelihood for each node with soft evidence; empty when there is none
	 */
	private Map<Node, float[]> softEvidenceRatios(JunctionTreeAlgorithm algorithm, Map<Node, Finding> apply) throws ActionException {
		Map<Node, float[]> ratios = new IdentityHashMap<Node, float[]>();
		Map<TreeVariable, double[]> targets = new LinkedHashMap<TreeVariable, double[]>();
		for (Map.Entry<Node, Finding> entry : apply.entrySet()) {
			if (entry.getValue().getKind() == Finding.Kind.SOFT) {
				// it has the node's own states: only a range splits them
				targets.put((TreeVariable) answered(entry.getKey()), entry.getValue().getLikelihood());
			}
		}
		if (targets.isEmpty()) {
			return ratios;
		}
		try {
			if (numeric != null) {
				numeric.enter();
			}
			for (Map.Entry<Node, Finding> entry : apply.entrySet()) {
				if (entry.getValue().getKind() != Finding.Kind.SOFT) {
					enter(entry.getKey(), entry.getValue());
				}
			}
			try {
				algorithm.propagate();
				JunctionTreeAlgorithm.checkEvidence(algorithm);
			} catch (RuntimeException e) {
				throw impossible(e);
			}
			if (!evidenceIsPossible()) {
				throw impossible(null);
			}
			// the time of the whole call counts, not only this fit's; without a call (a test), it starts here
			long start = calls.isEmpty() ? clock.getAsLong() : callStart;
			BooleanSupplier isOverTime = () -> !softEvidenceLimit.isZero() && clock.getAsLong() - start >= softEvidenceLimit.toNanos();
			try {
				softFit = SoftEvidenceFit.of(answered(), targets, () -> Thread.currentThread().isInterrupted() || isOverTime.getAsBoolean());
			} catch (NewProbabilitiesException e) {
				ResourceBundle words = new BnResources(); // the actions speak English
				throw new ActionException(ActionException.IMPOSSIBLE_EVIDENCE, e.what(words), e.whatToDo(words), e);
			} catch (CancellationException e) {
				throw new ActionException(ActionException.TIMEOUT, "the calculation was stopped"
						+ (isOverTime.getAsBoolean() ? " after " + softEvidenceLimit.toMillis() / 1000.0 + " s," : "")
						+ " before every node with soft evidence was on its numbers",
						"Give soft evidence to fewer nodes, or ask for less in one call.", e);
			}
			if (softFit == null) {
				throw impossible(null);
			}
			for (Map.Entry<Node, Finding> entry : apply.entrySet()) {
				if (entry.getValue().getKind() == Finding.Kind.SOFT) {
					ratios.put(entry.getKey(), softFit.getVector((TreeVariable) answered(entry.getKey())));
				}
			}
			return ratios;
		} finally {
			algorithm.clearVirtualNodes();
			algorithm.reset();
		}
	}

	/**
	 * The note to add to a result that reports P(evidence) when the network is an influence diagram
	 * and some decision has no finding, or null when there is nothing to say (no decisions, or every
	 * decision fixed). With an undecided decision the numbers, also those of the chance nodes, are
	 * the ones for an option picked at random that nobody was told (#935, #936, #3488). Clients
	 * quote them, so the assumption has to travel with them.
	 *
	 * @param findings the findings the probability was computed with, by node name
	 */
	public String probabilityOfEvidenceNote(Map<String, Finding> findings) {
		List<String> undecided = new ArrayList<String>();
		for (Node node : network.getNodes()) {
			if (node instanceof DecisionNode) {
				Finding finding = findings.get(node.getName());
				boolean leavesOne = finding != null && (finding.getKind() != Finding.Kind.NOT_STATE || node.getStatesSize() <= 2);
				if (!leavesOne) {
					undecided.add(node.getName());
				}
			}
		}
		if (undecided.isEmpty()) {
			return null;
		}
		boolean isOne = undecided.size() == 1;
		return "While " + (isOne ? "the decision " : "the decisions ") + String.join(", ", undecided) + (isOne ? " is" : " are")
				+ " open, P(evidence) and the probabilities are those you'd have if " + (isOne ? "its option" : "their options")
				+ " had been picked at random, each one equally likely, and you hadn't been told which. To see the probabilities for"
				+ " one option, choose it.";
	}

	/** True if the network has a decision node (an influence diagram). */
	public boolean isInfluenceDiagram() {
		for (Node node : network.getNodes()) {
			if (node instanceof DecisionNode) {
				return true;
			}
		}
		return false;
	}

	/**
	 * After propagation: true if the evidence entered is possible, that is P(evidence) &gt; 0.
	 * In an influence diagram, P(evidence) fixes decisions that have a finding and is the average
	 * over the options of the others; so this is true when the evidence is possible under at least
	 * one option (#193).
	 */
	boolean evidenceIsPossible() {
		// the logarithm too: with many findings P(evidence) can be too small for a float (#2916)
		return answered().PET() > 0 || answered().getJunctionTree().getLogN() > Double.NEGATIVE_INFINITY;
	}

	/**
	 * After propagation: P(evidence) as the actions return it. The float that the engine keeps, as written in decimal;
	 * when it is too small for a float, the double from the logarithm, to 7 digits (#2916). A double is 0 below about
	 * 1e-323; {@link #tinyEvidenceNote()} says so then.
	 *
	 * @return a number, or {@link JSONObject#NULL} if there is no probability: the evidence has a value of a number that isn't whole
	 */
	Object probabilityOfEvidence() {
		return valueWithoutProbability() == null ? (Object) probability() : JSONObject.NULL;
	}

	/**
	 * After propagation: adds {@link #probabilityOfEvidence()} to an answer. In a network with a number (#2803) also whether it is
	 * exact: <code>probabilityOfEvidencePrecision</code>, and for an approximate one
	 * <code>probabilityOfEvidenceApproximateBecause</code>. The names are longer than those of the other labels because
	 * <code>precision</code> next to it could be taken for the label of the whole answer. No probability has no label.
	 */
	JSONObject putProbabilityOfEvidence(JSONObject to) {
		Object probability = probabilityOfEvidence();
		to.put("probabilityOfEvidence", probability);
		if (numeric != null && probability != JSONObject.NULL) {
			InferenceActions.putPrecision(to, "probabilityOfEvidencePrecision", "probabilityOfEvidenceApproximateBecause",
					numeric.precisionOfEvidence());
		}
		return to;
	}

	/** @return the sentence for an answer from {@link #putProbabilityOfEvidence} that is approximate; null if it isn't */
	static String approximateEvidenceNote(JSONObject answer) {
		String because = answer.optString("probabilityOfEvidenceApproximateBecause", null);
		return because == null ? null : "P(evidence) is approximate: " + because + ".";
	}

	/** @return a number that isn't whole and whose value was observed: that has a density, not a probability. Null if there is none */
	private Node valueWithoutProbability() {
		if (numeric != null) {
			for (Node node : network.getNodes()) {
				if (NumericNodes.isNumber(node) && !NumericNodes.part(node).getType().isWhole() && numeric.hasValue(node)) {
					return node;
				}
			}
		}
		return null;
	}

	/** @return the natural logarithm of P(evidence) */
	private double logProbability() {
		return (softFit != null ? softFit.getLogProbabilityOfEvidence() : answered().getJunctionTree().getLogN()) + (numeric == null ? 0 : numeric.getLogScale());
	}

	private double probability() {
		float value = softFit != null ? softFit.getProbabilityOfEvidence() : answered().PET();
		double log = logProbability();
		if (numeric != null && numeric.getLogScale() != 0) {
			return new BigDecimal(Math.exp(log)).round(new MathContext(7)).doubleValue();
		}
		if (value >= Float.MIN_NORMAL || Double.isNaN(log) || Double.isInfinite(log)) {
			return decimal(value);
		}
		return new BigDecimal(Math.exp(log)).round(new MathContext(7)).doubleValue();
	}

	/**
	 * After propagation: a note with P(evidence) as a power of ten when it is possible but too small even for a double,
	 * so that the 0 in {@link #probabilityOfEvidence()} is not read as impossible (#2916); or why there is none (#2803); else null.
	 */
	String tinyEvidenceNote() {
		Node value = valueWithoutProbability();
		if (value != null) {
			return "P(evidence) isn't given, because the evidence has a value of " + value.getName()
					+ ": a single value of a number that isn't whole has a density, not a probability.";
		}
		if (!evidenceIsPossible() || probability() > 0) {
			return null;
		}
		return String.format(Locale.ROOT, "P(evidence) is about 10^%.1f, too small to write as a number, so it is given as 0.",
				logProbability() / Math.log(10));
	}

	/** After propagation: what to say about the evidence, {@link #tinyEvidenceNote()} and {@link #onlyJustFitNote()}; null if nothing. */
	String evidenceNote() {
		String tiny = tinyEvidenceNote();
		String close = onlyJustFitNote();
		return tiny == null ? close : close == null ? tiny : tiny + " " + close;
	}

	/** After propagation: says so if the answer is only close to the targets of the soft evidence, see {@link SoftEvidenceFit#isExact()}; else null. */
	String onlyJustFitNote() {
		return softFit == null || softFit.isExact() ? null : new BnResources().getString("onlyJustFit");
	}

	/** The error for evidence with probability 0, or too improbable to compute with (#2923). */
	static ActionException impossible(Throwable cause) {
		if (cause instanceof ImpossibleEvidenceException && ((ImpossibleEvidenceException) cause).isTooImprobable()) {
			return new ActionException(ActionException.IMPOSSIBLE_EVIDENCE,
					"the evidence is too improbable to compute an answer",
					"It may be possible, but its probability is too small for the engine. Remove some findings with clear_evidence.",
					cause);
		}
		return new ActionException(ActionException.IMPOSSIBLE_EVIDENCE,
				"the evidence has probability 0 in this network",
				"The findings contradict each other or a zero in a table. Remove one with clear_evidence.", cause);
	}

	/** A float as written in decimal: 0.05f gives 0.05, not 0.05000000074505806. */
	static double decimal(float value) {
		return Double.parseDouble(Float.toString(value));
	}

	/** Rounds to 6 significant decimals for messages. */
	static double round(double value) {
		return Math.round(value * 1e6) / 1e6;
	}

	/**
	 * Refuses an influence diagram whose decisions are not in one order (#908), unless the arcs show
	 * that it makes no difference (#4120): the junction tree otherwise fails with a message in the resource bundle's
	 * words. Checked here by structure, so the message and hint don't depend on the locale.
	 */
	private static void checkDecisionOrder(ProbabilisticNetwork net) throws ActionException {
		DecisionOrder order = DecisionOrder.of(net.getNodes());
		if (!order.isFound()) {
			String first = order.getFirst().getName();
			String second = order.getSecond().getName();
			// the web editor shows the message without the hint
			throw new ActionException(ActionException.COMPILE_FAILED,
					"could not compile: the order of the decisions " + first + " and " + second + " can make a difference here, and no arc "
							+ "gives it. Add an arc from the one that is made first to the other: an arc from " + first + " to " + second
							+ " means that " + second + " knows what " + first + " knew",
					"Settle which of the two is made first. After that, other decisions can still need an order.");
		}
	}

	/**
	 * The exception's message, or its class name; a wrapper whose message is only its cause's
	 * toString() gives the cause's message instead.
	 */
	static String describe(Throwable e) {
		// a wrapper whose message is just its cause (new RuntimeException(cause)) says nothing more
		Throwable t = e;
		while (t.getCause() != null && t.getCause() != t
				&& (t.getMessage() == null || t.getMessage().equals(t.getCause().toString()))) {
			t = t.getCause();
		}
		return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
	}
}
