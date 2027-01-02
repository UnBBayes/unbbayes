package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.prs.INode;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.Node;
import unbbayes.util.Debug;

/**
 * Abstract class for variables that will be shown in the tree of nodes and states with 
 * their probabilities in the compilation panel.
 */
public abstract class TreeVariable extends Node implements java.io.Serializable {

    // Clique associated to this variable.
    protected IRandomVariable cliqueAssociado;

    /** Store the marginal list (they add to 1). 
     * @deprecated use {@link #getMarginalAt(int)} and {@link #setMarginalAt(int, float)} to access these values.*/
    protected float[] marginalList;
    
    private float[] marginalCopy;

    private int evidence = -1;
//    private boolean hasLikelihood = false;

	private float[] likelihood = null;

	/** How often states were added or removed, to tell whether numbers by position are still for the same states. */
	private transient int stateChanges;
	/** {@link #stateChanges} of this node, and then of each node the likelihood depends on, when it was entered. */
	private transient int[] likelihoodStates;

	/** See {@link #getFittedVector()}. */
	private float[] fittedVector = null;

	/** See {@link #getVectorFinding()}. */
	private float[] vectorFinding = null;

	/** See {@link #isNegativeFinding()}. */
	private boolean negativeFinding = false;
	
	private List<INode> likelihoodParents = new ArrayList<INode>();

    /**
     * @deprecated use {@link #updateMarginal()} instead
     */
    protected abstract void marginal();
    
    /**
     * This method has to be overwritten in order to 
     * show the correct marginal list in the tree.
     * @deprecated the way marginal is updated depends on the underlying inference algorithm, so this method should not be here.
     */
    public void updateMarginal() {
    	this.marginal();
    }
    
    public void initMarginalList() {
    	marginalList = new float[getStatesSize()];
    }

    /**
     * Removes any state or option, but never the only one. The columns of the other states keep their numbers, here and in
     * the tables of the children; in a chance node's own table the row of the state goes, so a column may no longer add up
     * to 1 (#2986). {@link #removeStateAt(int)} is something else: it removes every state from that one on.
     *
     * @param index the state, from 0
     */
    public void removeState(int index) {
    	if (index < 0 || index >= getStatesSize()) {
    		throw new IndexOutOfBoundsException(getName() + " has no state " + index);
    	}
    	if (getStatesSize() > 1) {
    		changeStates(getStatesSize() - 1, index, () -> dropState(index));
    	}
    }

    /** Takes one state out of this node alone. A chance node takes its row out of its own table too. */
    protected void dropState(int index) {
    	states.remove(index);
    	atualizatamanhoinfoestados();
    }

    /**
     * Puts the states or options in another order (#2986). The numbers go with their states, here and in the tables of the
     * children, and so does a finding. Uncertain evidence stays as it is and is taken back by the next evaluation, as after
     * any change of the states. {@link StateOrder#apply} also moves the counts that the network keeps.
     *
     * @param order for each new place, the old place of its state
     * @throws IllegalArgumentException if it doesn't name each state once
     */
    public void reorderStates(int[] order) {
    	int size = getStatesSize();
    	int[] place = new int[size]; // where each old state goes
    	Arrays.fill(place, -1);
    	for (int i = 0; order.length == size && i < size; i++) {
    		if (order[i] >= 0 && order[i] < size) {
    			place[order[i]] = i;
    		}
    	}
    	for (int i = 0; i < size; i++) {
    		if (order.length != size || place[i] < 0) {
    			throw new IllegalArgumentException(getName() + ": not an order of its states: " + Arrays.toString(order));
    		}
    	}
    	List<Node> owners = new ArrayList<Node>();
    	owners.add(this);
    	owners.addAll(getChildren());
    	for (Node owner : owners) {
    		Object function = owner instanceof IRandomVariable ? ((IRandomVariable) owner).getProbabilityFunction() : null;
    		if (function instanceof PotentialTable) {
    			StateOrder.permute((PotentialTable) function, this, order);
    		}
    	}
    	String[] names = new String[size];
    	for (int i = 0; i < size; i++) {
    		names[i] = getStateAt(order[i]);
    	}
    	for (int i = 0; i < size; i++) {
    		setStateAt(names[i], i);
    	}
    	stateChanges++;
    	marginalList = permuted(marginalList, order);
    	marginalCopy = permuted(marginalCopy, order);
    	if (evidence >= 0 && !hasLikelihood() && vectorFinding == null) {
    		evidence = place[evidence];
    	}
    }

