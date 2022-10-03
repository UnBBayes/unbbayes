package unbbayes.prs.sbn;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.exception.InvalidParentException;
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

	private PotentialTable countTable;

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

		// cast to PotentialTable
		if (!(countTable instanceof PotentialTable)) {
			// instanceof: if null return false,
			// if type is incompatible, then also return false.
			throw new IllegalArgumentException(
					"Only " + PotentialTable.class + " is supported in this implementation.");
		}
		setCountTable((PotentialTable) countTable);

	}

	@Override
	public IProbabilityFunction getOpinionTable() {
		logger.debug("Started translating count table to opinion...");

		// Clone subnet
		ProbabilisticNetwork net = new ProbabilisticNetwork("clone subnet");

		PotentialTable countTable = getCountTable();
		if (countTable == null) {
			throw new IllegalStateException("You should call loadProbabilityFunction before this method.");
		}

		// Clone child
		ProbabilisticNode childClone = ((ProbabilisticNode) countTable.getVariableAt(0)).basicClone();
		if (childClone.getStatesSize() != 2) {
			throw new UnsupportedOperationException("Current implementation assumes binomial nodes only, but node "
					+ childClone + " was non-binomial.");
		}

		// making sure the rows in the cloned table will contain (d,b,u)
		childClone.setStateAt("d", 0);
		childClone.setStateAt("b", 1);
		// the child is binomial,
		// so we need to append 1 additional state to represent the uncertainty
		childClone.appendState("u");

		// Basicclone did not clone the table. It only created an empty table.
		// Adding the owner to the 0th index will initialize the table with the states
		// that the onwer has.
		// This function also creates the rows in the table
		// (based on the number of states in the owner node)
		childClone.getProbabilityFunction().addVariable(childClone);

		// add child to subnet
		net.addNode(childClone);

		// accessing the nodes
		for (int index = 1; index < countTable.variableCount(); index++) {
			ProbabilisticNode parentClone = ((ProbabilisticNode) countTable.getVariableAt(index)).basicClone();
			net.addNode(childClone);
			try {
				// This will also create new columns to the table
				net.addEdge(new Edge(parentClone, childClone));
			} catch (InvalidParentException e) {
				logger.warn("Failed to add parent {} to child {}", parentClone, childClone, e);
				throw new UnsupportedOperationException(e);
			}
		}

		// Done with cloning

		// now extract the opinion table (and populate it later)
		PotentialTable opinionTable = childClone.getProbabilityFunction();

		// TODO translate (s, r) to (b,d,u) and store to opinionTable

		logger.debug("Finished translation...");
		return opinionTable;

	}

	/**
	 * Description here
	 * 
	 * @param r : description about the parameters...
	 * @param s : ...
	 * @return : return value...
	 */
	protected float translateB(float r, float s) {
		return r / (2 + r + s);
	}

	protected float translateD(float r, float s) {
		return s / (2 + r + s);
	}

	protected float translateU(float r, float s) {
		return 2 / (2 + r + s);
	}

	@Override
	public IProbabilityFunction getProbabilityFunction() {
		return getCountTable();
	}

	@Override
	public void applyFunction(PotentialTable opinionTable) {
		// TODO
		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * <p>
	 * The {@link PotentialTable} is a 2-dimensional table structure which is
	 * actually stored with 1 dimension. It has a list of nodes: [Owner, Parent1,
	 * Parent2, ...]; It has the values (table itself): 1-dimensional array (but it
	 * represents a 2 dimensional table; Suppose that Owner is boolean (false,
	 * true), Parent1 (s1, s2, s3), Parent3 (no, yes), then the cells in the table
	 * would be:
	 * </p>
	 * 
	 * <pre>
	 * When the list of nodes is: [Owner, Parent1, Parent2] in this sequence;
	 * and the 1-dim array is [0,1,2,3,4,5,6,7,8,9,10,11];
	 * then:
	 * </pre>
	 * 
	 * <pre>
	 * ==========================================================
	 * |Parent2	| 	no	|	no	|	no	|	yes	|	yes	|	yes	|
	 * |Parent1	|	s1	|	s2	|	s3	|	s1	|	s2	|	s3	|
	 * ==========================================================
	 * |false	|	0	|	2	|	4	|	6	|	8	|	10	|
	 * |true	|	1	|	3	|	5	|	7	|	9	|	11	|
	 * ==========================================================
	 * </pre>
	 * 
	 * <pre>
	 * Array: [0,1,2,3,4,5,6,7,8,9,10,11];
	 * (Owner, Parent1, Paren2);
	 * [(0,0,0),  (1,0,0), (0,1,0), (1,1,0), (0,2,0), ... , (1,2,1))]
	 * </pre>
	 * 
	 * If we have only 1 parent: ParentX [false, true], then:
	 * 
	 * <pre>
	 * =========================
	 * |ParentX	|false	|true	|
	 * ==========================
	 * |false	|	0	|	2	|
	 * |true	|	1	|	3	|
	 * ==========================
	 * </pre>
	 * 
	 * If we call {@link PotentialTable#getValue(3)}, that's related to states
	 * (Owner = true, Parent1 = s2, Parent2 = no);
	 * 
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

	/**
	 * @return the opinionTable
	 */
	public PotentialTable getCountTable() {
		return countTable;
	}

	/**
	 * @param opinionTable the opinionTable to set
	 */
	public void setCountTable(PotentialTable opinionTable) {
		this.countTable = opinionTable;
	}

}
