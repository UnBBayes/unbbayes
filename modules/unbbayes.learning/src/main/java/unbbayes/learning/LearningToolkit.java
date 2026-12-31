package unbbayes.learning;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
  * 
  * @author Shou Matsumoto Edited by Young
  * @author Bo
  */
public abstract class LearningToolkit{
	public List<LearningNode> global_variables; 
	public Map<String, LearningNode> data_variables = new HashMap<String, LearningNode>(); 
    
	Map<LearningNode, float[][]> dataBaseForEachRV = new HashMap<LearningNode, float[][]>();
	/** Names of the parents, in order, that the counts in {@link #dataBaseForEachRV} were made for (LEARN-06, #364). */
	Map<LearningNode, List<String>> parentsForEachRV = new HashMap<LearningNode, List<String>>();

    protected long caseNumber;
    protected int[][] dataBase;
    protected int[] vector;
    protected boolean compacted;
     
    private ProbabilisticNetwork emptyNet = null;
    private ProbabilisticNetwork learnedNet = null;
    
	private boolean isSupportNonUniformPriors = false;
	private boolean isSupportHardConstraints = false;
	private float nonUniformPriorWeight = 1f;
    
    /** Error margin used in float comparisons */
	public static final float TABLE_FLOAT_ERROR_MARGIN = 0.0001f;
		
	/**
	 * @deprecated use {@link #getProbability(float[][], LearningNode)} instead
	 */
    protected void getProbability(int[][] arrayNijk, LearningNode variable){
    	float[][] arrayNijkFloat = new float[arrayNijk.length][arrayNijk[0].length];
    	for (int i = 0; i < arrayNijk.length; i++) {
			for (int j = 0; j < arrayNijk[i].length; j++) {
				arrayNijkFloat[i][j] = arrayNijk[i][j];
			}
		}
    	this.getProbability(arrayNijkFloat, variable);
    }

	/**
	 * This method sets the probability of a given learning node using an array.
	 * This will also update the count tables at
	 * {@link #getCountTable(Network, Node)}
	 * 
	 * @param arrayNijk
	 * @param variable
	 * @see CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX
	 * @see #getEmptyNet()
	 */
	/** Whether both tables have the same variables in the same order. */
	private static boolean hasSameVariables(PotentialTable first, PotentialTable second) {
		if (first.getVariablesSize() != second.getVariablesSize()) {
			return false;
		}
		for (int i = 0; i < first.getVariablesSize(); i++) {
			if (first.getVariableAt(i) != second.getVariableAt(i)) {
				return false;
			}
		}
		return true;
	}

	protected void getProbability(float[][] arrayNijk, LearningNode variable) {
		List<List<Integer>> instanceVector;
		List<Integer> instance = new ArrayList<>();
		float probability;
		// a float: expected counts from EM are fractional (#803)
		float nij;
		int ri = getStateSize(variable);
		int nijLength = getTotalParentStateSize(variable.getPais());
		instanceVector = getInstancesAsNodes(variable.getPais());

		for (int i = 0; i < nijLength; i++) {
			nij = 0;

			for (int j = 0; j < ri; j++) {
				nij += arrayNijk[j][i];
			}

			if (instanceVector.size() > 0) {
				instance = instanceVector.get(i);
			}

			for (int j = 0; j < ri; j++) {
				probability = (float) (1 + arrayNijk[j][i]) / (ri + nij);
				int coord[];
//				coord = new int[nijLength + 1];
				coord = new int[instance.size() + 1];
				coord[0] = j;

				for (int k = 1; k <= instance.size(); k++) {
					coord[k] = ((Integer) instance.get(k - 1)).intValue();
				}

				variable.getProbabilidades().setValue(coord, probability);
				// also fill table of counts
				// TODO ensure the variables in table of counts has same order or learning nodes when parameter learning is invoked twice
				String tablePropName = CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + variable.getName();
				PotentialTable countTable = null;
				countTable = (PotentialTable) getLearnedNet().getProperty(tablePropName);
				if (countTable != null && !hasSameVariables(countTable, variable.getProbabilidades())) {
					// made for another parent set: start a new table of counts (LEARN-06, #364)
					countTable = null;
				}
				if (countTable == null) {
					countTable = new ProbabilisticTable();
					for (int varIndex = 0; varIndex < variable.getProbabilidades().getVariablesSize(); varIndex++) {
						INode var = variable.getProbabilidades().getVariableAt(varIndex);
						countTable.addVariable(var);
					}
				}

				float count = arrayNijk[j][i];

				// check if we should consider prior probabilities specified by the user
				if (isSupportHardConstraints() || isSupportNonUniformPriors()) {
					// extract prior CPT if needed
					PotentialTable priorCPT = null;
					// extract the template net to extract the prior prob
					ProbabilisticNetwork templateNet = getEmptyNet();
					if (templateNet != null) {
						// extract the template node if any
						Node templateNode = templateNet.getNode(variable.getName());
						if (templateNode instanceof ProbabilisticNode) {
							// instanceof returns false if null
							// extract the non-uniform prior
							priorCPT = ((ProbabilisticNode) templateNode).getProbabilityFunction();
						}
					}
					if (priorCPT != null) {
//						float prior = priorCPT.getValue(coord);
						float prior = priorCPT.getValue(
								// Translate the index because variables may not be in the same order...
								// TODO optimize by ensuring the variables to be in the same order.
								priorCPT.translateTableIndex(variable.getProbabilityFunction(),
										variable.getProbabilityFunction().getLinearCoord(coord)));
						if (prior <= 0f) {
							// force hard constraint: 0% should not be overridden by data
							count = 0f;
						} else if (isSupportNonUniformPriors()) {
							// append weighted non-uniform prior
							count += Math.round(getNonUniformPriorWeight() * prior);
						}
					}
				}

				countTable.setValue(coord, count);
				learnedNet.addProperty(tablePropName, countTable);
			}
		}

		// ajusting probabilities above or below 100% caused by floating point's precision. Once, after every column is
		// set: it scans the whole table, and inside the loop over the parents' states it ran once per column, so a node
		// with many parent states took time quadratic in its table (#2617). The tables are the same: a fix to a column
		// not yet set was overwritten when it was set, and fixing a column again changes nothing.
		this.fixTotalProbability(variable);
	}