    private static float[] permuted(float[] values, int[] order) {
    	if (values == null || values.length != order.length) {
    		return values;
    	}
    	float[] result = new float[values.length];
    	for (int i = 0; i < values.length; i++) {
    		result[i] = values[order[i]];
    	}
    	return result;
    }

    /**
     * Adds a state or option at the end, or removes the last one, and brings the tables of the children along (#4015):
     * <ul>
     * <li>a column that still exists keeps its numbers exactly, wherever this node stands among the parents;</li>
     * <li>a column of a new state gets the average of the other states, for the same states of the other parents. With no other
     * state, as after {@code removeStates()}, a chance node is uniform and a payoff 0 (#4019).</li>
     * </ul>
     * Children without a table, such as decisions and continuous nodes, are left alone.
     *
     * @param newSize how many states this node has afterwards
     * @param change adds or removes the states of this node, and changes nothing in the children
     * @throws TableTooLargeException if a table would get too large. Nothing has changed then.
     */
    protected void changeStates(int newSize, Runnable change) {
    	changeStates(newSize, -1, change);
    }

    /** As {@link #changeStates(int, Runnable)}. {@code dropped} is the state that goes, or -1 for the last one or none. */
    private void changeStates(int newSize, int dropped, Runnable change) {
    	int oldSize = getStatesSize();
    	List<PotentialTable> tables = new ArrayList<PotentialTable>();
    	List<float[]> numbers = new ArrayList<float[]>();
    	for (Node child : getChildren()) {
    		Object function = child instanceof IRandomVariable ? ((IRandomVariable) child).getProbabilityFunction() : null;
    		if (function instanceof PotentialTable && ((PotentialTable) function).indexOfVariable(this) >= 0) {
    			PotentialTable table = (PotentialTable) function;
    			if (hasVariableWithoutStates(table)) {
    				long cells = 1; // the table is built again from nothing, so its old size says nothing about the new one
    				for (Node variable : table.cloneVariables()) {
    					cells = PotentialTable.checkedTableSize(cells * (variable == this ? newSize : variable.getStatesSize()));
    				}
    			} else if (newSize > oldSize) {
    				PotentialTable.checkedTableSize((long) table.tableSize() / oldSize * newSize);
    			}
    			float[] old = new float[table.tableSize()];
    			for (int cell = 0; cell < old.length; cell++) {
    				old[cell] = table.getValue(cell);
    			}
    			tables.add(table);
    			numbers.add(old);
    		}
    	}

    	// this node and the parents after it leave each table and come back in the same order, which gives the table its new size
    	List<List<Node>> removed = new ArrayList<List<Node>>();
    	for (PotentialTable table : tables) {
    		List<Node> variables = table.cloneVariables();
    		List<Node> after = variables;
    		if (hasVariableWithoutStates(table)) {
    			// there are no numbers to keep and no size to divide: removeStates() leaves a table that doesn't fit (#4019)
    			table.variableList.clear();
    		} else {
    			after = variables.subList(table.requireVariableIndex(this), variables.size());
    			for (int i = after.size() - 1; i >= 0; i--) {
    				table.removeVariable(after.get(i), true);
    			}
    		}
    		removed.add(after);
    	}
    	change.run();
    	for (int i = 0; i < tables.size(); i++) {
    		for (Node variable : removed.get(i)) {
    			tables.get(i).addVariable(variable);
    		}
    		writeBack(tables.get(i), numbers.get(i), oldSize, dropped);
    	}
    	keepFinding(oldSize, dropped);
    }

