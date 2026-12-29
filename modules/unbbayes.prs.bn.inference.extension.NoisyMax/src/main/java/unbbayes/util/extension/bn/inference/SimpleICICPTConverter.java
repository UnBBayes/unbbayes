package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Random;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * It reads some columns of a CPT and automatically fills other columns, so that
 * the CPT becomes a noisy-min/max/xor distribution.
 * 
 * @author cardialfly
 * 
 * @see Distribution
 */
public class SimpleICICPTConverter extends NoisyMaxCPTConverter
		implements ICIDistributionTypeHandler, ICINodeFactorizationHandler {

	private Distribution distributionType = Distribution.NOISY_MIN;

	private boolean useSuperclassNoisyMax = true;

	/** This is initialized in a getter */
	private List<Distribution> supportedDistributions = null;

	private Map<INode, PotentialTable> tableBackups = null;
	private Map<INode, Graph> networkBackup;
	private Map<INode, List<INode>> leakBackup;
	private Map<INode, List<INode>> divorcingNodesBackup;

	private static Random random = new Random();

	/**
	 * Default constructor is protected to allow inheritance but still avoiding
	 * public access.
	 */
	protected SimpleICICPTConverter() {
	}

	/**
	 * Default constructor initializing the canonical distribution type
	 * 
	 * @param distributionType : type of the model distribution to use.
	 * 
	 * @see #getSupportedDistributions()
	 * @see #setDistributionType(unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution)
	 */
	public SimpleICICPTConverter(Distribution distributionType) {
		this();
		this.setDistributionType(distributionType);
	}

	/**
	 * Reads noisy-min/max/xor free parameters (those in columns which only 1 parent
	 * is at non-zero state --i.e. those specified by user) from a cpt, and either
	 * updates other cells (non-free parameters) accordingly, or checks if the
	 * values in the other cells matches with the values that can be derived from
	 * the free parameters. <br/>
	 * <br/>
	 * The CPT of a noisy-min/max/xor node Y with parents [X1,..., XN] is equivalent
	 * to the conditional probability P(M|X1,..., XN) of the following BN:
	 * 
	 * <pre>
	 * M<--L1<--X1
	 * ^
	 * |---L2<--X2
	 * .
	 * .
	 * .
	 * |---LN<--XN
	 * </pre>
	 * 
	 * M (model node) and [L1,...,LN] (leak nodes) have the same states of Y. M is a
	 * deterministic min/max/xor, and [L1,...,LN] are nodes whose CPTs are:
	 * 
	 * <pre>
	 * P(Li = 0 | Xi = 0) = 100%
	 * P(Li = not 0 | Xi = 0) = 0%
	 * P(Li | Xi = not 0) = "Given by the user"
	 * (see {@link #isCPTColumnWithGivenParameter(int, IProbabilityFunction)})
	 * </pre>
	 * 
	 * Thus, the conditional probability P(M|X1,..., XN), abbreviated as P(M|X), can
	 * be calculated with the following formula:
	 * 
	 * <pre>
	 * P(M|X1,...,XN) = P(M,X1,...,XN)/P(X1,...,XN) = SUM_L[P(M,L1,...,LN,X1,...,XN)/P(X1,...,XN)]
	 * = SUM_L[P(M|L1,...,LN)PROD_i[P(Li|Xi)P(Xi)]/P(X1,...,XN)]
	 * = SUM_L[P(M|L1,...,LN)PROD_i[P(Li|Xi)]P(X1,...,XN)/P(X1,...,XN)]
	 * = SUM_L[P(M|L1,...,LN)PROD_i[P(Li|Xi)]]
	 * = SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
	 * </pre>
	 * 
	 * @param localDistribution : cpt to be verified
	 * @param isToOverwrite     : if true, will update (write) non-free parameters.
	 *                          If false, will check if non-free parameters are
	 *                          consistent with free parameters.
	 * 
	 * @return true if non-free parameters are consistent with free parameters.
	 *         False otherwise.
	 * 
	 * @see #isICI(IProbabilityFunction)
	 * @see #forceCPTToIndependenceCausalInfluence(IProbabilityFunction)
	 * @see #isCPTColumnWithGivenParameter(int, IProbabilityFunction)
	 * @see #getDistributionType()
	 * @see #buildICITable(PotentialTable)
	 */
	@Override
	protected boolean visitCPTCells(IProbabilityFunction localDistribution, boolean isToOverwrite) {

		// use superclass method if flag is set
		if (isUseSuperclassNoisyMax() && getDistributionType() == Distribution.NOISY_MAX) {
			Debug.println(getClass(), "Calculating noisy-max with " + getClass().getSuperclass());
			return super.visitCPTCells(localDistribution, isToOverwrite);
		}

		// basic assertions
		if (localDistribution == null) {
			throw new IllegalArgumentException("Local distribution was null.");
		}

		// noisy min/max/xor is not applicable for nodes with 1 or less parents
		// var at index 0 is always the owner,
		// so make sure the table has 1 (or more) parent + 1 owner
		if (localDistribution.variableCount() <= 2) {
			Debug.println(getClass(),
					"Noisy-min/max/xor is not applicable for " + localDistribution.variableCount() + " variables.");
			// indicate that there is no problem with cells themselves
			return true;
		}

		// use a PotentialTable so that we can access its cells
		if (!(localDistribution instanceof PotentialTable)) {
			throw new IllegalArgumentException(
					"Local distribution is expected to be an instance of " + PotentialTable.class);
		}
		PotentialTable table = (PotentialTable) localDistribution;

		// Verifying P(Y|X) = SUM_L[P(M|L)PROD_i[P(Li|Xi)]]...

		// build a new ICI table
		PotentialTable iciTable = buildICITable(table);
		if (iciTable.tableSize() != table.tableSize()) {
			throw new IllegalArgumentException(
					"Size of generated ICI table is " + iciTable.tableSize() + ". Expected " + table.tableSize());
		}

		// if original table is equal to ICI table, then we have ICI.
		for (int cellIndex = 0; cellIndex < iciTable.tableSize(); cellIndex++) {
			/*
			 * If getDistributionType() == Distribution.NOISY_MAX, we can optimize this loop
			 * by letting some columns (the one with only 1 parent in non-0 state) to have
			 * the same values of user-defined parameters (i.e., to keep such columns
			 * untouched). We can achieve this by calling continue if
			 * isCPTColumnWithGivenParameter(cellIndex, table) is true. However, this
			 * observation is not valid in other distributions.
			 */

			float value = iciTable.getValue(cellIndex);

			if (isToOverwrite) {
				// just set current cell to the estimated SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
				table.setValue(cellIndex, value);
			} else {
				// check if the value of current cell is SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
				// with some error margin
				float originalValue = table.getValue(cellIndex);
				if (Math.abs(originalValue - value) > getProbErrorMargin()) {
					// current cell diverges from SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
					return false;
				}
			}
		}

		// if reached this point, then table was OK
		return true;
	}

	/**
	 * 
	 * The CPT of a noisy-min/max/xor node Y with parents [X1,..., XN] is equivalent
	 * to the conditional probability P(M|X1,..., XN) of the following BN:
	 * 
	 * <pre>
	 * M<--L1<--X1
	 * ^
	 * |---L2<--X2
	 * .
	 * .
	 * .
	 * |---LN<--XN
	 * </pre>
	 * 
	 * M (model node) and [L1,...,LN] (leak nodes) have the same states of Y. M is a
	 * deterministic min/max/xor, and [L1,...,LN] are nodes whose CPTs are:
	 * 
	 * <pre>
	 * P(Li = 0 | Xi = 0) = 100%
	 * P(Li = not 0 | Xi = 0) = 0%
	 * P(Li | Xi = not 0) = "Given by the user"
	 * (see {@link #isCPTColumnWithGivenParameter(int, IProbabilityFunction)})
	 * </pre>
	 * 
	 * Thus, the conditional probability P(M|X1,..., XN), abbreviated as P(M|X), can
	 * be calculated with the following formula:
	 * 
	 * <pre>
	 * P(M|X1,...,XN) = P(M,X1,...,XN)/P(X1,...,XN) = SUM_L[P(M,L1,...,LN,X1,...,XN)/P(X1,...,XN)]
	 * = SUM_L[P(M|L1,...,LN)PROD_i[P(Li|Xi)P(Xi)]/P(X1,...,XN)]
	 * = SUM_L[P(M|L1,...,LN)PROD_i[P(Li|Xi)]P(X1,...,XN)/P(X1,...,XN)]
	 * = SUM_L[P(M|L1,...,LN)PROD_i[P(Li|Xi)]]
	 * = SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
	 * </pre>
	 * 
	 * @param originalTable
	 * 
	 * @return CPT of SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
	 * 
	 * @see #visitCPTCells(IProbabilityFunction, boolean)
	 * @see #getDistributionType()
	 */
	protected PotentialTable buildICITable(PotentialTable originalTable) {
		// ICI table is the same of original
		// if number of parents is smaller than 2
		if (originalTable == null
				// if table has 2 nodes, then table contain only the owner and 1 parent
				|| originalTable.getVariablesSize() <= 2) {
			return originalTable;
		}

		// extract owner of table
		INode ownerNode = originalTable.getVariableAt(0);

		// build the leak nodes (direct children of the parents in the ICI BN structure)
		List<INode> leakNodes = new ArrayList<>();
		for (int varIndex = 1; varIndex < originalTable.variableCount(); varIndex++) {
			INode leakNode = buildLeakNode(originalTable.getVariableAt(varIndex), originalTable.getVariableAt(0));
			leakNodes.add(leakNode);
		}

		// model node (deterministic min/max/xor) has same states of owner node
		ProbabilisticNode modelNode = buildModelNode(ownerNode, leakNodes);

		// create a table that will join the model table and leak tables
		ProbabilisticTable joinedTable = new ProbabilisticTable();
		// the joined table shall contain the model node
		joinedTable.addVariable(modelNode);
		// the joined table shall contain the leak nodes too
		for (INode leak : leakNodes) {
			joinedTable.addVariable(leak);
		}
		// the joined table shall contain the original parent nodes too
		for (int varIndex = 1; varIndex < originalTable.variableCount(); varIndex++) {
			joinedTable.addVariable(originalTable.getVariableAt(varIndex));
		}

		// initialize with null value of multiplication
		joinedTable.fillTable(1f);

		// joined table is the product of tables
		joinedTable.opTab(modelNode.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		for (INode leak : leakNodes) {
			joinedTable.opTab(((ProbabilisticNode) leak).getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}

		// marginalize out the leak nodes (to obtain table with only model node and
		// parents)
		for (INode leak : leakNodes) {
			joinedTable.removeVariable(leak);
		}

		// normalize table
		joinedTable.normalize();

		// normalize by model node to get P(model | parents)
		new NormalizeTableFunction().applyFunction(joinedTable);

		// just to make sure the name of table owner matches with original
		joinedTable.getVariableAt(0).setName(ownerNode.getName());

		// the resulting table is equivalent to P(owner | parents)
		return joinedTable;
	}

	/**
	 * Instantiates a leak node for the corresponding parent.
	 * 
	 * @param parent : the parent node corresponding to the leak node that will be
	 *               generated by this method.
	 * @param owner  : the child node which is the owner of the ICI distribution.
	 *               This must be a child of the specified parent node.
	 * 
	 * @return a leak node corresponding to the specified parent node.
	 */
	protected INode buildLeakNode(INode parent, INode owner) {

		// basic assertions
		if (!(owner instanceof ProbabilisticNode)) {
			throw new IllegalArgumentException("Owner node must be a " + ProbabilisticNode.class);
		}
		if (!(parent instanceof Node)) {
			throw new IllegalArgumentException("Parent node must be a " + Node.class);
		}

		// cast to probabilistic nodes
		ProbabilisticNode ownerNode = (ProbabilisticNode) owner;
		Node parentNode = (Node) parent;

		// extract the main cpt
		PotentialTable originalTable = ownerNode.getProbabilityFunction();
		int parentIndexInTable = originalTable.getVariableIndex(parentNode);
		if (parentIndexInTable <= 0) {
			// if 0, then parent == owner (invalid case).
			// If negative, then parent was not found in table
			// (i.e., parent was not actually a parent).
			throw new IllegalArgumentException(parent + " must be a parent of " + owner);
		}

		ProbabilisticNode leakNode = new ProbabilisticNode();
		// set a name like "L0_<NAME_OF_THE_PARENT>"
		leakNode.setName("L" + (parentIndexInTable - 1) + "_" + parent.getName());
		leakNode.removeAllStates();
		// Leak node also has same states of owner node.
		// Add state until number of states is the same.
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (leakNode.getStatesSize() >= ownerNode.getStatesSize()) {
				break;
			}
			leakNode.appendState("" + i);
		}

		PotentialTable leakTable = leakNode.getProbabilityFunction();
		if (leakTable.getVariablesSize() < 1) {
			leakTable.addVariable(leakNode);
		}
		leakTable.addVariable(parentNode);
		try {
			leakNode.addParentNode(parentNode);
		} catch (InvalidParentException e) {
			throw new IllegalStateException(e);
		}
		
		// build table P(Leak | Parent)
		// fill value of cells
		fillLeakTable(leakNode, ownerNode, parent);
		
		return leakNode;
	}


	/**
	 * @param ownerNode : original owner of the ICI table.
	 * @param leakNodes : leak nodes generated in
	 *                  {@link #buildICITable(PotentialTable)}
	 * 
	 * @return the model node : node with the CPT with deterministic min/max/xor
	 *         used in {@link #buildICITable(PotentialTable)}
	 */
	protected ProbabilisticNode buildModelNode(INode ownerNode, List<INode> leakNodes) {

		// model node (deterministic min/max/xor) has same states of owner node
		ProbabilisticNode modelNode = new ProbabilisticNode();
		modelNode.setName("M");
		modelNode.removeAllStates();
		// add state until number of states is the same
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (modelNode.getStatesSize() >= ownerNode.getStatesSize()) {
				break;
			}
			modelNode.appendState("" + i);
		}

		PotentialTable modelTable = modelNode.getProbabilityFunction();
		if (modelTable.getVariablesSize() < 1) {
			modelTable.addVariable(modelNode);
		}
		for (INode leakNode : leakNodes) {
			modelTable.addVariable(leakNode);
			try {
				modelNode.addParentNode(leakNode);
			} catch (InvalidParentException e) {
				throw new IllegalStateException(e);
			}
		}

		// build model (deterministic min/max/xor) table
		// fill value of cells
		this.fillModelTable(modelNode);

		return modelNode;
	}
	
	/**
	 * Fills the conditional probability table of leak nodes generated by
	 * {@link #buildLeakNode(INode, INode)}
	 * 
	 * @param leakNode : owner of the table to fill
	 * @param child    : child/owner of the ICI distribution subnet.
	 * @param parent   : parent respective to the leak node.
	 */
	protected void fillLeakTable(ProbabilisticNode leakNode, INode child, INode parent) {
		
		PotentialTable leakTable = leakNode.getProbabilityFunction();
		PotentialTable originalTable = ((ProbabilisticNode)child).getProbabilityFunction();
		
		int parentIndexInTable = originalTable.getVariableIndex((Node) parent);
		if (parentIndexInTable <= 0) {
			// if 0, then parent == owner (invalid case).
			// If negative, then parent was not found in table
			// (i.e., parent was not actually a parent).
			throw new IllegalArgumentException(parent + " must be a parent of " + child);
		}

		// TODO build count tables based on counts of parent

		for (int leakTableCellIndex = 0; leakTableCellIndex < leakTable.tableSize(); leakTableCellIndex++) {

			int[] statesLeakTable = leakTable.getMultidimensionalCoord(leakTableCellIndex);

			// P(Leak = 0 | Parent = 0) = 100%
			// P(Leak != 0 | Parent = 0) = 0%
			// P(Leak = x | Parent != 0) = P(Owner = x | Parent != 0, Others = 0)
			if (statesLeakTable[0] == 0 && statesLeakTable[1] == 0) {
				// P(Leak=0 | Parent=0) = 100%
				leakTable.setValue(leakTableCellIndex, 1f);
			} else if (statesLeakTable[0] != 0 && statesLeakTable[1] == 0) {
				// P(Leak=not 0 | Parent=0) = 0%
				leakTable.setValue(leakTableCellIndex, 0f);
			} else {
				// P(Leak = x | Parent = y) = P(Owner = x | Parent = y, Others = 0)
				// with y != 0

				// build coordinate of original table.
				// Use 0 in its argument to initialize all states with 0.
				int[] statesOriginalTable = originalTable.getMultidimensionalCoord(0);

				// Owner = Leak = x
				statesOriginalTable[0] = statesLeakTable[0];

				// Parent = y.
				// Extract index of parent in original table.
				// Index of parent in leak table is 1.
				statesOriginalTable[parentIndexInTable] = statesLeakTable[1];

				// set P(Leak=x | Parent=y) = P(Owner=x | Parent=y, Others = 0)
				leakTable.setValue(leakTableCellIndex, originalTable.getValue(statesOriginalTable));
			}
		} // end of iteration on cells in the leak table
		
	}

	/**
	 * Fills the conditional probability table of
	 * {@link #buildModelNode(INode, List)} accordingly to distribution type.
	 * 
	 * @param modelNode : owner of the table to be filled
	 * 
	 * @see #getDistributionType()
	 * @see #buildModelNode(INode, List)
	 */
	protected void fillModelTable(ProbabilisticNode modelNode) {

		PotentialTable modelTable = modelNode.getProbabilityFunction();

		for (int cellIndex = 0; cellIndex < modelTable.tableSize(); cellIndex++) {

			// the states of current cell
			int[] statesModelTable = modelTable.getMultidimensionalCoord(cellIndex);

			// find state of model node to be 100%, given states of parents (leak).
			// if noisy min, the state is the min of parents.
			// if noisy max, the state is the max of parents.
			// if noisy xor, the state is 1 when the number of L != 0 is odd
			// (otherwise, the state is 0)
			int stateToSet = -1;
			if (getDistributionType() == Distribution.NOISY_MIN) {
				// initialize with large state (to find states smaller than this)
				stateToSet = Integer.MAX_VALUE;
			} else if (getDistributionType() == Distribution.NOISY_XOR) {
				// initialize with 0 (because 0 parents is an even number).
				stateToSet = 0;
			}
			// iterate on states of parents (leak) to get the min/max/xor/sum state.
			// start from index 1 because index 0 is the model node
			double sum = 0;
			for (int varIndex = 1; varIndex < statesModelTable.length; varIndex++) {
				if (statesModelTable[varIndex] < 0) {
					throw new IllegalStateException("Found state " + statesModelTable[varIndex]
							+ " in a leak node while evaluating the Noisy min/max/xor/sum distribution in the CPT of "
							+ modelNode);
				}
				if (getDistributionType() == Distribution.NOISY_MIN) {
					// if noisy min, the state is the min of parents.
					if (statesModelTable[varIndex] < stateToSet) {
						stateToSet = statesModelTable[varIndex];
					}
				} else if (getDistributionType() == Distribution.NOISY_MAX) {
					// if noisy max, the state is the max of parents.
					if (statesModelTable[varIndex] > stateToSet) {
						stateToSet = statesModelTable[varIndex];
					}
				} else if (getDistributionType() == Distribution.NOISY_XOR) {
					// if noisy xor, the state is 1 when the number of L != 0 is odd
					// (otherwise, the state is 0)
					if (statesModelTable[varIndex] > 0) {
						stateToSet = (stateToSet + 1) % 2;
					}
				} else if (getDistributionType() == Distribution.NOISY_ADD) {
					// if noisy add, stateToSet stores the sum
					sum += getNumberFromStateIndex(modelTable.getVariableAt(varIndex), statesModelTable[varIndex]);
					// retrieve the state associated with this sum
					stateToSet = getStateIndexFromNumber(modelNode, sum);
				} else {
					throw new UnsupportedOperationException(getDistributionType() + " is not supported.");
				}
			}

			// P(M = min/max/xor/add | leak) = 100%, P(M = not min/max/xor/add | leak) = 0%
			float modelProb = (statesModelTable[0] == stateToSet) ? 1f : 0f;

			modelTable.setValue(cellIndex, modelProb);
			
		} // end of fill cells of model table
		
	}
	
	/**
	 * This is the inverse of {@link #getNumberFromStateIndex(INode, int)}
	 * 
	 * @param node : node containing the states to parse
	 * @param sum : number to search
	 * 
	 * @return index of the state representing a bin of this number..
	 */
	protected int getStateIndexFromNumber(INode node, double sum) {
		if (node == null) {
			throw new NullPointerException("Attempted to find state " + sum + " in null node.");
		}
		for (int state = 0; state < node.getStatesSize(); state++) {
			if (getNumberFromStateIndex(node, state) >= sum) {
				return state;
			}
		}
		return node.getStatesSize() - 1;
	}

	/**
	 * This is the inverse of {@link #getStateIndexFromNumber(INode, double)}
	 * 
	 * @param node  : node containing the states to parse
	 * @param index : the index of the state
	 * 
	 * @return Converts a state of a node to a number. The method will attempt to
	 *         parse the name of the state. If the name is not a number, then this
	 *         method will simply return the index. If index was invalid, it will
	 *         return zero.
	 */
	protected double getNumberFromStateIndex(INode node, int index) {
		try {
			// parse the state to a number.
			return Double.parseDouble(node.getStateAt(index));
		} catch (ArrayIndexOutOfBoundsException e) {
			// return default if index was invalid
			return 0d;
		} catch (Exception e) {
			// return the index directly if index was valid
			return index;
		}
	}

	/**
	 * Simply delegates to {@link #isICI(IProbabilityFunction)}
	 */
	@Override
	public boolean isICICompatible(INode node, Graph net) {

		// basic assertions
		if (node == null || net == null) {
			return false;
		}
		if (!(node instanceof ProbabilisticNode) || (node.getParentNodes().size() < 3)) {
			// no need to use ICI linear decomposition if this is not probabilistic node,
			// and there are less than 3 parents
			return false;
		}

		return isICI(((ProbabilisticNode) node).getProbabilityFunction());
	}

	/**
	 * Performs temporal factorization of this distribution, by also including leak
	 * nodes. For instance, A<-[B,C,D,E] will become:
	 * 
	 * <pre>
	 *  /--LB<-B   /--LC<-C  /--LD<-D
	 * v          v         v
	 * A<--------D1<-------D2<---LE<--E
	 * </pre>
	 * 
	 * Where LX are leak nodes for nodes X; and {D1,D2} are the nodes that divorces.
	 * 
	 * @param node : it is expected to be a {@link ProbabilisticNode}
	 * @param net  : it is expected to be a {@link ProbabilisticNetwork}
	 * 
	 */
	@Override
	public void treatICI(INode node, Graph net) {
		// basic assertions
		if (node == null || net == null) {
			return;
		}

		// make sure we are working with probabilistic nodes
		ProbabilisticNode mainNode;
		try {
			mainNode = (ProbabilisticNode) node;
		} catch (ClassCastException e) {
			throw new IllegalArgumentException("Node is expected to be a probabilistic node.", e);
		}
		// make sure we are working with probabilistic network
		ProbabilisticNetwork network;
		try {
			network = (ProbabilisticNetwork) net;
		} catch (ClassCastException e) {
			throw new IllegalArgumentException("Network is expected to be a probabilistic network.", e);
		}

		// backup what network was used for this node
		getNetworkBackup().put(mainNode, network);

		// get the CPT
		PotentialTable table = mainNode.getProbabilityFunction();

		// TODO also handle count table of leak nodes if applicable.
		// "Network#getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + mainNode.getName())"
		// can be used to retrieve the count tables for each node.

		// get parents. Use a clone, because the original list will be changed
		// (we'll remove parents from main node)
		ArrayList<INode> originalParents = new ArrayList<>(mainNode.getParentNodes());

		// create leak nodes
		// leakNodes and originalParents shall correspond by indexes
		List<INode> leakNodes = new ArrayList<>(originalParents.size());
		// noted before the nodes are made, so that undo() removes them also when this method fails halfway (#54)
		getLeakBackup().put(mainNode, leakNodes);
		for (INode parent : originalParents) {
			// decide a position to insert node
			Double x = null;
			Double y = null;
			if (parent instanceof Node) {
				// below the parent
				x = ((Node) parent).getPosition().getX();
				// place node somewhere in between child and parent, but closer to parent
				y = .4 * mainNode.getPosition().getY() + .6 * ((Node) parent).getPosition().getY();
			}
			

			ProbabilisticNode leak = (ProbabilisticNode) buildLeakNode(parent, mainNode);
			leak.setPosition(x, y);

			// make sure name is unique
			String name = "Leak_" + parent.getName();
			if (network.getNodeIndex(name) >= 0) {
				// find an suffix that does not exist in network yet
				int suffixNumber = 1;
				while (network.getNodeIndex(name + "_" + suffixNumber) >= 0) {
					suffixNumber++;
				}
				name += "_" + suffixNumber;
			}
			leak.setName(name);

			// don't forget to include node into network
			network.addNode(leak);

			// connect leak nodes with parents
			try {
				Edge edge = new Edge((Node) parent, leak);
				// avoid duplicate edges
				if (network.hasEdge((Node) parent, leak) < 0) {
					// do not use network.addEdge because it will automatically change the cpt
					((Node) parent).addChild(leak);
					leak.addParent((Node) parent);
					network.getEdges().add(edge);
				}
			} catch (InvalidParentException e) {
				throw new IllegalArgumentException(e);
			}

			leakNodes.add(leak);
		}

		// backup original CPT, because we'll change it
		getTableBackups().put(mainNode, (PotentialTable) table.clone());

		// disconnect main node from parents. This will change cpt of main node as well
		for (INode parent : originalParents) {
			Edge edge = network.getEdge((Node) parent, mainNode);
			if (edge != null) {
				network.removeEdge(edge);
			}
		}

		// Create divorcing/partition nodes. We need numParents-2 divorcing nodes
		List<INode> divorcingNodes = new ArrayList<>(leakNodes.size() - 2);
		getDivorcingNodesBackup().put(mainNode, divorcingNodes); // noted before the nodes are made, as the leak nodes
		for (int leakIndex = 0; leakIndex < leakNodes.size(); leakIndex++) {
			// extract the current leak node to be connected
			Node leak = (Node) leakNodes.get(leakIndex);

			// candidate of a child for the current leak node
			Node child = mainNode;

			// first leak is connected directly to main node
			if (leakIndex == 0) {
				try {
					network.addEdge(new Edge(leak, mainNode));
				} catch (InvalidParentException e) {
					throw new IllegalArgumentException(e);
				}
			} else if (leakIndex + 1 >= leakNodes.size()) {
				// last leak is connected directly to last divorcing node
				if (!divorcingNodes.isEmpty()) {
					child = (Node) divorcingNodes.get(divorcingNodes.size() - 1);
				}
				try {
					network.addEdge(new Edge(leak, child));
				} catch (InvalidParentException e) {
					throw new IllegalArgumentException(e);
				}
			} else {
				// create new divorcing node
				ProbabilisticNode divorcingNode = addNewNodeToNet("Partition_" + leak.getName(),
						leak.getPosition().getX(), mainNode.getPosition().getY()
								// place divorce node at the other side of the main node
								+ Math.abs(mainNode.getPosition().getY() - leak.getPosition().getY()),
						mainNode, network);

				// connect new divorcing node to last divorcing node
				// (if there is no divorcing node, connect to mainNode)
				if (!divorcingNodes.isEmpty()) {
					child = (Node) divorcingNodes.get(divorcingNodes.size() - 1);
				}
				try {
					network.addEdge(new Edge(divorcingNode, child));
				} catch (InvalidParentException e) {
					throw new IllegalArgumentException(e);
				}

				// connect leak node to new divorcing node
				try {
					// Note: cpt will be filled only after all parents were created
					network.addEdge(new Edge(leak, divorcingNode));
				} catch (InvalidParentException e) {
					throw new IllegalArgumentException(e);
				}

				divorcingNodes.add(divorcingNode);
			}

		}

		// distribution of main node will become deterministic
		fillModelTable(mainNode);

		// cpt of all divorcing nodes and main node are the same
		// (deterministic dist with 2 parents, all nodes with same number of states)
		for (INode divorcing : divorcingNodes) {
			if (divorcing instanceof ProbabilisticNode) {
				// just copy the table of main node to this node
				fillModelTable((ProbabilisticNode) divorcing);
			}
		}

	}

	/**
	 * @param name     : name of new node. Numbers will be appended if name is not
	 *                 unique in network
	 * @param x        : position of new node. If null, will be placed near
	 *                 mainNode.
	 * @param y        : position of new node. If null, will be placed near
	 *                 mainNode.
	 * @param mainNode : the states of new node will be the same of this node.
	 * @param network  : the new node will be added to this network. It is also used
	 *                 to check uniqueness of name.
	 * @return a new probabilistic node with specified name, position.
	 */
	protected ProbabilisticNode addNewNodeToNet(String name, Double x, Double y, ProbabilisticNode mainNode,
			ProbabilisticNetwork network) {

		ProbabilisticNode newNode = new ProbabilisticNode();

		if (x == null) {
			// randomly place it close to main node
			x = mainNode.getPosition().getX() + (random.nextBoolean() ? -1 : 1) * random.nextDouble() * 200;
		}
		if (y == null) {
			// randomly place it close to main node
			y = mainNode.getPosition().getY() + (random.nextBoolean() ? -1 : 1) * random.nextDouble() * 200;
		}

		newNode.setPosition(x, y);

		// node has same states of mainNode (child)
		for (int i = 0; i < mainNode.getStatesSize(); i++) {
			newNode.appendState(mainNode.getStateAt(i));
		}

		// make sure name is unique
		if (network.getNodeIndex(name) >= 0) {
			// find an suffix that does not exist in network yet
			int suffixNumber = 1;
			while (network.getNodeIndex(name + "_" + suffixNumber) >= 0) {
				suffixNumber++;
			}
			name += "_" + suffixNumber;
		}
		newNode.setName(name);
		newNode.setDescription(name);

		// initialize potential table too
		newNode.getProbabilityFunction().addVariable(newNode);

		// don't forget to include node into network
		network.addNode(newNode);

		return newNode;
	}

	@Override
	public void undo() {

		// all nodes and nets changed by this object were supposedly stored in
		// getNetworkBackup()
		for (Entry<INode, Graph> entry : getNetworkBackup().entrySet()) {

			// delete all divorcing nodes
			List<INode> nodes = getDivorcingNodesBackup().get(entry.getKey());
			if (nodes != null) {
				for (INode node : nodes) {
					// this will also remove the edges to/from this node
					try {
						entry.getValue().removeNode((Node) node);
					} catch (ClassCastException e) {
						Debug.println(getClass(), "Could not delete node " + node, e);
					}
				}
			}

			// delete all leak nodes
			nodes = getLeakBackup().get(entry.getKey());
			if (nodes != null) {
				for (INode node : nodes) {
					// this will also remove the edges to/from this node
					try {
						entry.getValue().removeNode((Node) node);
					} catch (ClassCastException e) {
						Debug.println(getClass(), "Could not delete node " + node, e);
					}
				}
			}

			// extract cpt of main node in order to reconnect parents
			// and restore probability
			PotentialTable backupTable = getTableBackups().get(entry.getKey());

			if (backupTable != null) {
				// reconnect parents and main node (parents must be connected in the same order)
				// start from 1, because 0 is the main node itself
				for (int i = 1; i < backupTable.getVariablesSize(); i++) {

					Node parent = (Node) backupTable.getVariableAt(i);
					try {
						entry.getValue().addEdge(new Edge(parent, (Node) entry.getKey()));
					} catch (Exception e) {
						Debug.println(getClass(), "Could not reconnect " + parent + " and " + entry.getKey(), e);
					}
				}

				// restore content of CPT of main node
				if (entry.getKey() instanceof ProbabilisticNode) {
					((ProbabilisticNode) entry.getKey()).getProbabilityFunction().setValues(backupTable.getValues());
				}
			}

		}

		// The network is as the user entered it again, so forget the backups. Otherwise the next call would put these old
		// tables and arcs back over what the user changes from now on (#4359).
		getNetworkBackup().clear();
		getDivorcingNodesBackup().clear();
		getLeakBackup().clear();
		getTableBackups().clear();
	}

	/**
	 * @return the distributionType
	 * 
	 * @see #visitCPTCells(IProbabilityFunction, boolean)
	 */
	@Override
	public Distribution getDistributionType() {
		return distributionType;
	}

	/**
	 * @param distributionType the distributionType to set
	 * 
	 * @see #visitCPTCells(IProbabilityFunction, boolean)
	 * @see #getSupportedDistributions()
	 */
	@Override
	public void setDistributionType(Distribution distributionType) {
		if (!getSupportedDistributions().contains(distributionType)) {
			throw new IllegalArgumentException(distributionType + " not supported.");
		}
		this.distributionType = distributionType;
	}

	/**
	 * @return if true, then {@link NoisyMaxCPTConverter} will be used when
	 *         {@link #getDistributionType()} is {@link Distribution#NOISY_MAX}.
	 */
	public boolean isUseSuperclassNoisyMax() {
		return useSuperclassNoisyMax;
	}

	/**
	 * @param useSuperclassNoisyMax : if true, then {@link NoisyMaxCPTConverter}
	 *                              will be used when {@link #getDistributionType()}
	 *                              is {@link Distribution#NOISY_MAX}.
	 */
	public void setUseSuperclassNoisyMax(boolean useSuperclassNoisyMax) {
		this.useSuperclassNoisyMax = useSuperclassNoisyMax;
	}

	@Override
	public synchronized List<Distribution> getSupportedDistributions() {
		if (supportedDistributions == null) {
			supportedDistributions = new ArrayList<>(3);
			supportedDistributions.add(Distribution.NOISY_MAX);
			supportedDistributions.add(Distribution.NOISY_MIN);
			supportedDistributions.add(Distribution.NOISY_XOR);
			supportedDistributions.add(Distribution.NOISY_ADD);
		}
		return supportedDistributions;
	}

	/**
	 * @param supportedDistributions the supportedDistributions to set
	 */
	protected synchronized void setSupportedDistributions(List<Distribution> supportedDistributions) {
		this.supportedDistributions = supportedDistributions;
	}

	/**
	 * @return the backups of the cpts of {@link Graph#getNodes()} used in
	 *         {@link #treatICI(INode, Graph)}. This will also lazily instantiate
	 *         map if null.
	 */
	public Map<INode, PotentialTable> getTableBackups() {
		if (tableBackups == null) {
			tableBackups = new HashMap<>();
		}
		return tableBackups;
	}

	/**
	 * @param tableBackups: the backups of the cpts of {@link Graph#getNodes()} used
	 *                      in {@link #treatICI(INode, Graph)}. This will also
	 *                      lazily instantiate map if null.
	 */
	protected void setTableBackups(Map<INode, PotentialTable> tableBackups) {
		if (tableBackups == null) {
			tableBackups = new HashMap<>();
		}
		this.tableBackups = tableBackups;
	}

	/**
	 * @return a backup of what network was used in {@link #treatICI(INode, Graph)}
	 */
	public Map<INode, Graph> getNetworkBackup() {
		if (networkBackup == null) {
			networkBackup = new HashMap<>();
		}
		return networkBackup;
	}

	/**
	 * @param networkBackup: a backup of what network was used in
	 *                       {@link #treatICI(INode, Graph)}
	 */
	protected void setNetworkBackup(HashMap<INode, Graph> networkBackup) {
		this.networkBackup = networkBackup;
	}

	/**
	 * @return the leak nodes generated at {@link #treatICI(INode, Graph)}. Will
	 *         lazily instantiate it if null.
	 */
	public Map<INode, List<INode>> getLeakBackup() {
		if (leakBackup == null) {
			leakBackup = new HashMap<>();
		}
		return leakBackup;
	}

	/**
	 * @param leakBackup the leak nodes generated at
	 *                   {@link #treatICI(INode, Graph)}. {@link #getLeakBackup()}
	 *                   will lazily instantiate it if null.
	 */
	protected void setLeakBackup(Map<INode, List<INode>> leakBackup) {
		this.leakBackup = leakBackup;
	}

	/**
	 * @return the divorcing nodes generated at {@link #treatICI(INode, Graph)}.
	 *         Will lazily instantiate it if null.
	 */
	public Map<INode, List<INode>> getDivorcingNodesBackup() {
		if (divorcingNodesBackup == null) {
			divorcingNodesBackup = new HashMap<>();
		}
		return divorcingNodesBackup;
	}

	/**
	 * @param divorcingNodesBackup the divorcing nodes generated at
	 *                             {@link #treatICI(INode, Graph)}.
	 *                             {@link #getDivorcingNodesBackup()} will lazily
	 *                             instantiate it if null.
	 */
	protected void setDivorcingNodesBackup(Map<INode, List<INode>> divorcingNodesBackup) {
		this.divorcingNodesBackup = divorcingNodesBackup;
	}

}
