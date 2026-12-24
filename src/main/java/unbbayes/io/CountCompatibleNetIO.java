package unbbayes.io;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.builder.IProbabilisticNetworkBuilder;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.UtilityNode;

/**
 * This is an extension to {@link NetIO} so that
 * parameters of Dirichlet-Multinomial distribution
 * (counts used for parameter learning)
 * are also properly stored and loaded in files with
 * extension ".net".
 * 
 * @author cardialfly
 */
public class CountCompatibleNetIO extends NetIO {

	/** Prefix to be used in {@link ProbabilisticNetwork#getProperty(String)} to retrieve/store table of counts. 
	 * The {@link PotentialTable} can be retrieved with this prefix + name of the node */
	public static final String DEFAULT_COUNT_TABLE_PREFIX = "DirichletDistributionParamTable_";
	
	/** Net file property name to be used to store a comma-separated list of nodes containing count tables. */
	private static final String UNBBAYES_COUNT_TABLE_NET_PROPERTY = "UnBBayes_Count_Tables";

	private List<String> nodesWithCounts = null;

	private boolean isForceCountTables = true;

	/** whether the tables of the network that is being read aren't probabilities yet */
	private boolean isReadingCounts = false;

	/**
	 * 
	 */
	public CountCompatibleNetIO () {
		setName("NET (Dirichlet)");
	}
	
	
	/**
	 * Method in superclass is overridden in order to store the count tables instead of
	 * the conditional probability tables.
	 * @see unbbayes.io.NetIO#savePotentialDeclarationBody(java.io.PrintStream, unbbayes.prs.Node, unbbayes.prs.bn.SingleEntityNetwork)
	 */
	@Override
	protected void savePotentialDeclarationBody(PrintStream stream, Node node, SingleEntityNetwork net) {
		
		PotentialTable countTable = getCountTable(node, net);
		if (countTable == null) {
			// if there is no count table to store, then reuse superclass' method
			super.savePotentialDeclarationBody(stream, node, net);
			return;
		}
		
		if (node instanceof ContinuousNode) {
			// just delegate to superclass
			super.savePotentialDeclarationBody(stream, node, net);
		} else if (node instanceof IRandomVariable) {
			// save the count table instead of probabilities 
			// (probabilities can be retrieved back by normalizing the count table)
			PotentialTable auxTable = countTable;
			
			// the rest of the code is the same of superclass' method
			
			int sizeVa1 = auxTable.variableCount();
			
			// stores whether this node is an utility.
			boolean isUtilityNode = (node instanceof UtilityNode);

			stream.print(" data = ");
			
//			TODO _if _this is an utility node, then we can simply write a space/tab separated list of utility;
//			(it doesnt have to be hierarchical with parenthesis anymore);
			
			int[] coord;
			boolean[] hasParenthesis = new boolean[sizeVa1];

			int dataSize = auxTable.tableSize();
			for (int tableCellIndex = 0; tableCellIndex < dataSize; tableCellIndex++) {	// iterating on each cell of the table
				coord = auxTable.getMultidimensionalCoord(tableCellIndex);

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
					if ((coord[tableVarIndex] == 0) && (!hasParenthesis[tableVarIndex])) {
						stream.print("(");
						hasParenthesis[tableVarIndex] = true;
					}
				}
				stream.print(" " + auxTable.getValue(tableCellIndex));
				if ((tableCellIndex % node.getStatesSize()) == node.getStatesSize() - 1) {
					stream.print(" ");
				}

				int cells = 1;

				Node auxNode2;
				
				tableVarIndex = 0;	// make sure index is reset
				// check if we should close parenthesis when this is an utility node
				if (isUtilityNode 			// this is an utility node
						&& sizeVa1 > 1 ) {	// node has 1 or more parents (sizeVa1 == 1 means no parent: i.e. the table has only 1 node -- the node itself)
					tableVarIndex = 1;		// start index from 1 (ignore the 0-th variable  -- the utility node itself -- when opening the parenthesis)
//					paren[tableVarIndex] = false;	// simply reset flag and don't add parenthesis
				} 
				for (; tableVarIndex < sizeVa1; tableVarIndex++) {
					auxNode2 = (Node)auxTable.getVariableAt(tableVarIndex);
					cells *= auxNode2.getStatesSize();
					// check for condition to close parenthesis
					if (((tableCellIndex + 1) % cells) == 0) {
						// close parenthesis
						stream.print(")");
						if (tableVarIndex == sizeVa1 - 1) {
							stream.print(";");
						}
						hasParenthesis[tableVarIndex] = false;
					}
				}

				if (((tableCellIndex + 1) % node.getStatesSize()) == 0) {
					stream.println();
				}
			}
		}
	}
	
	/** @return the node's counts, or null if it has none. A table that is calculated from a distribution (#2803) never has any. */
	private static PotentialTable getCountTable(Node node, SingleEntityNetwork net) {
		return isCalculated(node) ? null : (PotentialTable) net.getProperty(DEFAULT_COUNT_TABLE_PREFIX + node.getName());
	}

	private static boolean isCalculated(Node node) {
		return node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null;
	}

	/** Does nothing yet: the tables are counts until {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)} ends. */
	@Override
	protected void loadNumericParts(SingleEntityNetwork net) {
		if (!isReadingCounts) {
			super.loadNumericParts(net);
		}
	}

	/**
	 * Method in superclass is overridden in order to load the potential data
	 * to the count tables and then set the conditional probability tables to
	 * the normalized values of count tables.
	 * @see unbbayes.io.NetIO#load(java.io.File, unbbayes.prs.bn.SingleEntityNetwork, unbbayes.prs.builder.IProbabilisticNetworkBuilder)
	 * @see #loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)
	 */
	@Override
	protected void load(File input, SingleEntityNetwork net, IProbabilisticNetworkBuilder networkBuilder) throws IOException, LoadException {
		
		// run the same code of superclass (this should fill the potential tables with counts)
		isReadingCounts = true;
		try {
			super.load(input, net, networkBuilder);
		} finally {
			isReadingCounts = false;
		}
		
		// prepare component to normalize potential table.
		// A column that is already a distribution within float rounding is left as the file has it (#863):
		// counts are normalized as always, but a plain probability file keeps its numbers, so that what the
		// service imports is what NetIO reads (DesktopParityTest).
		NormalizeTableFunction normalizer = new NormalizeTableFunction(true);
		
		// copy the counts to proper place (property of network) and normalize the original potential table (so that they become probabilities)
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				// extract the potential table (it currently stores counts)
				ProbabilisticTable table = (ProbabilisticTable) ((ProbabilisticNode) node).getProbabilityFunction();
				
				// check if this node is supposed to have count tables
				if (nodesWithCounts == null) {
					if (isForceCountTables()) {
						// Consider as if all nodes have count tables
						// copy count table to proper place
						PotentialTable countTable = (PotentialTable)table.clone();
						net.addProperty(DEFAULT_COUNT_TABLE_PREFIX + node.getName(), countTable);
					} // do not add count tables to net if flag is off
				} else {
					if (nodesWithCounts.contains(node.getName())) {
						// copy count table to proper place
						PotentialTable countTable = (PotentialTable)table.clone();
						net.addProperty(DEFAULT_COUNT_TABLE_PREFIX + node.getName(), countTable);
					}
				}
				
				
				// convert original table to table of conditional probabilities (by normalization)
				normalizer.applyFunction(table);
			}
		}
		
		// the bins and tables of numbers depend on the probabilities above them, which are there only now (#2803)
		loadNumericParts(net);
		for (Node node : net.getNodes()) {
			if (isCalculated(node)) {
				net.removeProperty(DEFAULT_COUNT_TABLE_PREFIX + node.getName());
			}
		}
	}


	/* (non-Javadoc)
	 * @see unbbayes.io.NetIO#getSupportedFilesDescription(boolean)
	 */
	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "Net with Dirichlet (.net)";
	}

	
	/**
	 * Extends superclass by adding code to save list
	 * of names of nodes that have count tables.
	 * @see unbbayes.io.NetIO#saveNetHeaderBody(java.io.PrintStream, unbbayes.prs.bn.SingleEntityNetwork)
	 */
	@Override
	protected void saveNetHeaderBody(PrintStream stream, SingleEntityNetwork net) {
		super.saveNetHeaderBody(stream, net);
		saveCountTableNodeList(stream, net);
		
	}

	/**
	 * Writes to stream a list of nodes having count tables.
	 * @param stream
	 * @param net
	 * @see #saveNetHeaderBody(PrintStream, SingleEntityNetwork)
	 */
	protected void saveCountTableNodeList(PrintStream stream, SingleEntityNetwork net) {
		
		StringBuilder commaSeparatedNodeList = new StringBuilder();
		
		if (net != null) {
			boolean hasWritten = false;
			for (Iterator<Node> iterator = net.getNodes().iterator(); iterator.hasNext(); ) {
				// extract node and its count table
				Node node = iterator.next();
				PotentialTable countTable = getCountTable(node, net);
				if (countTable != null) {
					// this node has count tables
					if (hasWritten) {
						commaSeparatedNodeList.append(",");
					}
					commaSeparatedNodeList.append(node.getName());
					hasWritten = true;
				}
			}
		}
		if (commaSeparatedNodeList.length() > 0) {
			stream.println("     " + UNBBAYES_COUNT_TABLE_NET_PROPERTY +" = \"" + escapeString(commaSeparatedNodeList.toString()) + "\";");
		}
	}
	
	/**
	 * Loads comma separated list of nodes with count tables.
	 * Actual count tables are loaded at the end of {@link #load(File)}
	 * @see #UNBBAYES_COUNT_TABLE_NET_PROPERTY
	 * @see unbbayes.io.NetIO#loadNetHeaderBody(java.io.StreamTokenizer, unbbayes.prs.bn.SingleEntityNetwork)
	 */
	protected void loadNetHeaderBody(StreamTokenizer st,
			SingleEntityNetwork net) throws IOException {
		if (st.sval.equals(UNBBAYES_COUNT_TABLE_NET_PROPERTY)) {

			// read value
			getNext(st);
			String csv = st.sval;

			// parse value assuming that it's a comma separated list 
			// of node names
			if (csv != null && !csv.isEmpty()) {
				// keep track of what nodes are supposed to contain counts...
				if (nodesWithCounts == null) {
					nodesWithCounts = new ArrayList<>();
				} else {
					nodesWithCounts.clear();
				}
				for (String name : st.sval.split(",")) {
					if (name != null && !name.trim().isEmpty()) {
						nodesWithCounts.add(name);
					}
				}
			}

		} else {
			super.loadNetHeaderBody(st, net);
		}

	}


	/**
	 * @return list of names of nodes that are supposed to have count tables.
	 * These values are loaded at {@link #loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * from a string comma separated string property with name {@link #UNBBAYES_COUNT_TABLE_NET_PROPERTY}.
	 * If null, all nodes will be considered as having counts.
	 */
	public List<String> getNodesWithCounts() {
		return nodesWithCounts;
	}


	/**
	 * @param nodesWithCounts : list of names of nodes that are supposed to have count tables.
	 * These values are loaded at {@link #loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * from a string comma separated string property with name {@link #UNBBAYES_COUNT_TABLE_NET_PROPERTY}.
	 * If null, all nodes will be considered as having counts.
	 */
	public void setNodesWithCounts(List<String> nodesWithCounts) {
		this.nodesWithCounts = nodesWithCounts;
	}

	/**
	 * @return if true, nodes marked with no counts (i.e., Dirichlet parameters)
	 *         will be also forced to contain the counts equal to the
	 *         conditional probability tables loaded form the NET file.
	 * 
	 * @see #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)
	 */
	public boolean isForceCountTables() {
		return isForceCountTables;
	}

	/**
	 * @param isForceCountTables
	 *            : if true, nodes marked with no counts (i.e., Dirichlet
	 *            parameters) will be also forced to contain the counts equal to
	 *            the conditional probability tables loaded form the NET file.
	 * 
	 * @see #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)
	 */
	public void setForceCountTables(boolean isForceCountTables) {
		this.isForceCountTables = isForceCountTables;
	}
	
}
