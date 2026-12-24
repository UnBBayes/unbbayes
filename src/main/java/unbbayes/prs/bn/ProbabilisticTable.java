package unbbayes.prs.bn;

import java.util.ResourceBundle;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionNode;
import unbbayes.util.FloatCollection;

/**
 * Probabilistic Potential Table
 * @author Michael
 */
public class ProbabilisticTable extends PotentialTable implements java.io.Serializable {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
	/** Load resource file from this package */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.prs.bn.resources.BnResources.class.getName());
  	
  	/**
  	 * The two reusable temporary clones of one thread, and which of them
  	 * {@link ProbabilisticTable#getTemporaryClone()} returns next.
  	 * <br/><br/>
  	 * They used to be two static singletons shared by every thread, so two propagations
  	 * running at the same time (even on different networks) overwrote each other's
  	 * temporaries and returned wrong marginals or threw exceptions (#816). Keeping one
  	 * pair per thread gives every propagation its own pair while keeping the
  	 * allocation-free reuse that made the singletons fast: a propagation runs on one
  	 * thread, and on that thread the pair behaves exactly as the static pair did.
  	 */
  	private static final class TemporaryClonePair {
  		/** Returned when {@link #isFirstNext} is true. Lazily created. */
  		private PotentialTable first;
  		/** Returned when {@link #isFirstNext} is false. Lazily created. */
  		private PotentialTable second;
  		/**
  		 * Two consecutive calls must return different objects, because
  		 * {@link JunctionTree#absorb(Clique, Clique)} holds two temporary clones at once.
  		 */
  		private boolean isFirstNext = true;
  	}
  	
  	/** One {@link TemporaryClonePair} per thread (#816). */
  	private static final ThreadLocal<TemporaryClonePair> temporaryClonePairs = new ThreadLocal<TemporaryClonePair>() {
  		protected TemporaryClonePair initialValue() {
  			return new TemporaryClonePair();
  		}
  	};
  	
  	/**
  	 * True only on the reusable instances kept in {@link #temporaryClonePairs}, so that
  	 * {@link #releaseTemporaryClone(PotentialTable)} recognises them from any thread
  	 * without looking them up. Transient: a deserialized copy is an ordinary table.
  	 */
  	private transient boolean isReusableTemporaryClone = false;

	private static boolean isToUseSingletonInstanceAsTemporaryClone = true;

	public ProbabilisticTable() {
	}

	/**
	 *  Remove variable from table. This method can also be used for general marginalization.
	 *
	 *@param  variavel : variable to be removed from table.
	 */
	public void removeVariable(unbbayes.prs.INode variavel) {
		computeFactors();
		int index = variableList.indexOf(variavel);
		if (variavel.getType() == Node.DECISION_NODE_TYPE) {
			DecisionNode decision = (DecisionNode) variavel;
			int statesSize = keepOpenOptions(decision, index);
			if (decision.isMade()) {
				finding(variableList.size()-1, index, new int[variableList.size()], decision.getChoice());
			} else {
//				sum(variaveis.size()-1, index, 0, 0);
				sum(index);
				for (int i = dataPT.size-1; i >= 0; i--) {
					dataPT.data[i] = dataPT.data[i] / statesSize;
				}
			}
		} else {
//		  sum(variaveis.size()-1, index, 0, 0);
		  sum(index);
		}
		notifyModification();
		variableList.remove(index);
	}

	/**
	 * Sets the cells of the options that are ruled out to 0, so that a sum has only the others (#3675).
	 * @param index the place of the decision in this table
	 * @return by how many options to divide the sum
	 */
	private int keepOpenOptions(DecisionNode decision, int index) {
		int count = decision.countOpenOptions();
		if (count < decision.getStatesSize() && !decision.isMade()) {
			for (int i = 0; i < dataPT.size; i++) {
				if (!decision.isOpen(getMultidimensionalCoord(i)[index])) {
					dataPT.data[i] = 0;
				}
			}
		}
		return Math.max(1, count);
	}

	/**
	 * Remove the variable of the table. 
	 * 
	 * Note: 
	 * Substitute the previous method removeVariable(Node variable)
	 *
	 * @param variable  Variable to be removed
	 * @param normalize True if is to normalize the cpt after the node remotion
	 */	
	public void removeVariable(unbbayes.prs.INode variable, boolean normalize){
		int index = variableList.indexOf(variable);
		if (index < 0) {
			// variable not found. Ignore it.
			return;
		}
		computeFactors();
		
		if (variable.getType() == Node.DECISION_NODE_TYPE) {
			DecisionNode decision = (DecisionNode) variable;
			int statesSize = keepOpenOptions(decision, index);
			if (decision.isMade()) {
				finding(variableList.size()-1, index, new int[variableList.size()], decision.getChoice());
			} else {
				sum(index);
				if(normalize){
					for (int i = dataPT.size-1; i >= 0; i--) {
						dataPT.data[i] = dataPT.data[i] / statesSize;
					}
				}
			}
		} else if (variableList.size() <= 1) {
			// we are removing the only probabilistic node in this potential table, so we need neither to sum-out nor to normalize.
			dataPT.size = 0;
		} else {
			sum(index);
			if(normalize){
				int statesSize = variable.getStatesSize();
				for (int i = dataPT.size-1; i >= 0; i--) {
					dataPT.data[i] = dataPT.data[i] / statesSize;
				}
			}
		}
		notifyModification();
		variableList.remove(index);
		
		if (variableList.size() == 1
				&& dataPT.size <= 0) {
			// force table size to be equal to num states of owner
			int ownerStatesSize = variableList.get(0).getStatesSize();
			dataPT.ensureCapacity(ownerStatesSize);
			dataPT.size = ownerStatesSize;
		}
	}
	
	/**
	 *  Check the consistency of the property of this table.
	 *
	 * @throws Exception if table sums up to 100% for the states
	 *				   given parent's states.
	 */
	public void verifyConsistency() throws Exception {
		Node currentNode = variableList.get(0);
		int numerOfLinesInCPT = currentNode.getStatesSize();

		/* Check if the node represents a numeric attribute */
		if (numerOfLinesInCPT == 0) {
			/* 
			 * The node represents a numeric attribute which has no potential
			 * table. Just Return.
			 */
			return;
		}
		
		int numberOfColumnsInCPT = 1;
		int numberOfVariables = variableList.size();
		for (int k = 1; k < numberOfVariables; k++) {
			currentNode = variableList.get(k);
			numberOfColumnsInCPT *= currentNode.getStatesSize();
		}

		float sum;
		for (int j = 0; j < numberOfColumnsInCPT; j++) {
			sum = 0f;
			for (int i = 0; i < numerOfLinesInCPT; i++) {
				sum += dataPT.data[j * numerOfLinesInCPT + i] * 100;
			}
			if (Math.abs(sum - 100.0) > 0.01) {
				throw new Exception(resource.getString("variableTableName") + variableList.get(0) + resource.getString("inconsistencyName") + sum + "%\n");
			}
		}
	}
	

	/**
	 * Returns a new instance of a ProbabilisticTable. Implements the abstract method from PotentialTable.
	 * @return a new instance of a ProbabilisticTable.
	 */
	public PotentialTable newInstance() {
		return new ProbabilisticTable();
	}
	
	/**
	 * CAUTION: this method is over fit to {@link unbbayes.prs.bn.JunctionTree#absorb(Clique, Clique)}
	 * in order to reduce the amount of garbage.
	 * Returns a copy of the data from the table,
	 * but some optimizations may be performed by implementations (subclasses), assuming that
	 * the copy will only be alive temporary.
	 * @return A copy of the data from the table.
	 * CAUTION: by default ({@link #isToUseSingletonInstanceAsTemporaryClone()} is true), it
	 * returns one of two reusable instances that belong to the calling thread, alternately, and
	 * overwrites it at each call: the result is only valid until the next-but-one call on the
	 * same thread. Different threads get different instances, so propagations on different
	 * networks may run at the same time (#816); one table or one network still must not be
	 * used by two threads at once.
	 * @see unbbayes.prs.bn.PotentialTable#getTemporaryClone()
	 * @see #releaseTemporaryClone(PotentialTable)
	 * @see unbbayes.prs.bn.JunctionTree#absorb(Clique, Clique)
	 */
	public PotentialTable getTemporaryClone() {
		if (isToUseSingletonInstanceAsTemporaryClone) {
			// reuse one of the two temporary clones of the current thread (#816):
			// no allocation, and no sharing with propagations running on other threads.
			TemporaryClonePair pair = temporaryClonePairs.get();
			PotentialTable auxTab;
			// 2 consecutive calls do not return the same object, because
			// JunctionTree#absorb(Clique, Clique) holds two temporary clones at once
			if (pair.isFirstNext) {
				if (pair.first == null) {
					pair.first = newReusableTemporaryClone();
				}
				auxTab = pair.first;
			} else {
				if (pair.second == null) {
					pair.second = newReusableTemporaryClone();
				}
				auxTab = pair.second;
			}
			// swap at each call
			pair.isFirstNext = !pair.isFirstNext;
			
			// TODO check which is faster - just do clear + addAll or to use set(index,value) if size is OK
			auxTab.variableList.clear();
			auxTab.variableList.addAll(variableList);
			
			// perform fast  copy of content
			auxTab.dataPT.size = dataPT.size;
			if (auxTab.dataPT.data.length < dataPT.size) {
				// guarantee the size matches
				auxTab.dataPT.data = new float[dataPT.size];
			}
			System.arraycopy(dataPT.data, 0, auxTab.dataPT.data, 0, dataPT.size);
			
			// also copy factors (which is used to calculate indexes when summing out variables)
			if (factorsPT != null) {
				if (auxTab.factorsPT == null || auxTab.factorsPT.length < factorsPT.length) {
					// guarantee the size matches
					auxTab.factorsPT = new int[factorsPT.length];
				}
				System.arraycopy(factorsPT, 0, auxTab.factorsPT, 0, factorsPT.length);
			}
			
			// indicate that the singleton table was modified.
			auxTab.notifyModification();
			
			auxTab.setSumOperation(this.getSumOperation());
			
			
			return auxTab;
		} else {
			// TODO return from some kind of object pool
			return (PotentialTable) this.clone();
		}
	}

	/**
	 * Creates one of the reusable instances returned by {@link #getTemporaryClone()}
	 * and marks it, so that {@link #releaseTemporaryClone(PotentialTable)} recognises it.
	 * @return a new instance of this table's class ({@link #newInstance()}).
	 */
	private PotentialTable newReusableTemporaryClone() {
		PotentialTable instance = newInstance();
		if (instance instanceof ProbabilisticTable) {
			((ProbabilisticTable) instance).isReusableTemporaryClone = true;
		}
		return instance;
	}
	
	/**
	 * @param table : a table, possibly null.
	 * @return true if the table is one of the reusable instances returned by
	 * {@link #getTemporaryClone()} on any thread.
	 */
	private static boolean isReusableTemporaryClone(PotentialTable table) {
		if (table instanceof ProbabilisticTable && ((ProbabilisticTable) table).isReusableTemporaryClone) {
			return true;
		}
		// a subclass whose newInstance() is not a ProbabilisticTable cannot carry the mark:
		// compare with the current thread's pair (the usual case: released where it was taken)
		TemporaryClonePair pair = temporaryClonePairs.get();
		return table != null && (table == pair.first || table == pair.second);
	}

	/* (non-Javadoc)
	 * @see java.lang.Object#toString()
	 */
	public String toString() {
		return variableList+"@"+ super.toString();
	}

	/**
	 * This method just calls {@link #removeVariable(INode, boolean)},
	 * and then reallocates {@link FloatCollection#size} of space for {@link FloatCollection#data},
	 * because {@link #removeVariable(INode, boolean)} only changes the value of {@link FloatCollection#size}
	 * without reallocating.
	 * After that, this method expects the garbage collector to actually free the memory.
	 * @see unbbayes.prs.bn.PotentialTable#purgeVariable(unbbayes.prs.INode, boolean)
	 */
	public void purgeVariable(INode variable, boolean normalize) {
		this.removeVariable(variable, normalize);
		// reallocate with length = dataPT.size
		float[] aux = dataPT.data;
		dataPT.data = new float[dataPT.size];
		System.arraycopy(aux, 0, dataPT.data, 0, dataPT.size);
	}

	/**
	 * Drops the references that a temporary clone returned by {@link #getTemporaryClone()}
	 * holds to the variables (nodes) and to the sum operation of the table it was copied from.
	 * Call it when the temporary clone is no longer used.
	 * <br/><br/>
	 * By default the temporary clones are two reusable instances per thread
	 * (see {@link #isToUseSingletonInstanceAsTemporaryClone()}). Each one keeps the
	 * variable list of the last table copied into it, and a node keeps its network, so
	 * after a propagation the last compiled network (and, through the GUI objects the
	 * network references, its closed window) could never be garbage collected (#53).
	 * A thread that lives long (a pool thread, the GUI thread) keeps its pair alive,
	 * so the same applies to it.
	 * <br/><br/>
	 * If the given table is not one of the reusable instances (e.g. it is an ordinary clone
	 * because singletons are disabled, or it was created by another
	 * {@link PotentialTable} implementation), it is left untouched.
	 * The table can still be obtained again with {@link #getTemporaryClone()},
	 * which fills the variable list and the sum operation again.
	 * @param temporaryClone : an object returned by {@link #getTemporaryClone()}. Null is ignored.
	 * @see JunctionTree#absorb(Clique, Clique)
	 */
	public static void releaseTemporaryClone(PotentialTable temporaryClone) {
		if (!isReusableTemporaryClone(temporaryClone)) {
			return;
		}
		temporaryClone.variableList.clear();
		// a sum operation can be an inner object of the original table (which holds its variables)
		temporaryClone.setSumOperation(DEFAULT_MARGINALIZATION_OP);
	}

	/**
	 * If true, {@link #getTemporaryClone()} will return reusable instances
	 * (two per thread) instead of new clones.
	 * This is true by default.
	 * @return the isToUseSingletonInstanceAsTemporaryClone
	 * @deprecated the reusable instances are no longer shared between threads (#816), so
	 * switching them off is no longer needed to run propagations concurrently. The switch
	 * still works (false makes {@link #getTemporaryClone()} return ordinary clones).
	 */
	@Deprecated
	public static boolean isToUseSingletonInstanceAsTemporaryClone() {
		return isToUseSingletonInstanceAsTemporaryClone;
	}

	/**
	 * If true, {@link #getTemporaryClone()} will return reusable instances
	 * (two per thread) instead of new clones.
	 * This is true by default.
	 * @param isToUseSingletonInstanceAsTemporaryClone the isToUseSingletonInstanceAsTemporaryClone to set
	 * @deprecated the reusable instances are no longer shared between threads (#816), so
	 * switching them off is no longer needed to run propagations concurrently. The switch
	 * still works (false makes {@link #getTemporaryClone()} return ordinary clones, which
	 * costs about 20% more time in propagation because of the allocations).
	 */
	@Deprecated
	public static void setToUseSingletonInstanceAsTemporaryClone(
			boolean isToUseSingletonInstanceAsTemporaryClone) {
		ProbabilisticTable.isToUseSingletonInstanceAsTemporaryClone = isToUseSingletonInstanceAsTemporaryClone;
	}
	
	
}