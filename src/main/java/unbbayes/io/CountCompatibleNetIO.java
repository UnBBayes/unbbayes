package unbbayes.io;

import java.io.File;
import java.io.IOException;
import java.io.StreamTokenizer;
import java.util.List;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.builder.IProbabilisticNetworkBuilder;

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
	
	private List<String> nodesWithCounts = null;

	/** the names in the file that was read last; null if it doesn't name any */
	private List<String> namesInFile = null;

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
	 * Keeps the counts behind a node's table, as opening a file with counts does, and remembers what they held: a table
	 * changed since is not replaced by counts that nobody changed.
	 * @param counts with the variables of the node's table, in the same order; one node at a time
	 */
	public static void keepCounts(SingleEntityNetwork net, ProbabilisticNode node, PotentialTable counts) {
		CountTables.keep(net, node, counts, false);
	}

	/**
	 * Moves the numbers of a table of counts that the network keeps, as a new order of states does, without making them
	 * look changed by somebody.
	 * @param counts one of the network's tables of counts
	 * @param move rearranges its numbers
	 */
	public static void moveCounts(SingleEntityNetwork net, PotentialTable counts, Runnable move) {
		CountTables.moveKept(net, counts, move);
	}

	/**
	 * This class writes the counts of every node that has some, also if its table has other probabilities, as today's learning
	 * leaves it. Counts that were kept and that nobody changed since are written only while the table is their share: else the
	 * table is written. Changed counts are written, also if the table was changed too. No counts of another shape than the
	 * table are written: the file couldn't be opened.
	 */
	@Override
	protected PotentialTable getCountsToSave(Node node, SingleEntityNetwork net) {
		PotentialTable counts = node instanceof ProbabilisticNode ? CountTables.of(node, net) : null;
		if (counts == null || !CountTables.fits(counts, node)) {
			return null;
		}
		return CountTables.isAsKept(counts, net) && !CountTables.isTableOf(counts, (ProbabilisticNode) node) ? null : counts;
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
		namesInFile = null; // not those of the file before (#4250)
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
				if (getNodesWithCounts() == null) {
					if (isForceCountTables()) {
						// Consider as if all nodes have count tables
						// copy count table to proper place
						CountTables.keep(net, (ProbabilisticNode) node, false);
					} // do not add count tables to net if flag is off
				} else {
					if (getNodesWithCounts().contains(node.getName())) {
						// copy count table to proper place
						CountTables.keep(net, (ProbabilisticNode) node, true);
					}
				}
				
				
				// convert original table to table of conditional probabilities (by normalization)
				normalizer.applyFunction(table);
			}
		}
		
		// last, so that they replace the copy of the probabilities that was kept above
		CountTables.keepLearned(net);

		// the bins and tables of numbers depend on the probabilities above them, which are there only now (#2803)
		loadNumericParts(net);
		for (Node node : net.getNodes()) {
			if (CountTables.isCalculated(node)) {
				net.removeProperty(DEFAULT_COUNT_TABLE_PREFIX + node.getName());
			}
		}
	}


	/** Not while the file is read: {@link #load(File, SingleEntityNetwork, IProbabilisticNetworkBuilder)} does it at its end. */
	@Override
	protected void keepLearnedCounts(SingleEntityNetwork net) {
		if (!isReadingCounts) {
			super.keepLearnedCounts(net);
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
	 * Loads comma separated list of nodes with count tables.
	 * Actual count tables are loaded at the end of {@link #load(File)}
	 * @see CountTables#ATTRIBUTE
	 * @see unbbayes.io.NetIO#loadNetHeaderBody(java.io.StreamTokenizer, unbbayes.prs.bn.SingleEntityNetwork)
	 */
	protected void loadNetHeaderBody(StreamTokenizer st,
			SingleEntityNetwork net) throws IOException {
		if (st.sval.equals(CountTables.ATTRIBUTE)) {
			getNext(st);
			List<String> names = CountTables.names(st.sval);
			if (!names.isEmpty()) {
				namesInFile = names; // the tables become counts at the end of load
			}
		} else {
			super.loadNetHeaderBody(st, net);
		}

	}


	/**
	 * @return list of names of nodes that are supposed to have count tables.
	 * These values are loaded at {@link #loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * from a string comma separated string property with name {@code UnBBayes_Count_Tables}.
	 * If null, all nodes will be considered as having counts.
	 */
	public List<String> getNodesWithCounts() {
		return namesInFile != null ? namesInFile : nodesWithCounts;
	}


	/**
	 * @param nodesWithCounts : list of names of nodes that are supposed to have count tables.
	 * These values are loaded at {@link #loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}
	 * from a string comma separated string property with name {@code UnBBayes_Count_Tables}.
	 * If null, all nodes will be considered as having counts.
	 */
	public void setNodesWithCounts(List<String> nodesWithCounts) {
		this.nodesWithCounts = nodesWithCounts;
		this.namesInFile = null;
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

	/** Gives a copy of a network the counts of its nodes, by name (#2991), after a format that doesn't keep them. */
	public static void copyCounts(SingleEntityNetwork original, SingleEntityNetwork copy) {
		CountTables.copy(original, copy);
	}
}
