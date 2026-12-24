package unbbayes.prs.bn;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.ResourceBundle;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.cpt.IProbabilityFunctionAdapter;
import unbbayes.prs.bn.cpt.IProbabilityFunctionFactory;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
 * Represents probabilistic variable.
 * 
 * @author Michael Onishi
 * @author Rommel Carvalho
 */
public class ProbabilisticNode extends TreeVariable implements IRandomVariable, IProbabilityFunctionAdapter,
		java.io.Serializable, Cloneable {

	private static final long serialVersionUID = -8362313890037632119L;

	private ProbabilisticTable tabelaPot;

	private static Color descriptionColor = Color.yellow;

	private static Color explanationColor = Color.green;

	/**
	 * Colours of this node as a description and as an explanation node, when they differ from the
	 * class-wide ones (e.g. colours read from the file of the network, issue #130); null otherwise.
	 */
	private Color nodeDescriptionColor;

	private Color nodeExplanationColor;

	/** What the table is computed from, if it comes from a distribution (issue #2803); null for an ordinary node. */
	private NumericPart numericPart;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.prs.bn.resources.BnResources.class.getName());

	private int internalIdentificator = Integer.MIN_VALUE;

	private boolean isKeepOriginalCPTonAppendState = true;
	
	/** initialized with singleton instance of ProbabilisticTableFactory, which may instantiate a proxy */
	private static IProbabilityFunctionFactory probabilityTableFactory = ProbabilisticTableFactory.getInstance();

	/**
	 * Constructs a ProbabilisticNode with an initialized table and an
	 * incremented DrawElement.
	 */
	public ProbabilisticNode() {
		try {
			tabelaPot = (ProbabilisticTable) probabilityTableFactory.getProbabilityFunction();
		} catch (Exception e) {
			Debug.println(getClass(), "Could not instantiate probability function. Using default...", e);
			tabelaPot = new ProbabilisticTable();
		}
		// by young
		setColor(descriptionColor);
	}

	public int getType() {
		return PROBABILISTIC_NODE_TYPE;
	}

	/**
	 * Copies the main features to a new node.
	 * 
	 * @param radius
	 *            : the radius of the node. This is used in order to calculate
	 *            the new position of the new node, so that it does not overlap
	 *            the old node's postition.
	 * @return copy of the node
	 */
	public ProbabilisticNode clone(double radius) {
		// TODO Check whether we can eliminate radius
		ProbabilisticNode no = new ProbabilisticNode();

		for (int i = 0; i < getStatesSize(); i++) {
			no.appendState(getStateAt(i));
		}
		// the class-wide colours are not touched (issue #130)
		copyNodeColorsTo(no);
		no.setPosition(this.getPosition().getX() + 1.3 * radius, this
				.getPosition().getY() + 1.3 * radius);
		no.setName(resource.getString("copyName") + this.getName());
		no.setDescription(resource.getString("copyName")
				+ this.getDescription());
		no.tabelaPot = (ProbabilisticTable) this.tabelaPot.clone();
		no.numericPart = numericPart;
		return no;
	}
	
	@Override
	public ProbabilisticNode getClone(){
		ProbabilisticNode clone = new ProbabilisticNode();
		copyNodeColorsTo(clone);
		super.clone(clone);
		clone.tabelaPot = (ProbabilisticTable) this.tabelaPot.clone();
		clone.numericPart = numericPart;
		return clone;
	}
	
	public Object clone() {
		ProbabilisticNode cloned = new ProbabilisticNode();
		cloned.tabelaPot = (ProbabilisticTable) this.tabelaPot.clone();
		cloned.numericPart = numericPart;
		// the class-wide colours are not touched (issue #130)
		copyNodeColorsTo(cloned);
		cloned.setDescription(this.getDescription());
		cloned.setName(this.getName());
		cloned.setPosition(this.getPosition().getX(), this.getPosition().getY());
		cloned.setParents(SetToolkit.clone(parents));
		cloned.setChildren(SetToolkit.clone(this.getChildren()));
		cloned.setStates(SetToolkit.clone(states));
		cloned.setAdjacents(SetToolkit.clone(this.getAdjacents()));
		cloned.setSelected(this.isSelected());
		cloned.setExplanationDescription(this.getExplanationDescription());
		cloned.setPhrasesMap(this.getPhrasesMap());
		cloned.setInformationType(this.getInformationType());

		if (isMarginalList()) {
			float[] marginais = new float[super.marginalList.length];
			System.arraycopy(super.marginalList, 0, marginais, 0,
					marginais.length);
			cloned.marginalList = marginais;
			cloned.setInternalIdentificator(this.getInternalIdentificator());
		}

		// cloned.copyMarginal();
		return cloned;
	}

	/**
	 * Performs a clone which copies only basic attributes related to itself
	 * only (i.e. it does not copy CPT, parents, children, adjacents, and
	 * position)
	 * 
	 * @return a new instance
	 */
	public ProbabilisticNode basicClone() {
		ProbabilisticNode cloned = new ProbabilisticNode();
		cloned.setDescription(this.getDescription());
		cloned.setName(this.getName());
		// cloned.setPosition(this.getPosition().getX(),
		// this.getPosition().getY());
		cloned.setStates(SetToolkit.clone(states));
		cloned.numericPart = numericPart;
		if (super.marginalList != null) {
			float[] marginais = new float[super.marginalList.length];
			System.arraycopy(super.marginalList, 0, marginais, 0,
					marginais.length);
			cloned.marginalList = marginais;
			cloned.copyMarginalCopy(this);
		}
		if (this.hasEvidence()) {
			if (this.getVectorFinding() != null) {
				cloned.addVectorFinding(this.getVectorFinding());
			} else {
				cloned.addFinding(this.getEvidence(), this.isNegativeFinding());
			}
		}
		cloned.setInternalIdentificator(this.getInternalIdentificator());
		// TODO copy likelihood
		return cloned;
	}

	/**
	 * Returns the probabilistic table of this variable.
	 * 
	 * @return the CPT (potential table)
	 */
	public PotentialTable getProbabilityFunction() {
		return tabelaPot;
	}

	/**
	 * <b>Not yet public API:</b> numeric nodes are being built (issue #2803).
	 *
	 * @return what this node's table is computed from, or null for an ordinary node, whose table is all there is
	 */
	public NumericPart getNumericPart() {
		return numericPart;
	}

	/**
	 * Says what this node's table is computed from. It changes neither the states nor the table, and neither does a later
	 * change of an arc or a state: a copy often gets its arcs and its numbers after this. The copies of a node keep it.
	 * <p>
	 * <b>Not yet public API:</b> numeric nodes are being built (issue #2803).
	 *
	 * @param numericPart null for an ordinary node
	 */
	public void setNumericPart(NumericPart numericPart) {
		this.numericPart = numericPart;
	}

	/**
	 * Calculates the margin of this node.
	 */
	protected void marginal() {
		initMarginalList();
		if (cliqueAssociado == null) {
			try {
				Debug.println(
						getClass(),
						"Attempted to calculate marginal probability of node "
								+ this
								+ " from a junction tree, but junction tree was not properly initialized.");
			} catch (Throwable t) {
				t.printStackTrace();
			}
			return;
		}
		PotentialTable auxTab = (PotentialTable) ((PotentialTable) cliqueAssociado.getProbabilityFunction()).getTemporaryClone();
		int index = auxTab.indexOfVariable(this);
		int size = cliqueAssociado.getProbabilityFunction().variableCount();
		for (int i = 0; i < size; i++) {
			if (i != index) {
				auxTab.removeVariable(cliqueAssociado.getProbabilityFunction().getVariableAt(i));
			}
		}

		int tableSize = auxTab.tableSize();
		if (marginalList.length <= 0 && tableSize > 0) {
			ProbabilisticTable.releaseTemporaryClone(auxTab);
			// TODO use resource files instead
			throw new IllegalStateException(
					"Inconsistent quantity of marginal states. This may be caused by a node which cannot be handled by the selected algorithm.");
		} else {
			for (int i = 0; i < tableSize; i++) {
				marginalList[i] = auxTab.getValue(i);
			}
		}
		// the temporary clone may be a static singleton: do not let it keep the nodes (and their network) alive (#53)
		ProbabilisticTable.releaseTemporaryClone(auxTab);
	}

	/**
	 * Inserts a new state and updates the affected tables. Overrides Node's
	 * superclass method.
	 * 
	 * @param state
	 *            : a new state to be added.
	 */
	public void appendState(String state) {
		updateState(state, true);
	}

	// by young2010
	/**
	 * Remove all, but one, states by removing the last state until there is
	 * just one left.
	 */
	public void removeAllStates() {
		while (states.size() > 1) {
			removeLastState();
		}
	}
	
	/**
	 * Removes the newest state and updates the affected tables. Overwrites a
	 * Node's superclass method.
	 */
	public void removeLastState() {
		if (states.size() > 1) {
			// super.removeLastState();
			updateState(null, false);
		}
	}

	/**
	 * This method can be used to update the affected tables when inserting and
	 * removing new states.
	 * 
	 * @param state
	 *            state to be inserted / removed.
	 * @param isInsertion
	 *            true for insertion and false for remotion.
	 */
	private void updateState(String state, boolean isInsertion) {

		int numStates = getStatesSize();
		if (numStates > 0) {
			while (numStates <= tabelaPot.tableSize()) {
				if (isInsertion) {
					tabelaPot.addValueAt(numStates++, 0);
				} else {
					tabelaPot.removeValueAt(--numStates);
				}
				numStates += getStatesSize();
			}
		} else if (isInsertion && numStates == 0) {
			// special case: the table started from 0 elements and we are adding
			// a new state to node
			tabelaPot.addValueAt(numStates++, 0);
		}

		// keep a clone of the child cpts
		// so that we can retrieve original conditional probabilities later.
		// TODO find a more memory-efficient approach.
		List<PotentialTable> childCPTClones = new ArrayList<>(
				getChildren().size());

		// keep track of other parameters in the child CPT
		// before we make any adjustments
		@SuppressWarnings("unchecked")
		List<Node>[] varsInChildCPTs = new ArrayList[getChildren().size()];
		int[] modifiedNodeIndexInChildCPTs = new int[getChildren().size()];
		for (int childIndex = 0; childIndex < getChildren()
				.size(); childIndex++) {
			if (getChildren().get(childIndex)
					.getType() == Node.DECISION_NODE_TYPE
					|| getChildren().get(childIndex)
							.getType() == Node.CONTINUOUS_NODE_TYPE) {
				continue;
			}

			// extract the CPT of the child
			IRandomVariable child = (IRandomVariable) getChildren()
					.get(childIndex);
			PotentialTable childCPT = (PotentialTable) child
					.getProbabilityFunction();

			// retrieve and persist the variables in the original child CPT
			varsInChildCPTs[childIndex] = childCPT.cloneVariables();
			// the index of "this" in the child CPT
			modifiedNodeIndexInChildCPTs[childIndex] = childCPT
					.indexOfVariable(this);

			// also keep a clone of the CPT so that we can refer to its
			// conditional probabilities later
			if (isInsertion && isKeepOriginalCPTonAppendState()) {
				// use a clone to keep it
				// independent from the original reference
				PotentialTable cloneCPT = (PotentialTable) childCPT.clone();

				// substitute "this" node with another object
				// so that the joint states are not modified after
				// we append a new state to "this" node
				cloneCPT.setVariableAt(cloneCPT.getVariableIndex(this),
						// just a basic clone containing name and
						// states is enough for this purpose
						this.basicClone());

				childCPTClones.add(cloneCPT);
			}
		}

		// From the child CPT, remove all those parents
		// that comes after "this" (modified) variable.
		for (int childIndex = 0; childIndex < getChildren()
				.size(); childIndex++) {

			// ignore special types of nodes
			// that don't contribute to the CPT size
			if (getChildren().get(childIndex)
					.getType() == Node.DECISION_NODE_TYPE
					|| getChildren().get(childIndex)
							.getType() == Node.CONTINUOUS_NODE_TYPE) {
				continue;
			}

			// extract the CPT of current child
			PotentialTable currentChildCPT = (PotentialTable) ((IRandomVariable) getChildren()
					.get(childIndex)).getProbabilityFunction();

			// extract the variables that were present in the original CPT
			// before any changes
			List<Node> varsInChildCPT = varsInChildCPTs[childIndex];
			int modifiedNodeInChildCPT = modifiedNodeIndexInChildCPTs[childIndex];

			// remove all parents that appears after "this" (modified) node
			for (int varIndex = varsInChildCPT.size()
					- 1; varIndex >= modifiedNodeInChildCPT; varIndex--) {
				// remove var, so that it is added again
				// after the state is updated
				Node anotherParent = varsInChildCPT.get(varIndex);
				currentChildCPT.removeVariable(anotherParent, true);
			}
		}

		// actually add or remove the state from/to the list
		if (isInsertion) {
			super.appendState(state);
		} else {
			super.removeLastState();
		}

		// re-insert parents that were previously removed from child CPT
		for (int childIndex = 0; childIndex < getChildren()
				.size(); childIndex++) {

			// Again, ignore special types of nodes
			// that don't contribute to the CPT size
			if (getChildren().get(childIndex)
					.getType() == Node.DECISION_NODE_TYPE
					|| getChildren().get(childIndex)
							.getType() == Node.CONTINUOUS_NODE_TYPE) {
				continue;
			}

			// the child CPT
			IProbabilityFunction childProbFunction = ((IRandomVariable) getChildren()
					.get(childIndex)).getProbabilityFunction();

			// retrieve the indexes from original CPT (before changes)
			int modifiedNodeIndex = modifiedNodeIndexInChildCPTs[childIndex];
			List<Node> varsInOriginalChildCPT = varsInChildCPTs[childIndex];

			// re-insert all removed variables
			for (int varIndex = modifiedNodeIndex; varIndex < varsInOriginalChildCPT
					.size(); varIndex++) {
				childProbFunction
						.addVariable(varsInOriginalChildCPT.get(varIndex));
			}

			/*
			 * If this is insertion, retrieve some probabilities from the cloned
			 * cpts and insert them in the modified CPT so that cells that
			 * existed before modification have the same values before the
			 * change. NOTE: this code is assuming that the new state was
			 * appended at the end of "this" node.
			 */
			if (isInsertion && isKeepOriginalCPTonAppendState()
					&& (childProbFunction instanceof PotentialTable)) {

				// retrieve the number of states of modified (this) node
				int numStatesModifiedNode = this.getStatesSize();

				// convert childProbFunction to table
				PotentialTable childCPT = (PotentialTable) childProbFunction;
				// retrieve the CPT before changes
				PotentialTable clonedCPT = childCPTClones.get(childIndex);

				int numRowsInChildCPT = childCPT.getVariableAt(0)
						.getStatesSize();

				// iterate on columns
				for (int columnBase = 0; columnBase < childCPT
						.tableSize(); columnBase += numRowsInChildCPT) {

					// extract the states of each node in current column
					int[] coord = childCPT.getMultidimensionalCoord(columnBase);

					// iterate on rows of this table
					for (int rowOffset = 0; rowOffset < numRowsInChildCPT; rowOffset++) {

						// the row in a CPT represents
						// the state of the 1st variable (table owner)
						coord[0] = rowOffset;

						float valueToSet;
						if (coord[modifiedNodeIndex] >= (numStatesModifiedNode
								- 1)) {

							// This column is related to the
							// new appended state of parent.
							// Use average (sum + normalization)
							// of other states of same parent.

							// Use the sum (and run normalization later).
							// NOTE: code assumes that new state
							// was appended at the end.
							valueToSet = 0f;
							int[] coordForSum = Arrays.copyOf(coord,
									coord.length);
							for (int modifiedNodeState = 0; modifiedNodeState < (numStatesModifiedNode
									- 1); modifiedNodeState++) {
								coordForSum[modifiedNodeIndex] = modifiedNodeState;
								valueToSet += clonedCPT.getValue(coordForSum);
							}
						} else {
							// This column was present in old CPT as well.
							// Just reuse the original value.
							valueToSet = clonedCPT.getValue(
									// we can use the coord in modified table
									// because the structure is the same
									// (only the state at modifiedNodeIndex
									// would be greater).
									coord);
						}

						// Set value of current cell.
						// Do not reuse coord because
						// it might have been modified.
						childCPT.setValue(columnBase + rowOffset, valueToSet);

					} // end of iteration on rows in the CPT

				} // end of iteration on columns in the CPT

				// make sure the CPT is normalized after changes
				// (it won't be normal in the columns related to new state
				// because we set it to the SUM of cells in other columns)
				new NormalizeTableFunction().applyFunction(childCPT);

			} // else we don't need to reuse values from original table

		} // end of iteration on all children

	}

	/** The description colour, or for an explanation node the explanation colour (issue #964). */
	@Override
	public int getDefaultColorRGB() {
		Color color = getInformationType() == EXPLANATION_TYPE ? getNodeExplanationColor() : getNodeDescriptionColor();
		return color == null ? super.getDefaultColorRGB() : color.getRGB();
	}

	/**
	 * Returns node's color.
	 * 
	 * @return color of the probabilistic node.
	 */
	public static Color getDescriptionColor() {
		return descriptionColor;
	}

	/**
	 * Changes the description node's color.
	 * 
	 * @param c
	 *            RGB value of the new color.
	 */
	public static void setDescriptionColor(int c) {
		descriptionColor = new Color(c);
	}

	/**
	 * Changes the explanation's node's color.
	 * 
	 * @param c
	 *            RGB value of the new color.
	 */
	public static void setExplanationColor(int c) {
		explanationColor = new Color(c);
	}

	/**
	 * @return colour of this node as a description node: the one set by
	 * {@link #setNodeDescriptionColor(Color)}, or else the class-wide {@link #getDescriptionColor()}.
	 */
	@Override
	public Color getNodeDescriptionColor() {
		return nodeDescriptionColor == null ? descriptionColor : nodeDescriptionColor;
	}

	/**
	 * @return colour of this node as an explanation node: the one set by
	 * {@link #setNodeExplanationColor(Color)}, or else the class-wide {@link #getExplanationColor()}.
	 */
	@Override
	public Color getNodeExplanationColor() {
		return nodeExplanationColor == null ? explanationColor : nodeExplanationColor;
	}

	/**
	 * Sets the colour of this node as a description node, without changing the class-wide
	 * colour or other nodes (issue #130). A description node still in its previous description
	 * colour is repainted.
	 * 
	 * @param color : the colour; null for the class-wide {@link #getDescriptionColor()}
	 */
	public void setNodeDescriptionColor(Color color) {
		Color old = getNodeDescriptionColor();
		nodeDescriptionColor = color;
		if (getInformationType() != EXPLANATION_TYPE && old.equals(getColor())) {
			setColor(getNodeDescriptionColor());
		}
	}

	/**
	 * Sets the colour of this node as an explanation node, without changing the class-wide
	 * colour or other nodes (issue #130). An explanation node still in its previous explanation
	 * colour is repainted.
	 * 
	 * @param color : the colour; null for the class-wide {@link #getExplanationColor()}
	 */
	public void setNodeExplanationColor(Color color) {
		Color old = getNodeExplanationColor();
		nodeExplanationColor = color;
		if (getInformationType() == EXPLANATION_TYPE && old.equals(getColor())) {
			setColor(getNodeExplanationColor());
		}
	}

	/**
	 * Gives another node the description and explanation colours this node has of its own (see
	 * {@link #setNodeDescriptionColor(Color)}), e.g. when cloning.
	 * 
	 * @param other : node to change
	 */
	protected void copyNodeColorsTo(ProbabilisticNode other) {
		other.setNodeDescriptionColor(nodeDescriptionColor);
		other.setNodeExplanationColor(nodeExplanationColor);
	}

	/**
	 * Gives the probabilistic nodes of a loaded network the colours that its file keeps for the
	 * whole network (the UnBBayes_Color_* properties of .dne files, STATICPROPERTY of XMLBIF 0.4).
	 * They apply to the nodes of that network only, never to the class-wide colours shared by
	 * every network in the JVM (issue #130). Nodes still in their previous colour are repainted.
	 * 
	 * @param net : the loaded network
	 * @param descriptionRGB : RGB of description nodes; null to keep the class-wide colour
	 * @param explanationRGB : RGB of explanation nodes; null to keep the class-wide colour
	 * @see #setNodeDescriptionColor(Color)
	 * @see #setNodeExplanationColor(Color)
	 */
	public static void setNetworkColors(Graph net, Integer descriptionRGB, Integer explanationRGB) {
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				ProbabilisticNode probabilisticNode = (ProbabilisticNode) node;
				if (descriptionRGB != null) {
					probabilisticNode.setNodeDescriptionColor(new Color(descriptionRGB));
				}
				if (explanationRGB != null) {
					probabilisticNode.setNodeExplanationColor(new Color(explanationRGB));
				}
			}
		}
	}

	/**
	 * @param net : network to be saved
	 * @return RGB of description nodes to save for the whole network: the colour of its first
	 * probabilistic node (e.g. read from the file the network was loaded from), or else the
	 * class-wide {@link #getDescriptionColor()}
	 */
	public static int getNetworkDescriptionRGB(Graph net) {
		ProbabilisticNode node = firstProbabilisticNode(net);
		return (node == null ? descriptionColor : node.getNodeDescriptionColor()).getRGB();
	}

	/**
	 * @param net : network to be saved
	 * @return RGB of explanation nodes to save for the whole network: the colour of its first
	 * probabilistic node, or else the class-wide {@link #getExplanationColor()}
	 */
	public static int getNetworkExplanationRGB(Graph net) {
		ProbabilisticNode node = firstProbabilisticNode(net);
		return (node == null ? explanationColor : node.getNodeExplanationColor()).getRGB();
	}

	private static ProbabilisticNode firstProbabilisticNode(Graph net) {
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				return (ProbabilisticNode) node;
			}
		}
		return null;
	}

	/**
	 * Gets the explanationColor.
	 * 
	 * @return Returns a Color
	 */
	public static Color getExplanationColor() {
		return explanationColor;
	}

	/**
	 * @return the internalIdentificator
	 */
	public int getInternalIdentificator() {
		return internalIdentificator;
	}

	/**
	 * @param internalIdentificator
	 *            the internalIdentificator to set
	 */
	public void setInternalIdentificator(int internalIdentificator) {
		this.internalIdentificator = internalIdentificator;
	}

	/**
	 * Removes literally all states.
	 * This is different from {@link #removeAllStates()}, because {@link #removeAllStates()} keeps at least 1 state active.
	 * @see unbbayes.prs.Node#removeStates()
	 */
	public void removeStates() {
		// remove states but the last
		removeAllStates();
		// if any state is still left, remove it
		// don't use while(states.size() > 0) to avoid infinite loop
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			int numStates = states.size();
			if (numStates <= 0) {
				break;
			}
			updateState(null, false);
			if (states.size() == numStates) {
				// explicitly remove state if updateState did not remove it already
				states.remove(0);
			}
		}
	}

	/**
	 * This will remove all states that are at and after the given index.
	 * TODO implement a version that removes 1 state, shifts posterior states, and
	 * still keeps CPT consistent.
	 * @see unbbayes.prs.Node#removeStateAt(int)
	 * @deprecated use {@link #removeLastState()} or {@link #removeStates()}
	 */
	public void removeStateAt(int index) {
		while (getStatesSize() > index) {
			updateState(null, false);
			// updateState already removes the state
//			states.remove(index);
		}
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.cpt.IProbabilityFunctionAdapter#loadProbabilityFunction(unbbayes.prs.bn.IProbabilityFunction)
	 */
	public void loadProbabilityFunction(IProbabilityFunction probabilityFunction) {
		if (probabilityFunction instanceof PotentialTable) {
			// use a clone, because we are going to use cpt.removeVariable(variable) to marginalize out
			PotentialTable cpt = ((PotentialTable) probabilityFunction).getTemporaryClone();	// cpt to read
			// the cpt to be overwritten
			PotentialTable myCPT = this.getProbabilityFunction();
			
			// the table must specify the conditional probability of the same variable
			if (this.equals(cpt.getVariableAt(0))) {	// the 1st variable of CPT indicates who the CPT specifies
				// check which variables to marginalize out: they are the ones present in my table, but not in 
				for (int i = 0; i < cpt.getVariablesSize(); i++) {
					Node var = (Node) cpt.getVariableAt(i);
					if (this.getProbabilityFunction().getVariableIndex(var) < 0) {
						// not found. Remove and marginalize
						cpt.removeVariable(var, true);
						i--;
					}
				}
				
				
				// if I can do a quick copy, just do it
				if (cpt.tableSize() == myCPT.tableSize()) {
					// fast copy of values
					myCPT.setValues(cpt.getValues());
				} else {
					// reset content of my cpt to 1 (identity number in multiplication), and then do a matrix multiplication
					for (int i = 0; i < myCPT.tableSize(); i++) {
						myCPT.setValue(i, 1f);
					}
					myCPT.opTab(cpt, PotentialTable.PRODUCT_OPERATOR);
				}
				
			} else {
				// truncate the values of the argument (so that it fits to myCPT.tableSize())
				myCPT.setValues(cpt.getValues());
			}
			// the temporary clone may be a static singleton: do not let it keep the nodes (and their network) alive (#53)
			ProbabilisticTable.releaseTemporaryClone(cpt);
		}
	}

	/**
	 * @return the factory responsible for instantiating
	 * {@link #getProbabilityFunction()}.
	 */
	public static IProbabilityFunctionFactory getProbabilityTableFactory() {
		synchronized (ProbabilisticNode.class) {
			return probabilityTableFactory;
		}
	}

	/**
	 * @param factory : the factory responsible for instantiating
	 * {@link #getProbabilityFunction()}.
	 */
	public static void setProbabilityTableFactory(IProbabilityFunctionFactory factory) {
		synchronized (ProbabilisticNode.class) {
			probabilityTableFactory = factory;
		}
	}

	/**
	 * @return if true, {@link #appendState(String)} will attempt to keep the
	 *         original values of the CPT as much as possible. Setting this to
	 *         false may make the operation run faster, but CPTs of children may
	 *         become inconsistent.
	 */
	public boolean isKeepOriginalCPTonAppendState() {
		return isKeepOriginalCPTonAppendState;
	}

	/**
	 * @param keep
	 *            : if true, {@link #appendState(String)} will attempt to keep
	 *            the original values of the CPT as much as possible. Setting
	 *            this to false may make the operation run faster, but CPTs of
	 *            children may become inconsistent.
	 */
	public void setKeepOriginalCPTonAppendState(boolean keep) {
		this.isKeepOriginalCPTonAppendState = keep;
	}

}
