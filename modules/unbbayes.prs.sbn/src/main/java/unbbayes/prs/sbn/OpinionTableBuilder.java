package unbbayes.prs.sbn;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.util.Debug;

/**
 * 
 * Default implementation of {@link IOpinionTableBuilder}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class OpinionTableBuilder implements IOpinionTableBuilder {

	private static Logger logger = LoggerFactory.getLogger(OpinionTableBuilder.class);

	/**
	 * Default constructor is protected to avoid direct public access, but also to
	 * allow inheritance. For public access, use {@link #getInstance()} instead.
	 * 
	 * @see #getInstance()
	 */
	protected OpinionTableBuilder() {
		// Auto-generated constructor stub
	}

	public static IOpinionTableBuilder getInstance() {
		return new OpinionTableBuilder();
	}

	@Override
	public String getFunctionName() {
		return "Opinion-Beta/Dirichlet";
	}

	@Override
	public int compareTo(ITableFunction arg0) {
		return Integer.compare(this.hashCode(), arg0.hashCode());
	}

	@Override
	public void loadProbabilityFunction(IProbabilityFunction countTable) {
		// TODO Auto-generated method stub

	}

	@Override
	public IProbabilityFunction getProbabilityFunction() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public void applyFunction(PotentialTable countTable) {
		throw new UnsupportedOperationException("Not implemented yet");
	}
	

	/**
	 * 
	 * @param graph
	 * @param owner
	 * 
	 * @return the count (absolute frequency) table of
	 *         {@link #getProbabilityFunctionOwner()}
	 */
	public PotentialTable getCountTable(Graph graph, INode owner) {

		if (owner == null) {
			throw new NullPointerException("The owner of the table must be specified");
		}

		if (graph != null) {
			PotentialTable countTable = (PotentialTable) graph
					.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + owner.getName());
			if (owner instanceof ProbabilisticNode) {
				// this boolean var will become true
				// if we need to create a new count table
				boolean createCountTable = false;
				if (countTable == null) {
					Debug.println(getClass(),
							"No count table found for " + owner + ". Creating a new one from its CPT...");
					createCountTable = true;
				} else if (countTable.tableSize() != ((ProbabilisticNode) owner).getProbabilityFunction().tableSize()) {
					Debug.println(getClass(),
							"Size of count table is not matching. CPT size = "
									+ ((ProbabilisticNode) owner).getProbabilityFunction().tableSize()
									+ ",  count table size = " + countTable.tableSize());
					Debug.println(getClass(), "Count table of " + owner + " will be reallocated");
					createCountTable = true;
				} // else reuse the obtained count table

				if (createCountTable) {
					Debug.println(getClass(), "Creating count table of " + owner);
					try {
						// copy the potential table and use it as the count table
						countTable = (PotentialTable) ((ProbabilisticNode) owner).getProbabilityFunction().clone();
						// store the cloned table
						graph.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + owner.getName(),
								countTable);
					} catch (Exception e) {
						Debug.println(getClass(), "Failed to create a new count table for node " + owner, e);
					}
				}
			}
			return countTable;
		}

		return null;
	}

}