    private static boolean hasVariableWithoutStates(PotentialTable table) {
    	for (int i = 0; i < table.getVariablesSize(); i++) {
    		if (table.getVariableAt(i).getStatesSize() == 0) {
    			return true;
    		}
    	}
    	return false;
    }

    /**
     * Evidence is held by the number of a state, so a change of the states has to move it (#2986). A finding stays with its
     * state and goes with it when that state goes. Uncertain evidence stays as it is: its numbers no longer fit, and the
     * next evaluation takes it back and says so, naming the node.
     */
    private void keepFinding(int oldSize, int dropped) {
    	int size = getStatesSize();
    	if (size == oldSize) {
    		return;
    	}
    	stateChanges++;
    	boolean observed = hasEvidence() && !hasLikelihood() && vectorFinding == null;
    	int state = evidence;
    	boolean negative = negativeFinding;
    	boolean gone = dropped >= 0 ? state == dropped : state >= size;
    	if (marginalList != null) {
    		initMarginalList(); // one number for each state there is now
    	}
    	if (!observed) {
    		return;
    	}
    	if (gone) {
    		resetEvidence();
    		return;
    	}
    	evidence = dropped >= 0 && state > dropped ? state - 1 : state;
    	if (marginalList != null) {
    		addFinding(evidence, negative); // shows it on the states as they are now
    	}
    }

    /** Writes the numbers that the table had when this node had that many states. See {@link #changeStates(int, Runnable)}. */
    private void writeBack(PotentialTable table, float[] old, int oldSize, int dropped) {
    	int step = 1; // so many cells lie between a state of this node and the next one
    	for (int i = 0; i < table.requireVariableIndex(this); i++) {
    		step *= table.getVariableAt(i).getStatesSize();
    	}
    	int size = getStatesSize();
    	boolean payoffs = table.getVariableAt(0).getType() == Node.UTILITY_NODE_TYPE;
    	for (int cell = 0; cell < table.tableSize(); cell++) {
    		int state = cell / step % size;
    		int first = cell / step / size * oldSize * step + cell % step; // the same place, in the first state of this node
    		double value = 0;
    		if (state < oldSize) {
    			value = old[first + (dropped >= 0 && state >= dropped ? state + 1 : state) * step];
    		} else if (oldSize > 0) {
    			for (int other = 0; other < oldSize; other++) {
    				value += old[first + other * step];
    			}
    			value /= oldSize;
    		} else if (!payoffs) { // the first state: there is nothing to take an average of
    			value = 1d / table.getVariableAt(0).getStatesSize();
    		}
    		table.setValue(cell, (float) value);
    	}
    }
    
    //by young
	public boolean isMarginalList() 
	{  				
		if( marginalList != null )
			return true;
		
		return false;		
	}
   //by young end
	
    public void copyMarginal() {
    	if (marginalList == null) {
    		this.initMarginalList();
    	}
    	int size = marginalList.length;
    	marginalCopy = new float[size];
    	System.arraycopy(marginalList, 0, marginalCopy, 0, size);
    }
    
