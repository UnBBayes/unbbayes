package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.INode;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * It reads some columns of a CPT and automatically fills other columns, so that
 * the CPT becomes a noisy-min distribution.
 * 
 * @author cardialfly
 */
public class SimpleICICPTConverter extends NoisyMaxCPTConverter {

	private Distribution distributionType = Distribution.NOISY_MIN;

	/**
	 * The canonical distribution types supported by {@link SimpleICICPTConverter}.
	 * <ul>
	 * <li>{@link Distribution#NOISY_MAX} : generalization of Noisy-OR (noisy
	 * extension of boolean OR) for categorical variables with more than 2
	 * states.</li>
	 * <li>{@link Distribution#NOISY_MIN} : generalization of Noisy-AND (noisy
	 * extension of boolean AND) for categorical variables with more than 2
	 * states.</li>
	 * <li>{@link Distribution#NOISY_XOR} : Noisy extension to the boolean XOR
	 * (exclusive OR).</li>
	 * </ul>
	 * 
	 * @author cardialfly
	 */
	public static enum Distribution {
		/**
		 * Generalization of Noisy-OR (noisy extension of boolean OR) for categorical
		 * variables with more than 2 states
		 */
		NOISY_MAX,
		/**
		 * Generalization of Noisy-AND (noisy extension of boolean AND) for categorical
		 * variables with more than 2 states
		 */
		NOISY_MIN,
		/** Noisy extension to the boolean XOR (exclusive OR) */
		NOISY_XOR,
	}

//	/**
//	 * Default constructor. The distribution type will be set to
//	 * {@link Distribution#NOISY_MIN} by default.
//	 * 
//	 * @see #setDistributionType(Distribution)
//	 */
//	public SimpleICICPTConverter() {
//		this(Distribution.NOISY_MIN);
//	}