	/**
	 * Extracts the table of absolute frequencies (counts) of a node in a learned
	 * network
	 * 
	 * @param learnedNet : the learned network. See {@link #getLearnedNet()}
	 * @param node       : a node in the learned network.
	 * @return a {@link PotentialTable} with the absolute frequencies.
	 * @see CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX
	 * @see Network#getProperties()
	 */
	public PotentialTable getCountTable(Network learnedNet, Node node) {
		// extract the name of the property that stores the count table
		String countTablePropertyName = CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName();
		try {
			return (PotentialTable) learnedNet.getProperty(countTablePropertyName);
		} catch (Exception e) {
			Debug.println(getClass(),
					"Could not extract property " + countTablePropertyName + " from the network " + learnedNet, e);
		}
		return null;
	}

	/**
	 * This method fixes the probability values, if the sum of all possible states
	 * is not equal to 1.
	 * The adjustment is usually done by doing the following procedure:
	 * 		1 - find out the probability sum and get its difference compared to 1;
	 * 		2 - if there were a difference (the sum was not equal to 1), ajust
	 * 			the value of the greatest probability (find out what value in the
	 * 			table has the greatest probability and subtract the difference
	 * 			from it).
	 * 		3 - if the difference was positive
	 * value within the table.
	 * @param variable
	 */
	protected void fixTotalProbability(LearningNode variable) {
		
		PotentialTable table = variable.getProbabilityFunction();	// table to be analyzed
		
		int lineCounter = variable.getStatesSize();	// total numbers of lines
		int columnCounter = 1;						// total numbers of columns in this variable's table
		
		// calculate the number of columns
		int parentSize = variable.getParentNodes().size();
		for (int k = 0; k < parentSize; k++) {
			columnCounter *= variable.getParents().get(k).getStatesSize();
		}
		
		// verify the sum of all probabilities for each column
		for (int j = 0; j < columnCounter; j++) {
			
			float sum = 0;					// sum
			float greatestValue = -1.0f;	// greatest probability value of a column
			int greatestIndex = -1;			// index of the greatest probability value of a column
			
			// calculate the sum and update greatest value/index by iterating on lines
			for (int i = 0; i < lineCounter; i++) {
				int index = j * lineCounter + i;		// get the index of the next line of the same column
				float value = table.getValue(index);	// probability value of the current cell
				sum += value;
				
				if (value > greatestValue) {
					greatestValue = value;
					greatestIndex = index;
				}
			}
			
			float offset = 1.0f - sum;
			if (Math.abs(offset) > TABLE_FLOAT_ERROR_MARGIN) {
//				Debug.println(this.getClass(), "[" + variable.getName() + "] The sum of all probabilities was not exactly 1: obtained = " + sum + ".");
				
				// alter the value of the greatest probability value, using offset
				float oldValue = table.getValue(greatestIndex);
				float newValue = oldValue + offset;
				
				if (newValue >= 0.0f && newValue <= 1.0f) {
//					Debug.println(this.getClass(),"Altering value of index " + greatestIndex + " from " + oldValue + " to " + newValue);
					table.setValue(greatestIndex, newValue);
				} else {
					Debug.println("[" + this.getClass()+"] Offset error on index " + greatestIndex + ". Old value = " + oldValue + ", new value = " + newValue);
				}
			}
		}
	}

	public int getPosInData(LearningNode node){
		LearningNode dataNode = data_variables.get(node.getName());
		if (dataNode != null) {
			return dataNode.getPos();
		}
		return node.getPos();
	}
	