	/**
	 * This will copy the backup of marginals (see {@link #copyMarginal()} and
	 * {@link #restoreMarginal()}) from another node to this node. After calling
	 * this method, this.{@link #restoreMarginal()} will set
	 * this.{@link #getMarginalAt(int)} to those when
	 * another.{@link #copyMarginal()} was invoked (i.e., P(this.backup) = P(another.backup)).
	 * For example:
	 * 
	 * <pre>
	 * // The initial marginals & backups/copies of nodes 'another' and 'this' are: 
	 * // P(another) = [.4, .6]
	 * // P(anotherCopy) = null
	 * // P(this) = [1, 0]
	 * // P(thisCopy) = null
	 * 
	 * // This sets P(anotherCopy) = P(another)
	 * another.copyMarginal();
	 * 
	 * // Current values are:
	 * // P(another) = [.4, .6]
	 * // P(anotherCopy) = [.4, .6]
	 * // P(this) = [1, 0]
	 * // P(thisCopy) = null
	 * 
	 * // This sets P(another) = [.9, .1]
	 * another.setMarginalAt(0, 0.9);
	 * another.setMarginalAt(1, 0.1);
	 * 
	 * // Current values are:
	 * // P(another) = [.9, .1]
	 * // P(anotherCopy) = [.4, .6]
	 * // P(this) = [1, 0]
	 * // P(thisCopy) = null
	 * 
	 * // This sets P(thisCopy) = P(anotherCopy)
	 * this.copyMarginalCopy(another);
	 * 
	 * // Final values are:
	 * // P(another) = [.9, .1]
	 * // P(anotherCopy) = [.4, .6]
	 * // P(this) = [1, 0]
	 * // P(thisCopy) = [.4, .6]
	 * </pre>
	 * 
	 * @param another
	 */
    public void copyMarginalCopy(TreeVariable another) {
		if (another == null || another.marginalCopy == null) {
			Debug.println(getClass(),
					"Skipping attempt to access marginal copy == null.");
			return;
		}
    	int size = another.marginalCopy.length;
    	this.marginalCopy = new float[size];
    	System.arraycopy(another.marginalCopy, 0, this.marginalCopy, 0, size);
    }
    
    public void restoreMarginal() {
    	if (marginalCopy == null) {
    		return;
    	}
    	int size = marginalList.length;
    	System.arraycopy(marginalCopy, 0, marginalList, 0, size);
    }
    
    /**
     *  Return the marginal probability associated to a specific index/state.
     *
     *@param index the state of the node.
     *@return the marginal probability associated to the state defined by index.
     */
    public float getMarginalAt(int index) {
	//by young
    	if( marginalList != null )
    		return marginalList[index];
    	return -0.0f;
    //by young end
    }

    /**
     * Some algorithms leave only zeros when they have no answer for the evidence, as likelihood weighting does when no sample
     * agrees with it (#4153). Zeros aren't probabilities, so nobody should show them as numbers.
     * @return true if this is a chance node with states whose probabilities are all 0; false for any other node, and before
     *         there are probabilities
     */
    public boolean isWithoutAnswer() {
    	if (marginalList == null || marginalList.length == 0 || getType() != Node.PROBABILISTIC_NODE_TYPE) {
    		return false;
    	}
    	for (float value : marginalList) {
    		if (value != 0f) {
    			return false;
    		}
    	}
    	return true;
    }

    public void setMarginalAt(int index, float value) {
    	if (marginalList == null) {
    		initMarginalList();
    	}
        marginalList[index] = value;
    }
    
    /**
     * @return a copy of the marginals, or null if there are none. When a state is added or removed they become zeros, one for
     *         each state there is then, until the next calculation; a node whose finding stays shows the finding (#2986).
     */
    public float[] getMarginalProbabilities() {
    	return marginalList == null ? null : marginalList.clone();
    }

    /**
     * Sets the marginals of all the states.
     * <p>
     * Plug-ins from before UnBBayes 4.51.1 restore a "not this state" finding with {@link #addFinding(int)} followed by
     * the old marginals. So that they still work, a finding on a state becomes "not this state"
     * ({@link #isNegativeFinding()}) if the new marginal of that state is 0 and another one is above 0. It never works
     * the other way, and all zeros, which is what impossible evidence leaves, change nothing (#2923). New code must not
     * rely on this: say which kind it is with {@link #addFinding(int, boolean)}.
     * @param marginalProbabilities the marginal of each state
     */
    public void setMarginalProbabilities(float marginalProbabilities[]) {
    	System.arraycopy( marginalProbabilities, 0, marginalList, 0, marginalProbabilities.length);
    	if (isMarginalsOfNegativeFinding(marginalProbabilities)) {
    		negativeFinding = true;
    	}
//        for (int i = 0; i < getStatesSize(); i++) {
//            setMarginalAt(i, marginalProbabilities[i]);
//        }
    }

