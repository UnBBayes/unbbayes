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

	/** The default non-informative prior weight "W" used to estimate opinions. */
	public static final float DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT = 2;

	private float nonInformativePriorWeight = DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT;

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

		PotentialTable absoluteFrequencyTable = getCountTable(); // contains r and s
		if (absoluteFrequencyTable == null) {
			throw new IllegalStateException("You should call loadProbabilityFunction before this method.");
		}

		if (absoluteFrequencyTable.getVariableAt(0).getStatesSize() == 2) {
			return getBinaryOpinionTable(absoluteFrequencyTable);
		} else {
			return getMultinomialOpinionTable(absoluteFrequencyTable);
		}
	}

	/**
	 * Original implementation of opinion tables limited to binary variables.
	 * This method was already tested, so we chose to keep it as-is and extend
	 * it to a multinomial version at {@link #getMultinomialOpinionTable(PotentialTable)}
	 * instead.
	 * 
	 * @param countTable : the table of absolute frequency of data
	 * @return the opinion table
	 * @see #getMultinomialOpinionTable(PotentialTable)
	 */
	protected IProbabilityFunction getBinaryOpinionTable(PotentialTable countTable) {

		if (countTable == null) {
			throw new IllegalStateException("A null count table was provided to getBinaryOpinionTable... This might be due to version incompatibility.");
		}
		logger.debug("Started translating count table to BINARY opinion...");

		
		ProbabilisticNode childNode = (ProbabilisticNode) countTable.getVariableAt(0);
		if (childNode.getStatesSize() != 2) {
			throw new UnsupportedOperationException("Current implementation assumes binomial nodes only, but node "
					+ childNode + " was non-binomial.");
		}

		// Clone subnet
		ProbabilisticNetwork net = new ProbabilisticNetwork("clone subnet");
		
		// Clone child (82-117 cloning a net that contains b,d,u)
		ProbabilisticNode childClone = childNode.basicClone();
		if (childClone.getStatesSize() != 2) {
			throw new UnsupportedOperationException("Current implementation assumes binomial nodes only, but node "
					+ childClone + " was non-binomial.");
		}

		// making sure the rows in the cloned table will contain (d,b,u)
//		childClone.setStateAt("d", 0);
//		childClone.setStateAt("b", 1);
		// the child is binomial,
		// so we need to append 1 additional state to represent the uncertainty
		childClone.appendState("uncertainty");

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
			net.addNode(parentClone);
			try {
				// This will also create new columns to the table
				net.addEdge(new Edge(parentClone, childClone));
			} catch (InvalidParentException e) {
//				logger.warn("Failed to add parent {} to child {}", parentClone, childClone, e);
				throw new UnsupportedOperationException(
						"Failed to add parent '" + parentClone + "' to child '" + childClone + "'", e);
			}
		}

		// Done with cloning

		// now extract the opinion table (and populate it later)  
		PotentialTable opinionTable = childClone.getProbabilityFunction();
		
		// getting the number or rows in countable 
		int numRows = countTable.getVariableAt(0).getStatesSize();
		
		if (numRows != 2) {
			throw new UnsupportedOperationException("Only boolean variables are allowed; The variable was: "+ countTable.getVariableAt(0));
		}

		// for loop for countTable (alt + down for switching the order of lines); (command+shift+f = auto formatting)
		for (int offset = 0, opinionOffset = 0; offset < countTable.tableSize(); offset += numRows) {
			// translate (s, r) to (b,d,u) and store to opinionTable
			float s = countTable.getValue(offset); // 1st cell of each column
			float r = countTable.getValue(offset + 1); // 2nd cell of each column

			float b = this.translateB(r, s); // equivalent to r
			float d = this.translateD(r, s); // equivalent to s

			float u = this.translateU(r, s);
			opinionTable.setValue(opinionOffset, d); // 1st cell
			opinionTable.setValue(opinionOffset + 1, b); // 2nd cell

			opinionTable.setValue(opinionOffset + 2, u); // 3rd cell
			opinionOffset += numRows + 1;
		}
		

		logger.debug("Finished translation...");
		return opinionTable;

	
	}

	/**
	 * Extension of {@link #getBinaryOpinionTable(PotentialTable)} for multinomial
	 * variables.
	 * <p>
	 * The belief b_i of state i is given as:
	 * </p>
	 * 
	 * <pre>
	 * b_i = r_i / (W + SUM_j[r_j])
	 * </pre>
	 * <p>
	 * The uncertainty u is given as:
	 * </p>
	 * 
	 * <pre>
	 * u = W / (W + SUM_j[r_j])
	 * </pre>
	 * 
	 * While W is the non-informative prior weight, r_i is the absolute frequency of
	 * the i-th state
	 * 
	 * @param countTable : the table of absolute data frequency.
	 * @return multinomial opinion table.
	 */
	protected IProbabilityFunction getMultinomialOpinionTable(PotentialTable countTable) {

		if (countTable == null) {
			throw new IllegalStateException(
					"A null count table was provided to getBinaryOpinionTable... This might be due to version incompatibility.");
		}
		logger.debug("Started translating count table to MULTINOMIAL opinion...");

		ProbabilisticNode childNode = (ProbabilisticNode) countTable.getVariableAt(0);
		if (childNode.getStatesSize() == 2) {
			logger.warn(
					"getMultinomialOpinionTable was invoked for a binary variable. Repassing to the binary method instead... The table was: {}",
					countTable);
			return getBinaryOpinionTable(countTable);
		}

		// Clone subnet
		ProbabilisticNetwork net = new ProbabilisticNetwork("clone subnet");

		// Clone child
		ProbabilisticNode childClone = childNode.basicClone();
		if (childClone.getStatesSize() == 2) {
			throw new UnsupportedOperationException(
					"Invoked a method for non-binomial nodes, but " + childClone + " was binomial.");
		}

		// so we need to append 1 additional state to represent the uncertainty
		childClone.appendState("uncertainty");

		if (childClone.getProbabilityFunction().getVariableIndex(childClone) < 0) {
			// Basicclone did not clone the table. It only created an empty table.
			// Adding the owner to the 0th index will initialize the table with the states
			// that the onwer has.
			// This function also creates the rows in the table
			// (based on the number of states in the owner node)
			childClone.getProbabilityFunction().addVariable(childClone);
		}

		// add child to subnet
		net.addNode(childClone);

		// accessing the nodes
		for (int index = 1; index < countTable.variableCount(); index++) {
			ProbabilisticNode parentClone = ((ProbabilisticNode) countTable.getVariableAt(index)).basicClone();
			net.addNode(parentClone);
			try {
				// This will also create new columns to the table
				net.addEdge(new Edge(parentClone, childClone));
			} catch (InvalidParentException e) {
				throw new UnsupportedOperationException(
						"Failed to add parent '" + parentClone + "' to child '" + childClone + "'", e);
			}
		}

		// Done with cloning

		// now extract the opinion table (and populate it later)
		PotentialTable opinionTable = childClone.getProbabilityFunction();

		// getting the number or rows in countable
		int numRows = countTable.getVariableAt(0).getStatesSize();

		// for loop for countTable
		for (int offsetOriginalTable = 0, offsetNewTable = 0; offsetOriginalTable < countTable.tableSize();) {

			// iterate on the cells of current column in order to
			// calculate the sum of absolute frequency for the current column
			float sum = 0f;
			for (int row = 0; row < numRows; row++) {
				sum += countTable.getValue(offsetOriginalTable + row);
			}

			// Now that we have the sum, iterate again on each cell in current column
			for (int row = 0; row < numRows; row++) {
				// extract r_i
				float r = countTable.getValue(offsetOriginalTable + row);

				// b_i = r_i / (W + SUM_j[r_j])
				float b = this.translateMultinomialBelief(r, sum, getNonInformativePriorWeight());
				opinionTable.setValue(offsetNewTable + row, b);
			}

			// u = W / (W + SUM_j[r_j])
			float u = this.translateMultinomialUncertainty(sum, getNonInformativePriorWeight());
			opinionTable.setValue(offsetNewTable + numRows, u); // last row

			// go to next column in both tables
			// next column in original (count) table
			offsetNewTable += numRows + 1;
			// next column in new (opinion) table
			offsetOriginalTable += numRows;
		}

		logger.debug("Finished translation...");
		return opinionTable;

	}

	/**
	 * Translate absolute counts to opinion's belief.
	 * 
	 * <pre>
	 * b_i = r_i / (W + SUM_j[r_j])
	 * </pre>
	 * 
	 * @param r   : denote the number of observations of X
	 * @param sum : total number of observations of X.
	 * @param W   : non-informative prior weight. See
	 *            {@link #getNonInformativePriorWeight()}
	 * @return : belief of X
	 * @throws NumberFormatException
	 * @see {@link #getNonInformativePriorWeight()}
	 */
	protected float translateMultinomialBelief(float r, float sum, float W) {
		if (Float.isInfinite(r) || Float.isInfinite(sum) || Float.isInfinite(W)) {
			throw new NumberFormatException("This implementation does not accept inifinite data");
		}
		return r / (W + sum);
	}

	/**
	 * Translate absolute counts to opinion's uncertainty.
	 * 
	 * <pre>
	 * u = W / (W + SUM_j[r_j])
	 * </pre>
	 * 
	 * @param sum : total number of observations of X.
	 * @param W   : non-informative prior weight. See
	 *            {@link #getNonInformativePriorWeight()}
	 * @return : uncertainty of X
	 * @throws NumberFormatException
	 */
	private float translateMultinomialUncertainty(float sum, float W) {
		if (Float.isInfinite(sum) || Float.isInfinite(W)) {
			throw new NumberFormatException("This implementation does not accept inifinite data");
		}
		return W / (W + sum);
	}

	/**
	 * Translate absolute counts to opinion's belief.
	 * 
	 * @param r : denote the number of observations of X 
	 * @param s : denote the number of observations of Xﾌ�
	 * @return : belief of X
	 * @throws NumberFormatException
	 * @see {@link #getNonInformativePriorWeight()}
	 */
	protected float translateB(float r, float s) {
		if (Float.isInfinite(r) || (Float.isInfinite(s))) {
			throw new NumberFormatException("This implementation does not accept inifinite data");
		}
		return r / (getNonInformativePriorWeight() + r + s);
	}
	
	/**
	 * Translate absolute counts to opinion's disbelief.
	 * 
	 * @param r : denote the number of observations of X 
	 * @param s : denote the number of observations of Xﾌ�
	 * @return : disbelief of X
	 * @throws NumberFormatException
	 * @see {@link #getNonInformativePriorWeight()}
	 */
	protected float translateD(float r, float s) {
		if (Float.isInfinite(r) || (Float.isInfinite(s))) {
			throw new NumberFormatException("This implementation does not accept inifinite data");
		}
		return s / (getNonInformativePriorWeight() + r + s);
	}

	/**
	 * Translate absolute counts to opinion's uncertainty.
	 * 
	 * @param r : denote the number of observations of X 
	 * @param s : denote the number of observations of Xﾌ�
	 * @return : uncertainty of X
	 * @throws NumberFormatException
	 * @see {@link #getNonInformativePriorWeight()}
	 */
	protected float translateU(float r, float s) {
		if (Float.isInfinite(r) || (Float.isInfinite(s))) {
			throw new NumberFormatException("This implementation does not accept inifinite data");
	    }
		return getNonInformativePriorWeight() / (getNonInformativePriorWeight() + r + s);
	}
	
	
	/**
	 * Translate opinion to absolute counts.
	 * 
	 * @param b : denote the belief of X
	 * @param u : uncertainty of X
	 * @return : the number of observations of X
	 * @see {@link #getNonInformativePriorWeight()}
	 * @see #translateS(float, float)
	 * @see #translateB(float, float)
	 * @see #translateU(float, float)
	 */
	protected float translateR(float b, float u) {
		if (u != 0){
			return (getNonInformativePriorWeight()*b)/u;
		}
		else {
			float positiveInf = Float.POSITIVE_INFINITY;
			return b * positiveInf;
		}
	}
	
	/**
	 * Translate opinion to absolute counts.
	 * 
	 * @param d : denote the disbelif of X
	 * @param u : uncertainty of X
	 * @return : the number of observations of Xﾌ�
	 * @see {@link #getNonInformativePriorWeight()}
	 * @see #translateR(float, float))
	 * @see #translateD(float, float)
	 * @see #translateU(float, float)

	 */
	protected float translateS(float d, float u) {
		if (u != 0){
			return (getNonInformativePriorWeight()*d)/u;
		}
		else {
			float positiveInf = Float.POSITIVE_INFINITY;
			return d * positiveInf;
		}
	}

	@Override
	public IProbabilityFunction getProbabilityFunction() {
		return getCountTable();
	}

	
	@Override
	public void applyFunction(PotentialTable opinionTable) {
		
		logger.debug("Started translating opinion to countTable...");
		
		PotentialTable countTable = getCountTable(); //contains r and s 
		if (countTable == null) {
			throw new IllegalStateException("You should call loadProbabilityFunction before this method.");
		}
		
		// getting the number or rows in countable 
		int numRows = countTable.getVariableAt(0).getStatesSize();
		
		if (numRows != 2) {
			throw new UnsupportedOperationException("Only boolean variables are allowed; The variable was: "+ countTable.getVariableAt(0));
		}

		// for loop for countTable (alt + down for switching the order of lines); (command+shift+f = auto formatting)
		for (int offset = 0, opinionOffset = 0; offset < countTable.tableSize(); offset += numRows) {
			// translate (b,d,u) to (s, r) and storing them to countTable
			float d = opinionTable.getValue(opinionOffset);    			
			float b = opinionTable.getValue(opinionOffset+1);    
			float u = opinionTable.getValue(opinionOffset+2);    
			
			float s = this.translateS(d, u);
			float r = this.translateR(b, u);
			
			countTable.setValue(offset, s); // 1st cell
			countTable.setValue(offset + 1, r); // 2nd cell

			opinionOffset += numRows + 1;
		}
		logger.debug("Finished translation...");
	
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
	 * @return the countTable
	 */
	public PotentialTable getCountTable() {
		return countTable;
	}

	/**
	 * @param countTable the countTable to set
	 */
	public void setCountTable(PotentialTable countTable) {
		this.countTable = countTable;
	}

	/**
	 * @return non-informative prior weight "W" used for estimating opinions.
	 * 
	 * @see #DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT
	 */
	public float getNonInformativePriorWeight() {
		return nonInformativePriorWeight;
	}

	/**
	 * @param nonInformativePriorWeight : non-informative prior weight "W" used for
	 *                                  estimating opinions.
	 * 
	 * @see #DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT
	 */
	public void setNonInformativePriorWeight(float nonInformativePriorWeight) {
		this.nonInformativePriorWeight = nonInformativePriorWeight;
	}
}