	/**
	 * 
	 * @param variable
	 * @param parents: this is specified as a list of nodes, but this is actually a list
	 * of {@link LearningNode}
	 * @return
	 */
	protected float[][] getFrequencies(LearningNode variable, List<Node> parents) {
		float[][] arrayNijk; 

		// get existing data from each RV
//		float[][] existingarrayNijk = dataBaseForEachRV.get(variable);
		 
		{
			if (parents == null) {
				parents = new ArrayList<Node>();
				arrayNijk = new float[getStateSize(variable)][1];
			} else {
				arrayNijk = new float[getStateSize(variable)][getTotalParentStateSize(parents)];
			}
			 
			dataBaseForEachRV.put(variable, arrayNijk);
			List<String> parentNames = new ArrayList<String>();
			for (Node parent : parents) {
				parentNames.add(parent.getName());
			}
			parentsForEachRV.put(variable, parentNames);
		} 

		int parentsLength = parents.size();
		int stateVector[] = new int[parentsLength];
		int positionVector[] = new int[parentsLength];
		int maxVector[] = new int[parentsLength];

		for (int i = 0; i < parentsLength; i++) {
			Node node = parents.get(i);
			if (node instanceof LearningNode) {
				positionVector[i] = getPosInData((LearningNode) node);
			} else {
				positionVector[i] = -1;
			}
			maxVector[i] =  getStateSize(node);
			stateVector[i] = maxVector[i];
		}
		
		// the position of the current variable in data
		int pos = getPosInData(variable);
		// rows in the data with any missing data in the variable itself or in its parents
		List<Integer> missingRows = new ArrayList<>();
		
		// Fast path (#2694): when every parent is a column of the data, the joint parent state of a row is plain integer
		// arithmetic, so no list is built per row. It counts exactly as the general loop below does (that loop's list
		// has one entry here, so it adds 1f, or vector[row] / 1f), and leaves maxVector as that loop leaves it.
		boolean allParentsInData = true;
		for (int position : positionVector) {
			allParentsInData &= position >= 0;
		}
		if (allParentsInData && caseNumber > 0) {
			// stride[p]: the product of the state counts of the parents after p (the general loop's cumulative maxVector)
			int[] stride = new int[parentsLength];
			for (int p = parentsLength - 1; p >= 0; p--) {
				stride[p] = (p == parentsLength - 1) ? 1 : stride[p + 1] * maxVector[p + 1];
			}
			for (int p = parentsLength - 2; p >= 0; p--) {
				maxVector[p] *= maxVector[p + 1];
			}
			for (int dataRow = 0; dataRow < caseNumber; dataRow++) {
				int[] row = dataBase[dataRow];
				boolean missing = row[pos] == -1;
				int index = 0;
				for (int p = 0; p < parentsLength && !missing; p++) {
					int state = row[positionVector[p]];
					missing = state == -1;
					index += state * stride[p];
				}
				if (missing) {
					missingRows.add(dataRow);
				} else if (!compacted) {
					arrayNijk[row[pos]][index] += 1f / 1f;
				} else {
					arrayNijk[row[pos]][index] += vector[dataRow] / 1f;
				}
			}
		}
		
		for (int dataRow = 0; dataRow < (allParentsInData ? 0 : caseNumber); dataRow++) {
//			int index = 0;
			// use a list to support parents not declared in data
			// (parents declared in data will have only 1 entry, while the number of entries
			// for parents not found in data will be the number of its states)
			List<Integer> jointStatesOfCurrentParentInData = new ArrayList<Integer>(positionVector.length);	
			
			for (int parentIndex = positionVector.length - 1; parentIndex >= 0; parentIndex--) {
				int position = positionVector[parentIndex];
				if (parentIndex != positionVector.length - 1) {
					// 2nd iteration and so on
					if (position >= 0) {
//						index += dataBase[dataRow][position] * maxVector[parentIndex + 1];
						for (int i = 0; i < jointStatesOfCurrentParentInData.size(); i++) {
							jointStatesOfCurrentParentInData.set(i, jointStatesOfCurrentParentInData.get(i)
									+ dataBase[dataRow][position] * maxVector[parentIndex + 1]);
						}
					} else {
						// Negative position means parent was not in data
						// (parent is not an instance of LearningNode).
						// Extract current non-learning parent node
						Node parent = parents.get(parentIndex);
						int parentStateSize = getStateSize(parent);
						
						// update indexes
						List<Integer> newIndexes = new ArrayList<Integer>(
								jointStatesOfCurrentParentInData.size() * parentStateSize);
						for (int i = 0; i < jointStatesOfCurrentParentInData.size(); i++) {
							for (int state = 0; state < parentStateSize; state++) {
								// register all states of current parent
								newIndexes.add(
										jointStatesOfCurrentParentInData.get(i) + state * maxVector[parentIndex + 1]);
							}
						}
						// new indexes are considering all previous non-learning node parents as well
						jointStatesOfCurrentParentInData = newIndexes;
					}
					if (dataRow == 0) {
						maxVector[parentIndex] *= maxVector[parentIndex + 1];
					}
				} else {
					
					// 1st iteration
					if (position >= 0) {
//						index = dataBase[dataRow][position];
						// if parent is known, then just keep track of its state in data
						jointStatesOfCurrentParentInData.add(dataBase[dataRow][position]);
					} else {
						// Negative position means parent was not in data
						// (parent is not an instance of LearningNode).
						// Extract current non-learning parent node
						Node parent = parents.get(parentIndex);
						int parentStateSize = getStateSize(parent);
						for (int state = 0; state < parentStateSize; state++) {
							// register all states of current parent when parent is unknown
							// i.e., parent is not found in data
							jointStatesOfCurrentParentInData.add(state);
						}
					}
				}
			}
			if (!isMissingValue(positionVector, pos, dataRow)) {
				if (parentsLength == 0) {
					// there are no parents to this node
					if (!compacted) {
						arrayNijk[dataBase[dataRow][getPosInData(variable)]][0]++;
					} else {
						arrayNijk[dataBase[dataRow][getPosInData(variable)]][0] += vector[dataRow];
					}
				} else {
					// If parent was found in data, statesOfCurrentParentInData has only 1 entry.
					// If parent is unknown (not found in data), the number of entries in statesOfCurrentParentInData 
					// is the number of states of unknown parent.
					for (Integer ind : jointStatesOfCurrentParentInData) {
						if (!compacted) {
//							arrayNijk[dataBase[i][pos]][index]++;
							// append 1 if parent is known,
							// append 1/numStates if parent is unknown.
							arrayNijk[dataBase[dataRow][pos]][ind] += 1f
									/ ((float) jointStatesOfCurrentParentInData.size());
						} else {
//							arrayNijk[dataBase[i][pos]][index] += vector[i];
							arrayNijk[dataBase[dataRow][pos]][ind] += vector[dataRow]
									/ ((float) jointStatesOfCurrentParentInData.size());
						}
					}
				}
			} else {
				missingRows.add(dataRow);
			}
		}
		// if there are rows with missing data in current variable or any of its parents
		if (!missingRows.isEmpty()) {
			float[][] arrayNijkMissing = null;
//			int[][] vetorRepeticao = null;
			if (parentsLength == 0) {
				arrayNijkMissing = new float[getStateSize(variable)][1];				
			} else {
				arrayNijkMissing = new float[getStateSize(variable)][getTotalParentStateSize(parents)];				
			}
			for (int i = 0; i < missingRows.size(); i++) {
				int line = ((Integer) missingRows.get(i)).intValue();
				// a compacted row stands for vector[line] cases, as for complete rows above (LEARN-04, #362)
				float weight = compacted ? vector[line] : 1f;
				// array containing the states of the parents
				int[] missingVector = getMissingVector(positionVector, line);
				List<Integer> stateMissingVector = getStateMissingVector(stateVector, line, missingVector);
				List<List<Integer>> instances = getInstances(stateMissingVector);
				for (int j = 0; j < instances.size(); j++) {
					List<Integer> instance = instances.get(j);
					int cont = 0;
					int[] completeVector = copy(missingVector);
					for (int k = 0; k < missingVector.length; k++) {
						if (missingVector[k] == -1) {
							completeVector[k] = ((Integer) instance.get(cont)).intValue();
							cont++;
						}
					}
					int posJ = getJ(stateVector, completeVector);
					if (dataBase[line][getPosInData(variable)] == -1) {
						for (int k = 0; k < getStateSize(variable); k++) {							
							arrayNijkMissing[k][posJ] += weight / (getStateSize(variable) * instances.size());
						}
					} else {
						arrayNijkMissing[dataBase[line][getPosInData(variable)]][posJ] += weight / instances.size();						
					}

				}
				if (instances.isEmpty()) {
					for (int k = 0; k < getStateSize(variable); k++) {						
						arrayNijkMissing[k][0] += weight / getStateSize(variable);
					}
				}
			}
			arrayNijk = getProbability(arrayNijkMissing, arrayNijk, variable);
		} 
		
		return arrayNijk;
	}