    /** @return true if this node has a finding on one state, and the vector is 0 there and above 0 somewhere else */
    private boolean isMarginalsOfNegativeFinding(float[] vector) {
    	if (evidence < 0 || evidence >= vector.length || likelihood != null || vectorFinding != null
    			|| vector[evidence] != 0f || this instanceof ContinuousNode) { // its two numbers are mean and variance
    		return false;
    	}
    	for (float value : vector) {
    		if (value > 0f) {
    			return true;
    		}
    	}
    	return false;
    }

    /**
     * Reset the value of the evidence, which by default is -1 when there is no evidence.
     */
    public void resetEvidence() {
        evidence = -1;
        vectorFinding = null;
        negativeFinding = false;
        this.resetLikelihood();
    }

    /**
     * Enters a likelihood directly into the tables of the junction tree, for a network that cannot have virtual nodes
     * (an influence diagram). The node then has evidence, at index 0, like a node with a finding on one state; only
     * {@link #getVectorFinding()} tells them apart, because the propagation replaces the marginals.
     * @param vector the likelihood of each state
     */
    void addVectorFinding(float[] vector) {
    	addFinding(0);
    	setMarginalProbabilities(vector);
    	vectorFinding = vector.clone();
    	negativeFinding = false; // setMarginalProbabilities takes a likelihood of 0 for the first state for "not"
    }

    /**
     * The new probabilities in {@link #getLikelihood()} as a likelihood vector, from {@link SoftEvidenceFit}, until it is
     * propagated (#3494). {@link JeffreyRuleLikelihoodExtractor} returns it instead of working out a vector for this node alone.
     * @return null if there is none
     */
    float[] getFittedVector() {
    	return fittedVector == null ? null : fittedVector.clone();
    }

    /** @param vector see {@link #getFittedVector()}. The next likelihood or finding of this node takes it away */
    void setFittedVector(float[] vector) {
    	fittedVector = vector;
    }

    /** @return puts the evidence and the marginals of this node back as they are now */
    Runnable rememberFinding() {
    	final int oldEvidence = evidence;
    	final float[] oldLikelihood = likelihood == null ? null : likelihood.clone(); // the extractor changes it in place
    	final float[] oldVector = vectorFinding;
    	final float[] oldFitted = fittedVector;
    	final boolean wasNegative = negativeFinding;
    	final int[] oldStates = likelihoodStates;
    	final List<INode> oldParents = new ArrayList<INode>(likelihoodParents);
    	final float[] oldMarginals = marginalList == null ? null : marginalList.clone();
    	return () -> {
    		evidence = oldEvidence;
    		likelihood = oldLikelihood;
    		vectorFinding = oldVector;
    		fittedVector = oldFitted;
    		negativeFinding = wasNegative;
    		likelihoodStates = oldStates;
    		likelihoodParents = new ArrayList<INode>(oldParents);
    		marginalList = oldMarginals;
    	};
    }

    /**
     * @return the likelihood of each state if this node's evidence is a likelihood that was propagated without a virtual
     *         node, as in an influence diagram; null for any other evidence, and without evidence (#627)
     */
    public float[] getVectorFinding() {
    	return vectorFinding == null ? null : vectorFinding.clone();
    }

    /**
     * Tells the finding "not this state" from "this state". The node remembers it, because the marginals can't tell:
     * they hold the finding only until the next propagation, and after an impossible observation all of them are 0
     * (#2923).
     * @return true if the evidence says that the node is <b>not</b> in the state {@link #getEvidence()}; false for any
     *         other evidence, and without evidence
     */
    public boolean isNegativeFinding() {
    	return negativeFinding && hasEvidence() && !hasLikelihood();
    }


