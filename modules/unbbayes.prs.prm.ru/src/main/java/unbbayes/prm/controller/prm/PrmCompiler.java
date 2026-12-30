package unbbayes.prm.controller.prm;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.apache.ddlutils.model.Column;
import org.apache.ddlutils.model.Table;
import org.apache.log4j.Logger;

import unbbayes.prm.controller.dao.IDBController;
import unbbayes.prm.model.Attribute;
import unbbayes.prm.model.ParentRel;
import unbbayes.prm.view.resources.Texts;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.builder.IProbabilisticNetworkBuilder;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * This is the the main class related to compile a bayesian network based on
 * data base instances. It is the implementation of Probabilistic Relational
 * Models Algorithm [Geetor, 2001].
 * 
 * @author David Saldaña.
 * 
 */
public class PrmCompiler {
	Logger log = Logger.getLogger(PrmCompiler.class);
	private IProbabilisticNetworkBuilder networkBuilder;
	private IPrmController prmController;
	private IDBController dbController;

	private static final int NUM_COLUMNS = 3;
	private int nodePosition;

	private HashMap<ProbabilisticNode, String> evidence;
	private IInferenceAlgorithm inferenceAlgorithm;
	private List<String> createdNodeNames;

	/**
	 * key: node name. value: node object.
	 */
	private Hashtable<String, ProbabilisticNode> createdNodes;

	private Hashtable<ProbabilisticNode, Attribute> createdNodeAtts;

	/**
	 * The parent instances of each node, per id of the dependency through which they are parents. The order of the arcs
	 * of a node says nothing about the dependencies, so it is kept here (#3095).
	 */
	private Map<ProbabilisticNode, Map<String, Set<ProbabilisticNode>>> parentInstances;

	public PrmCompiler(IPrmController prmController, IDBController dbController) {
		this.prmController = prmController;
		this.dbController = dbController;
		networkBuilder = DefaultProbabilisticNetworkBuilder.newInstance();
	}

	/**
	 * Compile with PRM Algorithm.
	 * 
	 * @param qTable
	 *            query table.
	 * @param uniqueIndexColumn
	 *            unique index column.
	 * @param indexValue
	 *            index value.
	 * @param qColumn
	 *            query column.
	 * @param qValue
	 *            query value.
	 * @return created graph.
	 * @throws ImpossibleEvidenceException
	 *             if the observations in the database can't all be true, or are too improbable to compute with; its
	 *             message names them (#4824).
	 * @throws Exception
	 *             compiling exception.
	 */
	public Graph compile(Table qTable, Column uniqueIndexColumn,
			Object indexValue, Column qColumn, Object qValue) throws Exception {

		// Clear evidence
		evidence = new HashMap<ProbabilisticNode, String>();
		nodePosition = 0;
		createdNodeNames = new ArrayList<String>();
		createdNodes = new Hashtable<String, ProbabilisticNode>();
		createdNodeAtts = new Hashtable<ProbabilisticNode, Attribute>();
		// This is to create a dynamic CPT because it depends on the parents.
		parentInstances = new HashMap<ProbabilisticNode, Map<String, Set<ProbabilisticNode>>>();

		// Resultant network
		ProbabilisticNetwork resultNet = networkBuilder
				.buildNetwork("RESULTANT BN for " + qColumn.getName() + "="
						+ String.valueOf(qValue) + " with id " + indexValue);

		// // //// Create a node for the query instance /////
		Attribute queryAtt = new Attribute(qTable, qColumn);
		//
		// // Probabilistic node
		ProbabilisticNode queryNode = createProbNode(
				String.valueOf(indexValue), queryAtt, resultNet);
		//
		// // /// Evidence for the first node ///
		String specificValue = dbController.getSpecificValue(qColumn,
				new Attribute(qTable, uniqueIndexColumn), "" + indexValue);
		// Get instance value
		evidence.put(queryNode, specificValue);

		// ///// Create nodes for the parents //////
		fillNetworkWithParents(resultNet, queryAtt, queryNode,
				uniqueIndexColumn, indexValue, qValue);

		// Fill CPTs
		fillCPTs();

		inferenceAlgorithm = new JunctionTreeAlgorithm();
		inferenceAlgorithm.setNetwork(resultNet);
		inferenceAlgorithm.run();
		inferenceAlgorithm.reset();

		// Update evidences.
		addEvidences(resultNet);
		inferenceAlgorithm.propagate();
		// values that can't all be true give a network of zeros: say so instead (#4824)
		try {
			JunctionTreeAlgorithm.checkEvidence(inferenceAlgorithm);
		} catch (ImpossibleEvidenceException e) {
			throw new ImpossibleEvidenceException(describe(e.isTooImprobable()), e.isTooImprobable());
		}

		return resultNet;
	}