	/**
	 * Counts for parameter learning, as {@link #getFrequencies(LearningNode, List)} gives them, but
	 * taken from {@code expected} when it has the variable (issue #803). The counts are recorded for
	 * the next data set, as {@link #getFrequencies(LearningNode, List)} records them.
	 *
	 * @param variable the variable whose table is learned.
	 * @param parents its parents.
	 * @param expected the result of {@link #getExpectedCounts(List)}, or null.
	 * @return the counts, {@code [state][parent configuration]}.
	 */
	protected float[][] getFrequencies(LearningNode variable, List<Node> parents,
			Map<LearningNode, float[][]> expected) {
		float[][] counts = expected == null ? null : expected.get(variable);
		if (counts == null) {
			return getFrequencies(variable, parents);
		}
		dataBaseForEachRV.put(variable, counts);
		List<String> parentNames = new ArrayList<String>();
		if (parents != null) {
			for (Node parent : parents) {
				parentNames.add(parent.getName());
			}
		}
		parentsForEachRV.put(variable, parentNames);
		return counts;
	}

	/**
	 * Expected counts of every variable's family by EM over the whole network, for parameter
	 * learning with missing values (issue #803). This is the EM of {@link ParameterFitter}: each
	 * iteration propagates every distinct incomplete row through the network (junction tree) and
	 * adds each family's posterior, so a row with a missing parent still tells what its known
	 * values say about it. The per-family EM inside {@link #getFrequencies(LearningNode, List)}
	 * instead spreads such a row uniformly over the parent configurations and drops the child's
	 * known value; it is kept only for the structure scores.
	 * <p>
	 * EM runs on a copy of the structure, so the variables and their tables are not changed. It
	 * uses add-one smoothing, as {@link #getProbability(float[][], LearningNode)} does, so the
	 * tables made from these counts are EM's fixed point. A parent that is not a
	 * {@link LearningNode} (a node of {@link #getEmptyNet()} without data) is hidden: it has no
	 * column, and its table, and the tables of its own parents, start from the node's current
	 * numbers.
	 *
	 * @param variables the variables to learn; their parents are taken as they are.
	 * @return the counts of each {@link LearningNode} of {@code variables},
	 *         {@code [state][parent configuration]} with the last parent changing fastest, as
	 *         {@link #getFrequencies(LearningNode, List)} makes them; or null when no family has a
	 *         missing value or a parent without data, since plain counting then gives the same counts.
	 */
	protected Map<LearningNode, float[][]> getExpectedCounts(List<? extends Node> variables) {
		List<LearningNode> learned = new ArrayList<LearningNode>();
		for (Node node : variables) {
			if (node instanceof LearningNode) {
				learned.add((LearningNode) node);
			}
		}
		if (!hasMissingFamilyValue(learned)) {
			return null;
		}

		// a copy of the structure: the variables and every ancestor
		ProbabilisticNetwork copy = new ProbabilisticNetwork("EM");
		Map<Node, ProbabilisticNode> copies = new LinkedHashMap<Node, ProbabilisticNode>();
		List<Node> queue = new ArrayList<Node>(learned);
		for (int i = 0; i < queue.size(); i++) {
			Node node = queue.get(i);
			if (copies.containsKey(node)) {
				continue;
			}
			ProbabilisticNode nodeCopy = new ProbabilisticNode();
			nodeCopy.setName(node.getName());
			for (int s = 0; s < getStateSize(node); s++) {
				nodeCopy.appendState(node.getStateAt(s));
			}
			nodeCopy.getProbabilityFunction().addVariable(nodeCopy);
			copy.addNode(nodeCopy);
			copies.put(node, nodeCopy);
			queue.addAll(node.getParents());
		}
		for (Map.Entry<Node, ProbabilisticNode> entry : copies.entrySet()) {
			for (Node parent : entry.getKey().getParents()) {
				try {
					copy.addEdge(new Edge(copies.get(parent), entry.getValue()));
				} catch (Exception e) {
					throw new IllegalStateException("Could not copy the arc " + parent.getName() + " -> "
							+ entry.getKey().getName() + " for EM", e);
				}
			}
			startTable(entry.getKey(), entry.getValue());
		}

		// the data columns: the copies of the learning nodes
		List<INode> columns = new ArrayList<INode>();
		List<Integer> positions = new ArrayList<Integer>();
		for (Map.Entry<Node, ProbabilisticNode> entry : copies.entrySet()) {
			if (entry.getKey() instanceof LearningNode) {
				columns.add(entry.getValue());
				positions.add(getPosInData((LearningNode) entry.getKey()));
			}
		}
		int rows = (int) caseNumber;
		int[][] matrix = new int[rows][columns.size()];
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c < columns.size(); c++) {
				matrix[r][c] = dataBase[r][positions.get(c)];
			}
		}
		int[] counts = compacted ? Arrays.copyOf(vector, rows) : null;
		ParameterFitter.Report report = new ParameterFitter(copy).fit(columns, matrix, counts);
		Debug.println(getClass(), "Parameter learning with missing values: " + report);

		Map<LearningNode, float[][]> expected = new HashMap<LearningNode, float[][]>();
		for (LearningNode variable : learned) {
			expected.put(variable, toArrayNijk(variable, copies.get(variable), report.getCounts(variable.getName())));
		}
		return expected;
	}

	/** Whether a family of {@code variables} has a missing value or a parent without data. */
	private boolean hasMissingFamilyValue(List<LearningNode> variables) {
		List<Integer> positions = new ArrayList<Integer>();
		for (LearningNode variable : variables) {
			positions.add(getPosInData(variable));
			for (Node parent : variable.getParents()) {
				if (!(parent instanceof LearningNode)) {
					return true;
				}
				positions.add(getPosInData((LearningNode) parent));
			}
		}
		for (int r = 0; r < caseNumber; r++) {
			for (int position : positions) {
				if (dataBase[r][position] < 0) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Sets the table EM starts from: the node's current table when it is over the same variables
	 * (by name and number of states), in whatever order, else uniform.
	 * <p>
	 * The copy lists a node's parents in {@link Node#getParents()} order, which is often not the
	 * order of the node's own table (a network read from a .net file holds them reversed). The
	 * cells are therefore matched by variable name. Before #2719 a different order gave a uniform
	 * table, so a node without data (a hidden or deterministic node) was a fair coin during EM: its
	 * children were learned against it, EM never converged, and their tables came out wrong.
	 */
	static void startTable(Node node, ProbabilisticNode copy) {
		PotentialTable table = copy.getProbabilityFunction();
		PotentialTable current = node instanceof ProbabilisticNode
				? ((ProbabilisticNode) node).getProbabilityFunction()
				: null;
		int[] where = current == null ? null : positionsByName(current, table);
		if (where == null) {
			for (int cell = 0; cell < table.tableSize(); cell++) {
				table.setValue(cell, 1f / copy.getStatesSize());
			}
			return;
		}
		int[] coord = new int[where.length];
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int[] copyCoord = table.getMultidimensionalCoord(cell);
			for (int v = 0; v < where.length; v++) {
				coord[where[v]] = copyCoord[v];
			}
			table.setValue(cell, current.getValue(current.getLinearCoord(coord)));
		}
	}

	/**
	 * For each variable of {@code table}, the index of the variable of {@code current} with the same
	 * name and number of states; null if the two tables are not over the same variables.
	 */
	private static int[] positionsByName(PotentialTable current, PotentialTable table) {
		int size = table.getVariablesSize();
		if (current.getVariablesSize() != size || current.tableSize() != table.tableSize()) {
			return null;
		}
		int[] where = new int[size];
		boolean[] taken = new boolean[size];
		for (int v = 0; v < size; v++) {
			where[v] = -1;
			for (int w = 0; w < size; w++) {
				if (!taken[w] && current.getVariableAt(w).getName().equals(table.getVariableAt(v).getName())
						&& current.getVariableAt(w).getStatesSize() == table.getVariableAt(v).getStatesSize()) {
					where[v] = w;
					taken[w] = true;
					break;
				}
			}
			if (where[v] < 0) {
				return null;
			}
		}
		return where;
	}

	/**
	 * Turns counts in the order of a table's cells into {@code [state][parent configuration]},
	 * the last parent changing fastest, as {@link #getFrequencies(LearningNode, List)} makes them.
	 */
	private float[][] toArrayNijk(LearningNode variable, ProbabilisticNode copy, double[] cellCounts) {
		List<Node> parents = variable.getParents();
		int[] parentStates = new int[parents.size()];
		for (int p = 0; p < parentStates.length; p++) {
			parentStates[p] = getStateSize(parents.get(p));
		}
		PotentialTable table = copy.getProbabilityFunction();
		// table variable index of each parent
		int[] parentInTable = new int[parents.size()];
		for (int p = 0; p < parentInTable.length; p++) {
			for (int v = 1; v < table.getVariablesSize(); v++) {
				if (table.getVariableAt(v).getName().equals(parents.get(p).getName())) {
					parentInTable[p] = v;
				}
			}
		}
		float[][] arrayNijk = new float[getStateSize(variable)][getTotalParentStateSize(parents)];
		int[] parentCoord = new int[parents.size()];
		for (int cell = 0; cell < cellCounts.length; cell++) {
			int[] coord = table.getMultidimensionalCoord(cell);
			for (int p = 0; p < parentCoord.length; p++) {
				parentCoord[p] = coord[parentInTable[p]];
			}
			arrayNijk[coord[0]][getJ(parentStates, parentCoord)] += (float) cellCounts[cell];
		}
		return arrayNijk;
	}

	protected int[] copy(int[] missingVector) {
//		int[] completeVector = new int[missingVector.length];
//		for (int i = 0; i < missingVector.length; i++) {
//			completeVector[i] = missingVector[i];
//		}
//		return completeVector;
		return Arrays.copyOf(missingVector, missingVector.length);
	}

	/** Stop the EM iterations of {@link #getProbability(float[][], float[][], LearningNode)} when no probability moves more than this. */
	protected static final double EM_CONVERGENCE_DELTA = 1e-3;

	/** Upper bound on the EM iterations of {@link #getProbability(float[][], float[][], LearningNode)} for one parent configuration. */
	protected static final int EM_MAX_ITERATIONS = 10000;

	/**
	 * Expected counts with missing data, by EM: for each parent configuration, the cases with a
	 * missing value are spread over the states in proportion to the current estimate of their
	 * probability, until no state's probability changes by more than {@link #EM_CONVERGENCE_DELTA}
	 * (LEARN-05, issue #363).
	 * <p>
	 * Only the structure scores use this per-family EM now (through
	 * {@link #getFrequencies(LearningNode, List)}). Parameter learning takes its counts from the EM
	 * over the whole network of {@link #getExpectedCounts(List)} (issue #803).
	 */
	protected float[][] getProbability(float[][] arrayNijkMissing, float[][] arrayNijk, LearningNode variable) {
		float nij;
		int ri = getStateSize(variable);
		int nijLength = arrayNijk[0].length;
		float[][] arraySoma = new float[ri][nijLength];
		float somaMissing = 0;
		for (int i = 0; i < ri; i++) {
			for (int j = 0; j < nijLength; j++) {
				arraySoma[i][j] = arrayNijkMissing[i][j] + arrayNijk[i][j];
			}
		}
		float[] probability = new float[ri];
		for (int i = 0; i < nijLength; i++) {
			Arrays.fill(probability, 1f / ri);
			nij = 0;
			somaMissing = 0;
			for (int j = 0; j < ri; j++) {
				nij += arraySoma[j][i];
				somaMissing += arrayNijkMissing[j][i];
			}
			double change;
			int iteration = 0;
			do {
				// converged only when every state's probability is stable, not just the last one
				change = 0;
				for (int j = 0; j < ri; j++) {
					float newProbability = (1 + arraySoma[j][i]) / (ri + nij);
					change = Math.max(change, Math.abs(newProbability - probability[j]));
					probability[j] = newProbability;
					arraySoma[j][i] = arrayNijk[j][i] + (somaMissing * newProbability);
				}
			} while (change > EM_CONVERGENCE_DELTA && ++iteration < EM_MAX_ITERATIONS);

		}
		return arraySoma;
	}

	protected int getJ(int[] stateVector, int[] completeVector) {
		int index = 0;
		int acumulador = 1;
		for (int i = stateVector.length - 1; i >= 0; i--) {
			index += completeVector[i] * acumulador;
			acumulador *= stateVector[i];
		}
		return index;
	}

	protected List<Integer> getStateMissingVector(int[] stateVector, int line, int[] missingVector) {
		List<Integer> stateList = new ArrayList<Integer>();
		for (int i = 0; i < missingVector.length; i++) {
			if (missingVector[i] == -1) {
				stateList.add(Integer.valueOf(stateVector[i]));
			}
		}
		return stateList;
	}

	/**
	 * 
	 * @param posVector
	 * @param line
	 * @return int[]
	 */
	protected int[] getMissingVector(int[] posVector, int line) {
		int[] missingVector = new int[posVector.length];
		for (int i = 0; i < posVector.length; i++) {
			if (posVector[i] < 0) {
				missingVector[i] = -1;
			} else {
				missingVector[i] = dataBase[line][posVector[i]];
			}
		}
		return missingVector;
	}

	/**
	 * Verify if is there any missing value on the currenty line of the data base    *
	 * @param parentPos
	 * @param variablePos
	 * @param line
	 * @return boolean
	 */
	protected boolean isMissingValue(int[] parentPos, int variablePos, int line) {
		/*Se a variável tiver valor faltante*/
		if (dataBase[line][variablePos] == -1) {
			return true;
		}
		/*Se algum dos pais da variável tiver valor faltante*/
		for (int i = 0; i < parentPos.length; i++) {
			if (parentPos[i] < 0) {
				continue;
			}
			if (dataBase[line][parentPos[i]] == -1) {
				return true;
			}
		}
		return false;
	}

//    protected  int[][] getFrequencies(LearningNode variable, List<Node> parents){
//        LearningNode aux;
//        int[][] ArrayNijk;
//        int parentsLength;
//        int position;
//        if(parents == null){
//           parents = new ArrayList<Node>();
//        }
//        parentsLength = parents.size();
//        if(parentsLength == 0){
//            ArrayNijk = new int[variable.getEstadoTamanho()][1];
//        }else{
//            ArrayNijk = new int[variable.getEstadoTamanho()][getQ(parents)];
//        }
//        byte positionVector[] = new byte[parentsLength];
//        int maxVector[]      = new int[parentsLength];
//        for (int i = 0; i < parentsLength; i++ ){
//            aux = (LearningNode)parents.get(i);
//            positionVector[i] = (byte)aux.getPos();
//            maxVector[i] = aux.getEstadoTamanho();
//
//        }
//        int positionLength = positionVector.length;
//        int pos = variable.getPos();
//        int index =0;
//        for (int i = 0 ; i < caseNumber ; i++){
//            for (int j = positionLength - 1; j >=0; j-- ){
//                position = positionVector[j];
//                if(j != positionLength -1){
//                    index += dataBase[i][position]*maxVector[j+1];
//                    if(i == 0){
//                        if(maxVector[j] < 0){
//                            System.currentTimeMillis();
//                        }
//                        maxVector[j] *= maxVector[j+1];
//                        
//                    }
//                }else{
//                    index = dataBase[i][position];
//                }
//            }
//            if(parentsLength == 0){
//                if(! compacted){
//                         ArrayNijk[dataBase[i][variable.getPos()]][0]++;
//                    }else{
//                         ArrayNijk[dataBase[i][variable.getPos()]][0] += vector[i];
//                    }
//            }else{
//                  if(! compacted){
//                       ArrayNijk[dataBase[i][pos]][index]++;
//                  }else{                  	
//                  	if(dataBase[i][pos] == -39 || index == -39){
//                  		System.out.println("Break");
//                  	}
//                    ArrayNijk[dataBase[i][pos]][index] += vector[i];
//                  }
//            }
//        }
//        return ArrayNijk;
//    }

	
	@SuppressWarnings({ "deprecation", "unchecked" })
	protected List<List<Integer>> getInstances(List<Integer> list) {
		List<List<Integer>> instances = new ArrayList<>();
		List<List<Integer>> listAux = new ArrayList<>();
		List<Integer> array;
		List<Integer> arrayAux;
		if (list.size() == 0) {
			return instances;
		}
		for (int i = 0; i < list.size(); i++) {
			int tamanho = list.get(i).intValue();
			for (int k = 0; k < instances.size(); k++) {
				array = (List<Integer>) instances.get(k);
				for (int h = 0; h < tamanho; h++) {
					if (h == 0) {
						array.add(Integer.valueOf(h));
						listAux.add(array);
					} else {
						arrayAux = SetToolkit.clone(array);
						arrayAux.remove(array.size() - 1);
						arrayAux.add(Integer.valueOf(h));
						listAux.add(arrayAux);
					}
				}
			}
			instances.clear();
			instances = SetToolkit.clone(listAux);
			listAux.clear();
			if (instances.size() == 0) {
				for (int j = 0; j < tamanho; j++) {
					array = new ArrayList<>();
					array.add(Integer.valueOf(j));
					instances.add(array);
				}
			}
		}
		return instances;
	}
	
    @SuppressWarnings({ "deprecation", "unchecked" })
	protected List<List<Integer>> getInstancesAsNodes(List<Node> list){
        List<List<Integer>> instances = new ArrayList<List<Integer>>();
        List<List<Integer>> listAux = new ArrayList<List<Integer>>();;
        Node aux;
        List<Integer> array;
        List<Integer> arrayAux;
        if(list.size() == 0){
            return instances;
        }
        for(int i = 0; i < list.size(); i++){
            aux = list.get(i);
            for(int k = 0 ; k < instances.size(); k++){
                     array = (List<Integer>)instances.get(k);
                for(int h = 0 ; h < getStateSize(aux); h++){
                     if(h == 0){
                        array.add(Integer.valueOf(h));
                        listAux.add(array);
                     }else{
                        arrayAux = (List<Integer>) SetToolkit.clone(array);
                        arrayAux.remove(array.size()-1);
                        arrayAux.add(Integer.valueOf(h));
                        listAux.add(arrayAux);
                     }
                }
            }
            instances.clear();
            instances = (List<List<Integer>>) SetToolkit.clone(listAux);
            listAux.clear();
            if(instances.size() == 0){
                 for(int j = 0 ; j < getStateSize(aux); j++){
                         array = new ArrayList<Integer>();
                         array.add(Integer.valueOf(j));
                         instances.add(array);
                 }
            }
        }
        return instances;
    }

    
    /**
     * This method delegate to {@link #getTotalParentStateSize(List)
     * @param list: parents which must be instance of {@link LearningNode}
     * @return: size of joint states
     * @deprecated
     */
    protected int getQ(List<Node> list) {
    		return this.getTotalParentStateSize(list);
    		
    }
    
    protected int getTotalParentStateSize(List<Node> list) {
        Node variable;
        long qi = 1;
        if(list != null){
            int length  = list.size();
            for (int i = 0; i < length; i++ ){
                variable  = list.get(i); 
                qi = qi* getStateSize(variable);
                if (qi > Integer.MAX_VALUE) {
                	// counted on as an int it would wrap, and rows would be counted in the wrong place
                	throw new IllegalStateException("A variable has too many parents: its parents have more than "
                			+ Integer.MAX_VALUE + " combinations of states");
                }
            }
        }
        return (int) qi;
    }

    protected int getStateSize(Node variable) {
    	if (emptyNet != null) {
    		return emptyNet.getNode(variable.getName()).getStatesSize();
    	}
    	return variable.getStatesSize();
    }
    

    protected double log(double number){
        return Math.log(number)/Math.log(10);
    }

    protected double log2(double numero){
        return Math.log(numero)/Math.log(2);
    }

    /**
     * @return Template net in which arcs&nodes' structure will be reused
     */
	public ProbabilisticNetwork getEmptyNet() {
		return emptyNet;
	}

	/**
	 * @param emptyNet : Template net in which arcs&nodes' structure will be reused
	 */
	public void setEmptyNet(ProbabilisticNetwork emptyNet) {
		this.emptyNet = emptyNet;
	}

	/**
	 * @return : this will be the complete network after learning
	 */
	public ProbabilisticNetwork getLearnedNet() {
		return learnedNet;
	}

	/**
	 * @param learnedNet : this will be the complete network after learning
	 */
	public void setLearnedNet(ProbabilisticNetwork learnedNet) {
		this.learnedNet = learnedNet;
	}

	/**
	 * @return if true, then {@link #getProbability(float[][], LearningNode)} will
	 *         initialize the Dirichlet distribution (count table) with values from
	 *         the CPTs at {@link #getEmptyNet()} multiplied by a weight returned by
	 *         {@link #getNonUniformPriorWeight()}. This would allow count tables
	 *         (i.e., parameters of the Dirichlet distribution) to incorporate the
	 *         priors specified by an expert knowledge, together with the
	 *         probability distribution calculated from data (with some weight to
	 *         give more or less priority to the expert knowledge).
	 */
	public boolean isSupportNonUniformPriors() {
		return isSupportNonUniformPriors;
	}

	/**
	 * @param support : if true, then
	 *                {@link #getProbability(float[][], LearningNode)} will
	 *                initialize the Dirichlet distribution (count table) with
	 *                values from the CPTs at {@link #getEmptyNet()} multiplied by a
	 *                weight returned by {@link #getNonUniformPriorWeight()}. This
	 *                would allow count tables (i.e., parameters of the Dirichlet
	 *                distribution) to incorporate the priors specified by an expert
	 *                knowledge, together with the probability distribution
	 *                calculated from data (with some weight to give more or less
	 *                priority to the expert knowledge).
	 */
	public void setSupportNonUniformPriors(boolean support) {
		this.isSupportNonUniformPriors = support;
	}

	/**
	 * @return if true, then {@link #getProbability(float[][], LearningNode)} will
	 *         read prior probabilities from {@link #getEmptyNet()} and set the
	 *         count to 0 at cells in the CPT where 0% probability is found. This
	 *         can be used to set hard constraints to indicate that impossible
	 *         states should not be overwritten by data.
	 */
	public boolean isSupportHardConstraints() {
		return isSupportHardConstraints;
	}

	/**
	 * @param support : if true, then
	 *                {@link #getProbability(float[][], LearningNode)} will read
	 *                prior probabilities from {@link #getEmptyNet()} and set the
	 *                count to 0 at cells in the CPT where 0% probability is found.
	 *                This can be used to set hard constraints to indicate that
	 *                impossible states should not be overwritten by data.
	 */
	public void setSupportHardConstraints(boolean support) {
		this.isSupportHardConstraints = support;
	}

	/**
	 * @return a weight to be used in prior probabilities specified by the user if
	 *         {@link #isSupportNonUniformPriors()} == true. It should be
	 *         non-negative values. Higher weight indicate higher priority to
	 *         user-specified prior probability and thus lower priority to data.
	 * @see #getProbability(float[][], LearningNode)
	 */
	public float getNonUniformPriorWeight() {
		return nonUniformPriorWeight;
	}

	/**
	 * @param weight : a weight to be used in prior probabilities specified by the
	 *               user if {@link #isSupportNonUniformPriors()} == true. It should
	 *               be non-negative values. Higher weight indicate higher priority
	 *               to user-specified prior probability and thus lower priority to
	 *               data.
	 * @see #getProbability(float[][], LearningNode)
	 */
	public void setNonUniformPriorWeight(float weight) {
		this.nonUniformPriorWeight = weight;
	}

}