	/**
	 * Default constructor initializing the canonic distribution type
	 * 
	 * @param distributionType : type of the model distribution to use.
	 */
	public SimpleICICPTConverter(Distribution distributionType) {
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
	protected boolean visitCPTCells(IProbabilityFunction localDistribution, boolean isToOverwrite) {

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

//		// extract Y (the owner)
//		INode owner = table.getVariableAt(0);
//
//		// iterate on the table of P(Y|X), to check or overwrite its cells
//		for (int currentTableIndex = 0; currentTableIndex < table.tableSize(); currentTableIndex++) {
//
//			// there is no need to check/overwrite columns associated with user-defined
//			// parameters.
//			if (isCPTColumnWithGivenParameter(currentTableIndex, table)) {
//				continue;
//			}
//
//			// The states of Y and [X1,...,XN]
//			int[] coordYX = table.getMultidimensionalCoord(currentTableIndex);
//
//			// Let's calculate SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
//			float sum = 0;
//
//			// We shall iterate on L (joint states of L1,...,LN).
//			// M and L have the same states of Y,
//			// so joint states of L = (num states Y)^N.
//			// Use another PotentialTable, so that we can use its helper methods
//			PotentialTable jointLeakTable = new ProbabilisticTable();
//
//			// obtain a table of joint states of L1,...,LN
//			// by adding the owner (Y) N times
//			for (int varIndex = 1; varIndex < table.variableCount(); varIndex++) {
//				jointLeakTable.addVariable(owner);
//			}
//
//			// Now, iterate on the joint states of L1,...,LN
//			for (int jointLeakTableIndex = 0; jointLeakTableIndex < jointLeakTable.tableSize(); jointLeakTableIndex++) {
//
//				// extract the states of L1,...,LN related to current index
//				int[] leakStates = jointLeakTable.getMultidimensionalCoord(jointLeakTableIndex);
//
//				// calculate PROD_i[P(Li|Xi)]
//				double product = 1d;
//				// iterate on "i" of PROD_i[P(Li|Xi)]
//				for (int leakIndex = 0; leakIndex < leakStates.length; leakIndex++) {
//
//					// Let's obtain P(Li|Xi)
//					float currentProb = Float.NaN;
//
//					// Note: index of leak + 1 is the index of X in coordYX
//					if (leakStates[leakIndex] == 0 && coordYX[leakIndex + 1] == 0) {
//						// P(Li = 0 | Xi = 0) = 100% in a noisy min/max/xor distribution
//						currentProb = 1f;
//					} else if (leakStates[leakIndex] != 0 && coordYX[leakIndex + 1] == 0) {
//						// P(Li = not 0 | Xi = 0) = 0% in a noisy min/max/xor distribution
//						currentProb = 0f;
//					} else {
//						// P(Li | Xi = not 0) = "Given by the user"
//						// = P(Y|X1=0,X2=0,...,Xi=not 0,...,XN-1=0,XN=0).
//
//						// Get the index of (Y,X1=0,X2=0,...,Xi=not 0,...,XN-1=0,XN=0)
//						int[] userGivenProbCoord = table.getMultidimensionalCoord(currentTableIndex);
//
//						// state of Y is already set to current,
//						// so just set X1=0,X2=0,...,Xi=not 0,...,XN-1=0,XN=0
//						for (int varIndex = 1; varIndex < userGivenProbCoord.length; varIndex++) {
//							if (varIndex - 1 != leakIndex) {
//								// this is not Xi. Set state to 0.
//								userGivenProbCoord[varIndex] = 0;
//							} // else this is Xi. Use (keep) the current index value.
//
//						}
//
//						// This is the P(Y|X1=0,X2=0,...,Xi=not 0,...,XN-1=0,XN=0)
//						currentProb = table.getValue(userGivenProbCoord);
//					}
//
//					// Update PROD_i[P(Li|Xi)]
//					product *= currentProb;
//					if (product == 0f) {
//						break;
//					}
//
//				} // end of iterate on "i" of PROD_i[P(Li|Xi)]
//
//				// Let's calculate P(M|L) = deterministic model distribution
//
//				// find the state of M to be 100% given current states of L
//				// if noisy min, the state is the min of parents.
//				// if noisy max, the state is the max of parents.
//				// if noisy xor, the state is 1 when the number of L != 0 is odd
//				// (otherwise, the state is 0)
//				int stateToSetTo100 = -1;
//				if (getDistributionType() == Distribution.NOISY_MIN) {
//					// initialize with large state (to find states smaller than this)
//					stateToSetTo100 = Integer.MAX_VALUE;
//				} else if (getDistributionType() == Distribution.NOISY_XOR) {
//					// initialize with 0 (because 0 parents is an even number).
//					stateToSetTo100 = 0;
//				}
//				// iterate on states of L to get the min/max/xor state
//				for (int leakIndex = 0; leakIndex < leakStates.length; leakIndex++) {
//					if (leakStates[leakIndex] < 0) {
//						throw new IllegalStateException("Found state " + leakStates[leakIndex]
//								+ " in a leak node while evaluating the Noisy min/max/xor distribution in the CPT of "
//								+ owner);
//					}
//					if (getDistributionType() == Distribution.NOISY_MIN) {
//						// if noisy min, the state is the min of parents.
//						if (leakStates[leakIndex] < stateToSetTo100) {
//							stateToSetTo100 = leakStates[leakIndex];
//						}
//					} else if (getDistributionType() == Distribution.NOISY_MAX) {
//						// if noisy max, the state is the max of parents.
//						if (leakStates[leakIndex] > stateToSetTo100) {
//							stateToSetTo100 = leakStates[leakIndex];
//						}
//					} else if (getDistributionType() == Distribution.NOISY_XOR) {
//						// if noisy xor, the state is 1 when the number of L != 0 is odd
//						// (otherwise, the state is 0)
//						if (leakStates[leakIndex] > 0) {
//							stateToSetTo100 = (stateToSetTo100 + 1) % 2;
//						}
//					}
//				}
//				// P(M = min/max | L) = 100%, P(M = not min/max | L) = 0%
//				float modelProb = (coordYX[0] == stateToSetTo100) ? 1f : 0f;
//
//				// update sum with P(M|L)PROD_i[P(Li|Xi)]
//				sum += modelProb * product;
//
//			} // end of iteration on the joint states of L1,...,LN
//
//			if (isToOverwrite) {
//				// just set current cell to the estimated SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
//				table.setValue(currentTableIndex, sum);
//			} else {
//				// check if the value of current cell is SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
//				// with some error margin
//				float currentValue = table.getValue(currentTableIndex);
//				if (Math.abs(currentValue - sum) > getProbErrorMargin()) {
//					// current cell diverges from SUM_L[P(M|L)PROD_i[P(Li|Xi)]]
//					return false;
//				}
//			}
//
//		} // end of iteration on the table of P(Y|X)

		// build a new ICI table
		PotentialTable iciTable = buildICITable(table);
		if (iciTable.tableSize() != table.tableSize()) {
			throw new RuntimeException(
					"Size of generated ICI table is " + iciTable.tableSize() + ". Expected " + table.tableSize());
		}

		// if original table is equal to ICI table, then we have ICI.
		for (int cellIndex = 0; cellIndex < iciTable.tableSize(); cellIndex++) {
//			// let some columns (the one with only 1 parent in non-0 state) 
//			// to have the same values of user-defined parameters
//			if (isCPTColumnWithGivenParameter(cellIndex, table)) {
//				continue;
//			}
			// the above was commented out because 
			// they were only valid in noisy-max.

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

		// leak node also has same states of owner node
		List<ProbabilisticNode> leakNodes = new ArrayList<ProbabilisticNode>();
		for (int varIndex = 1; varIndex < originalTable.variableCount(); varIndex++) {
			ProbabilisticNode leakNode = new ProbabilisticNode();
			leakNode.setName("L" + (varIndex - 1));
			leakNode.removeAllStates();
			// add state until number of states is the same
			for (int i = 0; i < Integer.MAX_VALUE; i++) {
				if (leakNode.getStatesSize() >= ownerNode.getStatesSize()) {
					break;
				}
				leakNode.appendState("i");
			}
			leakNodes.add(leakNode);

			// build table P(Leak | Parent)
			PotentialTable leakTable = leakNode.getProbabilityFunction();
			if (leakTable.getVariablesSize() < 1) {
				leakTable.addVariable(leakNode);
			}
			leakTable.addVariable(originalTable.getVariableAt(varIndex));

			// fill value of cells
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
					statesOriginalTable[varIndex] = statesLeakTable[1];

					// set P(Leak=x | Parent=y) = P(Owner=x | Parent=y, Others = 0)
					leakTable.setValue(leakTableCellIndex, originalTable.getValue(statesOriginalTable));
				}
			}
		}

		// model node (deterministic min/max/xor) has same states of owner node
		ProbabilisticNode modelNode = new ProbabilisticNode();
		modelNode.setName("M");
		modelNode.removeAllStates();
		// add state until number of states is the same
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (modelNode.getStatesSize() >= ownerNode.getStatesSize()) {
				break;
			}
			modelNode.appendState("i");
		}