	/** How many observations the message lists before it only counts the rest (two or more): a database can give thousands. */
	static final int LISTED_OBSERVATIONS = 20;

	/**
	 * @return the message for the user: why there is no answer, the columns observed and the observations
	 */
	private String describe(boolean tooImprobable) {
		Set<String> columns = new TreeSet<String>();
		List<String> observations = new ArrayList<String>();
		for (Map.Entry<ProbabilisticNode, String> entry : evidence.entrySet()) {
			ProbabilisticNode node = entry.getKey();
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (node.getStateAt(i).equals(entry.getValue())) {
					Attribute attribute = createdNodeAtts.get(node);
					columns.add(attribute.getTable().getName() + "." + attribute.getAttribute().getName());
					observations.add(node.getName() + " = " + entry.getValue());
					break;
				}
			}
		}
		Collections.sort(observations);
		StringBuilder message = new StringBuilder(Texts.get(tooImprobable ? "tooImprobable" : "impossibleObservations"));
		message.append('\n').append(MessageFormat.format(Texts.get("observedColumns"), String.join(", ", columns)));
		// a single one more is listed: its line is as long as the count of what is left out
		int listed = observations.size() > LISTED_OBSERVATIONS + 1 ? LISTED_OBSERVATIONS : observations.size();
		for (int i = 0; i < listed; i++) {
			message.append('\n').append(observations.get(i));
		}
		if (observations.size() > listed) {
			message.append('\n').append(MessageFormat.format(Texts.get("moreObservations"), observations.size() - listed));
		}
		return message.toString();
	}

	private void fillCPTs() throws Exception {
		Enumeration<ProbabilisticNode> probNodes = createdNodeAtts.keys();

		while (probNodes.hasMoreElements()) {
			ProbabilisticNode pNode = (ProbabilisticNode) probNodes
					.nextElement();

			assignDynamicCPT(pNode, createdNodeAtts.get(pNode));

		}

	}

	private void addEvidences(ProbabilisticNetwork resultNet) {
		// Nodes with evidence.
		Set<ProbabilisticNode> nodes = evidence.keySet();

		// Adding evidence for each node.
		for (ProbabilisticNode node : nodes) {
			int statesSize = node.getStatesSize();

			for (int i = 0; i < statesSize; i++) {
				if (node.getStateAt(i).equals(evidence.get(node))) {
					node.addFinding(i);
					break;
				}
			}
		}
	}

	/**
	 * 
	 * @param resultNet
	 *            Network to fill.
	 * @param queryAtt
	 *            Attribute to convert to node recursively.
	 * @param queryNode
	 *            Current node of the query attribute.
	 * @param indexValue
	 *            id value to the instance.
	 * @param value
	 *            value of the instance.
	 */
	private void fillNetworkWithParents(ProbabilisticNetwork resultNet,
			Attribute queryAtt, ProbabilisticNode queryNode, Column indexCol,
			Object indexValue, Object value) throws Exception {

		// //////// Navigate by related parents until null references. ////////
		// Get the parent relationships of the probabilistic model.
		ParentRel[] parents = prmController.parentsOf(queryAtt);

		// Find parent instances for each parent relationship.
		for (ParentRel parentRel : parents) {

			Attribute parentAtt = parentRel.getParent();
			Attribute[] path = parentRel.getPath();

			// ////////// For intrinsic attributes ////////////////
			// If the parent is intrinsic, it only has two attributes in the
			// path, because it does not have foreign keys and the relationship
			// is in the same instance.
			if (path.length == 2) {
				// Create a new node.
				ProbabilisticNode parentNode = createProbNode(indexValue,
						parentAtt, resultNet);
				parentNode.setDescription(parentNode.getDescription() + " "
						+ parentRel.getIdRelationsShip());

				// Edge to the child.
				addEdge(resultNet, parentNode, queryNode, parentRel);

				// EVIDENCE
				String specificValue = dbController.getSpecificValue(
						parentAtt.getAttribute(),
						new Attribute(parentAtt.getTable(), indexCol), ""
								+ indexValue);

				// Get instance value
				evidence.put(parentNode, specificValue);

				// Fill with parents recursively.
				fillNetworkWithParents(resultNet, parentAtt, parentNode,
						indexCol, indexValue, specificValue);

				continue;
			} else if (path.length < 2) {
				throw new Exception("Invalid rel" + parentRel);
			} else {

				// /////////// For external attributes./////////////
				// Get the foreign key with the second element of the path.
				Attribute originAtt = path[1];

				// DIRECTION local.FK to other.ID or local.ID to other.FK. Child
				// to parent.
				boolean directionFKToId = !originAtt.getAttribute().isPrimaryKey();

				// Get the local table with the fist element of the path.
				Table childTable = parentRel.getChild().getTable();

				String initInstanceValue;

				if (directionFKToId) {
					// id value.
					initInstanceValue = String.valueOf(indexValue);
				} else {
					// Get FK value.
					initInstanceValue = dbController.getSpecificValue(
							path[path.length - 2].getAttribute(),
							new Attribute(childTable, childTable
									.getPrimaryKeyColumns()[0]), String
									.valueOf(indexValue));
				}

				// An empty foreign key (a person whose mother is not in the
				// table) means no parent instance: stop here, as the children
				// branch below does. Binding the text "null" to an INTEGER key
				// made Derby fail the whole compilation (#2384).
				if (initInstanceValue == null
						|| initInstanceValue.equalsIgnoreCase("null")) {
					log.debug("Foreign key is null: no parent instance for "
							+ queryNode.getName());
					continue;
				}

				// Get instances.
				String[][] instanceValues = dbController
						.getParentRelatedInstances(parentRel, initInstanceValue);

				// Create a node for each parent instance.
				for (int i = 0; i < instanceValues.length; i++) {
					// Index for the instance i.
					String afIndex = instanceValues[i][0];
					// Value for the instance i.
					String afValue = instanceValues[i][1];

					// Validate repeated node .

					// Create Node.
					ProbabilisticNode parentNode = createProbNode(afIndex,
							parentAtt, resultNet);
					parentNode.setDescription(parentNode.getDescription() + " "
							+ parentRel.getIdRelationsShip());

					// Store evidence.
					evidence.put(parentNode, afValue);

					// Edge to the child.
					addEdge(resultNet, parentNode, queryNode, parentRel);

					Column parentIndex;
					// Path id to the next node.
					if (directionFKToId) {
						parentIndex = parentRel.getPath()[parentRel.getPath().length - 2]
								.getAttribute();
					} else {
						Attribute lastAtt = parentRel.getPath()[parentRel
								.getPath().length - 1];
						try {
							parentIndex = lastAtt.getTable()
									.getPrimaryKeyColumns()[0];
						} catch (Exception e) {
							throw new Exception(
									"Error trying to load the primary key of "
											+ lastAtt, e);
						}

					}

					// Fill with parents recursively.
					fillNetworkWithParents(resultNet, parentAtt, parentNode,
							parentIndex, afIndex, afValue);
				}
			}
		}

		// ////////////////////////CHILDREN////////////////////////////////
		// //// Navigate by related children until null references. ///////
		ParentRel[] children = prmController.childrenOf(queryAtt);

		// For each child a new node is created and the recursive algorithm.
		for (ParentRel childRel : children) {

			Attribute childAtt = childRel.getChild();

			if (childRel.getPath().length == 2) {
				// Validate repeated value.
				if (createdNodeNames.contains(createNodeName(indexValue,
						childAtt))) {
					continue;
				}

				// Create a new node.
				ProbabilisticNode childNode = createProbNode(indexValue,
						childAtt, resultNet);

				queryNode.setDescription(queryNode.getDescription() + " "
						+ childRel.getIdRelationsShip());

				// Edge to the child.
				addEdge(resultNet, queryNode, childNode, childRel);

				// EVIDENCE
				String specificValue = dbController.getSpecificValue(
						childAtt.getAttribute(),
						new Attribute(childAtt.getTable(), indexCol), ""
								+ indexValue);

				// Get instance value
				evidence.put(childNode, specificValue);

				// Fill with children recursively.
				fillNetworkWithParents(resultNet, childAtt, childNode,
						indexCol, indexValue, specificValue);

				continue;
			} else if (childRel.getPath().length < 2) {
				// A path must be more than 1
				throw new Exception("Invalid rel" + childRel);

			} else {
				Attribute[] path = childRel.getPath();

				// /////////// For external attributes./////////////
				// Get the foreign key with the second element of the path.
				Attribute chilAttInit = path[1];

				// DIRECTION local.FK to other.ID or local.ID to other.FK
				boolean directionFKToId = !chilAttInit.getAttribute().equals(
						indexCol);

				// Get the local table with the fist element of the path.
				Table localTable = path[0].getTable();

				String initInstanceValue;

				if (directionFKToId) {
					// Get FK value.
					initInstanceValue = dbController.getSpecificValue(
							chilAttInit.getAttribute(), new Attribute(
									localTable, indexCol), String
									.valueOf(indexValue));
				} else {
					initInstanceValue = String.valueOf(indexValue);
				}

				// If it has children.
				if (initInstanceValue == null
						|| initInstanceValue.equalsIgnoreCase("null")) {
					log.debug("Foreign key is null. The recursivity must STOP here for this parent.");
					continue;
				}

				// Get instances.
				String[][] instanceValues = dbController
						.getChildRelatedInstances(childRel, initInstanceValue,
								indexCol, indexValue);

				// Relationship in description.
				if (instanceValues.length > 0) {
					queryNode.setDescription(queryNode.getDescription() + " "
							+ childRel.getIdRelationsShip());
				}

				// Create a node for each parent instance.
				for (int i = 0; i < instanceValues.length; i++) {
					// Index for the instance i.
					String afIndex = instanceValues[i][0];
					// Value for the instance i.
					String afValue = instanceValues[i][1];

					// Validate repeated value.
					if (createdNodeNames.contains(createNodeName(afIndex,
							childAtt))) {
						continue;
					}

					// create Node
					ProbabilisticNode childNode = createProbNode(afIndex,
							childAtt, resultNet);

					// Store evidence.
					evidence.put(childNode, afValue);

					// Edge to the child.
					addEdge(resultNet, queryNode, childNode, childRel);

					// Path to the next node
					Column childIndex;

					// Path id to the next node.
					if (directionFKToId) {
						childIndex = childRel.getPath()[1].getAttribute();

					} else {
						Attribute fistAtt = childRel.getPath()[0];

						try {
							childIndex = fistAtt.getTable()
									.getPrimaryKeyColumns()[0];
						} catch (Exception e) {
							throw new Exception(
									"Error trying to load the primary key of "
											+ fistAtt, e);
						}
					}

					// Fill with parents recursively.
					fillNetworkWithParents(resultNet, childAtt, childNode,
							childIndex, afIndex, afValue);
				}
			}
		}
	}

	/**
	 * Fills the table of a node from the tables that the user gave for its attribute.
	 * <p>
	 * Without a dependency the only table is used. A node with no parent in the data uses the attribute's "no parent"
	 * table (the ones that precede the conditional table in {@link IPrmController#getCPDs(Attribute)}, one for each
	 * dependency of the attribute on itself). Otherwise each column is read from the conditional table: a parent that
	 * isn't in the data is unknown, so its states are weighted by the "no parent" table of the dependency, and several
	 * parents through one dependency are combined with its aggregate function.
	 * 
	 * @param queryNode the node
	 * @param queryAtt the attribute that the node stands for
	 * @throws Exception if there is no table for the attribute, or an aggregate function is missing
	 */
	private void assignDynamicCPT(ProbabilisticNode queryNode, Attribute queryAtt) throws Exception {
		ParentRel[] parentRels = prmController.parentsOf(queryAtt);
		PotentialTable[] tables = prmController.getCPDs(queryAtt);
		if (tables == null) {
			throw new Exception("No CPTs for " + queryAtt);
		}
		if (parentRels.length == 0) {
			assignCPDToNode(queryNode, tables[0]);
			return;
		}
		Map<String, Set<ProbabilisticNode>> instances = parentInstances.containsKey(queryNode) ? parentInstances.get(queryNode)
				: new HashMap<String, Set<ProbabilisticNode>>();
		if (instances.isEmpty() && tables.length > 1) {
			assignCPDToNode(queryNode, tables[noParentTableOf(queryNode, queryAtt, parentRels, tables)]);
			return;
		}

		PotentialTable conditional = tables[tables.length - 1];
		PotentialTable nodeTable = queryNode.getProbabilityFunction();
		int[] coordinates = new int[conditional.getVariablesSize()];
		for (int cell = 0; cell < nodeTable.tableSize(); cell++) {
			int[] node = nodeTable.getMultidimensionalCoord(cell);
			coordinates[0] = node[0];
			nodeTable.setValue(cell, columnValue(1, coordinates, node, conditional, instances, queryAtt, parentRels, nodeTable));
		}

		// Normalize every column.
		int rows = queryNode.getStatesSize();
		for (int first = 0; first < nodeTable.tableSize(); first += rows) {
			float sum = 0;
			for (int i = first; i < first + rows; i++) {
				sum += nodeTable.getValue(i);
			}
			for (int i = first; i < first + rows; i++) {
				nodeTable.setValue(i, nodeTable.getValue(i) / sum);
			}
		}
	}

	/**
	 * @param level the variable of the conditional table to set: one for each dependency
	 * @param coordinates the states of the conditional table's variables, filled up to {@code level}
	 * @param node the states of the variables of the node's own table
	 * @return the value of the cell, before normalization
	 */
	private float columnValue(int level, int[] coordinates, int[] node, PotentialTable conditional,
			Map<String, Set<ProbabilisticNode>> instances, Attribute queryAtt, ParentRel[] parentRels, PotentialTable nodeTable)
			throws Exception {
		if (level == conditional.getVariablesSize()) {
			return conditional.getValue(conditional.getLinearCoord(coordinates));
		}
		String relationship = conditional.getVariableAt(level).getDescription();
		ParentRel rel = null;
		for (ParentRel each : parentRels) {
			if (each.getIdRelationsShip().equals(relationship)) {
				rel = each;
			}
		}
		if (rel == null) {
			throw new Exception("Relationship not found");
		}
		Set<ProbabilisticNode> parents = instances.get(relationship);
		if (parents == null) {
			float[] prior = unknownParent(rel, queryAtt, parentRels, conditional.getVariableAt(level).getStatesSize());
			float value = 0;
			for (int state = 0; state < prior.length; state++) {
				coordinates[level] = state;
				value += prior[state] * columnValue(level + 1, coordinates, node, conditional, instances, queryAtt, parentRels, nodeTable);
			}
			return value;
		}
		float[] values = new float[parents.size()];
		int count = 0;
		for (ProbabilisticNode parent : parents) {
			coordinates[level] = node[nodeTable.indexOfVariable(parent)];
			values[count++] = columnValue(level + 1, coordinates, node, conditional, instances, queryAtt, parentRels, nodeTable);
		}
		if (count > 1 && rel.getAggregateFunction() == null) {
			throw new Exception("Error: aggregate function is null for node: " + nodeTable.getVariableAt(0).getName());
		}
		return AggregateFunction.combine(rel.getAggregateFunction(), values);
	}

	/** @return the distribution of a parent that isn't in the data: its "no parent" table, or uniform if it has none */
	private float[] unknownParent(ParentRel rel, Attribute queryAtt, ParentRel[] parentRels, int states) {
		PotentialTable prior = null;
		PotentialTable[] tables = prmController.getCPDs(rel.getParent());
		if (tables != null) {
			if (rel.getParent().equals(queryAtt)) {
				int self = selfIndex(rel, queryAtt, parentRels);
				prior = self >= 0 && self < tables.length - 1 ? tables[self] : null;
			} else if (tables.length > 1 || prmController.parentsOf(rel.getParent()).length == 0) {
				prior = tables[0];
			}
		}
		float[] out = new float[states];
		for (int i = 0; i < states; i++) {
			out[i] = prior != null && prior.tableSize() == states ? prior.getValue(i) : 1f / states;
		}
		return out;
	}

	/** @return which of the attribute's dependencies on itself {@code rel} is, counting from 0; -1 if it is none */
	private int selfIndex(ParentRel rel, Attribute attribute, ParentRel[] parentRels) {
		int index = 0;
		for (ParentRel each : parentRels) {
			if (each.getParent().equals(attribute)) {
				if (each == rel) {
					return index;
				}
				index++;
			}
		}
		return -1;
	}

	/**
	 * @return which of the "no parent" tables a node without parents uses: the one of the dependency through which it is
	 *         a parent, if that is only one; else the first
	 */
	private int noParentTableOf(ProbabilisticNode node, Attribute attribute, ParentRel[] parentRels, PotentialTable[] tables) {
		Set<Integer> found = new HashSet<Integer>();
		for (Map<String, Set<ProbabilisticNode>> byRel : parentInstances.values()) {
			for (Map.Entry<String, Set<ProbabilisticNode>> entry : byRel.entrySet()) {
				for (ParentRel rel : parentRels) {
					int self = selfIndex(rel, attribute, parentRels);
					if (self >= 0 && self < tables.length - 1 && rel.getIdRelationsShip().equals(entry.getKey())
							&& entry.getValue().contains(node)) {
						found.add(self);
					}
				}
			}
		}
		return found.size() == 1 ? found.iterator().next() : 0;
	}

	private void addEdge(ProbabilisticNetwork resultNet,
			ProbabilisticNode parentNode, ProbabilisticNode queryNode, ParentRel rel) {
		try {
			resultNet.addEdge(new Edge(parentNode, queryNode));
		} catch (InvalidParentException e) {
			log.error(e);
		}
		parentInstances.computeIfAbsent(queryNode, key -> new HashMap<String, Set<ProbabilisticNode>>())
				.computeIfAbsent(rel.getIdRelationsShip(), key -> new LinkedHashSet<ProbabilisticNode>()).add(parentNode);
	}

	private String createNodeName(Object indexValue, Attribute parentAtt) {
		String nodeName = parentAtt.getTable().getName() + " " + indexValue
				+ " " + parentAtt.getAttribute().getName();
		return nodeName;
	}

	private ProbabilisticNode createProbNode(Object indexValue,
			Attribute attribute, ProbabilisticNetwork resultNet) {
		String nodeName = createNodeName(indexValue, attribute);
		// Possible values
		String[] possibleValues = dbController.getPossibleValues(attribute);

		// New node
		ProbabilisticNode node = createdNodes.get(nodeName);

		if (node != null) {
			return node;
		} else {
			node = new ProbabilisticNode();
			createdNodes.put(nodeName, node);
		}

		// Node position
		int x = (nodePosition % NUM_COLUMNS) * 310 + 20;// Only 5 Columns
		int y = (nodePosition / NUM_COLUMNS) * 150 + 20;
		node.setPosition(x, y);
		nodePosition++;

		node.setName(nodeName);

		// Add node states
		for (String state : possibleValues) {
			// Null value is not added as a new state.
			if (state.equalsIgnoreCase("null")) {
				continue;
			}
			// add state
			node.appendState(state);
		}

		// CPT
		// FIXME it depends on the parents
		PotentialTable cpd = node.getProbabilityFunction();
		cpd.addVariable(node);

		// Add to the network
		resultNet.addNode(node);

		createdNodeNames.add(nodeName);
		createdNodeAtts.put(node, attribute);
		return node;
	}

	/**
	 * This method is required because
	 * 
	 * @param queryNode
	 * @param cpd
	 * @throws Exception
	 */
	private void assignCPDToNode(ProbabilisticNode queryNode, PotentialTable cpd)
			throws Exception {
		int variablesSize = cpd.tableSize();
		PotentialTable probabilityFunction = queryNode.getProbabilityFunction();

		int nodeTableSize = probabilityFunction.tableSize();

		if (nodeTableSize != variablesSize) {
			throw new Exception("Error in CPT assignation in node "
					+ queryNode.getName() + ". Different table sizes "
					+ "CPT size=" + variablesSize + " Node size="
					+ nodeTableSize);
		}

		// Variable

		try {
			String assignedTable = "";

			for (int i = 0; i < variablesSize; i++) {
				probabilityFunction.setValue(i, cpd.getValue(i));

				assignedTable += cpd.getValue(i) + " ";

				if ((i + 1) % queryNode.getStatesSize() == 0) {
					assignedTable += "|";
				}
			}
			log.debug("Assigned table for node " + queryNode.getName() + ":\n"
					+ assignedTable);
		} catch (IndexOutOfBoundsException e) {
			throw new Exception("Error assigning the CPT for "
					+ queryNode.getName() + ". VariableSize=" + variablesSize
					+ " and CPT size=" + probabilityFunction.tableSize(), e);
		}

	}

	public IInferenceAlgorithm getInferenceAlgorithm() {
		return inferenceAlgorithm;
	}
}
