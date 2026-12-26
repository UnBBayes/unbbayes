package unbbayes.io;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.Reader;
import java.io.StreamTokenizer;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.IntPredicate;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.numeric.NumericPartText;
import unbbayes.prs.builder.IProbabilisticNetworkBuilder;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;
import unbbayes.prs.builder.impl.DefaultProbabilisticNodeBuilder;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;

/**
 * Manipulates input/output of DNE files.
 * @author Rommel N. Carvalho (rommel.carvalho@gmail.com)
 * @version 2.0
 */
public class DneIO implements BaseIO {

	/** Load resource file from this package */
	private static ResourceBundle resource =
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.io.resources.IoResources.class.getName());

	private static final String ERROR_NET = resource.getString("errorDne");
	
	// since the StreamTokenizer is not counting linenumber depending on the configuration,
	// let's count it by ourselves
	protected long lineno = 1;

	/** see {@link #setStatesOnly(boolean)} */
	private boolean isStatesOnly = false;
	
	/**
	 * RGB colours of probabilistic description/explanation nodes read by
	 * {@link #loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)} during the current load;
	 * null if the file has none. They apply to the loaded network only (issue #130).
	 */
	private Integer fileDescriptionRGB;
	
	private Integer fileExplanationRGB;
	
	// If the current node being loaded is discrete
	protected boolean isDiscreteNode;
	
	/** Array with a single element "dne" */
	public static final String[] SUPPORTED_EXTENSIONS = {"dne"};

	/** the following chars WILL be forced to be treated as ordinal chars in {@link #getNext(StreamTokenizer)} */
	public static final int[] DEFAULT_EXCEPTION_CHARS = {';', '}', '{'};
	
	private String name = "DNE";

	private boolean isToUseAbsurdState = false;

	/**
	 * True only while the top-level loop of a load reads the next declaration: the end of the file is
	 * normal there, and an error anywhere else (#1034).
	 */
	private boolean endOfFileExpected = false;

	private boolean isToAppendLevelsToState = false;
	
	/** The nodes that got the "absurd" state while loading (see {@link #isToUseAbsurdState()}) */
	private Set<Node> nodesWithAbsurdState = new HashSet<Node>();

	/** Non-fatal problems found by the last load (issue #116). */
	private List<LoadWarning> loadWarnings = new ArrayList<LoadWarning>();

	/**
	 * Nodes with blocks that were skipped, by the first word before the block (e.g. "user"), in the
	 * order they were found. Reported as one warning per kind of block at the end of a load (#116).
	 */
	private Map<String, List<String>> nodesWithIgnoredBlocks = new LinkedHashMap<String, List<String>>();

	/** Line of the first skipped block of each kind of {@link #nodesWithIgnoredBlocks} (#120). */
	private Map<String, Integer> ignoredBlockLines = new HashMap<String, Integer>();

	/** Nodes with names and also number ranges, whose ranges were left out (#4118), and those with another number of names than ranges. */
	private final List<String> nodesWithRangesLeftOut = new ArrayList<String>();
	private final List<String> nodesWithOtherCount = new ArrayList<String>();
	private int rangesLine;

	/** The evidence of the file, which this reader doesn't enter (#4119), with a weight for each state. */
	private final Map<Node, float[]> evidenceWeights = new LinkedHashMap<Node, float[]>();
	private int evidenceLine;
	private FileEvidence evidence = FileEvidence.none();
	/** Evidence that can't be used, such as "Age = 15" if no range has this number, and the first node with it. */
	private final List<String> evidenceNotUsed = new ArrayList<String>();
	private String nodeNotUsed;
	private int notUsedLine;

	/** Chance nodes without a table, whose states got equal probabilities (#4140): those without an equation, and those with one. */
	private final List<String> nodesWithoutTable = new ArrayList<String>();
	private final List<String> nodesWithEquationOnly = new ArrayList<String>();
	/** Nodes with cases that have no probabilities yet, {@code @undef}, whose states got equal ones there (#4119). */
	private final List<String> nodesWithUndefined = new ArrayList<String>();
	private int undefinedLine;
	/** Whether the table that was just read has no values. */
	private boolean isTableEmpty;
	/** Of the node being loaded: the names in "states" (null without it), and "levels". The entries of a "functable" need them. */
	private List<String> stateIds;
	private boolean hasStateNames;
	private List<String> levels = new ArrayList<String>();
	private int withoutTableLine;
	private int equationOnlyLine;

	/** Line of the "node" declaration being loaded, for its warnings (#120). */
	private int nodeDeclarationLine = 0;
	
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
	public ProbabilisticNetwork load(File input)
		throws LoadException, IOException {
		
		// create network using default builder
		ProbabilisticNetwork net = this.load(input, DefaultProbabilisticNetworkBuilder.newInstance());
		return net;		
	}
	
	/**
	 *  Loads a NET format file using network builder
	 * @see IProbabilisticNetworkBuilder
	 * @param  input  file to be read.
	 * @param  networkBuilder: builder to be used in order to generate expected instances
	 * of probabilistic network, probabilistic nodes, decision nodes and utility nodes. This
	 * is useful if you want to reuse NetIO for networks/nodes which extends ProbabilisticNetwork,
	 * ProbabilisticNode, DecisionNode and UtilityNode (or else NetIO will be bound to those 
	 * superclasses only).
	 * <p>The network is named after the file without its extension; a file name with
	 * no dot (or only a leading one) is used whole, so names like "asia" load too.</p>
	 * @return loaded net.
	 * @throws LoadException when there were errors loading the network
	 * @throws IOException in case there were errors when manipulating files.
	 */
	public ProbabilisticNetwork load(File input, IProbabilisticNetworkBuilder networkBuilder)
		throws LoadException, IOException {
		
		// The network id is the file name without its extension. A name with no dot
		// (or only a leading dot, as in ".dne") has no extension to strip, so the whole
		// name is used; this is the same guard NetIO applies (#38).
		String id = input.getName();
		int index = id.lastIndexOf('.');
		if (index > 0) {
			id = id.substring(0, index);
		}
		ProbabilisticNetwork net = networkBuilder.buildNetwork(id);
		
		try {
			load(input, net, networkBuilder);
		} catch (HasImpossProbDeclarationException impossException) {
			// there is a cpt with @imposs. Retry using isToUseAbsurdState() == true
			boolean backup = isToUseAbsurdState();	// backup original value
			setToUseAbsurdState(true);				// force this class to append an "absurd" state to all nodes
			try {
				net = networkBuilder.buildNetwork(id);	// guarantee that old network is discarded
				this.load(input, net, networkBuilder);	// reload network using new config
			} catch (IOException e) {
				setToUseAbsurdState(backup);
				throw e; // says what is wrong with the file
			} catch (Exception e) {
				setToUseAbsurdState(backup);			// restore backup
				throw new IOException(e);
			} 
			// I'm not using the "finally" in order to restore backup, because for some reason JRE (not created by Sun) was not executing it
			setToUseAbsurdState(backup);			// restore backup
		}
		return net;		
	}

	/**
	 * Saves a network in the Netica DNE format: discrete chance nodes, decision nodes and utility
	 * nodes (issue #85); continuous nodes are not supported. Names that are not Netica identifiers
	 * (see {@link #toNeticaId(String, Set)}) are saved changed, and the original names of states
	 * are kept in "statetitles". Explanation nodes have no DNE equivalent and are saved as ordinary nodes.
	 *
	 * @param  output file where the net should be saved.
	 * @param graph network to be saved.
	 * @throws IllegalArgumentException if the network has a node that cannot be saved. No file is written then.
	 */
	public void save(File output, Graph graph) throws FileNotFoundException {
		SingleEntityNetwork net = (SingleEntityNetwork) graph;
		
		// check all nodes before writing anything
		List<Node> nodes = this.parentsFirst(net);
		for (Node node : nodes) {
			this.checkNodeCanBeSaved(node);
		}
		Map<Node, String> ids = new HashMap<Node, String>();
		Set<String> usedIds = new HashSet<String>();
		for (Node node : nodes) {
			ids.put(node, this.toNeticaId(node.getName(), usedIds));
		}
		
		// strings are ASCII, with the escapes of escapeString(String); UTF-8 only for characters outside Windows-1252
		final SingleEntityNetwork toSave = net;
		final List<Node> toWrite = nodes;
		final Map<Node, String> toIds = ids;
		// written next to the target and renamed over it, so an error half way keeps the old file (#1035)
		AtomicFileWrite.writeOrNotFound(output, new AtomicFileWrite.Writer() {
			public void write(File temp) throws IOException {
				PrintStream stream = new PrintStream(new FileOutputStream(temp), false, "UTF-8"); // the name form: the Charset form is Java 10 (#1440)
				try {
					saveNetHeader(stream, toSave);
					for (Node node : toWrite) {
						saveNodeDeclaration(stream, node, toIds);
					}
					stream.println("};");
				} finally {
					stream.close();
				}
				if (stream.checkError()) {
					throw new IOException("could not write " + temp);
				}
			}
		});
	}
	
	
	/**
	 * Loads the file into the network. A damaged file is reported as a {@link LoadException}, never as
	 * an unchecked exception (a missing token, a number that is not one, an index past the end) and
	 * never as a hang (issue #1034).
	 * @param input : file to be read
	 * @param net : network to fill
	 * @param networkBuilder : builder of the network elements
	 * @throws LoadException if the file is truncated, damaged or not a DNE file
	 * @throws IOException if the file cannot be read
	 */
	protected void load(File input, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder) 
				throws IOException, LoadException {
		try {
			this.endOfFileExpected = false;
			loadDeclarations(input, net, networkBuilder);
		} catch (RuntimeException e) {
			throw new LoadException(ERROR_NET + " l." + this.lineno + ": " + e);
		}
	}

	/** The loading proper: see {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)}. */
	private void loadDeclarations(File input, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder) 
				throws IOException, LoadException {
		
		this.nodesWithAbsurdState.clear();
		this.loadWarnings = new ArrayList<LoadWarning>();
		this.fileDescriptionRGB = null;
		this.fileExplanationRGB = null;
		this.nodesWithIgnoredBlocks.clear();
		this.ignoredBlockLines.clear();
		this.nodesWithRangesLeftOut.clear();
		this.nodesWithOtherCount.clear();
		this.evidenceWeights.clear();
		this.evidence = FileEvidence.none();
		this.evidenceNotUsed.clear();
		this.nodesWithoutTable.clear();
		this.nodesWithEquationOnly.clear();
		this.nodesWithUndefined.clear();
		// the lines of a load start from 1, also when this instance loaded files before (#120)
		this.lineno = 1;
		Reader r = new StringReader(this.normalizeStrings(this.readText(input)));
		StreamTokenizer st = new DneTokenizer(r, resource); // each node with its states first and its table last
		this.setUpStreamTokenizer(st);

		// treat header 
		
		// not for now
		
//		getNext(st);
//		if (st.sval.equals("net")) {
//			this.loadNetHeader(st, net);
//		} else {
//			throw new LoadException(
//				ERROR_NET + resource.getString("LoadException"));
//		}

		// start treating body
		boolean foundNetwork = false; // a DNE file has a "bnet <name> {" declaration (#1200)
		while (getNextDeclaration(st) != StreamTokenizer.TT_EOF) {
			
			if (st.ttype == StreamTokenizer.TT_WORD && st.sval.equals("bnet")) {
				foundNetwork = true;
			}
			if (st.ttype == '"') {
				// a value (e.g. a comment or title of the network), never a declaration (issue #111)
				continue;
			}
			
			if (st.ttype == StreamTokenizer.TT_WORD && st.sval.equals("param")) {
				// fails if it is a "param <name> {" declaration (issue #113)
				this.checkParamDeclaration(st);
				// otherwise, the token after "param" is read again
				continue;
			}

			// if declaration is "bnet <name> {", read the name of the network
			this.loadNetName(st, net);
			
			// if declaration is "visual" type, treat it
			this.loadVisualDeclaration(st, net, networkBuilder);
			
			// if declaration is "node" type, treat it
			this.loadNodeDeclaration(st, net, networkBuilder);
			
			// if declaration is "continuous node" type, treat it
//			this.loadContinuousNodeDeclaration(st, net, networkBuilder);
			
			// if declaration is "potential" type, treat it
//			this.loadPotentialDeclaration(st, net);
			
			// ignore other declarations
		}
		
		r.close();
		
		if (!foundNetwork) {
			// an empty file or garbage is not an empty network (#1200): it used to load as one with 0 nodes
			throw new LoadException(ERROR_NET + resource.getString("dneNoNetwork"));
		}
		
		// colours of the UnBBayes_Color_* properties, if any, apply to this network only (issue #130)
		ProbabilisticNode.setNetworkColors(net, this.fileDescriptionRGB, this.fileExplanationRGB);
		
		this.reportIgnoredBlocks();
		this.reportLeftOut();
		this.reportWithoutTable();
	}	

	/**
	 * @return the non-fatal problems found by the last load (issue #116): blocks of nodes that were
	 * skipped (e.g. user-defined fields), "statetitles" that could not name the states, and the
	 * policies of solved decision nodes, which are ignored.
	 * @see BaseIO#getLoadWarnings()
	 */
	public List<LoadWarning> getLoadWarnings() {
		return Collections.unmodifiableList(this.loadWarnings);
	}

	/** The evidence that the last file was saved with (#4119). It isn't in the network. */
	@Override
	public FileEvidence getEvidence() {
		return this.evidence;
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
	 * Adds one warning per kind of skipped block (e.g. "user"), naming the nodes that had one (#116).
	 */
	protected void reportIgnoredBlocks() {
		for (Map.Entry<String, List<String>> entry : this.nodesWithIgnoredBlocks.entrySet()) {
			List<String> nodes = entry.getValue();
			String kind = entry.getKey();
			Integer line = this.ignoredBlockLines.get(kind);
			this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_BLOCK_IGNORED,
					(nodes.size() == 1) ? nodes.get(0) : null, (line == null) ? 0 : line.intValue(),
					kind, nodes.size(), String.join(", ", nodes), kind.equals("user") ? 1 : 0));
		}
	}

	/** Adds one warning for all nodes whose number ranges were left out, and one for all whose evidence was (#4118). */
	private void reportLeftOut() {
		int ranges = this.nodesWithRangesLeftOut.size();
		if (ranges > 0) {
			this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_RANGES_LEFT_OUT, ranges == 1 ? this.nodesWithRangesLeftOut.get(0) : null,
					this.rangesLine, ranges, String.join(", ", this.nodesWithRangesLeftOut), this.nodesWithOtherCount.size(),
					String.join(", ", this.nodesWithOtherCount)));
		}
		this.evidence = new FileEvidence(this.evidenceWeights);
		List<String> nodes = new ArrayList<String>();
		this.evidenceWeights.keySet().forEach(node -> nodes.add(node.getName()));
		if (!nodes.isEmpty()) {
			this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_EVIDENCE_LEFT_OUT, nodes.size() == 1 ? nodes.get(0) : null,
					this.evidenceLine, nodes.size(), String.join(", ", nodes)));
		}
		int notUsed = this.evidenceNotUsed.size();
		if (notUsed > 0) {
			this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_EVIDENCE_NOT_USED, notUsed == 1 ? this.nodeNotUsed : null,
					this.notUsedLine, notUsed, String.join(", ", this.evidenceNotUsed)));
		}
	}

	/** Adds one warning for all chance nodes without a table, one for those that have an equation instead (#4140), and one for gaps in tables. */
	private void reportWithoutTable() {
		reportWithoutTable(LoadWarning.DNE_PROBS_MISSING, this.nodesWithoutTable, this.withoutTableLine);
		reportWithoutTable(LoadWarning.DNE_EQUATION_ONLY, this.nodesWithEquationOnly, this.equationOnlyLine);
		reportWithoutTable(LoadWarning.DNE_PROBS_UNDEFINED, this.nodesWithUndefined, this.undefinedLine);
	}

	private void reportWithoutTable(String code, List<String> nodes, int line) {
		if (!nodes.isEmpty()) {
			this.addLoadWarning(LoadWarning.create(code, nodes.size() == 1 ? nodes.get(0) : null, line, nodes.size(),
					String.join(", ", nodes)));
		}
	}

	/**
	 * @param st : the tokenizer of the file being loaded
	 * @return the line of its current token, from 1 (issue #120)
	 */
	protected int getLine(StreamTokenizer st) {
		return (int) ((st.lineno() < this.lineno) ? this.lineno : st.lineno());
	}

	protected int getNext(StreamTokenizer st) throws IOException {
		return this.getNext(st, DEFAULT_EXCEPTION_CHARS);
//		do {
//			st.nextToken();
//			if (st.ttype == StreamTokenizer.TT_EOL) {
//				this.lineno++;
//			}
//			// force the following chars to be treated as ordinal chars, no matter what is the config of the st
//			if (st.ttype == ';') {
//				st.sval = ";";
//			}
//			if (st.ttype == '}') {
//				st.sval = "}";
//			}
//			if (st.ttype == '{') {
//				st.sval = "{";
//			}
//		} while (
//			(st.ttype != StreamTokenizer.TT_WORD)
//				&& (st.ttype != '"')
//				&& (st.ttype != ';')
//				&& (st.ttype != '{')
//				&& (st.ttype != '}')
//				&& (st.ttype != StreamTokenizer.TT_EOF));
//		return st.ttype;
	
	}
	
	/**
	 * @param st : tokenizer to parse the input
	 * @param charsAsString : arrays of chars that will be considered as words in this context
	 * @return the token at {@link StreamTokenizer#ttype}
	 * @throws IOException
	 * @see {@link #getNext(StreamTokenizer)}
	 */
	protected int getNext(final StreamTokenizer st, int... charsAsString)
			throws IOException {

		// use a hash to speed up
		HashSet<Integer> charsAsStringSet = new HashSet<Integer>();
		for (int ch : charsAsString) {
			charsAsStringSet.add(ch);
		}

		do {
			st.nextToken();
			if (st.ttype == StreamTokenizer.TT_EOL) {
				this.lineno++;
			}

			// force the following chars to be treated as ordinal chars, no
			// matter what is the config of the st
			if (charsAsStringSet.contains(st.ttype)) {
				st.sval = String.valueOf((char) st.ttype);
				break;
			}
		} while ((st.ttype != StreamTokenizer.TT_WORD)
				&& (st.ttype != '"')
				&& (st.ttype != StreamTokenizer.TT_EOF));
		if (st.ttype == StreamTokenizer.TT_EOF && !this.endOfFileExpected) {
			// the file ends inside a declaration; without this, loops that wait for a ';' or a '}' would
			// read TT_EOF forever (#1034)
			throw new LoadException(ERROR_NET + " l." + ((st.lineno() < this.lineno) ? this.lineno : st.lineno())
					+ ": unexpected end of file");
		}
		return st.ttype;
	}

	/**
	 * Reads the token that starts the next declaration; the end of the file is normal here.
	 * @param st : tokenizer to parse the input
	 * @return the token at {@link StreamTokenizer#ttype}, possibly {@link StreamTokenizer#TT_EOF}
	 * @throws IOException
	 */
	private int getNextDeclaration(StreamTokenizer st) throws IOException {
		this.endOfFileExpected = true;
		try {
			return getNext(st);
		} finally {
			this.endOfFileExpected = false;
		}
	}


	/**
	 * Skips a block whose opening brace is the current token, with the blocks nested in it.
	 * Quoted strings are single tokens, so a brace inside a string does not count.
	 * @param st : tokenizer whose current token is "{"
	 * @param nodeName : name of the node the block is in, for the error message
	 * @throws LoadException if the file ends inside the block
	 * @throws IOException
	 * @return the token after the closing brace of the block (usually ";")
	 */
	protected int skipBlock(StreamTokenizer st, String nodeName) throws IOException, LoadException {
		int depth = 1;
		while (depth > 0) {
			getNext(st);
			if (st.ttype == StreamTokenizer.TT_EOF) {
				throw new LoadException(ERROR_NET + " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ ": end of file in node " + nodeName);
			} else if (st.ttype == '{') {
				depth++;
			} else if (st.ttype == '}') {
				depth--;
			}
		}
		return getNext(st);
	}

	/**
	* Reads and skips all tokens before next end of line token.
	*
	* @param tokenizer Stream tokenizer
	* @throws IOException EOF not found
	*/
	protected void readTillEOL(StreamTokenizer tokenizer) throws IOException {
		// Stop at the end of the stream too (#846): TT_EOF repeats forever, so waiting for TT_EOL
		// alone would hang on a file cut inside a comment line.
		int type;
		while ((type = tokenizer.nextToken()) != StreamTokenizer.TT_EOL && type != StreamTokenizer.TT_EOF) {
		}
		tokenizer.pushBack();
	}

	protected String formatString(String string) {
		return string.replace('\n', '#');
	}

	protected String unformatString(String string) {
		return string.replace('#', '\n');
	}

	/** Netica's 8-bit character set: the code of a non-ASCII character in a \XX escape (issue #111). */
	public static final Charset NETICA_CHARSET = Charset.forName("windows-1252");

	/**
	 * Reads the text of a DNE file (issue #111). Netica writes ASCII files (non-ASCII characters of
	 * strings as \XX escapes, see {@link #escapeString(String)}). Other bytes are read as UTF-8 if the
	 * file is valid UTF-8 (e.g. written by this class, or by UnBBayes with a UTF-8 default charset),
	 * or else as Windows-1252 (e.g. written by UnBBayes with a Windows-1252 default charset).
	 * @param input : the file
	 * @return the text of the file, without a byte order mark
	 * @throws IOException
	 */
	protected String readText(File input) throws IOException {
		byte[] bytes = Files.readAllBytes(input.toPath());
		String text;
		try {
			text = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(bytes)).toString();
		} catch (CharacterCodingException e) {
			text = new String(bytes, NETICA_CHARSET);
		}
		if (!text.isEmpty() && text.charAt(0) == (char) 0xFEFF) {
			text = text.substring(1);
		}
		return text;
	}

	/**
	 * Rewrites the quoted strings of a DNE text into the escapes that {@link StreamTokenizer} decodes
	 * (issue #111). Netica writes:
	 * <ul>
	 * <li>a backslash at the end of a line to continue a long string on the next line: the line break and
	 * the spaces and tabs that indent the next line are not part of the string (they are removed, and the
	 * line breaks are moved after the string, so that line numbers do not change);</li>
	 * <li>\| to end that indentation (so that a line of the string can start with spaces): removed;</li>
	 * <li>\XX, a backslash and two hexadecimal digits (uppercase), for the Windows-1252 code of a non-ASCII
	 * character: replaced by that character;</li>
	 * <li>\" for a quote, \\ for a backslash and \n for a line break: kept (StreamTokenizer decodes them).</li>
	 * </ul>
	 * Text outside strings, and "//" comments, are kept; {@code /# ... #/} comments are not.
	 * @param text : the text of a DNE file
	 * @return the text with the strings rewritten
	 */
	protected String normalizeStrings(String text) {
		StringBuilder ret = new StringBuilder(text.length());
		int length = text.length();
		int i = 0;
		while (i < length) {
			char c = text.charAt(i);
			if (c == '/' && i + 1 < length && text.charAt(i + 1) == '/') {
				// comment until the end of the line
				int end = i;
				while (end < length && text.charAt(end) != '\n' && text.charAt(end) != '\r') {
					end++;
				}
				ret.append(text, i, end);
				i = end;
			} else if (c == '/' && i + 1 < length && text.charAt(i + 1) == '#') {
				// a comment up to #/, which can have several lines: only its line breaks stay
				int end = text.indexOf("#/", i + 2);
				for (end = (end < 0) ? length : end + 2; i < end; i++) {
					if (text.charAt(i) == '\n' || text.charAt(i) == '\r') {
						ret.append(text.charAt(i));
					}
				}
			} else if (c == '"') {
				ret.append(c);
				i++;
				int lineBreaks = 0;	// removed from the string, written after it
				while (i < length) {
					c = text.charAt(i);
					if (c == '"' || c == '\n' || c == '\r') {
						// end of the string (StreamTokenizer also ends a string at a line break)
						break;
					}
					if (c != '\\' || i + 1 >= length) {
						ret.append(c);
						i++;
						continue;
					}
					char next = text.charAt(i + 1);
					if (next == '\n' || next == '\r') {
						// line continuation: skip the line break and the indentation of the next line
						i += 2;
						if (next == '\r' && i < length && text.charAt(i) == '\n') {
							i++;
						}
						lineBreaks++;
						while (i < length && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) {
							i++;
						}
					} else if (next == '|') {
						// end of the indentation
						i += 2;
					} else if (i + 2 < length && isUpperHexDigit(next) && isUpperHexDigit(text.charAt(i + 2))) {
						// \XX: a character of Netica's character set
						byte code = (byte) Integer.parseInt(text.substring(i + 1, i + 3), 16);
						char decoded = new String(new byte[] {code}, NETICA_CHARSET).charAt(0);
						if (decoded == '"' || decoded == '\\') {
							ret.append('\\').append(decoded);
						} else if (decoded == '\n') {
							ret.append("\\n");
						} else if (decoded == '\r') {
							ret.append("\\r");
						} else {
							ret.append(decoded);
						}
						i += 3;
					} else {
						// other escapes (e.g. \" \\ \n): StreamTokenizer decodes them
						ret.append(c).append(next);
						i += 2;
					}
				}
				if (i < length && text.charAt(i) == '"') {
					ret.append('"');
					i++;
				}
				for (int j = 0; j < lineBreaks; j++) {
					ret.append('\n');
				}
			} else {
				ret.append(c);
				i++;
			}
		}
		return ret.toString();
	}

	private static boolean isUpperHexDigit(char c) {
		return (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F');
	}
	
	/**
	 * Configures valid/invalid character ranges of stream tokenizer.
	 * By setting up using protected method, it becomes easier to extend this class
	 * @param st: StreamTokenizer to set up
	 */
	protected void setUpStreamTokenizer(StreamTokenizer st) throws IOException {
		
		st.resetSyntax();
		
		st.wordChars('A', 'Z');
		st.wordChars('a', '}');
		st.wordChars('\u00A0', '\u00FF'); // characters with accents
		st.wordChars('_', '_');
		st.wordChars('-', '-');
		st.wordChars('+', '+'); // Netica writes 1e+006 (#4118)
		st.wordChars('0', '9');
		st.wordChars('.', '.');
		st.wordChars('%', '%');
		st.ordinaryChars('(', ')');
		st.ordinaryChar(';');
		st.ordinaryChar('{');
		st.ordinaryChar('}');
		st.eolIsSignificant(false);
		st.quoteChar('"');
		st.slashSlashComments(true);
		//st.commentChar('%');
		
	}

	/**
	 * Start loading net{} header from .net specification file; iterating under 
	 * {@link DneIO#loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * in order to treat each declaration.
	 * {@link DneIO#loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * must ignore incompatible declaration.
	 * @param st
	 * @param net
	 * @throws IOException
	 */
	protected void loadNetHeader(StreamTokenizer st, SingleEntityNetwork net)
								throws IOException {
		
		getNext(st);
		if (st.ttype == '{') {
			getNext(st);
			while (st.ttype != '}') {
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
			getNext(st);
			getNext(st);
			net.setRadius(Double.parseDouble(st.sval) / 2);
		} else if (st.sval.equals("UnBBayes_Color_Utility")) {
			getNext(st);
			// the class-wide colours are not changed (issue #130); new utility nodes are cyan anyway
			Integer.parseInt(st.sval);
		} else if (st.sval.equals("UnBBayes_Color_Decision")) {
			getNext(st);
			// the class-wide colours are not changed (issue #130); new decision nodes are orange anyway
			Integer.parseInt(st.sval);
		} else if (st.sval.equals("UnBBayes_Color_Probabilistic_Description")) {
            getNext(st);
            // applied to the nodes of this network at the end of the load (issue #130)
            this.fileDescriptionRGB = Integer.parseInt(st.sval);
        } else if (st.sval.equals("UnBBayes_Color_Probabilistic_Explanation")) {
            getNext(st);
            this.fileExplanationRGB = Integer.parseInt(st.sval);
        }
		
	}
	
	/**
	 * If the current token is the "bnet" of the "bnet &lt;name&gt; {" declaration, reads the name
	 * of the network (a Netica identifier) into net. Otherwise, it does not move the token index.
	 * @param st : tokenizer responsible for reading the DNE file
	 * @param net :  the network to be filled
	 * @throws IOException
	 */
	protected void loadNetName(StreamTokenizer st, SingleEntityNetwork net) throws IOException {
		if (st.ttype == StreamTokenizer.TT_WORD && st.sval.equals("bnet")) {
			if (this.getNext(st) != StreamTokenizer.TT_WORD) {
				throw new LoadException(
						ERROR_NET
						+ " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ resource.getString("LoadException3"));
			}
			net.setName(st.sval);
		}
	}
	
	/**
	 * Called when the current token is a "param" outside nodes. If it starts a
	 * "param &lt;name&gt; {" declaration, a {@link LoadException} is thrown (issue #113): a param is
	 * a disconnected input node of a network fragment (e.g. the evidence models of the RNetica
	 * package), declared with states but no table, so the fragment is not a Bayesian network
	 * UnBBayes can represent (like the nodes of kind DISCONNECTED).
	 * Otherwise, the last token read is pushed back.
	 * @param st : tokenizer whose current token is "param"
	 * @throws LoadException if it is a "param" declaration
	 * @throws IOException
	 */
	protected void checkParamDeclaration(StreamTokenizer st) throws IOException, LoadException {
		if (this.getNext(st) == StreamTokenizer.TT_WORD) {
			String name = st.sval;
			if (this.getNext(st) == '{') {
				throw new LoadException(ERROR_NET + " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ ": param " + name + " is a disconnected input node of a network fragment (it has no table)."
						+ " UnBBayes does not support disconnected nodes");
			}
		}
		st.pushBack();
	}
	
	/**
	 * This method handles the "VISUAL" declaration of a DNE file.
	 * @param st : tokenizer responsible for reading the DNE file
	 * @param net :  the network to be filled
	 * @param networkBuilder : builder for generating new nodes or networks. This may be used by subclasses extending this method in order
	 * to create new nodes/networks whenever necessary.
	 * @throws IOException 
	 */
	protected void loadVisualDeclaration(StreamTokenizer st, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder) throws IOException {
		if (st.sval.equals("visual")) {
			// read name (identificator) of the "visual" declaration block, but ignore it
			if (this.getNext(st) != st.TT_WORD) {
				throw new LoadException(
						ERROR_NET
						+ " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ resource.getString("LoadException3"));
			}
			// read block initiator "{"
			this.getNext(st);
			if (st.ttype != '{') {
				throw new LoadException(
						ERROR_NET
						+ " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ resource.getString("LoadException3"));
			}
			// start reading visual content
			while (this.getNext(st) != st.TT_EOF) {
				// TODO actually reflect it into UnBBayes config, like node colors, etc
				if (st.ttype == '}') {
					// end of visual content
					// expect end of declaration ";"
					if (this.getNext(st) == ';') {
						// end of "visual" block
						break;
					} else {
						throw new LoadException(
								ERROR_NET
								+ " l."
								+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
								+ resource.getString("LoadException3"));
					}
				} else if (st.ttype == '{') {
					// This is beginning of an inner block. Read content until we find end of inner block, but ignore contents
					// TODO do not ignore content of inner "visual" block
					while(this.getNext(st) != st.TT_EOF) {
						// caution: this if-clause assumes the second term of AND expression is only evaluated if the first is true (this is the default in java)
						if (st.ttype == '}' && this.getNext(st) == ';') {	
							// end of inner block: "}" followed by ";"
							break;
						}
					}
				} else {
					// ignore reserved words and declarations in "<attribute> = <value>;" format
				}
			}
		}
	}
	
	/**
	 * If the current declaration is of type "node", loads that node (creating new instances
	 * using networkBuilder) and adds it to net. The node is built as a chance node, and
	 * rebuilt as a decision or utility node when its "kind" says so (see
	 * {@link #loadNodeDeclarationBody(StreamTokenizer, Node, SingleEntityNetwork, IProbabilisticNetworkBuilder)}).
	 * If declaration is not "node", it will not move the token index from st.
	 * @param st
	 * @param net
	 * @param networkBuilder
	 * @throws IOException
	 * @throws LoadException
	 */
	protected void loadNodeDeclaration (StreamTokenizer st, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder)
										throws IOException , LoadException{
		if (st.sval.equals("node")) {
				this.nodeDeclarationLine = getLine(st);
				Node auxNode = networkBuilder.getProbabilisticNodeBuilder().buildNode();

				getNext(st);
				auxNode.setName(st.sval);
				getNext(st);
				if (st.ttype == '{') {
//					boolean discrete = true;
					getNext(st);
					isDiscreteNode = true;
					this.loadNodeDeclarationBody(st, auxNode, net, networkBuilder);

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
	 * If the current declaration is "potential", treat that declaration and adds it
	 * to a node contained within net.
	 * If current declaration is not "potential", this method ignores it and remains the
	 * st untouched
	 * @param st
	 * @param net
	 * @throws IOException
	 * @throws LoadException
	 */
	protected void loadParents(StreamTokenizer st, Node node, SingleEntityNetwork net) 
											throws IOException , LoadException {
		
			IRandomVariable auxTableVar = null;
			PotentialTable auxPotentialTable = null;
			
			if (node instanceof IRandomVariable) {
				auxTableVar = (IRandomVariable) node;
				auxPotentialTable = (PotentialTable)auxTableVar.getProbabilityFunction();
				auxPotentialTable.addVariable(node);
			}

			Node parent;
			Edge edge;
			while (getNext(st) != ';') {
				parent = net.getNode(st.sval);
				if (parent == null) {
					// Netica declares the parents of a node before it, except the parents through
					// time-delay links of a dynamic network (issue #113), which UnBBayes does not support
					String line = ERROR_NET + " l." + ((st.lineno() < this.lineno)?this.lineno:st.lineno()) + ": ";
					if (st.sval.equals(node.getName())) {
						throw new LoadException(line + "node " + node.getName()
								+ " is its own parent, through a time-delay link (\"delays\" of a dynamic network)."
								+ " UnBBayes does not support dynamic networks");
					}
					throw new LoadException(line + "parent " + st.sval + " of node " + node.getName()
							+ " is not declared before it. Netica writes it so only for a time-delay link"
							+ " (\"delays\" of a dynamic network), which UnBBayes does not support");
				}
				edge = new Edge(parent, node);
				try {
					net.addEdge(edge);
				} catch (InvalidParentException e) {
					throw new LoadException(e.getMessage());
				}
			}
			
			/*
			 * Invert the parents in the table, to
			 * mantain consistency in the program.
			 * Internal pre-requisite.
			 */
			if (node instanceof IRandomVariable) {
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
			
	}
	
	/**
	 * Reads inside the node declaration and add node to net when necessary.
	 * 			node {[READS THIS CONTENT]}
	 * @param st
	 * @param node: node to be filled
	 * @param net : network where node will be inserted.
	 * @throws IOException
	 */
	protected void loadNodeDeclarationBody(StreamTokenizer st , Node node, SingleEntityNetwork net) throws IOException, LoadException {
		this.loadNodeDeclarationBody(st, node, net, DefaultProbabilisticNetworkBuilder.newInstance());
	}

	/**
	 * Reads inside the node declaration and add node to net when necessary.
	 * 			node {[READS THIS CONTENT]}
	 * <br/>
	 * The "kind" of the node (issue #85):
	 * <ul>
	 * <li>NATURE: a chance node (node itself). Its "belief" is the result that Netica last showed, with the evidence of that
	 * moment in it, so it is never read as the table. Without a table, all states are equally likely (#4140);</li>
	 * <li>DECISION: a decision node, built by networkBuilder. Its parents are information arcs.
	 * Its "functable" (the policy Netica writes after solving the network) and "belief" are ignored:
	 * UnBBayes computes the policy when it compiles the network;</li>
	 * <li>UTILITY: a utility node, built by networkBuilder, whose table is read from "functable"
	 * (numbers, the last parent varying fastest, as in "probs");</li>
	 * <li>CONSTANT: a chance node with one state and a table of 1 (as before #85). A CONSTANT node without
	 * states, such as a Netica title node, gets the state {@link #CONSTANT_STATE} (#621);</li>
	 * <li>ASSUME (old Netica files): a chance node;</li>
	 * <li>DISCONNECTED, ADVERSARY: not supported, a {@link LoadException} is thrown.</li>
	 * </ul>
	 * Netica writes "kind" first in a node. A DECISION or UTILITY kind after the "parents" of the
	 * node cannot be applied, so a {@link LoadException} is thrown then.
	 * @param st
	 * @param node: node to be filled. It is replaced by a node built by networkBuilder if its kind is DECISION or UTILITY.
	 * @param net : network where node will be inserted.
	 * @param networkBuilder : builds the decision and utility nodes
	 * @throws IOException
	 */
	protected void loadNodeDeclarationBody(StreamTokenizer st , Node node, SingleEntityNetwork net,
			IProbabilisticNetworkBuilder networkBuilder) throws IOException, LoadException {
		boolean isParentsDeclared = false;	// if true, the "parents" were read (so the node cannot be replaced anymore)
		boolean isConstantNode = false;	// if true, this node is a constant (i.e. do not represent random variable)
		boolean isTableRead = false;	// if true, the table of the node was read ("probs" or "functable") (#120)
		boolean hasEquation = false;	// if true, the node has an "equation", which isn't read (#4140)
		int stateTitlesLine = 0;	// line of "statetitles", for its warnings (#120)
		DneFinding finding = null;	// the "evidence", which needs the states (#4119)
		int findingLine = 0;
		
		// the entries of "states" and "statetitles" (null for an empty entry), if read (issue #113)
		this.stateIds = null;
		List<String> stateTitles = null;
		this.levels = new ArrayList<String>();
		int limitsLine = 0;
		int numbered = 0;	// "numstates", for a node without names and levels (#4119)
		boolean isStatesAdded = false;
		
		// the words of the current attribute that is not read, e.g. "user U1" before a block (#116)
		List<String> ignoredWords = new ArrayList<String>();
		
		while (st.ttype != '}') {
			if (st.ttype == StreamTokenizer.TT_EOF) {
				throw new LoadException(ERROR_NET + " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ ": end of file in node " + node.getName());
			}
			if (st.ttype == '"') {
				// a value (e.g. of a "comment" or a user field), never an attribute (issue #111)
				getNext(st);
				continue;
			}
			if (st.ttype == '{') {
				// a block that UnBBayes does not read, e.g. the user-defined fields "user U1 { ... };" (issue #113).
				// Its closing brace is not the end of the node.
				String kind = ignoredWords.isEmpty() ? "{" : ignoredWords.get(0);
				List<String> nodes = this.nodesWithIgnoredBlocks.get(kind);
				if (nodes == null) {
					nodes = new ArrayList<String>();
					this.nodesWithIgnoredBlocks.put(kind, nodes);
					this.ignoredBlockLines.put(kind, getLine(st));
				}
				if (!nodes.contains(node.getName())) {
					nodes.add(node.getName());
				}
				ignoredWords.clear();
				this.skipBlock(st, node.getName());
				continue;
			}
			if (!isStatesAdded && (st.sval.equals("parents") || st.sval.equals("probs") || st.sval.equals("functable"))) {
				isConstantNode |= addStates(node, stateTitles, numbered, isConstantNode); // the DneTokenizer puts them before these
				isStatesAdded = true;
			}
			if (st.sval.equals("whenchanged")) {
				// ignore
				while (getNext(st) != ';');
				getNext(st);
			} else if (st.sval.equals("title")) {
				getNext(st);
				node.setDescription(st.sval);
				getNext(st);
			} else if (st.sval.equals("discrete")) {
				getNext(st);
				isDiscreteNode = st.sval.equals("TRUE");
				getNext(st);
				// If discrete
			} else if (st.sval.equals("states")
					|| st.sval.equals("statetitles")) {

				List<String> entries = new ArrayList<String>();
				if (st.sval.equals("states")) {
					this.stateIds = entries;
				} else {
					stateTitles = entries;
					stateTitlesLine = getLine(st);
				}
				// read states until we find ';'
				// getNext shall not skip ',' and ';'
				String lastStateBeforeSplitter = null; // last state read until ','
				boolean isEmpty = true;
				for (int token = getNext(st, ',',';'); token != ';'; token = getNext(st, ',', ';')) {
					isEmpty = false;
					if (token == ',') {
						entries.add(lastStateBeforeSplitter);
						lastStateBeforeSplitter = null;
					} else {
						lastStateBeforeSplitter = st.sval;
					}
				}
				if (isEmpty) {
					throw new LoadException(refusal(getLine(st), "dneNoStates", node.getName()));
				}
				entries.add(lastStateBeforeSplitter);
				// If continuous, but in a discrete way
			} else if (st.sval.equals("levels")) {
				limitsLine = getLine(st);
				this.levels.clear();
				while (getNext(st) != ';') {
					this.levels.add(st.sval);
				}
			} else if (st.sval.equals("numstates") && ignoredWords.isEmpty()) {
				getNext(st);
				if (!st.sval.matches("0*[1-9]\\d{0,5}")) {
					throw new LoadException(refusal(getLine(st), "dneNoStates", node.getName()));
				}
				numbered = Integer.parseInt(st.sval);
				getNext(st);
			} else if (st.sval.equals("evidence") && ignoredWords.isEmpty()) { // not a name in another attribute, such as "inputs"
				findingLine = getLine(st);
				finding = readFinding(st);
			} else if (st.sval.equals("parents")) {
				loadParents(st, node, net);
				isParentsDeclared = true;
			} else if (st.sval.equals("delays")) {
				// the time delay of each link from a parent (dynamic networks, issue #113): all must be 0
				while (getNext(st) != ';') {
					if (st.ttype == StreamTokenizer.TT_WORD && !st.sval.matches("0+")) {
						throw new LoadException(ERROR_NET + " l."
								+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
								+ ": node " + node.getName() + " has a time-delay link (\"delays\" of a dynamic network)."
								+ " UnBBayes does not support dynamic networks");
					}
				}
				getNext(st);
			} else if ((st.sval.equals("probs") || st.sval.equals("functable") || st.sval.equals("belief"))
					&& node.getType() == Node.DECISION_NODE_TYPE) {
				// the policy (functable) and the expected utilities (belief) Netica computed.
				// UnBBayes computes them when it compiles the network: ignore.
				if (!st.sval.equals("belief")) {
					this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_DECISION_POLICY_IGNORED,
							node.getName(), getLine(st), node.getName(), st.sval));
				}
				while (getNext(st) != ';');
				getNext(st);
			} else if ((st.sval.equals("probs") || st.sval.equals("functable"))
					&& node.getType() == Node.UTILITY_NODE_TYPE) {
				loadUtilityTable(st, node);
				isTableRead = true;
			} else if (st.sval.equals("belief")) {
				// the probabilities or the expected utility Netica computed, with the evidence in them: never a table (#4140)
				while (getNext(st) != ';');
				getNext(st);
			} else if (st.sval.equals("probs") || st.sval.equals("functable")) {
				this.isTableEmpty = false;
				if (st.sval.equals("probs")) {
					loadPotentialDataOrdinal(st, node);
				} else {
					loadPotentialDataFuncTable(st, node);
				}
				isTableRead = !this.isTableEmpty; // "probs = ();" is no table
			} else if (st.sval.equals("visual")) {
				getNext(st); // The name of the visual
				getNext(st);
				if (st.ttype == '{') {
					// read the "center" of the block, not of its inner blocks (e.g. "link 1 { ... };"),
					// up to the closing brace of the block (issue #113)
					int depth = 1;
					while (depth > 0) {
						getNext(st);
						if (st.ttype == StreamTokenizer.TT_EOF) {
							throw new LoadException(ERROR_NET + " l."
									+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
									+ ": end of file in node " + node.getName());
						} else if (st.ttype == '{') {
							depth++;
						} else if (st.ttype == '}') {
							depth--;
						} else if (depth == 1 && st.ttype == StreamTokenizer.TT_WORD && st.sval.equals("center")) {
							getNext(st);
							int x = Integer.parseInt(st.sval);
							if (x <= 0) {
								x = Node.getDefaultWidth();
							}
							getNext(st);
							int y = Integer.parseInt(st.sval);
							if (y <= 0) {
								y = Node.getDefaultHeight();
							}
							node.setPosition(x, y);
						}
					}
					// the token after the block (";"): the node goes on until its own closing brace
					getNext(st);
				} else {
					throw new LoadException(
							ERROR_NET
							+ " l."
							+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
							+ resource.getString("LoadException3"));
				}
			} else if (st.sval.equals("kind")) {
				this.getNext(st);// read "=" and then the kind of node (e.g. CONSTANT, NATURE, etc.)
				String kind = st.sval;
				isConstantNode = isConstantNode || kind.equalsIgnoreCase("CONSTANT");
				if (kind.equalsIgnoreCase("DECISION") || kind.equalsIgnoreCase("UTILITY")) {
					boolean isDecision = kind.equalsIgnoreCase("DECISION");
					int type = isDecision ? Node.DECISION_NODE_TYPE : Node.UTILITY_NODE_TYPE;
					if (node.getType() != type) {
						if (isParentsDeclared) {
							throw new LoadException(ERROR_NET + " l."
									+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
									+ ": the kind " + kind + " of node " + node.getName()
									+ " must be declared before its parents");
						}
						Node built = (isDecision ? networkBuilder.getDecisionNodeBuilder()
								: networkBuilder.getUtilityNodeBuilder()).buildNode();
						built.setName(node.getName());
						built.setDescription(node.getDescription());
						built.setPosition(node.getPosition().getX(), node.getPosition().getY());
						if (isDecision) {
							for (int i = 0; i < node.getStatesSize(); i++) {
								built.appendState(node.getStateAt(i));
							}
						}
						node = built;
					}
				} else if (kind.equalsIgnoreCase("DISCONNECTED") || kind.equalsIgnoreCase("ADVERSARY")) {
					throw new LoadException(ERROR_NET + " l."
							+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
							+ ": node " + node.getName() + " has kind = " + kind
							+ ", which UnBBayes does not support (only NATURE, DECISION, UTILITY, CONSTANT and ASSUME)");
				} else if (!kind.equalsIgnoreCase("NATURE") && !kind.equalsIgnoreCase("CONSTANT")) {
					// e.g. ASSUME in old Netica files: load as a chance node
					Debug.println(getClass(), "Loading node " + node.getName() + " of kind " + kind + " as a chance node");
					this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_KIND_READ_AS_CHANCE, node.getName(),
							getLine(st), node.getName(), kind));
				}
				this.getNext(st);
			} else {
				// Ignore for now...
				// TODO treat other types of attributes
				if (st.sval.equals(";")) {
					ignoredWords.clear();
				} else if (st.ttype == StreamTokenizer.TT_WORD) {
					hasEquation |= ignoredWords.isEmpty() && st.sval.equals("equation");
					ignoredWords.add(st.sval);
				}
				getNext(st);
			}
		}
		if (!isStatesAdded) {
			isConstantNode |= addStates(node, stateTitles, numbered, isConstantNode);
		}
		if (this.stateIds != null || stateTitles != null) {
			checkRangesLeftOut(node, this.stateIds != null ? this.stateIds.size() : stateTitles.size(), this.levels, limitsLine);
		}
		if (finding != null && !isConstantNode) { // the number of a constant is its value, not evidence
			keepFinding(node, finding, findingLine); // before the titles, because it has the identifiers
		}
		if (stateIds != null && stateTitles != null) {
			// after the whole node, because a "functable" names the states by their identifiers
			this.applyStateTitles(node, stateIds, stateTitles, stateTitlesLine);
		}
		if (isConstantNode) {
			if (node.getStatesSize() == 0 && node.getType() == Node.PROBABILISTIC_NODE_TYPE) {
				// a title node (a text box, no "states") gets one state, so it can be saved (#621)
				node.appendState(CONSTANT_STATE);
			}
			// set the CPT of the node to 1
			this.setConstantCPT(node);
		} else if (!isTableRead && node.getType() == Node.PROBABILISTIC_NODE_TYPE) {
			// a chance node without a table: for Netica, its states are equally likely, except if it has an equation (#120, #4140)
			this.setEqualProbabilities(node);
			if (hasEquation) {
				if (this.nodesWithEquationOnly.isEmpty()) {
					this.equationOnlyLine = this.nodeDeclarationLine;
				}
				this.nodesWithEquationOnly.add(node.getName());
			} else {
				if (this.nodesWithoutTable.isEmpty()) {
					this.withoutTableLine = this.nodeDeclarationLine;
				}
				this.nodesWithoutTable.add(node.getName());
			}
		}
		net.addNode(node);
	}

	/** @return the value up to the ";", or null if there is none. All signs count: what isn't known here must not look like a state. */
	private DneFinding readFinding(StreamTokenizer st) throws IOException {
		List<String> words = new ArrayList<String>();
		while (st.nextToken() != ';') {
			if (st.ttype == StreamTokenizer.TT_WORD) {
				words.add(st.sval);
			} else if (st.ttype == '"') {
				words.add('"' + st.sval + '"');
			} else if (st.ttype == StreamTokenizer.TT_EOF) {
				st.pushBack();
				getNext(st); // throws that the file ends here
			} else if (st.ttype > ' ' && !(words.isEmpty() && st.ttype == '=')) {
				words.add(String.valueOf((char) st.ttype));
			}
		}
		st.pushBack();
		getNext(st);
		return words.isEmpty() ? null : new DneFinding(words);
	}

	private void keepFinding(Node node, DneFinding finding, int line) {
		boolean isDecision = node.getType() == Node.DECISION_NODE_TYPE;
		float[] weights = isDecision || node.getType() == Node.PROBABILISTIC_NODE_TYPE
				? finding.weights(namesInFile(node), this.levels, isDiscreteNode, isDecision) : null;
		if (weights != null) {
			if (this.evidenceWeights.isEmpty()) {
				this.evidenceLine = line;
			}
			this.evidenceWeights.put(node, Arrays.copyOf(weights, node.getStatesSize())); // the "absurd" state gets 0
			return;
		}
		if (this.evidenceNotUsed.isEmpty()) {
			this.nodeNotUsed = node.getName();
			this.notUsedLine = line;
		}
		this.evidenceNotUsed.add(node.getName() + " = " + finding);
	}

	/**
	 * Gives every state of the node the same probability, in every column of its table (#4140). The "absurd" state (see
	 * {@link #isToUseAbsurdState()}) gets 0, and 1 in the columns where a parent is in its own.
	 */
	private void setEqualProbabilities(Node node) {
		PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
		int states = node.getStatesSize();
		boolean hasAbsurdState = this.nodesWithAbsurdState.contains(node);
		float equal = 1f / (hasAbsurdState ? states - 1 : states);
		for (int cell = 0; cell < table.tableSize(); cell++) {
			boolean isAbsurdState = hasAbsurdState && cell % states == states - 1; // the states of the node itself vary fastest
			if (hasAbsurdState && this.isAbsurdStateLinearCoord(table, cell, true)) {
				table.setValue(cell, isAbsurdState ? 1f : 0f);
			} else {
				table.setValue(cell, isAbsurdState ? 0f : equal);
			}
		}
	}
	
	/**
	 * Adds the states of a node (#4119): those with a name; else a range between each two "levels", or, if the node is discrete, one
	 * for each level, with the number as its name; else as many as "numstates" says, with the names state0, state1 and so on, because
	 * Netica counts them from 0. The "absurd" state comes last (see {@link #isToUseAbsurdState()}), except on a decision.
	 * @return whether the node is a constant, because it has one state
	 */
	private boolean addStates(Node node, List<String> titles, int numbered, boolean isConstant) throws LoadException {
		if (node.getType() == Node.UTILITY_NODE_TYPE) {
			return false;
		}
		List<String> names = new ArrayList<String>();
		List<String> declared = this.stateIds != null ? this.stateIds : titles;
		this.hasStateNames = declared != null;
		if (declared != null) {
			for (String name : declared) {
				names.add(name != null ? name : "unknownState" + names.size());
			}
			if (isDiscreteNode && isToAppendLevelsToState()) {
				names.addAll(this.levels);
			}
		} else if (!this.levels.isEmpty() && isDiscreteNode) {
			for (String level : this.levels) { // a number can be there twice
				String name = level;
				for (int again = 2; names.contains(name); again++) {
					name = level + "_" + again;
				}
				names.add(name);
			}
		} else if (!this.levels.isEmpty()) {
			for (int i = 1; i < this.levels.size(); i++) {
				names.add(this.levels.get(i - 1) + "To" + this.levels.get(i));
			}
		} else if (!isConstant) {
			for (int i = 0; i < numbered; i++) {
				names.add("state" + i);
			}
		}
		if (names.isEmpty() && !isConstant) {
			throw new LoadException(refusal(this.nodeDeclarationLine, "dneNoStates", node.getName()));
		}
		names.forEach(node::appendState);
		if (names.size() > 1 && isToUseAbsurdState() && node.getType() != Node.DECISION_NODE_TYPE) {
			String absurdState = "absurd";
			for (int i = 0; this.indexOfState(node, absurdState) >= 0; i++) {
				absurdState = "absurd" + i;
			}
			node.appendState(absurdState);
			this.nodesWithAbsurdState.add(node);
		}
		return names.size() == 1;
	}

	/** @return how many states of the node are in the file */
	private int statesInFile(Node node) {
		return node.getStatesSize() - (this.nodesWithAbsurdState.contains(node) ? 1 : 0);
	}

	/** @return the states of the node being loaded, by their identifiers if it has them */
	private List<String> namesInFile(Node node) {
		List<String> names = new ArrayList<String>();
		int count = statesInFile(node);
		for (int i = 0; i < count; i++) {
			names.add(this.stateIds != null && this.stateIds.size() == count && this.stateIds.get(i) != null ? this.stateIds.get(i)
					: node.getStateAt(i));
		}
		return names;
	}

	private String refusal(int line, String key, Object... args) {
		return ERROR_NET + " l." + line + ": " + MessageFormat.format(resource.getString(key), args);
	}

	/**
	 * Remembers a node with names whose number ranges aren't used, for {@link #reportLeftOut()}. A discrete node has a value for
	 * each state there, not ranges; but one more limit than names can only be ranges, also without "discrete = FALSE".
	 */
	private void checkRangesLeftOut(Node node, int names, List<String> limits, int line) {
		int ranges = limits.size() - 1;
		if (ranges < 1 || isDiscreteNode && ranges != names) {
			return;
		}
		if (this.nodesWithRangesLeftOut.isEmpty()) {
			this.rangesLine = line;
		}
		this.nodesWithRangesLeftOut.add(node.getName());
		if (ranges != names) {
			this.nodesWithOtherCount.add(node.getName());
		}
	}

	/**
	 * Names the states of a node that has both "states" and "statetitles" (issue #113): a state is
	 * named by its title, as when there is no "states" line (so the names UnBBayes writes in
	 * "statetitles", see {@link #saveStates(PrintStream, Node)}, come back), or by its identifier if
	 * its title is empty. If the names would not be unique, or the lists have different sizes, the
	 * states are not renamed.
	 * @param node : node whose first states are named by ids (or titles, if "statetitles" came first)
	 * @param ids : the entries of "states", null for an empty entry
	 * @param titles : the entries of "statetitles", null for an empty entry
	 */
	protected void applyStateTitles(Node node, List<String> ids, List<String> titles) {
		this.applyStateTitles(node, ids, titles, 0);
	}

	/**
	 * As {@link #applyStateTitles(Node, List, List)}, with the line of "statetitles" for the warnings (#120).
	 * @param node : node whose first states are named by ids (or titles, if "statetitles" came first)
	 * @param ids : the entries of "states", null for an empty entry
	 * @param titles : the entries of "statetitles", null for an empty entry
	 * @param line : line of "statetitles" in the file, or 0 if not known
	 */
	protected void applyStateTitles(Node node, List<String> ids, List<String> titles, int line) {
		if (ids.size() != titles.size() || node.getStatesSize() < ids.size()) {
			Debug.println(getClass(), "Node " + node.getName() + " has " + ids.size() + " states and "
					+ titles.size() + " state titles: the titles are ignored");
			this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_STATE_TITLES_MISMATCH, node.getName(), line,
					node.getName(), ids.size(), titles.size()));
			return;
		}
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < ids.size(); i++) {
			String title = titles.get(i);
			String id = ids.get(i);
			names.add((title != null && !title.isEmpty()) ? title : ((id != null) ? id : node.getStateAt(i)));
		}
		Set<String> unique = new HashSet<String>(names);
		for (int i = ids.size(); i < node.getStatesSize(); i++) {
			unique.add(node.getStateAt(i));	// e.g. the "absurd" state
		}
		if (unique.size() != node.getStatesSize()) {
			Debug.println(getClass(), "The state titles of node " + node.getName()
					+ " are not unique: the states keep their identifiers");
			this.addLoadWarning(LoadWarning.create(LoadWarning.DNE_STATE_TITLES_DUPLICATE, node.getName(), line,
					node.getName(), String.join(", ", names)));
			return;
		}
		for (int i = 0; i < names.size(); i++) {
			node.setStateAt(names.get(i), i);
		}
	}
	
	/**
	 * Forces the CPT of a node to constant. It assumes that the node has only 1 state
	 * @param node
	 */
	protected void setConstantCPT(Node node) {
		// remove all states if there are more than 1
		while (node.getStatesSize() > 1) {
			Debug.println(getClass(), "Found constant node " + node + " with more than 1 state.");
			node.removeLastState();
		}
		// force the CPT of the node to 1
		if (node instanceof ProbabilisticNode) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, 1f);
			}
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

		int line = getLine(st);
		int states = statesInFile(node);
		List<Float> values = new ArrayList<Float>();
		boolean hasUndefined = false;
		while (getNext(st) != ';') {
			if (st.sval.equalsIgnoreCase("@imposs")) {
				if (!isToUseAbsurdState()) {
					// cannot represent @Imposs without using the absurd state.
					throw new HasImpossProbDeclarationException(
							ERROR_NET
							+ " l."
							+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
							+ resource.getString("LoadException4"));
				}
				// @Imposs is represented in unbbayes as absurd with 100% probability and all other states with 0% probability
				values.add(0f);
			} else if (st.sval.equalsIgnoreCase("@undef")) {
				values.add(Float.NaN);
				hasUndefined = true;
			} else {
				try {
					values.add(Float.parseFloat(st.sval));
				} catch (NumberFormatException e) {
					throw new LoadException(refusal(getLine(st), "dneNotANumber", node.getName(), st.sval));
				}
			}
		}
		if (values.isEmpty()) {
			this.isTableEmpty = true;
			return;
		}
		checkCount(node, auxPotentialTable, values.size(), states, line);
		if (hasUndefined) {
			for (int column = 0; column < values.size(); column += states) {
				List<Float> cells = values.subList(column, column + states);
				if (cells.contains(Float.NaN)) { // equals, not ==, so it finds it
					Collections.fill(cells, 1f / states);
				}
			}
			addUndefined(node, line);
		}

		int nDim = 0;
		
		float probSum = 0f;			// sum of a column in cpt (the sum is usually 1, except for cpts having tags instead of numbers, like "@imposs").
		for (float value : values) {
			/*
			 * if isToUseAbsurdState() == true, the following routine should fill the cpt as the following example:
			 * 
			 * CPT in the dmp file (note: t = true, f = false, I = @Imposs):
			 * 
			 * 		t		t		f		f
			 * 		t		f		t		f
			 * 	t	.1		.2		I		.4
			 * 	f	.9		.8		I		.6
			 * 
			 * CPT in UnBBayes (note: "a" represents the "absurd" state):
			 * 
			 * 		t		t		t		f		f		f		a		a		a
			 * 		t		f		a		t		f		a		t		f		a
			 * t	.1		.2		0		0		.4		0		0		0		0
			 * f	.9		.8		0		0		.6		0		0		0		0
			 * a	0		0		1		1		0		1		1		1		1
			 * 
			 * The basic rules for filling the CPT in unbbayes were: 
			 * 	1 - if parent state is "absurd", then the probability of "absurd" is 100% for this node
			 * 	2 - if the dmp is using @imposs as the probability value, then the probability of absurd is 100% for this node
			 */
			// NOTE: we are assuming that all nodes contain at least 1 state other than the absurd
			auxPotentialTable.setValue(
					nDim++,
					value);
			probSum += value;	// update the sum of probability of that column
			
			// if the absurd state is present, then each node has 1 additional state, so we should increment nDim properly
			if (isAbsurdStateLinearCoord(auxPotentialTable, nDim, false)) {
				// only the main node (i.e. auxPotentialTable.getVariableAt(0)) is in absurd state
				// prob of being absurd is 1 - sum of other cells in the same column 
				// if we find @imposs, which is considered to be 0%, absurd becomes 100%
				auxPotentialTable.setValue(
						nDim++,
						1 - probSum);
				probSum = 0f;	// reset probSum
			}
			while (isAbsurdStateLinearCoord(auxPotentialTable, nDim, true)) {
				// this is a column in which a parent is in absurd state. Fill all values with 0 except for the last column (main node := absurd), which will be 1.
				auxPotentialTable.setValue(nDim++,0);	// again, we are assuming that all nodes contain at least 1 state other than the absurd
				if (auxPotentialTable.getMultidimensionalCoord(nDim)[0] == auxPotentialTable.getVariableAt(0).getStatesSize() - 1) {
					// in this column, the main node is in absurd state. This is supposedly the last cell in the column
					auxPotentialTable.setValue(nDim++,1);
				}
			}
		}
	}
	
	/** Refuses a table with another number of values than its node and its parents need, instead of filling it up with zeros. */
	private void checkCount(Node node, PotentialTable table, int values, int perCase, int line) throws LoadException {
		long needed = perCase;
		for (int i = 1; i < table.getVariablesSize(); i++) {
			needed *= statesInFile((Node) table.getVariableAt(i));
		}
		if (values != needed) {
			throw new LoadException(refusal(line, "dneTableSize", node.getName(), values, needed));
		}
	}

	private void addUndefined(Node node, int line) {
		if (this.nodesWithUndefined.isEmpty()) {
			this.undefinedLine = line;
		}
		this.nodesWithUndefined.add(node.getName());
	}

	/**
	 * @param word an entry of a "functable": a state by its name, {@code #0} for the first one, its number without the sign, as older
	 * files have it, or, if the node has ranges, a number in one of them
	 * @return the index of the state
	 */
	private int stateOf(Node node, String word, int line) throws LoadException {
		int count = statesInFile(node);
		int state = -1;
		if (this.hasStateNames) { // else a number is not a name: "2" is the third state, also if one has the value 2
			state = namesInFile(node).indexOf(word);
			state = state < 0 ? indexOfState(node, word) : state; // in another case, or by its title
		}
		if (state < 0 && word.matches("#?\\d{1,9}") && (isDiscreteNode || word.startsWith("#"))) {
			state = Integer.parseInt(word.replace("#", ""));
		} else if (state < 0 && !isDiscreteNode) {
			float[] weights = new DneFinding(Collections.singletonList(word)).weights(namesInFile(node), this.levels, false, true);
			for (int i = 0; weights != null && i < count; i++) {
				state = weights[i] > 0 ? i : state;
			}
		}
		if (state < 0 || state >= count) {
			throw new LoadException(refusal(line, "dneNoSuchState", node.getName(), word));
		}
		return state;
	}

	/**
	 * Loads potential declaration's content assuming it is declaring
	 * deterministic declaration (i.e. only 1 and 0)
	 * @param st
	 * @param node
	 * @throws LoadException
	 * @throws IOException
	 */
	protected void loadPotentialDataFuncTable(StreamTokenizer st, Node node)
								throws LoadException , IOException {
		
		PotentialTable auxPotentialTable = (PotentialTable)((IRandomVariable)node).getProbabilityFunction();
		
		
		if (node.getType() == Node.DECISION_NODE_TYPE) {
			throw new LoadException(
				ERROR_NET
					+ " l."
					+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
					+ resource.getString("LoadException4"));
		}

		// the while loop below assumes that the potential tables are initialized with zeros.
		// this may not be true when using special implementations, such as the proxy tables, 
		// so make sure table contains only zeros.
		auxPotentialTable.fillTable(0);
		
		int line = getLine(st);
		List<Integer> entries = new ArrayList<Integer>(); // the index of a state; -1 for @undef
		while (getNext(st) != ';') {
			if (st.sval.equalsIgnoreCase("@imposs")) {
				if (!isToUseAbsurdState()) {
					throw new HasImpossProbDeclarationException(ERROR_NET + " l." + getLine(st) + resource.getString("LoadException4"));
				}
				entries.add(node.getStatesSize() - 1); // the "absurd" state
			} else {
				entries.add(st.sval.equalsIgnoreCase("@undef") ? -1 : stateOf(node, st.sval, getLine(st)));
			}
		}
		if (entries.isEmpty()) {
			this.isTableEmpty = true;
			return;
		}
		checkCount(node, auxPotentialTable, entries.size(), 1, line);
		if (entries.contains(-1)) {
			addUndefined(node, line);
		}

		int cptIndex = 0;
		for (int indexOfStateToSetTo1 : entries) {
			// convert cptIndex to multi-dimensional coordinate (so that we can use indexOfStateToSetTo1 directly)
			int[] multidimensionalCoord = auxPotentialTable.getMultidimensionalCoord(cptIndex);
			
			if (indexOfStateToSetTo1 < 0) {
				for (int i = 0; i < statesInFile(node); i++) {
					multidimensionalCoord[0] = i;
					auxPotentialTable.setValue(auxPotentialTable.getLinearCoord(multidimensionalCoord), 1f / statesInFile(node));
				}
			} else {
				// make the state of main node (i.e. auxPotentialTable.getVariableAt(0)) to point to indexOfStateToSetTo1
				multidimensionalCoord[0] = indexOfStateToSetTo1;
				
				// set the cell (of the CPT) of that state to 1. Note: by default, all other cells are supposedly 0.
				auxPotentialTable.setValue(auxPotentialTable.getLinearCoord(multidimensionalCoord), 1);
			}
			
			// move multidimensionalCoord to the end of the column, convert to linear coordinate and increment 1, so that we reach first cell of next column.
			multidimensionalCoord[0] = auxPotentialTable.getVariableAt(0).getStatesSize()-1;
			cptIndex = auxPotentialTable.getLinearCoord(multidimensionalCoord) + 1;
			
			// the next iteration will update next column of the cpt
			
			// make sure that columns with the parents in "absurd" state are filled consistently
			while (isAbsurdStateLinearCoord(auxPotentialTable, cptIndex, true)) {
				// this is a column in which a parent is in absurd state. Fill all values with 0 except for the last column (main node := absurd), which will be 1.
				auxPotentialTable.setValue(cptIndex++,0);	// again, we are assuming that all nodes contain at least 1 state other than the absurd
				if (auxPotentialTable.getMultidimensionalCoord(cptIndex)[0] == auxPotentialTable.getVariableAt(0).getStatesSize() - 1) {
					// in this column, the main node is in absurd state. This is supposedly the last cell in the column
					auxPotentialTable.setValue(cptIndex++,1);
				}
			}
		}
	}
	
	/**
	 * Loads the table of a utility node from a "functable" (or "probs") declaration: numbers,
	 * nested in parentheses by parent, the last parent varying fastest (issue #85).
	 * The cells in which a parent is in the absurd state (see {@link #isToUseAbsurdState()}) are 0.
	 * @param st
	 * @param node : the utility node
	 * @throws LoadException if a value is not a number, or the number of values is not the size of the table
	 * @throws IOException
	 */
	protected void loadUtilityTable(StreamTokenizer st, Node node) throws LoadException, IOException {
		PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
		table.fillTable(0);
		int index = 0;
		while (getNext(st) != ';') {
			while (index < table.tableSize() && isAbsurdStateLinearCoord(table, index, true)) {
				table.setValue(index++, 0);
			}
			if (index >= table.tableSize()) {
				throw new LoadException(ERROR_NET + " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ ": utility node " + node.getName() + " has more than " + table.tableSize() + " values");
			}
			try {
				table.setValue(index++, Float.parseFloat(st.sval));
			} catch (NumberFormatException e) {
				throw new LoadException(ERROR_NET + " l."
						+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
						+ ": utility node " + node.getName() + " has the value " + st.sval + ", which is not a number");
			}
		}
		while (index < table.tableSize() && isAbsurdStateLinearCoord(table, index, true)) {
			table.setValue(index++, 0);
		}
		if (index != table.tableSize()) {
			throw new LoadException(ERROR_NET + " l."
					+ ((st.lineno() < this.lineno)?this.lineno:st.lineno())
					+ ": utility node " + node.getName() + " has " + index + " values instead of " + table.tableSize());
		}
	}
	
	/**
	 * This method is used in {@link #loadPotentialDataOrdinal(StreamTokenizer, Node)}
	 * in order to verify if the current cell of the CPT is representing the probability for the
	 * "absurd" state of some variable in the CPT.
	 * @param table : table being analyzed. If null, the method will return false
	 * (there is no way it is in absurd state, if there is no table to analyze).
	 * @param linearCoord : the linear coordinate of the values in table
	 * @param isToIgnoreMainNode : if true, the node {@link PotentialTable#getVariableAt(0)} of the argument "table" will be ignored.
	 * @return true if linearCoord is pointing to any absurd state. The absurd state is always
	 * the last state of a node if {@link #isToUseAbsurdState()} is true. Nodes without the absurd
	 * state (e.g. decision nodes, utility nodes and nodes with one state) are never in the absurd state.
	 */
	protected boolean isAbsurdStateLinearCoord(PotentialTable table, int linearCoord, boolean isToIgnoreMainNode) {
		// initial assertions
		if (!isToUseAbsurdState()) {
			// automatically false, because the absurd state is supposedly absent if isToUseAbsurdState() == false
			return false;
		}
		if (table == null) {
			// consider that there is no way it is in absurd state, if there is no table to analyze.
			return false;
		}
		
		// turn the linear coordinate into a multi-dimensional coordinate
		int[] multidimensionalCoord = table.getMultidimensionalCoord(linearCoord);

		// if isToIgnoreMainNode == true, start from variable 1 instead of variable 0 (i.e. do not consider the index 0, which is the main node).
		for (int i = (isToIgnoreMainNode?1:0); i < table.getVariablesSize(); i++) {
			// check that multidimensionalCoord of the current variable is pointing to the last state (i.e. absurd state)
			if (this.nodesWithAbsurdState.contains(table.getVariableAt(i))
					&& multidimensionalCoord[i] == table.getVariableAt(i).getStatesSize()-1) {
				// if at least 1 node is in the absurd state (last state of that node), then return true
				return true;
			}
		}
		// no node in the coordinate is pointing to the last state
		return false;
	}
	
	/**
	 * @return : the index of the state. -1 if not present
	 * @param node : node to look for state
	 * @param state : name of the state to look for
	 */
	private int indexOfState(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equalsIgnoreCase(state)) {
				return i;
			}
		}
		return -1;
	}
	
	/**
	 * The longest name Netica accepts for a network, a node or a state.
	 */
	public static final int MAX_NETICA_ID_LENGTH = 30;

	/**
	 * Name of the one state given to a CONSTANT node that declares no states, such as a Netica title node
	 * (a text box: {@code kind = CONSTANT; discrete = FALSE;}). Without a state such a node could not be saved in
	 * any format (issue #621).
	 */
	public static final String CONSTANT_STATE = "constant";
	
	/**
	 * Fills the PrintStream with the header of a DNE file and the "bnet &lt;name&gt; {" declaration.
	 * @param stream: stream to write to
	 * @param net: network to be saved to stream
	 */
	protected void saveNetHeader(PrintStream stream, SingleEntityNetwork net) {
		stream.println("// ~->[DNET-1]->~");
		stream.println();
		stream.println("// File created by UnBBayes.");
		stream.println();
		stream.println("bnet " + toNeticaId(net.getName(), new HashSet<String>()) + " {");
		stream.println("autoupdate = TRUE;");
		stream.println();
	}
	
	/**
	 * Says what {@link #save(File, Graph)} does with a node whose table is calculated from a distribution (issue #2803).
	 * @param statesOnly true to save its states and its table, without the distribution; false, the default, to refuse the network,
	 * so that nobody loses a distribution without a word
	 */
	public void setStatesOnly(boolean statesOnly) {
		this.isStatesOnly = statesOnly;
	}

	/**
	 * Checks that a node can be saved in a DNE file: discrete chance nodes, decision nodes and utility nodes can (issue #85).
	 * @param node : node to check
	 * @throws IllegalArgumentException if the node cannot be saved
	 */
	protected void checkNodeCanBeSaved(Node node) {
		String kind = null;
		if (node instanceof ContinuousNode) {
			kind = "continuous";
		} else if (node.getType() == Node.DECISION_NODE_TYPE) {
			if (node.getStatesSize() <= 0) {
				kind = "decision (without states)";
			}
		} else if (node.getType() == Node.UTILITY_NODE_TYPE) {
			if (!(node instanceof IRandomVariable)) {
				kind = "utility (without table)";
			}
		} else if (!(node instanceof IRandomVariable) || node.getStatesSize() <= 0) {
			kind = "non-discrete";
		}
		if (!isStatesOnly && !NumericPartText.of(node).isEmpty()) {
			throw new IllegalArgumentException("Cannot save the distribution of node " + node.getName()
					+ " in the Netica .dne format, which has only states and tables. Save the network as .net or .xml instead.");
		}
		if (kind != null) {
			throw new IllegalArgumentException("Cannot save the " + kind + " node " + node.getName()
					+ " in the Netica .dne format: only discrete chance, decision and utility nodes are supported");
		}
	}
	
	/**
	 * Converts a name to a Netica identifier: letters, digits and "_", starting with a letter,
	 * at most {@link #MAX_NETICA_ID_LENGTH} characters, and not in usedIds.
	 * @param name : name to convert
	 * @param usedIds : identifiers already used in the same scope. The returned identifier is added to it.
	 * @return name itself if it is a Netica identifier not used yet, or else a changed name
	 */
	protected String toNeticaId(String name, Set<String> usedIds) {
		StringBuilder id = new StringBuilder();
		if (name != null) {
			for (int i = 0; i < name.length(); i++) {
				char c = name.charAt(i);
				id.append(((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) ? c : '_');
			}
		}
		if (id.length() == 0 || !Character.isLetter(id.charAt(0))) {
			id.insert(0, 'N');
		}
		if (id.length() > MAX_NETICA_ID_LENGTH) {
			id.setLength(MAX_NETICA_ID_LENGTH);
		}
		String base = id.toString();
		String ret = base;
		for (int suffix = 2; usedIds.contains(ret); suffix++) {
			String end = "_" + suffix;
			ret = base.substring(0, Math.min(base.length(), MAX_NETICA_ID_LENGTH - end.length())) + end;
		}
		usedIds.add(ret);
		return ret;
	}
	
	/**
	 * @return the string between double quotes, escaped by {@link #escapeString(String)}.
	 */
	protected String quote(String string) {
		return "\"" + escapeString(string) + "\"";
	}

	/**
	 * Escapes a string as Netica does in quoted strings (issue #111): a backslash as \\, a double quote
	 * as \", a line break (LF, CRLF or CR) as \n, and a non-ASCII character of Windows-1252
	 * ({@link #NETICA_CHARSET}) as a backslash and the two hexadecimal digits of its code (e.g. \E9 for
	 * an e with acute accent). Characters outside Windows-1252 are kept (the file is written in UTF-8).
	 * Other characters, including tabs, are kept.
	 * @param string : string to escape. Null is the empty string.
	 * @return the escaped string, without the quotes
	 */
	public static String escapeString(String string) {
		if (string == null) {
			return "";
		}
		CharsetEncoder encoder = NETICA_CHARSET.newEncoder();
		StringBuilder ret = new StringBuilder(string.length());
		for (int i = 0; i < string.length(); i++) {
			char c = string.charAt(i);
			if (c == '\\') {
				ret.append("\\\\");
			} else if (c == '"') {
				ret.append("\\\"");
			} else if (c == '\n') {
				ret.append("\\n");
			} else if (c == '\r') {
				if (i + 1 < string.length() && string.charAt(i + 1) == '\n') {
					i++;	// CRLF
				}
				ret.append("\\n");
			} else if (c < 0x80 || !encoder.canEncode(c)) {
				ret.append(c);
			} else {
				ret.append('\\').append(String.format("%02X", NETICA_CHARSET.encode(String.valueOf(c)).get() & 0xFF));
			}
		}
		return ret.toString();
	}
	
	/**
	 * @return the nodes of the network, each node after its parents
	 * (the loader resolves the parents of a node when it reads the node). The nodes that likelihood evidence added
	 * are left out (#3972).
	 */
	protected List<Node> parentsFirst(SingleEntityNetwork net) {
		List<Node> ordered = new ArrayList<Node>();
		Set<Node> visited = new HashSet<Node>();
		for (Node node : net.getOwnNodes()) {
			this.addParentsFirst(node, ordered, visited);
		}
		return ordered;
	}
	
	private void addParentsFirst(Node node, List<Node> ordered, Set<Node> visited) {
		if (visited.add(node)) {
			for (Node parent : node.getParents()) {
				this.addParentsFirst(parent, ordered, visited);
			}
			ordered.add(node);
		}
	}
	
	/**
	 * Writes to a PrintStream a "node &lt;name&gt; { ... };" declaration.
	 * @param stream
	 * @param node : node to write
	 * @param ids : the Netica identifier of each node of the network
	 */
	protected void saveNodeDeclaration(PrintStream stream, Node node, Map<Node, String> ids) {
		stream.println("node " + ids.get(node) + " {");
		boolean isDecision = node.getType() == Node.DECISION_NODE_TYPE;
		boolean isUtility = node.getType() == Node.UTILITY_NODE_TYPE;
		if (isUtility) {
			// a utility node has no states: its table has one value per configuration of its parents
			stream.println("\tkind = UTILITY;");
			stream.println("\tdiscrete = FALSE;");
			stream.println("\tmeasure = RATIO;");
			stream.println("\tchance = DETERMIN;");
		} else if (isDecision) {
			stream.println("\tkind = DECISION;");
			stream.println("\tdiscrete = TRUE;");
			stream.println("\tchance = DETERMIN;");
		} else {
			stream.println("\tkind = NATURE;");
			stream.println("\tdiscrete = TRUE;");
			stream.println("\tchance = CHANCE;");
		}
		if (!isUtility) {
			this.saveStates(stream, node);
		}
		
		if (isDecision) {
			// the information arcs. A decision has no table: UnBBayes computes the policy when it compiles.
			StringBuilder parents = new StringBuilder();
			for (Node parent : node.getParents()) {
				parents.append(parents.length() > 0 ? ", " : "").append(ids.get(parent));
			}
			stream.println("\tparents = (" + parents + ");");
		} else {
			// the parents, in the order of the table: the first parent varies slowest
			PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
			StringBuilder parents = new StringBuilder();
			for (int i = table.variableCount() - 1; i > 0; i--) {
				parents.append(parents.length() > 0 ? ", " : "").append(ids.get(table.getVariableAt(i)));
			}
			stream.println("\tparents = (" + parents + ");");
			if (isUtility) {
				// the utility node itself is the variable 0 of its table, with 1 state: the parents vary fastest from variable 1
				stream.println("\tfunctable = ");
				stream.println("\t\t" + this.probs(table, table.variableCount() - 1, 0, "\t\t", Math.min(1, table.variableCount() - 1)) + ";");
			} else {
				stream.println("\tprobs = ");
				stream.println("\t\t" + this.probs(table, table.variableCount() - 1, 0, "\t\t") + ";");
			}
		}
		
		if (node.getDescription() != null) {
			stream.println("\ttitle = " + this.quote(node.getDescription()) + ";");
		}
		// the loader expects the "visual" block at the end of the node
		stream.println("\tvisual V1 {");
		stream.println("\t\tcenter = (" + (int) node.getPosition().getX() + ", " + (int) node.getPosition().getY() + ");");
		stream.println("\t\t};");
		stream.println("\t};");
		stream.println();
	}
	
	/**
	 * Writes the "states" of a node, and their original names in "statetitles" if they are not Netica identifiers.
	 * @param stream
	 * @param node
	 */
	protected void saveStates(PrintStream stream, Node node) {

		// states, and their original names if they are not Netica identifiers
		Set<String> usedStateIds = new HashSet<String>();
		StringBuilder states = new StringBuilder();
		StringBuilder titles = new StringBuilder();
		boolean isStateChanged = false;
		for (int i = 0; i < node.getStatesSize(); i++) {
			String state = node.getStateAt(i);
			String stateId = this.toNeticaId(state, usedStateIds);
			isStateChanged = isStateChanged || !stateId.equals(state);
			states.append(i > 0 ? ", " : "").append(stateId);
			titles.append(i > 0 ? ", " : "").append(this.quote(state));
		}
		stream.println("\tstates = (" + states + ");");
		if (isStateChanged) {
			stream.println("\tstatetitles = (" + titles + ");");
		}
	}
	
	/**
	 * @param table : the table to write
	 * @param variable : index of the variable of the table that the parentheses being written enclose
	 * (the main node, whose states vary fastest, is index 0)
	 * @param offset : linear index of the first cell enclosed
	 * @param indent : what precedes the opening parenthesis on its line (tabs and spaces)
	 * @return the cells of the table in the nested parentheses of the "probs" declaration
	 */
	protected String probs(PotentialTable table, int variable, int offset, String indent) {
		return this.probs(table, variable, offset, indent, 0);
	}
	
	/**
	 * @param table : the table to write
	 * @param variable : index of the variable of the table that the parentheses being written enclose
	 * @param offset : linear index of the first cell enclosed
	 * @param indent : what precedes the opening parenthesis on its line (tabs and spaces)
	 * @param innermost : index of the variable whose values are listed in the innermost parentheses.
	 * 0 for "probs" (a probability per state of the node); 1 for the "functable" of a utility node, whose variable 0
	 * (the utility node itself, with 1 state) is not written. The variables below innermost must have 1 state.
	 * @return the cells of the table in nested parentheses
	 */
	protected String probs(PotentialTable table, int variable, int offset, String indent, int innermost) {
		StringBuilder ret = new StringBuilder("(");
		if (variable == innermost) {
			int stride = 1;
			for (int i = 0; i < variable; i++) {
				stride *= table.getVariableAt(i).getStatesSize();
			}
			for (int i = 0; i < table.getVariableAt(variable).getStatesSize(); i++) {
				ret.append(i > 0 ? ", " : "").append(table.getValue(offset + i * stride));
			}
		} else {
			int stride = 1;
			for (int i = 0; i < variable; i++) {
				stride *= table.getVariableAt(i).getStatesSize();
			}
			for (int i = 0; i < table.getVariableAt(variable).getStatesSize(); i++) {
				ret.append(i > 0 ? ",\n" + indent + " " : "").append(this.probs(table, variable - 1, offset + i * stride, indent + " ", innermost));
			}
		}
		return ret.append(")").toString();
	}
	
	/**
	 * @return SUPPORTED_EXTENSIONS_LOAD[0].equalsIgnoreCase(extension) && isLoadOnly;
	 * {@link #save(File, Graph)} writes the Netica syntax since issue #83 (influence diagrams since issue #85), but this still
	 * returns false for saving (so the GUI does not offer it) until the saved files are checked in Netica.
	 */
	public boolean supports(String extension, boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS[0].equalsIgnoreCase(extension) && isLoadOnly;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return isLoadOnly?SUPPORTED_EXTENSIONS:null;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#getSupportedFilesDescription(boolean)
	 */
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return isLoadOnly?"Netica (.dne)":null;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.BaseIO#supports(java.io.File, boolean)
	 */
	public boolean supports(File file, boolean isLoadOnly) {
		String fileExtension = null;
		try {
			int index = file.getName().lastIndexOf(".");
			if (index >= 0) {
				fileExtension = file.getName().substring(index + 1);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not retrieve file extension" + file, e);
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
	
	/**
	 * If true, {@link #loadNodeDeclarationBody(StreamTokenizer, Node, SingleEntityNetwork)}
	 * will automatically add the "absurd" state to all nodes, to consistently
	 * represent impossible probability distribution (e.g. the @Absurd
	 * tag in {@link #loadPotentialDataOrdinal(StreamTokenizer, Node)}).
	 * @param isToUseAbsurdState the isToUseAbsurdState to set
	 */
	public void setToUseAbsurdState(boolean isToUseAbsurdState) {
		this.isToUseAbsurdState = isToUseAbsurdState;
	}

	/**
	 * If true, {@link #loadNodeDeclarationBody(StreamTokenizer, Node, SingleEntityNetwork)}
	 * will automatically add the "absurd" state to all nodes, to consistently
	 * represent impossible probability distribution (e.g. the @Absurd
	 * tag in {@link #loadPotentialDataOrdinal(StreamTokenizer, Node)}).
	 * @return the isToUseAbsurdState
	 */
	public boolean isToUseAbsurdState() {
		return isToUseAbsurdState;
	}

	/**
	 * @return the isToAppendLevelsToState : if true, then if a node block has a "levels" statement, then entries in
	 * such statements will be appended to discrete node's states. If false, then levels statements for discrete nodes will be ignored.
	 */
	public boolean isToAppendLevelsToState() {
		return isToAppendLevelsToState;
	}

	/**
	 * 
	 * @param isToAppendLevelsToState the isToAppendLevelsToState to set. If true, then if a node block has a "levels" statement, then entries in
	 * such statements will be appended to discrete node's states. If false, then levels statements for discrete nodes will be ignored.
	 */
	public void setToAppendLevelsToState(boolean isToAppendLevelsToState) {
		this.isToAppendLevelsToState = isToAppendLevelsToState;
	}

	/**
	 * This is just a subclass of IOException
	 * thrown when {@link DneIO#loadPotentialDataOrdinal(StreamTokenizer, Node)}
	 * detects a @Imposs tag
	 * @author Shou Matsumoto
	 */
	public class HasImpossProbDeclarationException extends IOException {
		private static final long serialVersionUID = 5193370925842884205L;
		public HasImpossProbDeclarationException() {
			super();
		}
		public HasImpossProbDeclarationException(String message, Throwable cause) {
			super(message, cause);
		}
		public HasImpossProbDeclarationException(String message) {
			super(message);
		}
		public HasImpossProbDeclarationException(Throwable cause) {
			super(cause);
		}
	}
}