		// build model (deterministic min/max/xor) table
		PotentialTable modelTable = modelNode.getProbabilityFunction();
		if (modelTable.getVariablesSize() < 1) {
			modelTable.addVariable(modelNode);
		}
		for (ProbabilisticNode leakNode : leakNodes) {
			modelTable.addVariable(leakNode);
		}
		// fill value of cells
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
			// iterate on states of parents (leak) to get the min/max/xor state.
			// start from index 1 because index 0 is the model node
			for (int varIndex = 1; varIndex < statesModelTable.length; varIndex++) {
				if (statesModelTable[varIndex] < 0) {
					throw new IllegalStateException("Found state " + statesModelTable[varIndex]
							+ " in a leak node while evaluating the Noisy min/max/xor distribution in the CPT of "
							+ ownerNode);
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
				}
			}

			// P(M = min/max/xor | leak) = 100%, P(M = not min/max/xor | leak) = 0%
			float modelProb = (statesModelTable[0] == stateToSet) ? 1f : 0f;

			modelTable.setValue(cellIndex, modelProb);
		} // end of fill cells of model table

		// create a table that will join the model table and leak tables
		ProbabilisticTable joinedTable = new ProbabilisticTable();
		// the joined table shall contain the model node
		joinedTable.addVariable(modelNode);
		// the joined table shall contain the leak nodes too
		for (ProbabilisticNode leak : leakNodes) {
			joinedTable.addVariable(leak);
		}
		// the joined table shall contain the original parent nodes too
		for (int varIndex = 1; varIndex < originalTable.variableCount(); varIndex++) {
			joinedTable.addVariable(originalTable.getVariableAt(varIndex));
		}

		// initialize with null value of multiplication
		joinedTable.fillTable(1f);

		// joined table is the product of tables
		joinedTable.opTab(modelTable, PotentialTable.PRODUCT_OPERATOR);
		for (ProbabilisticNode leak : leakNodes) {
			joinedTable.opTab(leak.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}

		// marginalize out the leak nodes (to obtain table with only model node and
		// parents)
		for (ProbabilisticNode leak : leakNodes) {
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
	 * @return the distributionType
	 * 
	 * @see #visitCPTCells(IProbabilityFunction, boolean)
	 */
	public Distribution getDistributionType() {
		return distributionType;
	}

	/**
	 * @param distributionType the distributionType to set
	 * 
	 * @see #visitCPTCells(IProbabilityFunction, boolean)
	 */
	public void setDistributionType(Distribution distributionType) {
		this.distributionType = distributionType;
	}

}