    /**
     * Returns true if there is evidence associated to the node, false otherwise.
     *
     * @return true if there is evidence associated to the node, false otherwise.
     */
    public boolean hasEvidence() {
        return (evidence != -1);
    }


    /**
     * Returns the index associated to the node that is the evidence of this node.
     * @return the index associated to the node that is the evidence of this node.
     */
    public int getEvidence() {
        return evidence;
    }
    
    public void resetLikelihood() {
//    	if (hasLikelihood) {
//    		evidence = -1;
//    		hasLikelihood = false;
//    	}
    	if (hasLikelihood()) {
    		evidence = -1;
    	}
    	likelihood = null;
    	fittedVector = null;
    	if (this.getLikelihoodParents() != null) {
    		this.getLikelihoodParents().clear();
    	}
    }
    
    /**
     * @return true if there is a likelihood evidence set to this node.
     * False otherwise.
     */
    public boolean hasLikelihood() {
//    	return hasLikelihood;
    	return likelihood != null;
    }


    /**
     * Add the state associated to the given index as the evidence.
     *
     * @param stateIndex the index of the state to be set as evidence.
     */
    public void addFinding(int stateIndex) {
    	this.addFinding(stateIndex, false);
    }
    
    /**
     * Add the state associated to the given index as the evidence. It replaces a likelihood or new probabilities that were
     * entered in this node and aren't propagated yet.
     *
     * @param stateIndex the index of the state to be set as evidence.
     * @param isNegative: if set to true, the evidence will have the meaning
     * "NOT in the state identified by index stateIndex"
     */
    public void addFinding(int stateIndex, boolean isNegative) {
//        float[] likelihood = new float[getStatesSize()];
//        likelihood[stateIndex] = 1;
//        setMarginalProbabilities(likelihood);
        if (hasLikelihood()) {
        	resetLikelihood(); // it waits for the next propagation, and would count there instead of this state (#3494)
        }
        evidence = stateIndex;
        vectorFinding = null;
        negativeFinding = isNegative;
        for (int i = 0; i < getStatesSize(); i++) {
        	// if not isNegative, set marginal to 1 if stateindex == i; 0 otherwise.
        	// if isNegative, set marginal to 0 if stateindex == i; 1 otherwise.
			setMarginalAt(i, ((i==stateIndex)?(isNegative?0:1):(isNegative?1:0)) );
		}
    }
    
    /**
     * @return whether no state was added to or removed from this node, or a node that its likelihood depends on, since the
     *         likelihood was entered. The count alone doesn't tell: one state can go and another come (#4705).
     */
    public boolean isLikelihoodForPresentStates() {
    	return likelihoodStates == null || Arrays.equals(likelihoodStates, countStateChanges());
    }

    private int[] countStateChanges() {
    	int[] changes = new int[1 + likelihoodParents.size()];
    	changes[0] = stateChanges;
    	for (int i = 0; i < likelihoodParents.size(); i++) {
    		INode parent = likelihoodParents.get(i);
    		changes[i + 1] = parent instanceof TreeVariable ? ((TreeVariable) parent).stateChanges : 0;
    	}
    	return changes;
    }

    /**
     * This is the same of {@link #addLikeliHood(float[], null)}
     * The new likelihood replaces the likelihood evidence entered before in this node, even if the
     * older one was already propagated (issue #921). With the Jeffrey rule extractor, the new target
     * is relative to the posterior without the evidence being replaced.
     * @param likelihood
     * @see #addLikeliHood(float[], List)
     */
    public void addLikeliHood(float likelihood[]) {
    	this.addLikeliHood(likelihood, null);
    }

