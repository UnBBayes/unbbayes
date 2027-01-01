package unbbayes.io;

//by young 
import java.awt.Color;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.Reader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Stack;


import unbbayes.io.exception.LoadException;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.bn.numeric.NumericPartText;
import unbbayes.prs.builder.IProbabilisticNetworkBuilder;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;
import unbbayes.prs.builder.impl.DefaultProbabilisticNodeBuilder;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.ArrayMap;
import unbbayes.util.Debug;

/**
 * Manipulates input/output of NET files.
 * This implements specification version 2 of .net file specification of Hugin.
 * Therefore, do not make changes in the format and attributes written to the file,
 * or else you may break compatibility with Hugin.
 * @author Rommel N. Carvalho
 * @author Michael S. Onishi
 * @author Mario Henrique Paes Vieira (mariohpv@bol.com.br)
 * @author Shou Matsumoto
 * @version 2.1
 */
public class NetIO implements BaseIO, IPrintStreamBuilder, IReaderBuilder, IReaderPrinterBaseIO {

	/** Load resource file from this package */
	private static ResourceBundle resource =
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.io.resources.IoResources.class.getName());

	private static final String ERROR_NET = resource.getString("errorNet");
	
	// since the StreamTokenizer is not counting linenumber depending on the configuration,
	// let's count it by ourselves
	protected long lineno = 1;
	
	/** Single array containing "net" */
	public static final String[] SUPPORTED_EXTENSIONS = {"net"};

	/**
	 * The attribute for the notes of the network and of every node that isn't an explanation node, whose text stays in
	 * {@code %descricao}. Also the name of the network's property that holds its notes. Older versions skip it.
	 */
	public static final String NOTES = "UnBBayes_Notes";
	/** The network's attribute that holds the note {@link LearnedFromFile}; other programs and older versions skip it (issue #3408). */
	static final String LEARNED_FROM_FILE = "UnBBayes_LearnedFromFile";

	public static final String UNBBAYES_COLOR_ATTRIBUTE_NAME = "UNBBAYES_NODE_COLOR";
	
	private String name = "NET";
	
	private IPrintStreamBuilder printStreamBuilder = this;
	private IReaderBuilder readerBuilder = this;
	
	private String defaultNodeNamePrefix = "";

	private boolean isToDisableDirection = false;

	private boolean forceTableSizeJointState = false;

	private boolean isToSaveEvidenceNodes = false;
	
	/** Non-fatal problems found by the last load (issue #116). */
	private List<LoadWarning> loadWarnings = new ArrayList<LoadWarning>();

	/** The texts of nodes with a distribution (issue #2803), until all nodes and arcs are there: {@link #loadNumericParts}. */
	private final Map<Node, Map<String, String>> numericTexts = new IdentityHashMap<Node, Map<String, String>>();

	/** The nodes whose tables are counts, as the file being read names them (#4250); null if it doesn't. */
	private List<String> countTableNames = null;

	/** The nodes whose counts the file being written names in its {@code net} block (#4250). */
	private final java.util.Set<Node> savedWithCounts = java.util.Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());

	/** Line of the "tree" declaration of the last load, for the warning of repaired labels (#120). */
	private int hierarchyLine = 0;

	/** Nodes with HUGIN declarations (HR_...) of the last load, in the order they were found (#120). */
	private java.util.Set<String> nodesWithHuginDeclarations = new java.util.LinkedHashSet<String>();

	/** Names of the HUGIN declarations of nodes of the last load (#120). */
	private java.util.Set<String> huginDeclarations = new java.util.LinkedHashSet<String>();

	/** Line of the first HUGIN declaration of a node of the last load (#120). */
	private int huginDeclarationLine = 0;
	
	public NetIO() {
		super();
		try {
			this.setForceTableSizeJointState(Debug.isDebugMode());
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 *  Loads a NET format file using default node/network builder.
	 *  In other words, this method returns exactly instances of ProbabilisticNetwork filled
	 *  by DecisionNode, ProbabilisticNode and UtilityNode.
	 * @see DefaultProbabilisticNodeBuilder
	 * @param  input  file to be read.
	 * @return loaded net.
	 * @throws LoadException when there were errors loading the network
	 * @throws IOException in case there were errors when manipulating files.
	 */
	public Graph load(File input)
			throws LoadException, IOException {

		// create network using default builder
		IProbabilisticNetworkBuilder networkBuilder = DefaultProbabilisticNetworkBuilder
				.newInstance();

		return load(input, networkBuilder);
	}
	
	/**
	 *  Loads a NET format file using network builder.
	 *  It calls {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)} internally.
	 * @see IProbabilisticNetworkBuilder
	 * @param  input  file to be read.
	 * @param  networkBuilder: builder to be used in order to generate expected instances
	 * of probabilistic network, probabilistic nodes, decision nodes and utility nodes. This
	 * is useful if you want to reuse NetIO for networks/nodes which extends ProbabilisticNetwork,
	 * ProbabilisticNode, DecisionNode and UtilityNode (or else NetIO will be bound to those 
	 * superclasses only).
	 * 
	 * @return loaded net.
	 * @throws LoadException when there were errors loading the network
	 * @throws IOException in case there were errors when manipulating files.
	 * @see #getReaderBuilder()
	 */
	public ProbabilisticNetwork load(File input, IProbabilisticNetworkBuilder networkBuilder)
		throws LoadException, IOException {

		String id = input.getName();
		int index = input.getName().lastIndexOf('.');
		if (index > 0) {
			id = id.substring(0, index);
		}
		
		ProbabilisticNetwork net = networkBuilder.buildNetwork(id);
		
		load(input, net, networkBuilder);
		
		if (isToDisableDirection()) {
			for (Edge edge : net.getEdges()) {
				edge.setDirection(false);
			}
		}
		return net;		
	}

	/**
	 * @param isToSaveEvidenceNodes true to write the nodes that likelihood evidence added to the network too. It is for a copy
	 * that has to give the same answers as the network with its evidence. The default is false: a file that the user keeps has
	 * only the user's nodes (#3972).
	 * @see SingleEntityNetwork#isEvidenceNode(unbbayes.prs.INode)
	 */
	public void setToSaveEvidenceNodes(boolean isToSaveEvidenceNodes) {
		this.isToSaveEvidenceNodes = isToSaveEvidenceNodes;
	}

	/** @return see {@link #setToSaveEvidenceNodes(boolean)} */
	public boolean isToSaveEvidenceNodes() {
		return isToSaveEvidenceNodes;
	}

	/**
	 * Saves a network in basic NET file format. The nodes that likelihood evidence added are left out, unless
	 * {@link #setToSaveEvidenceNodes(boolean)} was called.
	 * If you need to save it to a stream other than
	 * a file, then change {@link #setPrintStreamBuilder(IPrintStreamBuilder)}
	 * @param  output file where the net should be saved.
	 * @param graph network to be saved.
	 * @throws IllegalArgumentException if the network has a node that cannot be saved (a continuous
	 * node, #102). Nothing is written then.
	 * @see #getPrintStreamBuilder()
	 * @see #checkNetworkCanBeSaved(SingleEntityNetwork)
	 */
	public void save(File output, Graph graph) throws FileNotFoundException {
		output = withExtension(output);
		
		SingleEntityNetwork net = (SingleEntityNetwork) graph;
		
		// check all nodes before writing anything (#102)
		this.checkNetworkCanBeSaved(net);
		
		if (getPrintStreamBuilder() == this) {
			// a plain file: write it next to the target and rename, so an error half way leaves
			// the old file as it was instead of a truncated one (#1035)
			final SingleEntityNetwork toSave = net;
			AtomicFileWrite.writeOrNotFound(output, new AtomicFileWrite.Writer() {
				public void write(File temp) throws IOException {
					PrintStream stream = getPrintStreamFromFile(temp);
					try {
						writeNetTo(stream, toSave);
					} finally {
						stream.close();
					}
					if (stream.checkError()) {
						throw new IOException("could not write " + temp);
					}
				}
			});
			return;
		}
		
		// another kind of stream (e.g. a string): there is no file to replace
		PrintStream stream = getPrintStreamBuilder().getPrintStreamFromFile(output);
		writeNetTo(stream, net);
		stream.close();
	}

	/** Writes the whole network, in NET format, to the stream (the stream is not closed). */
	private void writeNetTo(PrintStream stream, SingleEntityNetwork net) {
		this.savedWithCounts.clear(); // the net block fills it
		this.saveNetHeader(stream, net);

		
		// start filling node/decision/utility declaration
		
		List<Node> nodes = isToSaveEvidenceNodes() ? net.getNodes() : net.getOwnNodes();
		for (Node node : nodes) {
			this.saveNodeDeclaration(stream, node, net);
		}
		/* 
		 * end of variable writing
		 * let's start writing potenciais!
		 */
		for (Node node : nodes) {
			this.savePotentialDeclaration(stream, node, net);
		}
	}
	
	/**
	 * Checks, before anything is written, that every node of the network can be saved in a .net file.
	 * @param net : the network to be saved
	 * @throws IllegalArgumentException if a node cannot be saved
	 * @see #checkNodeCanBeSaved(Node)
	 */
	protected void checkNetworkCanBeSaved(SingleEntityNetwork net) {
		for (int i = 0; i < net.getNodeCount(); i++) {
			this.checkNodeCanBeSaved(net.getNodeAt(i));
		}
	}

	/**
	 * Checks that a node can be saved in a .net file (#102).
	 * <br/>
	 * Continuous nodes cannot. Hugin's .net grammar has conditional Gaussian nodes, but NetIO cannot
	 * read their distributions back ({@link #loadPotentialDataContinuous(StreamTokenizer, Node)}
	 * skips them), and it wrote them in a form that does not match UnBBayes' model (one coefficient
	 * per parent, discrete parents included, and a single distribution whatever the states of the
	 * discrete parents). Continuous nodes are deprecated in UnBBayes core; XMLBIF saves them.
	 * Subclasses may override this method to accept more nodes.
	 * @param node : node to check
	 * @throws IllegalArgumentException if the node cannot be saved
	 */
	protected void checkNodeCanBeSaved(Node node) {
		if (node instanceof ContinuousNode) {
			throw new IllegalArgumentException("Cannot save the continuous node " + node.getName()
					+ " in the .net format: UnBBayes cannot read the distribution of a continuous node back from a .net file."
					+ " Save the network as XMLBIF (.xml) instead.");
		}
	}

	/**
	 * Loads a network from file, specifying what instance of {@link SingleEntityNetwork} to fill,
	 * and what instance of {@link IProbabilisticNetworkBuilder} to use in order
	 * to instantiate network components (e.g. nodes).
	 * If you need to load network from tokenizable streams that are not files, then 
	 * change {@link #setReaderBuilder(IReaderBuilder)}. 
	 * @param input
	 * @param net
	 * @param networkBuilder
	 * @throws IOException
	 * @throws LoadException if the file is truncated, damaged or not a NET file: a damaged file is
	 * never reported as an unchecked exception (a missing token, a number that is not one, an unknown
	 * node) and never hangs (issue #1034)
	 * @see #getReaderBuilder()
	 */
	protected void load(File input, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder) 
				throws IOException, LoadException {
		boolean loaded = false;
		try {
			loadDeclarations(input, net, networkBuilder);
			loaded = true;
		} catch (RuntimeException e) {
			throw new LoadException(ERROR_NET + " l." + this.lineno + ": " + e);
		} finally {
			if (!loaded) {
				net.getNodes().forEach(this.numericTexts::remove);
			}
		}
	}

	/** The loading proper: see {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)}. */
	private void loadDeclarations(File input, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder) 
				throws IOException, LoadException {
		
		this.loadWarnings = new ArrayList<LoadWarning>();
		// the lines of a load start from 1, also when this instance loaded files before (#120)
		this.lineno = 1;
		this.hierarchyLine = 0;
		this.countTableNames = null;
		this.nodesWithHuginDeclarations.clear();
		this.huginDeclarations.clear();
		this.huginDeclarationLine = 0;
		Reader reader = this.getReaderBuilder().getReaderFromFile(input);
		StreamTokenizer st = new StreamTokenizer(reader);
		
		this.setUpStreamTokenizer(st);

		// treat header
		
		getNext(st);
		if (st.sval.equals("net")) {
			try {
				this.loadNetHeader(st, net);
			} catch (NumberFormatException e) {
				throw new LoadException(ERROR_NET + " l." + st.lineno() + ": " + e.getMessage());
			}
		} else {
			throw new LoadException(
				ERROR_NET + resource.getString("LoadException"));
		}

		// start treating body
		while (getNextOrEof(st) != StreamTokenizer.TT_EOF) {
			
			// if declaration is "node" type, treat it
			this.loadNodeDeclaration(st, net, networkBuilder);
			
			// if declaration is "continuous node" type, treat it
			this.loadContinuousNodeDeclaration(st, net, networkBuilder);
			
			// if declaration is "potential" type, treat it
			this.loadPotentialDeclaration(st, net);
			
			// ignore other declarations
		}
		
		reader.close();
		
		this.reportHuginDeclarations();
		this.setUpHierarchicTree(net);
	}	

	/**
	 * @param st : the tokenizer of the file being loaded
	 * @return the line of its current token, from 1 (issue #120)
	 */
	protected int getLine(StreamTokenizer st) {
		return (int) ((st.lineno() < this.lineno) ? this.lineno : st.lineno());
	}

	/**
	 * Adds one warning for the HUGIN declarations (HR_...) of nodes that were ignored (#120).
	 * Those of the net header (settings of the HUGIN application, e.g. grid and fonts) are not
	 * reported.
	 */
	protected void reportHuginDeclarations() {
		if (this.nodesWithHuginDeclarations.isEmpty()) {
			return;
		}
		List<String> nodes = new ArrayList<String>(this.nodesWithHuginDeclarations);
		this.addLoadWarning(LoadWarning.create(LoadWarning.NET_HUGIN_DECLARATIONS_IGNORED,
				(nodes.size() == 1) ? nodes.get(0) : null, this.huginDeclarationLine,
				nodes.size(), String.join(", ", nodes), String.join(", ", this.huginDeclarations)));
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.IReaderBuilder#getReaderFromFile(java.io.File)
	 */
	public Reader getReaderFromFile(File file)  throws FileNotFoundException {
		return (new BufferedReader(new FileReader(file)));
	}

	/**
	 * @return the non-fatal problems found by the last load (issue #116): labels of the hierarchy
	 * of an older file repaired, and quoted strings of an older file cut at an unescaped quote.
	 * @see BaseIO#getLoadWarnings()
	 */
	public List<LoadWarning> getLoadWarnings() {
		return Collections.unmodifiableList(this.loadWarnings);
	}

	/**
	 * Reports a non-fatal problem of the file being loaded (issue #116).
	 * Subclasses may call it for problems of their own.
	 * @param warning : the problem
	 * @see #getLoadWarnings()
	 */
	protected void addLoadWarning(LoadWarning warning) {
		this.loadWarnings.add(warning);
	}

	/**
	 * Skips the rest of the line, as {@link #readTillEOL(StreamTokenizer)}, and reports a warning if
	 * it is not blank (issue #116): files written before #109 did not escape the quotes of
	 * explanation texts, so a text with a quote ends there and the rest of the line is lost.
	 * @param tokenizer : tokenizer whose last token is the quoted string
	 * @param nodeName : node of the string, for the warning
	 * @param phraseNode : for an explanation phrase, the node it is for; null for the explanation description
	 * @param read : the part of the string that was read, for the warning
	 */
	protected void readTillEOLWarningIfNotBlank(StreamTokenizer tokenizer, String nodeName, String phraseNode,
			String read) throws IOException {
		int line = getLine(tokenizer);
		StringBuilder rest = new StringBuilder();
		while (tokenizer.nextToken() != StreamTokenizer.TT_EOL && tokenizer.ttype != StreamTokenizer.TT_EOF) {
			if (tokenizer.ttype == StreamTokenizer.TT_WORD) {
				rest.append(tokenizer.sval);
			} else if (tokenizer.ttype == '"') {
				rest.append('"').append(tokenizer.sval).append('"');
			} else if (tokenizer.ttype != StreamTokenizer.TT_NUMBER) {
				rest.append((char) tokenizer.ttype);
			}
		}
		tokenizer.pushBack();
		if (!rest.toString().trim().isEmpty()) {
			this.addLoadWarning(LoadWarning.create(LoadWarning.NET_UNESCAPED_QUOTE, nodeName, line,
					nodeName, (phraseNode == null) ? 0 : 1, (phraseNode == null) ? "" : phraseNode, read,
					rest.toString().trim()));
		}
	}

	/**
	 * Reads the next word or quoted string.
	 * @throws LoadException if the stream ends, since the caller expects more content.
	 */
	protected int getNext(StreamTokenizer st) throws IOException {
		int type = getNextOrEof(st);
		if (type == StreamTokenizer.TT_EOF) {
			throw new LoadException(ERROR_NET + " l." + ((st.lineno() < this.lineno) ? this.lineno : st.lineno())
					+ resource.getString("netUnexpectedEof"));
		}
		return type;
	}

	/** Same as {@link #getNext(StreamTokenizer)}, but returns {@link StreamTokenizer#TT_EOF} at the end of the stream. */
	protected int getNextOrEof(StreamTokenizer st) throws IOException {
		do {
			st.nextToken();
			if (st.ttype == StreamTokenizer.TT_EOL) {
				this.lineno++;
			}
		} while (
			(st.ttype != StreamTokenizer.TT_WORD)
				&& (st.ttype != '"')
				&& (st.ttype != StreamTokenizer.TT_EOF));
		return st.ttype;
	}

	/**
	 * Label of the root of a hierarchy read from a .net file. The root is not stored in the file.
	 */
	public static final String NET_HIERARCHY_ROOT_LABEL = "Information Variable";

	/**
	 * Parses the value of a {@code tree = "...";} declaration (#66), e.g.
	 * {@code (Folder(Node A,Node B),Node C)}. Each label becomes an entry; a label followed by
	 * {@code (} is a folder containing the entries up to the matching {@code )}.
	 * <br/>
	 * A backslash makes the next character part of the label (#103), so that labels may contain
	 * {@code (}, {@code )}, {@code ,} and {@code \}: see {@link #escapeHierarchyLabel(String)}.
	 * Files written before #103 have no escapes, and their labels containing these characters are
	 * split; {@link #setUpHierarchicTree(SingleEntityNetwork)} repairs the common case.
	 * @param declaration : the value of the declaration, without the quotes
	 * @return the hierarchy, with a root labelled {@link #NET_HIERARCHY_ROOT_LABEL}
	 * @throws RuntimeException if the declaration is malformed (e.g. it ends inside a label)
	 */
	protected NodeHierarchy loadNodeHierarchy(String declaration) {
		NodeHierarchy hierarchy = new NodeHierarchy(NET_HIERARCHY_ROOT_LABEL);
		NodeHierarchy.Entry root = hierarchy.getRoot();
		// same algorithm as the parser used before #66 (loadHierarchicTree), so that files are read the same way
		NodeHierarchy.Entry nextRoot = null;
		Stack<NodeHierarchy.Entry> stack = new Stack<NodeHierarchy.Entry>();
		int size = declaration.length();
		for (int i = 0; i < size; i++) {
			char c = declaration.charAt(i);
			if (c == '(') {
				if (nextRoot != null) {
					stack.push(root);
					root = nextRoot;
				}
			} else if (c == ')') {
				if (stack.size() > 0) {
					root = stack.pop();
				}
			} else if (c == ',') {
			} else {
				StringBuilder newWord = new StringBuilder();
				while ((c != '(') && (c != ')') && (c != ',') && (i < size)) {
					if (c == '\\' && i + 1 < size) {
						// escaped character (#103)
						i++;
						c = declaration.charAt(i);
					}
					newWord.append(c);
					i++;
					// throws StringIndexOutOfBoundsException at the end of an unterminated declaration
					c = declaration.charAt(i);
				}
				i--;
				nextRoot = root.add(newWord.toString());
			}
		}
		return hierarchy;
	}

	/**
	 * Writes a hierarchy as the value of a {@code tree = "...";} declaration (#66): the children of
	 * the root, as {@code (label,folder(label,label),...)}. The root itself is not written.
	 * @param hierarchy : the hierarchy, may be null
	 * @return the declaration, or null if the hierarchy is null or empty (nothing is written then)
	 * @see #loadNodeHierarchy(String)
	 */
	protected String saveNodeHierarchy(NodeHierarchy hierarchy) {
		if (hierarchy == null || hierarchy.isEmpty()) {
			return null;
		}
		StringBuilder tree = new StringBuilder();
		appendHierarchyChildren(hierarchy.getRoot(), tree);
		return tree.toString();
	}

	/**
	 * Appends {@code (child,child(grandchild))} for the children of the entry, labels escaped
	 * with {@link #escapeHierarchyLabel(String)}; nothing if it has no children.
	 */
	private void appendHierarchyChildren(NodeHierarchy.Entry entry, StringBuilder tree) {
		if (entry.isLeaf()) {
			return;
		}
		tree.append('(');
		for (int i = 0; i < entry.getChildCount(); i++) {
			if (i > 0) {
				tree.append(',');
			}
			NodeHierarchy.Entry child = entry.getChildAt(i);
			tree.append(escapeHierarchyLabel(child.getLabel()));
			appendHierarchyChildren(child, tree);
		}
		tree.append(')');
	}

	/**
	 * Escapes a label of the hierarchy for the {@code tree} declaration (#103): a backslash is
	 * put before {@code (}, {@code )}, {@code ,} and {@code \}, the separators of the declaration.
	 * Labels without these characters are written as before. The declaration is then written as a
	 * string with {@link #escapeString(String)}, which also takes care of line breaks and quotes.
	 * @param label : a label
	 * @return the escaped label
	 * @see #loadNodeHierarchy(String)
	 */
	protected String escapeHierarchyLabel(String label) {
		StringBuilder escaped = new StringBuilder(label.length());
		for (int i = 0; i < label.length(); i++) {
			char c = label.charAt(i);
			if (c == '(' || c == ')' || c == ',' || c == '\\') {
				escaped.append('\\');
			}
			escaped.append(c);
		}
		return escaped.toString();
	}

	/**
	 * Escapes the content of a quoted string of a .net file (#103, #109): {@code \} and {@code "}
	 * get a backslash, and line breaks are written {@code \n} and {@code \r}, so that the
	 * string stays on one line. These are the escapes of Java's {@link StreamTokenizer}, which
	 * reads the files (in this and in older versions of UnBBayes), and of C strings. Strings
	 * without these characters are written as before.
	 * <br/>
	 * Every quoted string that is not a number goes through it: the network name, the
	 * {@code tree}, node labels, state names, and the explanation description and phrases (#109).
	 * @param string : the content of the string, without the quotes
	 * @return the escaped content
	 */
	protected String escapeString(String string) {
		if (string == null) {
			return null;
		}
		StringBuilder escaped = new StringBuilder(string.length());
		for (int i = 0; i < string.length(); i++) {
			char c = string.charAt(i);
			if (c == '\\' || c == '"') {
				escaped.append('\\').append(c);
			} else if (c == '\n') {
				escaped.append("\\n");
			} else if (c == '\r') {
				escaped.append("\\r");
			} else {
				escaped.append(c);
			}
		}
		return escaped.toString();
	}

	/** The signs that {@link #setUpStreamTokenizer(StreamTokenizer)} does not read as part of a name, so a name that has one is written quoted. */
	private static final String SIGNS_THAT_END_A_NAME = ",\"\\()!#$&'*/:;<=>?@[]^`~";

	/**
	 * Formats a node name (with {@link #getDefaultNodeNamePrefix()}) to be written in a node or
	 * potential declaration (#775). Names with a space or other whitespace, or with a sign that would end the name as the file is
	 * read, such as a comma, a quote, {@code #} or {@code ?} (#4424), are not identifiers, so they are written as a quoted string, with
	 * {@link #escapeString(String)}, which {@link #readNodeName(StreamTokenizer)} reads back.
	 * Other names are written as they are.
	 * @param name : the name of a node
	 * @return the name, as it should be written in the file
	 */
	protected String formatNodeName(String name) {
		String full = getDefaultNodeNamePrefix() + name;
		for (int i = 0; i < full.length(); i++) {
			char c = full.charAt(i);
			if (Character.isWhitespace(c) || SIGNS_THAT_END_A_NAME.indexOf(c) >= 0) {
				return "\"" + escapeString(full) + "\"";
			}
		}
		return full;
	}

	/**
	 * Reads a node name, starting at the current token (a word), in a node, decision, utility or
	 * potential declaration (#101).
	 * <br/>
	 * Hugin names are identifiers, but UnBBayes also writes the names of the nodes of MEBN
	 * situation-specific networks, such as {@code AreRelated(member3,person3)}, as they are. So a
	 * word immediately followed by {@code (} (no space in between) continues up to the matching
	 * {@code )}, which is kept in the name with everything in between. A {@code (} after a space,
	 * as in {@code potential (A | B)}, is not part of a name, so identifiers are read as before.
	 * @param st : the tokenizer, whose current token is the first word of the name
	 * @return the name, as written in the file (default node name prefix included)
	 * @throws LoadException if a parenthesis is not closed before the end of the line
	 * @see #setUpStreamTokenizer(StreamTokenizer)
	 */
	protected String readNodeName(StreamTokenizer st) throws IOException, LoadException {
		if (st.ttype == '"') {
			// quoted name (#775), see formatNodeName
			return st.sval;
		}
		StringBuilder name = new StringBuilder(st.sval);
		if (st.nextToken() != '(') {
			st.pushBack();
			return name.toString();
		}
		int depth = 0;
		while (true) {
			if (st.ttype == StreamTokenizer.TT_WORD) {
				name.append(st.sval);
			} else if (st.ttype == StreamTokenizer.TT_EOF || st.ttype == StreamTokenizer.TT_EOL
					|| st.ttype == '\n' || st.ttype == '\r' || st.ttype == '"') {
				throw new LoadException(ERROR_NET + " l." + ((st.lineno() < this.lineno) ? this.lineno : st.lineno())
						+ ": unbalanced parentheses in the name " + name);
			} else {
				if (st.ttype == '(') {
					depth++;
				} else if (st.ttype == ')') {
					depth--;
				}
				name.append((char) st.ttype);
				if (depth == 0) {
					return name.toString();
				}
			}
			st.nextToken();
		}
	}

	/**
	 * @param name : a node name read from the file
	 * @return the name without {@link #getDefaultNodeNamePrefix()}, if it starts with it
	 */
	protected String removeDefaultNodeNamePrefix(String name) {
		return name.startsWith(getDefaultNodeNamePrefix()) ? name.substring(getDefaultNodeNamePrefix().length()) : name;
	}

	/**
	* Reads and skips all tokens before next end of line token.
	*
	* @param tokenizer Stream tokenizer
	* @throws IOException if the stream cannot be read (a missing end of line at the end of the stream is not an error here)
	*/
	protected void readTillEOL(StreamTokenizer tokenizer) throws IOException {
		// Stop at the end of the stream too (#846): a file cut inside a comment line has no end of
		// line, and TT_EOF repeats forever, so waiting for TT_EOL alone would hang. The caller then
		// meets the same TT_EOF and reports the truncated file.
		int type;
		while ((type = tokenizer.nextToken()) != StreamTokenizer.TT_EOL && type != StreamTokenizer.TT_EOF) {
		}
		tokenizer.pushBack();
	}

	/**
	 * Line breaks are written as '#' (as before #109). So that a literal '#' (#879) and a literal
	 * backslash survive, they are written as "\\#" and "\\\\" at this level.
	 * @see #unformatString(String)
	 */
	protected String formatString(String string) {
		StringBuilder sb = new StringBuilder(string.length());
		for (int i = 0; i < string.length(); i++) {
			char c = string.charAt(i);
			if (c == '\n') {
				sb.append('#');
			} else if (c == '#' || c == '\\') {
				sb.append('\\').append(c);
			} else {
				sb.append(c);
			}
		}
		return sb.toString();
	}

	/**
	 * Reverts {@link #formatString(String)}: '#' is a line break, "\\#" a '#' and "\\\\" a backslash.
	 * A backslash followed by anything else is kept (files written before #879).
	 */
	protected String unformatString(String string) {
		StringBuilder sb = new StringBuilder(string.length());
		for (int i = 0; i < string.length(); i++) {
			char c = string.charAt(i);
			if (c == '\\' && i + 1 < string.length()
					&& (string.charAt(i + 1) == '#' || string.charAt(i + 1) == '\\')) {
				sb.append(string.charAt(++i));
			} else if (c == '#') {
				sb.append('\n');
			} else {
				sb.append(c);
			}
		}
		return sb.toString();
	}
	
	/**
	 * Configures valid/invalid character ranges of stream tokenizer.
	 * By setting up using protected method, it becomes easier to extend this class.
	 * The {@link StreamTokenizer} is instantiated in {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)},
	 * and such method is likely to be using {@link #getReaderBuilder()} in order to instantiate
	 * the {@link StreamTokenizer}.
	 * @param st: StreamTokenizer to set up
	 */
	protected void setUpStreamTokenizer(StreamTokenizer st) throws IOException {
		
		st.resetSyntax();
		
		st.wordChars('A', 'Z');
		st.wordChars('a', '}');
		st.wordChars('\u00A0', '\u00FF'); // characters with accents
		st.wordChars('_', '_');
		st.wordChars('-', '-');
		// The sign of an exponent: 0.000e+00 must stay one word, as 1e-5 does with the '-' above (#1684).
		st.wordChars('+', '+');
		st.wordChars('0', '9');
		st.wordChars('.', '.');
		st.wordChars('%', '%');
		st.ordinaryChars('(', ')');
		st.eolIsSignificant(false);
		st.quoteChar('"');
		//st.commentChar('%');
		
	}

	/**
	 * Start loading net{} header from .net specification file; iterating under 
	 * {@link NetIO#loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * in order to treat each declaration.
	 * {@link NetIO#loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * must ignore incompatible declaration.
	 * @param st
	 * @param net
	 * @throws IOException
	 */
	protected void loadNetHeader(StreamTokenizer st, SingleEntityNetwork net)
								throws IOException {
		
		getNext(st);
		if (st.sval.equals("{")) {
			getNext(st);
			while (!st.sval.equals("}")) {
				this.loadNetHeaderBody(st, net);
				getNext(st);
			}			
		}
	}
	
	/**
	 * If a declaration inside net header is treatable, treat it.
	 * The currently compatible declarations are:
	 * 			name, node_size, tree, UnBBayes_Color_Utility, UnBBayes_Color_Decision,
	 * 			UnBBayes_Color_Probabilistic_Description, UnBBayes_Color_Probabilistic_Explanation.
	 * If declaration is not compatible, it will be ignored.
	 * @param st
	 * @param net
	 * @throws IOException
	 */
	protected void loadNetHeaderBody(StreamTokenizer st, SingleEntityNetwork net)
													throws IOException {
		
		if (st.sval.equals("name")) {
			getNext(st);
			net.setName(st.sval);
		} else if (st.sval.equals("node_size")) {
			// node_size = (width height): keep both numbers (#159)
			getNext(st);
			net.setNodeSizeWidth(Double.parseDouble(st.sval));
			getNext(st);
			net.setRadius(Double.parseDouble(st.sval) / 2);
		} else if (st.sval.equals("tree")) {
			this.hierarchyLine = getLine(st);
			getNext(st);
			try {
				net.setNodeHierarchy(loadNodeHierarchy(st.sval));
			} catch (Exception e) {
				Debug.println(getClass(), "Failed while loading hierarchic tree. Ignoring. Tree = " + st.toString(), e);
			}
		} else if (st.sval.equals("UnBBayes_Color_Utility")) {
			getNext(st);
			//by young
			//UtilityNode.setColor(Integer.parseInt(st.sval));
			Integer.parseInt(st.sval);
			//by young end
		} else if (st.sval.equals("UnBBayes_Color_Decision")) {
			getNext(st);
			//by young
			//DecisionNode.setColor(Integer.parseInt(st.sval));
			Integer.parseInt(st.sval);
			//by young end
		} else if (st.sval.equals("UnBBayes_Color_Probabilistic_Description")) {
            getNext(st);
            //by young
            Integer.parseInt(st.sval);
            //ProbabilisticNode.setDescriptionColor(Integer.parseInt(st.sval));
            //by young end
        } else if (st.sval.equals("UnBBayes_Color_Probabilistic_Explanation")) {
            getNext(st);
            //by young
            Integer.parseInt(st.sval);
            //ProbabilisticNode.setExplanationColor(Integer.parseInt(st.sval));
            //by young end
        } else if (st.sval.equals(LEARNED_FROM_FILE)) {
			getNext(st);
			LearnedFromFile.setText(net, st.sval); // also one that can't be read
        } else if (st.sval.equals(CountTables.ATTRIBUTE)) {
			getNext(st);
			this.countTableNames = CountTables.names(st.sval);
        } else if (st.sval.equals(CountTables.LEARNED_ATTRIBUTE)) {
			getNext(st);
			net.addProperty(CountTables.LEARNED_ATTRIBUTE, st.sval);
        } else if (st.sval.equals(NOTES)) {
			getNext(st);
			net.addProperty(NOTES, st.sval);
        }
		
	}
	
	/**
	 * If the current declaration is of type "node" (or "decision" or "utility"), loads
	 * that node (creating new instances using networkBuilder) and adds it to net.
	 * If declaration is not "node" (or "decision" or "utility"), it will not move the
	 * token index from st.
	 * @param st
	 * @param net
	 * @param networkBuilder
	 * @throws IOException
	 * @throws LoadException
	 */
	protected void loadNodeDeclaration (StreamTokenizer st, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder)
										throws IOException , LoadException{
		if (st.sval.equals("node")
				|| st.sval.equals("decision")
				|| st.sval.equals("utility")) {
				Node auxNode = null;
				if (st.sval.equals("node")) {
//					auxNo = new ProbabilisticNode();
					auxNode = networkBuilder.getProbabilisticNodeBuilder().buildNode();
				} else if (st.sval.equals("decision")) {
//					auxNo = new DecisionNode();
					auxNode = networkBuilder.getDecisionNodeBuilder().buildNode();
				} else { // utility
//					auxNo = new UtilityNode();
					auxNode = networkBuilder.getUtilityNodeBuilder().buildNode();
				}

				getNext(st);
				auxNode.setName(removeDefaultNodeNamePrefix(readNodeName(st)));
				getNext(st);
				if (st.sval.equals("{")) {
					getNext(st);
					while (!st.sval.equals("}")) {
						this.loadNodeDeclarationBody(st, auxNode);
					}
					net.addNode(auxNode);
				} else {
					throw new LoadException(
						ERROR_NET
							+ " l."
							+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
							+ resource.getString("LoadException3"));
				}
			}
	}
	
	
	/**
	 * If the current declaration is of type "continuous node", loads
	 * that node (creating new instances using networkBuilder) and adds it to net.
	 * If declaration is not "continuous node", it will not move the
	 * token index from st.
	 * @param st
	 * @param net
	 * @param networkBuilder
	 * @throws IOException
	 * @throws LoadException
	 * @deprecated Continuous node is no longer supported in UnBBayes core. It has 
	 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
	 */
	protected void loadContinuousNodeDeclaration (StreamTokenizer st, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder)
										throws IOException , LoadException{
		if (st.sval.equals("continuous")) {
			this.getNext(st);
			if (st.sval.equals("node")) {
				Node continuousNode = networkBuilder.getContinuousNodeBuilder().buildNode();;
				
				getNext(st);
				continuousNode.setName(removeDefaultNodeNamePrefix(readNodeName(st)));
				getNext(st);
				if (st.sval.equals("{")) {
					getNext(st);
					while (!st.sval.equals("}")) {
						this.loadNodeDeclarationBody(st, continuousNode);
					}
					net.addNode(continuousNode);
				} else {
					throw new LoadException(
						ERROR_NET
							+ " l."
							+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
							+ resource.getString("LoadException3"));
				}
			}
		}
	}
	
	
	/**
	 * If the current declaration is "potential", treat that declaration and adds it
	 * to a node contained within net.
	 * If current declaration is not "potential", this method ignores it and remains the
	 * st untouched
	 * @param st
	 * @param net
	 * @throws IOException
	 * @throws LoadException
	 */
	protected void loadPotentialDeclaration(StreamTokenizer st, SingleEntityNetwork net) 
											throws IOException , LoadException {
		
		if (st.sval.equals("potential")) {
			
			int potentialLine = getLine(st);
			IRandomVariable auxTableVar = null;
			PotentialTable auxPotentialTable = null;
			
			getNext(st);	// node name
			Node auxNode1 = net.getNode(removeDefaultNodeNamePrefix(readNodeName(st)));

			if (auxNode1 instanceof IRandomVariable) {
				auxTableVar = (IRandomVariable) auxNode1;
				// TODO find a way to implement without assumption of potential table
				auxPotentialTable = (PotentialTable)auxTableVar.getProbabilityFunction();
				auxPotentialTable.addVariable(auxNode1);
			}

			getNext(st);
			if (st.sval.equals("|")) {
				getNext(st);	// parent names
			}

			Node auxNo2;
			Edge auxArco;
			while (!st.sval.startsWith("{")) {
				auxNo2 = net.getNode(removeDefaultNodeNamePrefix(readNodeName(st)));
				if (auxNo2 == null || auxNode1 == null) {
					throw new LoadException(ERROR_NET + " l." + st.lineno() + resource.getString("unknownNode") + st.sval);
				}
				auxArco = new Edge(auxNo2, auxNode1);
				try {
					net.addEdge(auxArco);
				} catch (InvalidParentException e) {
					throw new LoadException(e.getMessage());
				}
				getNext(st);
			}
			
			/*
			 * Invert the parents in the table, to
			 * mantain consistency in the program.
			 * Internal pre-requisite.
			 */
			if (auxNode1 instanceof IRandomVariable) {
				int sizeVetor = auxPotentialTable.variableCount() / 2;
				for (int k = 1; k <= sizeVetor; k++) {
					Object temp = auxPotentialTable.getVariableAt(k);
					auxPotentialTable.setVariableAt(
						k,
						auxPotentialTable.getVariableAt(
							auxPotentialTable.variableCount() - k));
					auxPotentialTable.setVariableAt(
						auxPotentialTable.variableCount() - k,
						(Node) temp);
				}
			}
			
			if (st.sval.length() == 1) {
				getNext(st);
			}
			
			if (st.sval.startsWith("%")) {
				// ignore other types of comments which do not have special meaning
				readTillEOL(st);
				getNext(st);
			}
			
			if (st.sval.endsWith("}")) {
				// there were nothing declared
				Debug.println(this.getClass(), "Empty potential declaration found for " + auxNode1.getName());
				if (auxNode1.getType() == Node.PROBABILISTIC_NODE_TYPE && !(auxNode1 instanceof ContinuousNode)) {
					// its table is not filled in (decision nodes have empty potentials) (#120)
					this.addLoadWarning(LoadWarning.create(LoadWarning.NET_POTENTIAL_EMPTY, auxNode1.getName(),
							potentialLine, auxNode1.getName()));
				}
			}

			while (!st.sval.endsWith("}")) {
				if (st.sval.startsWith("%")) {
					// ignore other types of comments which do not have special meaning
					readTillEOL(st);
					getNext(st);
				}
				if (st.sval.equals("data")) {
					getNext(st);	// extract "normal"
					if (st.sval.equals("normal")) {
						// this is a continuous node
						this.loadPotentialDataContinuous(st, auxNode1);
					} else {
						// this is a ordinal node
						this.loadPotentialDataOrdinal(st, auxNode1);
					}
					
				} else {
					throw new LoadException(
						ERROR_NET
							+ " l."
							+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
							+ resource.getString("LoadException5"));
				}
			}
		}
	}
	
	
	/**
	 * Sets up the hierarchic tree after the network is completely loaded
	 * @param net
	 */
	protected void setUpHierarchicTree(SingleEntityNetwork net) {
		// files written before #103 did not escape the labels of the hierarchy
		repairUnescapedHierarchyLabels(net);
		// links the hierarchy to the description nodes, and adds the missing ones at its top level (#66)
		net.updateNodeHierarchy();
		// here, and not in load: the OOBN plug-in has a load of its own, which ends with this call
		this.separateCounts(net); // first, because a distribution can depend on the probabilities above it
		this.keepLearnedCounts(net);
		this.loadNumericParts(net);
	}

	/**
	 * The tables that the file names as counts get the probabilities of those counts, which stay in the network (#4250). A column
	 * of zeros, a case that was never seen, becomes an even split. The other tables are left as the file has them.
	 */
	private void separateCounts(SingleEntityNetwork net) {
		if (this.countTableNames == null) {
			return;
		}
		NormalizeTableFunction normalizer = new NormalizeTableFunction(true);
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode && this.countTableNames.contains(node.getName())) {
				CountTables.keep(net, (ProbabilisticNode) node, true);
				normalizer.applyFunction((ProbabilisticTable) ((ProbabilisticNode) node).getProbabilityFunction());
			}
		}
		this.countTableNames = null;
	}

	/** Keeps the counts of the learned tables that the file names (#3137). */
	protected void keepLearnedCounts(SingleEntityNetwork net) {
		CountTables.keepLearned(net);
	}

	/**
	 * Writes the names of the nodes that are saved with their counts, if there are any (#4250).
	 * @see #getCountsToSave(Node, SingleEntityNetwork)
	 */
	protected void saveCountTableNodeList(PrintStream stream, SingleEntityNetwork net) {
		this.savedWithCounts.clear();
		StringBuilder names = new StringBuilder();
		StringBuilder learned = new StringBuilder();
		for (Node node : net.getNodes()) {
			if (getCountsToSave(node, net) != null) {
				this.savedWithCounts.add(node);
				names.append(names.length() == 0 ? "" : ",").append(node.getName());
				continue;
			}
			PotentialTable counts = CountTables.ofLearnedTable(node, net);
			if (counts != null) {
				learned.append(learned.length() == 0 ? "" : ";").append(node.getName());
				for (int cell = 0; cell < counts.tableSize(); cell++) {
					float count = counts.getValue(cell);
					learned.append(' ').append(count == (long) count ? Long.toString((long) count) : Float.toString(count));
				}
			}
		}
		if (names.length() > 0) {
			stream.println("     " + CountTables.ATTRIBUTE + " = \"" + escapeString(names.toString()) + "\";");
		}
		if (learned.length() > 0) {
			stream.println("     " + CountTables.LEARNED_ATTRIBUTE + " = \"" + escapeString(learned.toString()) + "\";");
		}
	}

	/**
	 * @return the counts to write instead of the node's probabilities: those that were read with it, or learned, as long as its
	 * table still agrees with them. Null to write the table
	 */
	protected PotentialTable getCountsToSave(Node node, SingleEntityNetwork net) {
		// a learned table is written as it is, also where even counts have the same shares: older readers take the numbers as they are
		return CountTables.ofLearnedTable(node, net) != null ? null : CountTables.ofUnchangedTable(node, net);
	}

	/**
	 * Gives the nodes that were read with a distribution their {@link unbbayes.prs.bn.numeric.NumericPart} (issue #2803). It is
	 * called when all nodes, arcs and tables are there. What can't be taken over as the file has it becomes a warning.
	 * @param net the network that was read
	 */
	protected void loadNumericParts(SingleEntityNetwork net) {
		Map<Node, Map<String, String>> texts = new IdentityHashMap<Node, Map<String, String>>();
		for (Node node : net.getNodes()) {
			Map<String, String> text = this.numericTexts.remove(node);
			if (text != null) {
				texts.put(node, text);
			}
		}
		for (NumericPartText.Problem problem : NumericPartText.restore(net, texts)) {
			this.addLoadWarning(LoadWarning.of(problem));
		}
	}

	/**
	 * Repairs the labels that files written before #103 split into folders (#103).
	 * <br/>
	 * Those files did not escape the labels of the {@code tree} declaration, so the description
	 * {@code AreRelated(member3,person3)} of a node of a MEBN situation-specific network was read
	 * as a folder {@code AreRelated} holding {@code member3} and {@code person3}, and the node was
	 * then added again at the top level. A folder whose children are all leaves is turned back into
	 * one entry when its label and children, written {@code label(child,child)}, are the
	 * description of a node, and that description is not an entry already.
	 * @param net : the network just loaded, before its hierarchy is linked to its nodes
	 */
	protected void repairUnescapedHierarchyLabels(SingleEntityNetwork net) {
		NodeHierarchy hierarchy = net.getNodeHierarchy();
		if (hierarchy == null || hierarchy.isEmpty()) {
			return;
		}
		java.util.Set<String> descriptions = new java.util.HashSet<String>();
		for (Node node : net.getDescriptionNodes()) {
			descriptions.add(node.getDescription());
		}
		java.util.Set<String> labels = new java.util.HashSet<String>();
		for (NodeHierarchy.Entry entry : hierarchy.getRoot().breadthFirst()) {
			if (entry.isLeaf()) {
				labels.add(entry.getLabel());
			}
		}
		List<String> repaired = new ArrayList<String>();
		for (NodeHierarchy.Entry entry : hierarchy.getRoot().breadthFirst()) {
			if (entry == hierarchy.getRoot() || entry.isLeaf()) {
				continue;
			}
			boolean childrenAreLeaves = true;
			for (NodeHierarchy.Entry child : entry.getChildren()) {
				childrenAreLeaves &= child.isLeaf();
			}
			String joined = entry.toTreeString();
			if (childrenAreLeaves && descriptions.contains(joined) && !labels.contains(joined)) {
				entry.removeAllChildren();
				entry.setLabel(joined);
				labels.add(joined);
				repaired.add(joined);
			}
		}
		if (!repaired.isEmpty()) {
			hierarchy.fireChanged();
			// one warning for the file (an SSBN has many such labels), naming the first ones (issue #116)
			int shown = Math.min(3, repaired.size());
			String examples = String.join(", ", repaired.subList(0, shown)) + (repaired.size() > shown ? ", ..." : "");
			this.addLoadWarning(LoadWarning.create(LoadWarning.NET_HIERARCHY_LABELS_REPAIRED, null,
					this.hierarchyLine, repaired.size(), examples));
		}
	}
	
	
	/**
	 * Reads inside the node declaration.
	 * 			node {[READS THIS CONTENT]}
	 * @param st
	 * @param node: node to be filled
	 * @throws IOException
	 */
	protected void loadNodeDeclarationBody(StreamTokenizer st , Node node) throws IOException, LoadException {
		if (st.sval.equals("label")) {
			getNext(st);
			node.setDescription(st.sval);
			getNext(st);
		} else if (st.sval.equals("position")) {
			getNext(st);
			int x = Integer.parseInt(st.sval);
			getNext(st);
			if (x <= 0) {
				//by young
				x = node.getWidth();
				//by young end
			}
			int y = Integer.parseInt(st.sval);
			if (y <= 0) {
				//by young
				y = node.getHeight();
				//by young end
			}
			
//			node.getPosition().setLocation(x, y);
			node.setPosition(x, y);
			
			getNext(st);
		}  //by young
		else if (st.sval.equals(UNBBAYES_COLOR_ATTRIBUTE_NAME)) {
			getNext(st);
			int c = Integer.parseInt(st.sval);
		 
			node.setColor(new Color(c));
			
			getNext(st);
		} //by young end
		else if (st.sval.equals("states")) {
			while (getNext(st) == '"') {
				node.appendState(st.sval);
			}
		} else if (st.sval.equals("meanPerClass")) {
			ArrayList<String> array = new ArrayList<String>();
			while (getNext(st) == '"') {
				array.add(st.sval);
			}
			int size = array.size();
			double[] mean = new double[size];
			for (int i = 0; i < size; i++) {
				mean[i] = Double.parseDouble(array.get(i));
			}
			node.setMean(mean);
		} else if (st.sval.equals("stdDevPerClass")) {
			ArrayList<String> array = new ArrayList<String>();
			while (getNext(st) == '"') {
				array.add(st.sval);
			}
			int size = array.size();
			double[] stdDev = new double[size];
			for (int i = 0; i < size; i++) {
				stdDev[i] = Double.parseDouble(array.get(i));
			}
			node.setStandardDeviation(stdDev);
		} else if (NumericPartText.isKey(st.sval)) {
			String key = st.sval;
			if (getNext(st) == '"') {
				this.numericTexts.computeIfAbsent(node, n -> new LinkedHashMap<String, String>()).put(key, st.sval);
				getNext(st);
			}
		} else if (st.sval.equals(NOTES)) {
			if (getNext(st) == '"') {
				node.setExplanationDescription(st.sval); // it stays the kind of node it is
				getNext(st);
			}
		} else if (st.sval.equals("%descricao")) {
			getNext(st);
			node.setExplanationDescription(
				unformatString(st.sval));
			node.setInformationType(Node.EXPLANATION_TYPE);
			readTillEOLWarningIfNotBlank(st, node.getName(), null, st.sval);
			getNext(st);
		} else if (st.sval.equals("%frase")) {
			getNext(st);
			ExplanationPhrase explanationPhrase =
				new ExplanationPhrase();
			explanationPhrase.setNode(st.sval);
			getNext(st);
			try {
				explanationPhrase.setEvidenceType(
					Integer.parseInt(st.sval));
			} catch (Exception ex) {
				throw new LoadException(
					ERROR_NET
						+ " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ resource.getString("LoadException2")
						+ st.sval);
			}
			getNext(st);
			explanationPhrase.setPhrase(
				unformatString(st.sval));
			node.addExplanationPhrase(explanationPhrase);
			readTillEOLWarningIfNotBlank(st, node.getName(), String.valueOf(explanationPhrase.getNode()), st.sval);
			getNext(st);
		} else if (st.sval.contains("HR_")) {
			// this is a HUGIN specific declaration.
			// let's ignore it
			Debug.println(this.getClass(), "Ignoring HR declaration: " + st.sval);
			// reported once for the file, at the end of the load (#120)
			if (this.nodesWithHuginDeclarations.isEmpty()) {
				this.huginDeclarationLine = getLine(st);
			}
			this.nodesWithHuginDeclarations.add(node.getName());
			this.huginDeclarations.add(st.sval);
			while (getNext(st) == '"');
		} else if (st.sval.startsWith("%")) {
			// ignore other types of comments which do not have special meaning
			readTillEOL(st);
			getNext(st);
		} else {
//			throw new LoadException(
//				ERROR_NET
//					+ " l."
//					+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
//					+ resource.getString("LoadException2")
//					+ st.sval);
			// instead of throwing exception, try to ignore it
			System.err.println(
					ERROR_NET
					+ " l."
					+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
					+ resource.getString("LoadException2")
					+ st.sval);
			while (getNext(st) == '"');
		}
	}
	
	/**
	 * Loads potential declaration's content assuming it is declaring
	 * ordinal "stateful" probability declaration
	 * @param st
	 * @param node
	 * @throws LoadException
	 * @throws IOException
	 */
	protected void loadPotentialDataOrdinal(StreamTokenizer st, Node node)
								throws LoadException , IOException {
		
		PotentialTable auxPotentialTable = (PotentialTable)((IRandomVariable)node).getProbabilityFunction();
		
		if (node.getType() == Node.DECISION_NODE_TYPE) {
			throw new LoadException(
				ERROR_NET
					+ " l."
					+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
					+ resource.getString("LoadException4"));
		}
//		this.getNext(st);
		int nDim = 0;
		while (!st.sval.equals("}")) {
			if (st.sval.equals("%")) {
				readTillEOL(st);
			} else {
				auxPotentialTable.setValue(
					nDim++,
					Float.parseFloat(st.sval));
			}
			getNext(st);
		}
	}
	
	/**
	 * Loads potential declaration assuming it is declaring continuous distribution
	 * @param st
	 * @param node
	 */
	protected void loadPotentialDataContinuous (StreamTokenizer st, Node node)
												throws LoadException , IOException {
		// TODO finish implementing this
		Debug.println(this.getClass(), "Continuous potential loading is not implemented yet: " + node.getName());
		while (!st.sval.equals("}")) {
			// just skip it...
			getNext(st);
		}
	}
	
	
	/**
	 * Fills the PrintStream with net{} header, starting with "net {" declaration and closing with "}"
	 * @param stream: stream to write to
	 * @param net: network to be saved to stream
	 */
	protected void saveNetHeader(PrintStream stream, SingleEntityNetwork net) {
		
		stream.println("net");
		stream.println("{");
		
		this.saveNetHeaderBody(stream, net);
		
		
		stream.println("}");
		stream.println();
		
	}
	
	/** Writes nothing when there are no notes, so that such a file stays as it was. */
	protected void saveNotes(PrintStream stream, String notes) {
		if (notes != null && !notes.isEmpty()) {
			stream.println("     " + NOTES + " = \"" + escapeString(notes) + "\";");
		}
	}

	/**
	 * Stores the content of net{[CONTENT]} header to a stream.
	 * the informations are: 
	 * 			node_size, name, tree, UnBBayes_Color_Probabilistic_Description, 
	 * 			UnBBayes_Color_Probabilistic_Explanation, UnBBayes_Color_Utility,
	 * 			UnBBayes_Color_Decision.
	 * @param stream
	 * @param net
	 */
	protected void saveNetHeaderBody(PrintStream stream, SingleEntityNetwork net) {
		stream.println(
				"     node_size = ("
					+ (int) net.getNodeSizeWidth()
					+ " "
					+ (int) (net.getRadius() * 2)
					+ ");");
		stream.println("     name = \"" + escapeString(net.getName()) + "\";");
		String tree = saveNodeHierarchy(net.getNodeHierarchy());
		if (tree != null)
			stream.println("     tree = \"" + escapeString(tree) + "\";");
		saveNotes(stream, (String) net.getProperty(NOTES));
		String learnedFromFile = LearnedFromFile.textOf(net);
		if (learnedFromFile != null)
			stream.println("     " + LEARNED_FROM_FILE + " = \"" + escapeString(LearnedFromFile.inAscii(learnedFromFile)) + "\";");
        stream.println("     UnBBayes_Color_Probabilistic_Description = \"" + ProbabilisticNode.getDescriptionColor().getRGB() + "\";");
        stream.println("     UnBBayes_Color_Probabilistic_Explanation = \"" + ProbabilisticNode.getExplanationColor().getRGB() + "\";");
		
        //by young
//      stream.println("     UnBBayes_Color_Utility = \"" + "1" + "\";");
//		stream.println("     UnBBayes_Color_Decision = \"" + "1" + "\";");
		saveCountTableNodeList(stream, net);
        //stream.println("     UnBBayes_Color_Utility = \"" + UtilityNode.getColor().getRGB() + "\";");
		//stream.println("     UnBBayes_Color_Decision = \"" + DecisionNode.getColor().getRGB() + "\";");
		//by young end
	}
	
	
	/**
	 * Writes to a PrintStream a node/decision/utility{} declaration.
	 * 						node|decision|utility [NAME] {[CONTENT]}
	 * @param stream
	 * @param node
	 * @param net
	 */
	protected void saveNodeDeclaration(PrintStream stream, Node node, SingleEntityNetwork net) {
		if (node instanceof ContinuousNode) {
			stream.print("continuous node");
		} else if (node.getType() == Node.PROBABILISTIC_NODE_TYPE) {
			stream.print("node");
		} else if (node.getType() == Node.DECISION_NODE_TYPE) {
			stream.print("decision");
		} else { // TVU
			stream.print("utility");
		}

		stream.println(" " + formatNodeName(node.getName()));
		stream.println("{");
		
		this.saveNodeDeclarationBody(stream, node, net);
		
		stream.println("}");
		stream.println();
	}
	
	/**
	 * Writes to a PrintStream the body of node/decision/utility{} declaration.
	 * 						node|decision|utility [NAME] {[THIS_CONTENT_IS_WRITTEN]}
	 * @param stream
	 * @param node
	 * @param net
	 */
	protected void saveNodeDeclarationBody(PrintStream stream, Node node, SingleEntityNetwork net) {
			
			this.saveNodeLabelAndPosition(stream, node);

			stream.println(
					"     " + UNBBAYES_COLOR_ATTRIBUTE_NAME + " = \""
						+ node.getColor().getRGB()
						+ "\";");

			if (node instanceof ContinuousNode) {
				// a continuous node only needs to save label and position				
			} else {
				if (!(node.getType() == Node.UTILITY_NODE_TYPE)) {
					/* Check if the node represents a numeric attribute */
					if (node.getStatesSize() == 0) {
						/* The node represents a numeric attribute */
						double[] mean = node.getMean();
						double[] stdDev = node.getStandardDeviation();
						StringBuffer auxString = new StringBuffer();
						
						/* Mean per class */
						auxString.append("\"" + mean[0] + "\"");
						for (int i = 1; i < mean.length; i++) {
							auxString.append(" \"" + mean[i] + "\"");
						}
						stream.println(
								"     meanPerClass = (" + auxString.toString() + ");");
						
						/* Standard deviation per class */
						auxString = new StringBuffer();
						auxString.append("\"" + stdDev[0] + "\"");
						for (int i = 1; i < mean.length; i++) {
							auxString.append(" \"" + stdDev[i] + "\"");
						}
						stream.println(
								"     stdDevPerClass = (" + auxString.toString() + ");");
					} else {
						/* The node represents a nominal attribute */
						StringBuffer auxString =
							new StringBuffer("\"" + escapeString(node.getStateAt(0)) + "\"");

						int sizeEstados = node.getStatesSize();
						for (int c2 = 1; c2 < sizeEstados; c2++) {
							auxString.append(" \"" + escapeString(node.getStateAt(c2)) + "\"");
						}
						stream.println(
							"     states = (" + auxString.toString() + ");");
					}
				}
				// an older version skips these attributes and reads a node with states (issue #2803)
				NumericPartText.of(node).forEach((key, text) -> stream.println("     " + key + " = \"" + escapeString(text) + "\";"));
				
				if (node.getInformationType() != Node.EXPLANATION_TYPE) {
					saveNotes(stream, node.getExplanationDescription());
				}
				
				if (node.getInformationType() == Node.EXPLANATION_TYPE)
		                        {
		                          // line breaks are written '#' (as before #109), then the string is escaped
		                          String explanationDescription = escapeString(formatString(node.getExplanationDescription()));
		                          stream.println("     %descricao \"" + explanationDescription + "\"");
		                          ArrayMap arrayMap = node.getPhrasesMap();
		                          int size = arrayMap.size();
		                          ArrayList keys = arrayMap.getKeys();
		                          for (int i = 0; i < size; i++)
		                          {
		                            Object key = keys.get(i);
		                            ExplanationPhrase explanationPhrase = (ExplanationPhrase) arrayMap.get(key);
		                            stream.println("     %frase \""+ escapeString(explanationPhrase.getNode())+ "\" "+ "\""
		                                + explanationPhrase.getEvidenceType()+ "\" "+ "\""
		                                + escapeString(formatString(explanationPhrase.getPhrase()))+ "\"");
		                          }
				}
			}
	}
	
	
	/**
	 * Stores to PrintStream the potential{} declaration
	 * @param stream
	 * @param node
	 * @param net
	 */
	protected void savePotentialDeclaration(PrintStream stream, Node node, SingleEntityNetwork net) {
		ArrayList<Node> auxParentList = node.getParents();

		stream.print("potential (" + formatNodeName(node.getName()));

		int sizeVa = auxParentList.size();
		if (sizeVa > 0) {
			stream.print(" |");
			for (int c2 = 0; c2 < sizeVa; c2++) {
				Node auxNo2 = null;
				// If this is a random variable, the order of the parents 
				// has to follow (be consistent) the order in the CPT
				if (node instanceof IRandomVariable) {
					PotentialTable auxTabPot =
						(PotentialTable)((IRandomVariable) node).getProbabilityFunction();
					// The order of the parents in the CPT is the inverse of the order it is added
					auxNo2 = (Node) auxTabPot.getVariableAt(sizeVa - c2);
				} else {
					auxNo2 = (Node) auxParentList.get(c2);
				}
				stream.print(" " + formatNodeName(auxNo2.getName()));
			}
		}
		
		stream.println(")");
		stream.println("{");
		
		this.savePotentialDeclarationBody(stream, node, net);

		stream.println("}");
		stream.println();
	}
	
	
	/**
	 * Stores to PrintStream the [BODY] of potential {[BODY]} declaration
	 * @param stream
	 * @param node
	 * @param net
	 */
	protected void savePotentialDeclarationBody(PrintStream stream, Node node, SingleEntityNetwork net) {
		if (node instanceof ContinuousNode) {
			// not reached from save(File, Graph), which refuses continuous nodes (#102)
			// TODO stub!!
			// TODO implement continuous node's potential treatment
			Debug.println(this.getClass(), "TODO implement continuous node's potential treatment: " + node);
			
			ContinuousNode continuous = (ContinuousNode)node;
			stream.print(" data = normal ( ");
			stream.print(continuous.getCnNormalDistribution().getMean(0));
			for (int i = 0; i < continuous.getParents().size(); i++) {
				// TODO implement continuous node's parent treatment. This is stub
				try {
					Debug.println(this.getClass(), "TODO implement continuous node's parent treatment: " + continuous.getParents().get(i).getName());
				} catch (Throwable t) {
					t.printStackTrace();
				}
				
				stream.print(" + " + continuous.getCnNormalDistribution().getConstantAt(i, 0));
				stream.print(" * " + formatNodeName(continuous.getParents().get(i).getName()));
			}

			stream.print(", " + continuous.getCnNormalDistribution().getVariance(0));
			stream.println(" );");
		
		} else if (node instanceof IRandomVariable) {
			PotentialTable auxTabPot = this.savedWithCounts.contains(node) ? getCountsToSave(node, net)
				: (PotentialTable)((IRandomVariable) node).getProbabilityFunction();
			int sizeVa1 = auxTabPot.variableCount();
			
			// stores whether this node is an utility.
			boolean isUtilityNode = (node instanceof UtilityNode);

			stream.print(" data = ");
			
//			TODO _if _this is an utility node, then we can simply write a space/tab separated list of utility;
//			(it doesnt have to be hierarchical with parenthesis anymore);
			
			int[] coord;
			boolean[] paren = new boolean[sizeVa1];

			int dataSize = auxTabPot.tableSize();
			// calculate the joint state size to make sure it's consistent
			if (isForceTableSizeJointState()) {
				int numJointStates = 1;
				for (int varIndex = 0; varIndex < auxTabPot
						.variableCount(); varIndex++) {
					numJointStates *= auxTabPot.getVariableAt(varIndex)
							.getStatesSize();
				}
				if (numJointStates != dataSize) {
					Debug.println("[WARNING] expected table size of "
							+ auxTabPot + " is " + numJointStates
							+ ", but obtained " + dataSize);
					if (numJointStates < dataSize) {
						Debug.println(
								"[WARNING] forcing table size of " + auxTabPot
										+ " to " + numJointStates + " now...");
						dataSize = numJointStates;
					} else {
						throw new ArrayIndexOutOfBoundsException(
								"Expected table size of " + auxTabPot + " is "
										+ numJointStates + ", but obtained "
										+ dataSize);
					}
				}
			}
			for (int tableCellIndex = 0; tableCellIndex < dataSize; tableCellIndex++) {	// iterating on each cell of the table
				coord = auxTabPot.getMultidimensionalCoord(tableCellIndex);

				int tableVarIndex = 0;		// index to be used to iterate on variables in the table
				if (isUtilityNode 			// this is an utility node
						&& sizeVa1 > 1 ) {	// node has 1 or more parents (sizeVa1 == 1 means no parent: i.e. the table has only 1 node -- the node itself)
					// if this is an utility node with 1 or more parents, then utility node has only 1 state, but the table has more than 1 cell.
					// if we add parenthesis in this scenario, each number will come between parenthesis, like "(((100) (50)) ((10) (-10))))"
					// Since Hugin cannot open such specification, this should be converted to "((100 50) (10 -10)))"
					tableVarIndex = 1;		// start index from 1 (ignore the 0-th variable  -- the utility node itself -- when opening the parenthesis)
//					paren[0] = true;		// but mark utility node as visited, for compatibility
				}
				// include open parenthesis
				for (; tableVarIndex < sizeVa1; tableVarIndex++) {
					if ((coord[tableVarIndex] == 0) && (!paren[tableVarIndex])) {
						stream.print("(");
						paren[tableVarIndex] = true;
					}
				}
				stream.print(" " + auxTabPot.getValue(tableCellIndex));
				if ((tableCellIndex % node.getStatesSize())
					== node.getStatesSize() - 1) {
					stream.print(" ");
				}

				int celulas = 1;

				Node auxNo2;
				
				tableVarIndex = 0;	// make sure index is reset
				// check if we should close parenthesis when this is an utility node
				if (isUtilityNode 			// this is an utility node
						&& sizeVa1 > 1 ) {	// node has 1 or more parents (sizeVa1 == 1 means no parent: i.e. the table has only 1 node -- the node itself)
					tableVarIndex = 1;		// start index from 1 (ignore the 0-th variable  -- the utility node itself -- when opening the parenthesis)
//					paren[tableVarIndex] = false;	// simply reset flag and don't add parenthesis
				} 
				for (; tableVarIndex < sizeVa1; tableVarIndex++) {
					auxNo2 = (Node)auxTabPot.getVariableAt(tableVarIndex);
					celulas *= auxNo2.getStatesSize();
					// check for condition to close parenthesis
					if (((tableCellIndex + 1) % celulas) == 0) {
						// close parenthesis
						stream.print(")");
						if (tableVarIndex == sizeVa1 - 1) {
							stream.print(";");
						}
						paren[tableVarIndex] = false;
					}
				}

				if (((tableCellIndex + 1) % node.getStatesSize()) == 0) {
					stream.println();
				}
			}
		}
	}
	
	/**
	 * Stores node's label = "[LABEL]"; and position = ([X], [Y]); declarations 
	 * inside "node" declaration's body
	 * @param stream
	 * @param node
	 */
	protected void saveNodeLabelAndPosition(PrintStream stream, Node node) {
		stream.println(
				"     label = \"" + escapeString(node.getDescription()) + "\";");
		stream.println(
			"     position = ("
				+ (int) node.getPosition().getX()
				+ " "
				+ (int) node.getPosition().getY()
				+ ");");
	}

	/**
	 * Checks if file extension is compatible to what this i/o expects.
	 * @see #supports(File, boolean)
	 * @param extension
	 * @param isLoadOnly
	 * @return
	 */
	public boolean supports(String extension, boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS[0].equalsIgnoreCase(extension);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFilesDescription(boolean)
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "Net (.net)";
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#supports(java.io.File, boolean)
	 */
	public boolean supports(File file, boolean isLoadOnly) {
		String fileExtension = null;
		try {
			if (file.isDirectory()) {
				// do not support directory
				return false;
			}
			int index = file.getName().lastIndexOf(".");
			if (!isLoadOnly && index < 0) {
				// force this to support saving files with no extension
				return true;
			}
			if (index > 0) {
				fileExtension = file.getName().substring(index + 1);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not get file extension for " + file, e);
			return false;
		}
		return this.supports(fileExtension, isLoadOnly);
	}

	/**
	 * @return the name
	 */
	public String getName() {
		return name;
	}

	/**
	 * @param name the name to set
	 */
	public void setName(String name) {
		this.name = name;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.IPrintStreamBuilder#getPrintStreamFromFile(java.io.File)
	 */
	public PrintStream getPrintStreamFromFile(File file) throws FileNotFoundException {
		return new PrintStream(new FileOutputStream(file));
	}

	/**
	 * This is used in {@link #save(File, Graph)}
	 * in order to generate an instance of {@link PrintStream}
	 * to be used in order to write to a {@link File}.
	 * You may use {@link StringPrintStreamBuilder}
	 * in order to write to a {@link String} instead
	 * of a {@link File}.
	 * @return the printStreamBuilder
	 * @see #getPrintStreamFromFile(File)
	 * @see StringPrintStreamBuilder
	 */
	public IPrintStreamBuilder getPrintStreamBuilder() {
		return printStreamBuilder;
	}

	/**
	 * This is used in {@link #save(File, Graph)}
	 * in order to generate an instance of {@link PrintStream}
	 * to be used in order to write to a {@link File}
	 * You may use {@link StringPrintStreamBuilder}
	 * in order to write to a {@link String} instead
	 * of a {@link File}.
	 * @param printStreamBuilder the printStreamBuilder to set
	 * @see #getPrintStreamFromFile(File)
	 * @see StringPrintStreamBuilder
	 */
	public void setPrintStreamBuilder(IPrintStreamBuilder printStreamBuilder) {
		this.printStreamBuilder = printStreamBuilder;
	}

	/**
	 * This is used in {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)} in order
	 * to generate a {@link Reader} to be used to read a stream
	 * and create new instance of network.
	 * You may want to use {@link StringReaderBuilder}
	 * if you want to read from {@link String} instead of 
	 * from a {@link File}.
	 * @return the readerBuilder
	 * @see #getReaderFromFile(File)
	 * @see StringReaderBuilder
	 */
	public IReaderBuilder getReaderBuilder() {
		return readerBuilder;
	}

	/**
	 * This is used in {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)} in order
	 * to generate a {@link Reader} to be used to read a stream
	 * and create new instance of network;
	 * You may want to use {@link StringReaderBuilder}
	 * if you want to read from {@link String} instead of 
	 * from a {@link File}.
	 * @param readerBuilder the readerBuilder to set
	 * @see #getReaderFromFile(File)
	 * @see StringReaderBuilder
	 */
	public void setReaderBuilder(IReaderBuilder readerBuilder) {
		this.readerBuilder = readerBuilder;
	}

	/**
	 * This prefix will be automatically inserted to node names
	 * if the node names do not start from a letter.
	 * @return the defaultNodeNamePrefix
	 */
	public String getDefaultNodeNamePrefix() {
		return defaultNodeNamePrefix;
	}

	/**
	 * This prefix will be automatically inserted to node names
	 * if the node names do not start from a letter.
	 * @param defaultNodeNamePrefix the defaultNodeNamePrefix to set
	 */
	public void setDefaultNodeNamePrefix(String defaultNodeNamePrefix) {
		this.defaultNodeNamePrefix = defaultNodeNamePrefix;
	}

	/**
	 * @return the isToDisableDirection : if set to true, then {@link #load(File)} will set {@link Edge#setDirection(boolean)} to false for all
	 * arcs in the network being returned. This is false by default.
	 */
	public boolean isToDisableDirection() {
		return isToDisableDirection;
	}

	/**
	 * @param isToDisableDirection the isToDisableDirection to set: if set to true, then {@link #load(File)} will set {@link Edge#setDirection(boolean)} to false for all
	 * arcs in the network being returned. This is false by default.
	 */
	public void setToDisableDirection(boolean isToDisableDirection) {
		this.isToDisableDirection = isToDisableDirection;
	}

	/**
	 * @return if true,
	 *         {@link #savePotentialDeclarationBody(PrintStream, Node, SingleEntityNetwork)}
	 *         will enforce the potential size to be the calculated joint state
	 *         instead of {@link PotentialTable#tableSize()}. This is to make
	 *         sure {@link PotentialTable#tableSize()} is consistent.
	 */
	public boolean isForceTableSizeJointState() {
		return forceTableSizeJointState;
	}

	/**
	 * @param forceTableSizeJointState
	 *            : if true,
	 *            {@link #savePotentialDeclarationBody(PrintStream, Node, SingleEntityNetwork)}
	 *            will enforce the potential size to be the calculated joint
	 *            state instead of {@link PotentialTable#tableSize()}. This is
	 *            to make sure {@link PotentialTable#tableSize()} is consistent.
	 */
	public void setForceTableSizeJointState(boolean forceTableSizeJointState) {
		this.forceTableSizeJointState = forceTableSizeJointState;
	}

	/** @return the file that is written: a name without extension gets .net */
	private static File withExtension(File output) {
		return output.getName().lastIndexOf(".") < 0 ? new File(output.getPath() + "." + SUPPORTED_EXTENSIONS[0]) : output;
	}

	/**
	 * The file, with .net added to a name without extension. This class can write only a {@link SingleEntityNetwork}, so any
	 * other graph is saved by a subclass in its own way, and .net isn't added for it: the MSBN plug-in saves to a folder, and
	 * its versions up to 1.2.1 don't override this method.
	 */
	@Override
	public java.util.List<File> getFilesWritten(File output, Graph graph) {
		boolean mine = graph == null || graph instanceof SingleEntityNetwork;
		return java.util.Collections.singletonList(mine ? withExtension(output) : output);
	}

	/** The note is an attribute of the network, {@link #LEARNED_FROM_FILE}. */
	@Override
	public boolean keepsLearnedFromFile(File file) {
		return true;
	}
}
