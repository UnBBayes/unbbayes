package unbbayes.prs.bn;

import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
import unbbayes.prs.bn.cpt.IProbabilityFunctionAdapter;
import unbbayes.prs.bn.cpt.IProbabilityFunctionFactory;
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

	/** see {@link #setValuesUsed} */
	private transient Set<String> valuesUsed = Collections.emptySet();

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
		no.valuesUsed = valuesUsed;
		return no;
	}
	
	@Override
	public ProbabilisticNode getClone(){
		ProbabilisticNode clone = new ProbabilisticNode();
		copyNodeColorsTo(clone);
		super.clone(clone);
		clone.tabelaPot = (ProbabilisticTable) this.tabelaPot.clone();
		clone.numericPart = numericPart;
		clone.valuesUsed = valuesUsed;
		return clone;
	}
	
	public Object clone() {
		ProbabilisticNode cloned = new ProbabilisticNode();
		cloned.tabelaPot = (ProbabilisticTable) this.tabelaPot.clone();
		cloned.numericPart = numericPart;
		cloned.valuesUsed = valuesUsed;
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
		cloned.valuesUsed = valuesUsed;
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
	 * @return what this node's table is computed from, or null for an ordinary node, whose table is all there is
	 */
	public NumericPart getNumericPart() {
		return numericPart;
	}

	/**
	 * Says what this node's table is computed from. It changes neither the states nor the table, and neither does a later
	 * change of an arc or a state: a copy often gets its arcs and its numbers after this. The copies of a node keep it.
	 *
	 * @param numericPart null for an ordinary node
	 */
	public void setNumericPart(NumericPart numericPart) {
		this.numericPart = numericPart;
	}

	/**
	 * For a node with states and no {@linkplain #getNumericPart() numeric part}, whose table was nevertheless computed from the
	 * values of numbers above it, as for a node that another program built. {@link unbbayes.prs.bn.numeric.AnswerPrecision} then
	 * says that answers which depend on this table are close and not exact, unless those numbers have steps of one whole number
	 * each. A value that is observed of such a number later doesn't change that, because nothing calculates the table again: don't
	 * name a number whose value was already known when the table was computed. It changes no probability and isn't saved; copies of the node keep it. Parents are found by these
	 * names, so tell them again if one is renamed.
	 * The mark also stays when the node gets another table by hand: whoever replaces the table clears it with no names.
	 *
	 * @param parentNames the names of the parents whose values, not known exactly, the table uses; none for an ordinary table
	 * @since 5.0
	 */
	public void setValuesUsed(String... parentNames) {
		valuesUsed = parentNames.length == 0 ? Collections.<String>emptySet()
				: Collections.unmodifiableSet(new LinkedHashSet<String>(Arrays.asList(parentNames)));
	}

	/**
	 * @return the names that {@link #setValuesUsed} was told, in their order; empty for an ordinary table
	 * @since 5.0
	 */
	public Set<String> getValuesUsed() {
		return valuesUsed == null ? Collections.<String>emptySet() : valuesUsed; // null after deserialization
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
		int index = auxTab.requireVariableIndex(this);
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
	 * In the tables of the children, the columns of the new state get the
	 * average of the other states, and all others keep their numbers.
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
	 * In the tables of the children, the columns that are left keep their
	 * numbers exactly. Before 4.53.0 they got the average of all states, the
	 * removed one too (#4015).
	 */
	public void removeLastState() {
		if (states.size() > 1) {
			// super.removeLastState();
			updateState(null, false);
		}
	}

	/**
	 * Adds a state at the end or removes the last one, in this node's own table and in the tables of its children. See
	 * {@link #changeStates(int, Runnable)} for the numbers that the children keep.
	 * 
	 * @param state
	 *            the name of the state to add; ignored when one is removed.
	 * @param isInsertion
	 *            true to add, false to remove.
	 */
	private void updateState(String state, boolean isInsertion) {
		changeStates(getStatesSize() + (isInsertion ? 1 : -1), () -> {
			resizeOwnTable(isInsertion);
			if (isInsertion) {
				super.appendState(state);
			} else {
				super.removeLastState();
			}
		});
	}

	/** Adds a cell with 0 at the end of each column of this node's table, or removes the last one. */
	private void resizeOwnTable(boolean isInsertion) {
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
		} else if (isInsertion) {
			// special case: the table started from 0 elements and we are adding
			// a new state to node
			tabelaPot.addValueAt(0, 0);
		}
	}

	@Override
	protected void dropState(int index) {
		int size = getStatesSize();
		for (int cell = tabelaPot.tableSize() - size + index; cell >= 0; cell -= size) {
			tabelaPot.removeValueAt(cell); // from the end, so that the cells before keep their places
		}
		super.dropState(index);
		// the table's own cells moved: a compile may have left it with the places of the old number of states
		tabelaPot.notifyModification();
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
			if (SameName.same(this, cpt.getVariableAt(0))) {	// the 1st variable of CPT indicates who the CPT specifies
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
	 * @return what {@link #setKeepOriginalCPTonAppendState(boolean)} was last given; true at first. It has no effect since 4.53.0:
	 *         the children's tables always keep their numbers.
	 */
	public boolean isKeepOriginalCPTonAppendState() {
		return isKeepOriginalCPTonAppendState;
	}

	/**
	 * @param keep
	 *            has no effect since 4.53.0: the children's tables always keep their numbers when a state is added or removed (#4015).
	 */
	public void setKeepOriginalCPTonAppendState(boolean keep) {
		this.isKeepOriginalCPTonAppendState = keep;
	}

}