    /**
     * Add likelihood to the variable.
     * The new likelihood replaces the likelihood evidence entered before in this node, even if the
     * older one was already propagated (issue #921). With the Jeffrey rule extractor, the new target
     * is relative to the posterior without the evidence being replaced.
     *
     * @param likelihood : the likelihood ratio.
     * @param dependencies : if the likelihood is a function of other variables, add
     * such variables to this list. A copy of the list will be stored in this {@link TreeVariable}. Hence,
     * you should access {@link #getLikelihoodParents()} to modify its content, or {@link #resetLikelihood()}
     * to clear its content.
     * @see #setLikelihoodParents(List)
     */
    public void addLikeliHood(float likelihood[], final List<INode> dependencies) {
    	this.likelihood = likelihood;
    	this.vectorFinding = null;
    	this.fittedVector = null;
    	this.negativeFinding = false;
    	if (dependencies != null) {
    		this.setLikelihoodParents(new ArrayList<INode>(dependencies));
    	} else {
    		this.setLikelihoodParents(new ArrayList<INode>());
    	}
    	if (hasLikelihood()) {
    		evidence = 0;
    	}
    	
//    	hasLikelihood = true;
//    	 Does it matter which state is set as evidence?
//    	 For now we are choosing the one with the highest probability.
//    	float largestProb = likelihood[0];
////    	float sumLikelihood = 0;
//    	evidence = 0;
//        for (int i = 0; i < getStatesSize(); i++) {
//            setMarginalAt(i, likelihood[i]);
//            if (likelihood[i] > largestProb) {
//            	largestProb = likelihood[i];
//            	evidence = i;
//            }
////            sumLikelihood += likelihood[i];
//        }
//        
////        for (int i = 0; i < getStatesSize(); i++) {
////            setMarginalAt(i, likelihood[i]/largestProb);
////            setMarginalAt(i, likelihood[i]/sumLikelihood);
////        }
        
    	likelihoodStates = countStateChanges();
    }

    /**
     *  Returns the clique associated to this variable.
     *
     *@return the clique associated to this variable.
     */
    public IRandomVariable getAssociatedClique() {
        return this.cliqueAssociado;
    }

    /**
     *  Associate this variable to the given clique.
     *
     *@param  clique the clique to associate to this variable.
     */
    public void setAssociatedClique(IRandomVariable clique) {
        this.cliqueAssociado = clique;
    }
	
    /**
     * Multiplies the evidence vector (the current marginal list, which holds the finding's
     * indicator or, on the likelihood fallback path, the likelihood vector) into a table of
     * the junction tree that contains this variable. It delegates to
     * {@link PotentialTable#updateEvidences(float[], int)}.
     * <p>
     * The table is the one of {@link #getAssociatedClique()}, except when that is a
     * {@link Separator} and the vector is not a 0/1 vector: then it is the table of a clique
     * that the separator connects (see {@link #getCliqueForEvidence()}).
     */
	protected void updateEvidences() {
		if (evidence != -1) {
			PotentialTable auxTab = (PotentialTable)getCliqueForEvidence().getProbabilityFunction();
			int index = auxTab.requireVariableIndex(this);
			// the following 2 lines were migrated to PotentialTable.updateEvidences
//			auxTab.computeFactors();
//			updateRecursive(auxTab, 0, 0, index, 0);			
			auxTab.updateEvidences(marginalList, index);
		}
	}

	/**
	 * Chooses the clique or separator whose table {@link #updateEvidences()} multiplies the
	 * evidence vector into.
	 * <p>
	 * Nodes are usually associated with their smallest separator, so that marginals are cheap
	 * to compute. Separators sit in the denominator of the Hugin invariant, so a vector λ
	 * multiplied into a separator acts as 1/λ in the next absorption. For a 0/1 vector this
	 * is harmless, because the division rule x/0 = 0 of the absorption turns it back into λ;
	 * for any other vector (a likelihood entered through the fallback of
	 * {@link JunctionTreeAlgorithm#DEFAULT_INFERENCE_ALGORITHM_LISTENER}, e.g. in influence
	 * diagrams) the posteriors would be wrong (issue #814). Such vectors therefore go into a
	 * clique that the separator connects, which also contains this variable.
	 *
	 * @return {@link #getAssociatedClique()}, or a clique connected by it if it is a separator
	 *         and the current marginal list holds a value other than 0 or 1.
	 * @see #updateEvidences()
	 */
	protected IRandomVariable getCliqueForEvidence() {
		IRandomVariable associated = getAssociatedClique();
		if (!(associated instanceof Separator) || isZeroOneVector(marginalList)) {
			// hard and negative findings keep their historical path (and its marginal cost)
			return associated;
		}
		Separator separator = (Separator) associated;
		// prefer the child side (clique2): it is a descendant of the separator, so it is
		// inside any subtree whose propagation covers the separator
		if (separator.getClique2() != null && separator.getClique2().getNodesList().contains(this)) {
			return separator.getClique2();
		}
		if (separator.getClique1() != null && separator.getClique1().getNodesList().contains(this)) {
			return separator.getClique1();
		}
		Debug.println(getClass(), "No clique connected by " + separator + " contains " + this
				+ "; entering the evidence vector into the separator.");
		return associated;
	}

	/**
	 * @param vector : a vector of evidence values; may be null.
	 * @return true if every value is exactly 0 or 1 (or the vector is null).
	 */
	private static boolean isZeroOneVector(float[] vector) {
		if (vector == null) {
			return true;
		}
		for (float value : vector) {
			if (value != 0f && value != 1f) {
				return false;
			}
		}
		return true;
	}
	
	// the following method was migrated to PotentialTable
//	private void updateRecursive(PotentialTable tab, int c, int linear, int index, int state) {
//    	if (c >= tab.variableList.size()) {
//    		tab.dataPT.data[linear] *= marginalList[state];
//    		return;    		    		
//    	}
//    	
//    	if (index == c) {
//    		for (int i = tab.variableList.get(c).getStatesSize() - 1; i >= 0; i--) {    		    		
//	    		updateRecursive(tab, c+1, linear + i*tab.factorsPT[c] , index, i);
//    		}
//    	} else {
//	    	for (int i = tab.variableList.get(c).getStatesSize() - 1; i >= 0; i--) {    		    		
//	    		updateRecursive(tab, c+1, linear + i*tab.factorsPT[c] , index, state);
//    		}
//    	}
//    }

	/**
	 * @return the likelihood of a likelihood evidence
	 */
	public float[] getLikelihood() {
		return likelihood;
	}

//	/**
//	 * This is the same of {@link #addLikeliHood(float[])}
//	 * @param likelihood the likelihood to set
//	 */
//	public void setLikelihood(float[] likelihood) {
//		this.addLikeliHood(likelihood);
//	}

	/**
	 * This list is related to {@link #getLikelihood()}. If the likelihood
	 * is conditional (i.e. if it depends to a state of other variables),
	 * then this list must store such variables, in the order compatible
	 * with {@link #getLikelihood()}.
	 * @see JunctionTreeAlgorithm#addVirtualNode(List)
	 * @see JeffreyRuleLikelihoodExtractor
	 * @see  #addLikeliHood(float[], List)
	 * @return the likelihoodParents
	 */
	public List<INode> getLikelihoodParents() {
		return likelihoodParents;
	}

	/**
	 * This list is related to {@link #getLikelihood()}. If the likelihood
	 * is conditional (i.e. if it depends to a state of other variables),
	 * then this list must store such variables, in the order compatible
	 * with {@link #getLikelihood()}.
	 * @see JunctionTreeAlgorithm#addVirtualNode(List)
	 * @see JeffreyRuleLikelihoodExtractor
	 *  @see  #addLikeliHood(float[], List)
	 * @param likelihoodParents the likelihoodParents to set. Setting this to null will call {@link List#clear()}
	 */
	protected void setLikelihoodParents(List<INode> likelihoodParents) {
		if (likelihoodParents != null) {
			this.likelihoodParents = likelihoodParents;
		} else {
			// this is trying to set to null
			if (this.likelihoodParents != null) {
				this.likelihoodParents.clear();
			} else {
				this.likelihoodParents = new ArrayList<INode>();
			} 
		}
		
	}
	
}