package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
import unbbayes.prs.bn.numeric.OptionWeights;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
 * This class represents a junction tree for Bayes Nets.
 *@author     Michael
 *@author     Rommel
 */
public class JunctionTree implements java.io.Serializable, IJunctionTree {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;
	
	
	private boolean initialized = false;

	/**
	 * The probability of the evidence, as {@link #totalMantissa} times 2 to the power of {@link #totalExponent}: the
	 * product of the normalising factors of all cliques. One float ran out of range with many findings and then gave a
	 * value that was far too large (#2916). Zero until the first propagation.
	 */
	private double totalMantissa;
	private long totalExponent;

	/**
	 * The same product in one float, or NaN once it left a float's normal range or a table was rescaled. {@link #getN()}
	 * returns it while it is usable, so that ordinary results keep the digits they had before #2916.
	 */
	private float floatTotal;

	/** True if a clique became all zeros and a float cannot tell whether the evidence is impossible or only too improbable. */
	private boolean totalUnknown;

	/**
	 * While messages are multiplied into a clique table, its largest cell stays below 2 to the power of this number, so
	 * that many findings around one clique do not overflow it (#2916). A float ends at 2 to the power of 128; the rest is
	 * room for the sum of the table. It is high on purpose: scaling down pushes the smallest cells towards 0, so it is
	 * only done when the next message could overflow the table, and not for tables whose cells become small.
	 */
	private static final int LARGEST_EXPONENT = 100;

	/** What a scaled table's largest cell becomes, as a power of 2, unless the next message needs more room. */
	private static final int RESCALED_EXPONENT = 60;

	/** A clique's cells are compared with {@link #SMALLEST_SAFE_CELL} after each group of this many messages, to save time. */
	private static final int MESSAGES_PER_CHECK = 4;

	/** A cell below this is close enough to the end of a float's range that the next messages may turn it into 0. */
	private static final float SMALLEST_SAFE_CELL = 1e-20f;

	/**
	 * Lost digits only matter below this total, as a logarithm: ln(1e-20). A cell loses digits below 1.2e-38. So all lost
	 * cells of a table with ten million cells hold less than 1.2e-31 of the probability, before the findings that come
	 * later. The findings can make that at most 1 / (their total) times larger: below 2e-11 of the answer at this limit,
	 * and a float has 7 digits (#2923). So a state that is possible can still read 0, but only if its probability is below
	 * about 1e-11.
	 */
	private static final double LOG_SAFE_TOTAL = Math.log(1e-20);

	/** True if a cell that isn't 0 became 0, or too small for all digits of a float, since the compiled tables. */
	private boolean lostDigits;

	/** The same, but already in the compiled tables. */
	private boolean compiledLostDigits;

	/** See {@link #setLogTables(Map)}; null if no table has them. */
	private Map<Node, double[]> logTables;

	/** True if the compiled tables were replaced by ones that have findings in them, so the nodes' tables don't give them. */
	private boolean compiledWithFindings;

	/** True if something else than the network's own propagation changed the tables, such as a message of an MSBN. */
	private boolean changedOutside;

	/** True while the network itself propagates; see {@link #changedOutside}. */
	private boolean networkPropagates;

	/** True if the tables are the ones that {@link LogPropagation} wrote after the last propagation. */
	private boolean repeated;

	/** The logarithm of the total of all propagations since the compiled tables were put back. */
	private double logSinceCompiled;

	/** The largest total that lost cells can be compared with: {@link #logSinceCompiled}, less what tables were scaled down. */
	private double logForLimit;

	/** {@link #hasLostCombination} asks about no more than this, as each one takes a propagation. */
	private static final int MOST_COMBINATIONS_ASKED = 1000;

	/** What {@link #logOfLargeValues} gave after the last propagation that had lost digits. */
	private double logOfLargeValues;

	/** {@link #logForLimit} when the compiled tables were stored. */
	private double logForLimitAtCopy;

	/** By how many powers of two {@link #makeRoom} scaled tables down in this propagation. */
	private long scaledDown;

	
	private List<Clique> cliques;

	/**
	 *  List of Associated separatorsMap.
	 */
	private Collection<Separator> separators = new ArrayList<Separator>();
	private Map<Clique, Set<Separator>> separatorsMap = new HashMap<Clique, Set<Separator>>();


	private boolean isUsingSafeOrdering = true;

	/** If true, {@link #absorb(Clique, Clique)} will use singleton temporary lists in order to reduce garbage */
	private static boolean isToUseSingletonListsInAbsorb = true;
	
	/** 
	 * The temporary list reused by {@link #absorb(Clique, Clique)} when {@link #isToUseSingletonListsInAbsorb()} == true.
	 * It belongs to this tree: it used to be one static list shared by every tree, so two
	 * propagations running at the same time on different networks overwrote each other's
	 * list (#816). A tree is propagated by one thread at a time, so a per-tree list is safe
	 * and costs nothing.
	 * It is cleared at the end of {@link #absorb(Clique, Clique)}, so that it does not keep nodes (and their network) alive (#53).
	 * Transient and lazily created, so a deserialized tree gets a new one.
	 */
	private transient List<Node> reusableListForAbsorb = null;

//	/**
//	 * Pre-calculated coordinates for optimizing the method absorb
//	 */
//	private int coordSep[][][];

	/**
	 * Default constructor for junction tree. It initializes the list {@link #getCliques()}.
	 */
	public JunctionTree() {
//		separatorsMap = new ArrayList<Separator>();
		cliques = new ArrayList<Clique>();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getN()
	 */
	public float getN() {
		return ownN();
	}

	/** The total of this class, also when a subclass overrides {@link #getN()}. */
	private float ownN() {
		if (totalUnknown) {
			return 0f;	// as before #2916: a clique became all zeros
		}
		if (floatTotal >= Float.MIN_NORMAL) {
			return floatTotal;
		}
		// the exponent is limited only to fit an int; far outside of the range of a double, the result is 0 or infinity
		return (float) Math.scalb(totalMantissa, (int) Math.max(-5000, Math.min(5000, totalExponent)));
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getLogN()
	 */
	public double getLogN() {
		float n = getN();
		if (n != ownN() && !(Float.isNaN(n) && Float.isNaN(ownN()))) {
			// a subclass has a total of its own, such as the max-product tree of the LPE plug-in
			return Math.log(n);
		}
		if (totalUnknown) {
			return Double.NaN;
		}
		return Math.log(totalMantissa) + totalExponent * Math.log(2);
	}
	
	/**
	 * Caution: {@link Separator#setInternalIdentificator(int)} must be set
	 * to a value before calling this method.
	 * This method does not update {@link Clique#getParent()} and {@link Clique#getChildren()}.
	 * @see unbbayes.prs.bn.IJunctionTree#addSeparator(unbbayes.prs.bn.Separator)
	 */
	public void addSeparator(Separator sep) {
		separators.add(sep);
		Set<Separator> seps = separatorsMap.get(sep.getClique1());
		if (seps == null) {
			seps = new HashSet<Separator>();
			seps.add(sep);
			separatorsMap.put(sep.getClique1(), seps);
		} else {
			seps.add(sep);
		}
		seps = separatorsMap.get(sep.getClique2());
		if (seps == null) {
			seps = new HashSet<Separator>();
			seps.add(sep);
			separatorsMap.put(sep.getClique2(), seps);
		} else {
			seps.add(sep);
		}
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#removeSeparator(unbbayes.prs.bn.Separator)
	 */
	public void removeSeparator(Separator sep) {
		if (sep != null) {
			Set<Separator> seps = separatorsMap.get(sep.getClique1());
			if (seps != null) {
				seps.remove(sep);
				// if the list became empty, delete the key too
				if (seps.isEmpty()) {
					separatorsMap.remove(sep.getClique1());
				}
			}
			seps = separatorsMap.get(sep.getClique2());
			if (seps != null) {
				seps.remove(sep);
				// if the list became empty, delete the key too
				if (seps.isEmpty()) {
					separatorsMap.remove(sep.getClique2());
				}
			}
		}
		separators.remove(sep);
	}
	

//	/**
//	 * (non-Javadoc)
//	 * @see unbbayes.prs.bn.IJunctionTree#getSeparatorsSize()
//	 */
//	public int getSeparatorsSize() {
//		return separatorsMap.size();
//	}
//
//	/*
//	 * (non-Javadoc)
//	 * @see unbbayes.prs.bn.IJunctionTree#getSeparatorAt(int)
//	 */
//	public Separator getSeparatorAt(int index) {
//		return separatorsMap.get(index);
//	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getCliques()
	 */
	public List<Clique> getCliques() {
		return cliques;
	}
	

	/**
	 * This method propagates the evidence of all cliques
	 * accessible from the 1st clique at {@link #getCliques()}
	 * (which is supposedly the root clique of the junction tree).
	 * In the current implementation, the root clique is connected
	 * to all disconnected sub-cliques through empty separators, therefore,
	 * calling this method will automatically consider
	 * all disconnected sub-trees as well.
	 * @see unbbayes.prs.bn.IJunctionTree#consistency()
	 * @see #consistency(Clique)
	 */
	public void consistency() throws Exception {
		this.consistency(cliques.get(0),true);	// 2nd arg == true -> assume there are evidences in any clique - so call recursive even when separator is empty
	}
	
	/**
	 * This is basically the same of {@link #consistency()}, but
	 * it is customized for {@link #initBeliefs()}, so that underflow is avoided.
	 * @throws Exception
	 */
	protected void initConsistency() throws Exception {
		Clique rootClique = cliques.get(0);
		resetTotal();
		collectEvidence(rootClique,true, true);
		distributeEvidences(rootClique, true);
	}
	
	/**
	 * Basically, this method propagates evidences by calling
	 * {@link #coleteEvidencia(Clique)} and {@link #distributeEvidences(Clique)},
	 * passing as their arguments the clique specified in the argument.
	 * @param rootClique this clique will be considered as the root node
	 * of the junction tree during this propagation, and evidences will
	 * only be propagated across this node and descendants.
	 * This is useful in order to force the propagation to be limited
	 * to a subtree of the junction tree, specially if such subtree is supposedly
	 * disconnected from other portions, and no other evidence is expected in other
	 * cliques disconnected from the current clique.
	 * If null, then the 1st clique in {@link #getCliques()} will be used.
	 * 
	 * @param isToContinueOnEmptySep : if false, propagation will not recursively
	 * guarantee global consistency to subtrees connected with empty separators.
	 * If evidences are expected to be across several cliques, set this to true,
	 * otherwise, if evidences are expected to be present only at the subtree
	 * of rootClique, then set this as false.
	 * @throws Exception
	 * @see unbbayes.prs.bn.IJunctionTree#consistency()
	 * @see {@link #consistency()}
	 * @see #distributeEvidences(Clique)
	 * @see #collectEvidence(Clique, boolean, boolean)
	 */
	public void consistency(Clique rootClique, boolean isToContinueOnEmptySep) throws Exception {
		if (!networkPropagates) {
			changedOutside = true;
			repeated = false;
			for (Clique clique : cliques) {
				clique.smallestCell = 0;
			}
		}
		if (rootClique == null) {
			rootClique = cliques.get(0);
		}
		propagate(rootClique, isToContinueOnEmptySep);
	}

	/** One pass to the root and back, after the findings were entered. */
	protected void propagate(Clique rootClique, boolean isToContinueOnEmptySep) throws Exception {
		resetTotal();
		collectEvidence(rootClique, isToContinueOnEmptySep);
		distributeEvidences(rootClique, isToContinueOnEmptySep);
	}

	/** Normalizes a clique during a propagation. */
	protected float normalize(Clique clique) throws Exception {
		return clique.normalize();
	}

	/** Puts back what a table had before a propagation, to do another one. */
	protected void putBack(IRandomVariable place, float[] cells) {
		System.arraycopy(cells, 0, ((PotentialTable) place.getProbabilityFunction()).getValues(), 0, cells.length);
		if (place instanceof Clique) {
			((Clique) place).smallestCell = 0;	// not known any more
		}
	}
	

	/**
	 * Simply delegates to {@link #collectEvidence(Clique, boolean)} passing true in its second argument
	 * @param clique
	 * @throws Exception
	 * @deprecated use {@link #collectEvidence(Clique, boolean)} instead
	 */
	@Deprecated
	protected void coleteEvidencia(Clique clique) throws Exception {
		this.collectEvidence(clique, true);
	}
	
	/**
	 * Delegates to {@link #collectEvidence(Clique, boolean, boolean)} setting the last argument to false.
	 */
	protected void collectEvidence(Clique clique, boolean isToContinueOnEmptySep) throws Exception {
		this.collectEvidence(clique, isToContinueOnEmptySep, false);
	}
	/**
	 * Processes the collection of evidences.
	 * It absorbs child cliques.
	 *@param  clique  clique.
	 *@param isToContinueOnEmptySep: if false, will stop propagation if empty separator is found.
	 *@param isInitialization: if true, will attempt to run optimizations for the context of {@link #initBeliefs()}.
	 */
	private void collectEvidence(Clique clique, boolean isToContinueOnEmptySep, boolean isInitialization) throws Exception {
		boolean hadTinyCell = false;	// whether a cell of this clique came close to the end of a float's range
		int messages = 0;	// absorbed so far
		// one message alone cannot overflow the table: a cell is not above the separator value it is divided by
		boolean mayOverflow = !isInitialization && clique.getChildren().size() > 1;
		int largestExponent = 0;	// no cell is above 2 to this power: a table starts as probabilities
		for (Clique auxClique : clique.getChildren()) {
			if (isToContinueOnEmptySep) {
				// call recursive regardless of separator
				this.collectEvidence(auxClique,isToContinueOnEmptySep, isInitialization);
				if (mayOverflow) {
					largestExponent = makeRoom(clique, getSeparator(clique, auxClique), largestExponent);
				}
				absorb(clique, auxClique);
				if (isInitialization) {
					// not normalizing now may cause underflow if there are plenty of child cliques during initBelief
					normalizeInitial(clique);
				} else if (++messages % MESSAGES_PER_CHECK == 0) {
					hadTinyCell = hadTinyCell || !holdsProbabilities() && hasTinyCell(clique);
				}
			} else {
				// call recursive only if separator can propagate evidence (non-empty and more than 1 state)
				Separator sep = getSeparator(clique, auxClique); 
				if (sep.getProbabilityFunction().tableSize() > 1) {
					this.collectEvidence(auxClique,isToContinueOnEmptySep, isInitialization);
					if (mayOverflow) {
						largestExponent = makeRoom(clique, sep, largestExponent);
					}
					absorb(clique, auxClique);
					if (isInitialization) {
						// not normalizing now may cause underflow if there are plenty of child cliques during initBelief
						normalizeInitial(clique);
					} else if (++messages % MESSAGES_PER_CHECK == 0) {
						hadTinyCell = hadTinyCell || !holdsProbabilities() && hasTinyCell(clique);
					}
				}
			}
		}

		if (!isInitialization) {
			if (mayOverflow) {
				checkDivision(clique, largestExponent);
			}
			float factor = normalize(clique);
			if (factor > 1) {
				clique.smallestCell /= factor;	// else the cells only became larger
			}
			if (factor == 0 && (hadTinyCell || lostDigits) && totalMantissa != 0) {
				// the cells may have been possible, and only too small for a float
				totalUnknown = true;
			} else if (Float.isNaN(factor) || Float.isInfinite(factor)) {
				totalUnknown = true;	// the table overflowed all the same: its numbers mean nothing
			} else if (!(factor == 0 && totalUnknown)) {
				// (a clique above one that became all zeros is all zeros too, which says nothing new)
				multiplyTotal(factor);
			}
		} else if (clique.getChildren().isEmpty()) {
			// leaf cliques may not have been normalized in initialization
			normalizeInitial(clique);
		}
	}

	/**
	 * True if the tables of this tree are probabilities, so that a total of 0 says something about the findings. The trees
	 * of plug-ins that change the propagation don't count: those of the LPE plug-in keep only the largest products, and
	 * MarkovEngine keeps amounts of money in them, where 0 is an ordinary value (#2923).
	 */
	private boolean holdsProbabilities() {
		return getClass() == JunctionTree.class || this instanceof unbbayes.prs.id.JunctionTreeID;
	}

	/**
	 * After a propagation: true if the total is 0. The findings can't all be true then, or a product of small numbers
	 * became 0; {@link EvidenceSupport} tells which (#2923). A tree of a plug-in that keeps something else than sums can
	 * answer for its own tables (#4239).
	 */
	protected boolean isEvidenceImpossible() {
		return holdsProbabilities() && totalMantissa == 0 && !totalUnknown;
	}

	/** After a propagation: true if a table became all zeros or infinite only because floats end there (#2923). */
	protected boolean isEvidenceTooImprobable() {
		return holdsProbabilities() && (totalUnknown || Double.isNaN(totalMantissa));
	}

	/**
	 * To call by the network before it enters its findings: says that the next propagation is its own.
	 */
	void startPropagation() {
		networkPropagates = true;
	}

	/** To call by the network before it multiplies the vector of a finding into a table. */
	void checkFinding(IRandomVariable place, float[] vector) {
		if (lostDigits || !holdsProbabilities()) {
			return;
		}
		PotentialTable table = (PotentialTable) place.getProbabilityFunction();
		if (place instanceof Clique) {
			((Clique) place).smallestCell = 0;	// not known any more
		}
		float smallest = 1;
		for (float value : vector) {
			if (value > 0 && value < smallest) {
				smallest = value;
			}
		}
		lostDigits = smallest < 1 && smallestCell(table) * smallest < Float.MIN_NORMAL;
	}

	/**
	 * Gives the exact logarithms of tables with numbers that are too small for a float, such as the density of a value far
	 * out in a tail (#2803). They are used when a propagation is repeated with logarithms: its total is then right however
	 * small it is. Call it after the network is compiled and before the propagation. The node's own table has the
	 * same numbers, as far as a float can hold them.
	 * @param logTables : for each such node, the natural logarithm of each cell of its table. They aren't copied.
	 */
	public void setLogTables(Map<Node, double[]> logTables) {
		this.logTables = logTables == null || logTables.isEmpty() ? null : logTables;
	}

	/**
	 * To call by the network after its propagation. If cells lost digits, and the total is so small that they can matter,
	 * this repeats the propagation with logarithms in double ({@link LogPropagation}), from the compiled tables. So the
	 * tables, the marginals and the total are right also when many findings contradict each other (#2923).
	 * <p>
	 * It doesn't do so in an influence diagram, whose utilities go through the tree too, nor if the tables were changed by
	 * something else than findings. The total is then unknown, and {@link JunctionTreeAlgorithm#checkEvidence} says so.
	 * @param network : the network of this tree.
	 * @param failed : true if the propagation ended with an exception.
	 * @return false if there is no answer because the propagation failed.
	 */
	boolean finishPropagation(SingleEntityNetwork network, boolean failed) {
		networkPropagates = false;
		repeated = false;
		if (!holdsProbabilities()) {
			return !failed;
		}
		double before = logSinceCompiled;
		double log = failed || totalUnknown ? Double.NaN : Math.log(totalMantissa) + totalExponent * Math.log(2);
		logSinceCompiled += log;
		logForLimit += log - scaledDown * Math.log(2);
		boolean fromNodes = compiledLostDigits || logTables != null;
		if (!(lostDigits || fromNodes || totalUnknown || failed)) {
			return !failed;
		}
		logOfLargeValues = logOfLargeValues(network);
		if (logForLimit - logOfLargeValues >= LOG_SAFE_TOTAL) {
			if (network.isID() && hasLostCombination(network)) {
				totalUnknown = true;
				logForLimit = Double.NaN;
			}
			return !failed;
		}
		double all = Double.NaN;
		if (getClass() == JunctionTree.class && !network.isID() && !changedOutside
				&& !(fromNodes && compiledWithFindings)) {
			try {
				all = LogPropagation.run(network, this, fromNodes, logTables);
			} catch (OutOfMemoryError e) {
				Debug.println(getClass(), "Not enough memory to repeat the propagation in double", new Exception(e));
			}
		}
		if (Double.isNaN(all)) {
			totalUnknown = true;
			logForLimit = Double.NaN;	// the tables mean nothing now, so the next propagation can't use their total either
			return !failed;
		}
		// the tables are floats again: cells may have lost digits in them, so the next propagation can't start there
		lostDigits = true;
		repeated = true;
		logSinceCompiled = all;
		logForLimit = logForLimitAtCopy + all;
		// the total is the one of this propagation alone, as in float
		setTotal(Double.isNaN(before) || Double.isInfinite(before) ? all : all - before);
		return true;
	}

	/**
	 * The best option of a decision is chosen without the options under which the findings are impossible: those with a
	 * probability of 0 in the tables. If digits were lost, such a 0 can also be a combination of options that is possible, but
	 * too improbable for a float. {@link OptionWeights} knows, and without such a combination nothing is computed (#3520).
	 * @return true if one was lost, or if there are too many to tell: the total can look normal all the same
	 */
	private boolean hasLostCombination(SingleEntityNetwork network) {
		OptionWeights weights = null;
		int asked = 0;
		Set<Map<DecisionNode, Integer>> known = new HashSet<Map<DecisionNode, Integer>>();
		for (Clique clique : cliques) {
			PotentialTable left = probabilitiesOfChoices(clique);
			for (int i = 0; left != null && i < left.tableSize(); i++) {
				if (left.getValue(i) != 0) {
					continue;
				}
				int[] states = left.getMultidimensionalCoord(i);
				Map<DecisionNode, Integer> choices = new HashMap<DecisionNode, Integer>();
				for (int k = 0; k < states.length; k++) {
					choices.put((DecisionNode) left.getVariableAt(k), states[k]);
				}
				if (!known.add(choices)) {
					continue;
				}
				if (weights == null) {
					weights = OptionWeights.of(network, logTables);
				}
				if (++asked > MOST_COMBINATIONS_ASKED || !weights.isImpossible(choices)) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return the total of a clique's table for each combination of its open decisions; null if it has none */
	protected static PotentialTable probabilitiesOfChoices(Clique clique) {
		PotentialTable left = (PotentialTable) clique.getProbabilitiesOfOptions().clone();
		for (Node node : clique.getNodesList()) {
			if (!(node instanceof DecisionNode) || ((DecisionNode) node).isMade()) {
				if (left.variableCount() == 1) {
					return null;
				}
				left.removeVariable(node);
			}
		}
		return left;
	}

	/**
	 * A likelihood is a ratio, so its values may be above 1, such as 100 to 1. They make the total larger without making
	 * the findings more probable, so they don't count for the limit.
	 * @return the logarithm of the product of the largest value of each finding, where that is above 1.
	 */
	private static double logOfLargeValues(SingleEntityNetwork network) {
		double log = 0;
		for (Node node : network.getNodesCopy()) {
			if (!(node instanceof TreeVariable) || !((TreeVariable) node).hasEvidence()) {
				continue;
			}
			float largest = 1;
			float[] vector = ((TreeVariable) node).getVectorFinding();
			for (int i = 0; vector != null && i < vector.length; i++) {
				largest = Math.max(largest, vector[i]);
			}
			// a likelihood with a virtual node is in the table of that node
			PotentialTable table = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getProbabilityFunction() : null;
			for (int i = 0; table != null && i < table.tableSize(); i++) {
				largest = Math.max(largest, table.getValue(i));
			}
			log += Math.log(largest);
		}
		return log;
	}

	/** Sets the total from its natural logarithm. */
	private void setTotal(double log) {
		resetTotal();
		if (log == Double.NEGATIVE_INFINITY) {
			totalMantissa = 0;
			floatTotal = 0;
			return;
		}
		totalExponent = (long) Math.floor(log / Math.log(2));
		totalMantissa = Math.exp(log - totalExponent * Math.log(2));
		floatTotal = Float.NaN;	// so that getN() uses the two above
	}

	/** To call when the stored copy of the tables was replaced by the current ones, which have findings in them. */
	void compiledTablesReplaced() {
		compiledLostDigits |= lostDigits;
		compiledWithFindings = true;
		for (Clique clique : cliques) {
			clique.smallestCell = 0;
			clique.smallestCopiedCell = 0;
		}
		logSinceCompiled = 0;
		if (repeated) {
			// The second pass wrote these tables: what is lost in them is below 1.2e-38 of the answer with the findings in
			// them, as after compiling. So only the findings from now on count for the limit.
			logForLimitAtCopy = 0;
			return;
		}
		// cells that lose digits from now on are compared with the total from now on, but earlier ones with all of it
		logForLimitAtCopy = lostDigits ? Math.min(0, logForLimit - logOfLargeValues) : Math.min(0, logForLimit);
	}

	/**
	 * Notes whether a product that is about to be done loses digits: whether a cell that isn't 0, times a value that isn't
	 * 0, is below the smallest number that has all digits in a float. It reads the clique's table only if the bound in
	 * {@link Clique#smallestCell} doesn't rule that out, so that ordinary propagations take no longer.
	 */
	private void checkProduct(Clique clique, PotentialTable factor) {
		if (lostDigits || !holdsProbabilities()) {
			return;
		}
		float smallest = 1;	// a factor above 1 can't make a cell smaller
		float[] values = factor.getValues();
		for (int i = factor.tableSize() - 1; i >= 0; i--) {
			if (values[i] < smallest && values[i] > 0) {
				smallest = values[i];
			}
		}
		if (clique.smallestCell * smallest < Float.MIN_NORMAL) {
			clique.smallestCell = smallestCell(clique.getProbabilityFunction());
		}
		if (clique.smallestCell * smallest >= Float.MIN_NORMAL) {
			clique.smallestCell *= smallest;
			return;	// the usual case: even the smallest of both keeps its digits
		}
		// the two smallest ones may belong to different states: look at the real products
		PotentialTable cells = clique.getProbabilityFunction();
		int[] position = LogPropagation.positions(cells, LogPropagation.variables(factor));
		for (int i = 0; i < position.length; i++) {
			double product = (double) cells.getValue(i) * factor.getValue(position[i]);
			if (product > 0 && product < Float.MIN_NORMAL) {
				lostDigits = true;
				return;
			}
		}
		clique.smallestCell = Float.MIN_NORMAL;
	}

	/**
	 * Notes whether normalizing a table loses digits. Only one with several messages in it can have a sum far above 1.
	 * @param largestExponent : no cell is above 2 to the power of this.
	 */
	private void checkDivision(Clique clique, int largestExponent) {
		PotentialTable table = clique.getProbabilityFunction();
		if (lostDigits || !holdsProbabilities()
				|| clique.smallestCell / Math.scalb((double) table.tableSize(), largestExponent) >= Float.MIN_NORMAL) {
			return;
		}
		double sum = 0;
		for (int i = table.tableSize() - 1; i >= 0; i--) {
			sum += table.getValue(i);
		}
		lostDigits = sum > 1 && smallestCell(table) / sum < Float.MIN_NORMAL;
	}

	/** Normalizes a table while the tree is compiled. */
	private void normalizeInitial(Clique clique) throws Exception {
		checkDivision(clique, LARGEST_EXPONENT);	// the cells can be above 1 here
		clique.normalize();
		clique.smallestCell = 0;	// not known any more
	}

	/** The smallest cell of a table that isn't 0; 1 if none is below 1. */
	private static float smallestCell(PotentialTable table) {
		float[] cells = table.getValues();
		float smallest = 1;
		for (int i = table.tableSize() - 1; i >= 0; i--) {
			if (cells[i] < smallest && cells[i] > 0) {
				smallest = cells[i];
			}
		}
		return smallest;
	}

	/** Says that a propagation lost numbers that count, so there is no answer. */
	protected void setTotalUnknown() {
		totalUnknown = true;
	}

	/** Starts the total of a propagation at 1. */
	private void resetTotal() {
		totalMantissa = 1;
		totalExponent = 0;
		totalUnknown = false;
		floatTotal = 1;
		scaledDown = 0;
	}

	/** Multiplies the total by a factor. The mantissa stays between 1 and 2, so the total never leaves the range of a double. */
	private void multiplyTotal(float factor) {
		floatTotal *= factor;
		if (!(floatTotal >= Float.MIN_NORMAL) || Float.isInfinite(floatTotal)) {
			floatTotal = Float.NaN;	// and it stays NaN: a larger factor later would not bring the lost digits back
		}
		totalMantissa *= factor;
		if (totalMantissa != 0 && !Double.isNaN(totalMantissa) && !Double.isInfinite(totalMantissa)) {
			int exponent = Math.getExponent(totalMantissa);
			totalMantissa = Math.scalb(totalMantissa, -exponent);
			totalExponent += exponent;
		}
	}

	/**
	 * Called before a clique absorbs a message: scales its table down if the message could overflow it, and puts the
	 * scale into the total. The scale is a power of two, so the digits of the cells do not change. Without this, findings
	 * that agree overflow the table and the marginals are NaN (#2916): 100 of them on an ordinary state, 12 on a state
	 * with probability 1e-6.
	 * <p>
	 * A message multiplies a cell by new / old, the two values of a separator cell. The new one comes from a normalized
	 * table and is at most 1, so 1 / (the smallest old cell) bounds the growth. The table itself is only read when the sum
	 * of these bounds says that it may be needed.
	 * @param clique : the clique that is going to absorb.
	 * @param separator : the separator of the message, with its values before it; null if there is none.
	 * @param largestExponent : no cell of the clique is above 2 to the power of this.
	 * @return the same limit for the table after the message.
	 */
	private int makeRoom(Clique clique, Separator separator, int largestExponent) {
		if (separator == null) {
			return largestExponent;
		}
		PotentialTable old = separator.getProbabilityFunction();
		float smallest = 1;
		for (int i = old.tableSize() - 1; i >= 0; i--) {
			float cell = old.getValue(i);
			if (cell < smallest && cell > 0) {
				smallest = cell;
			}
		}
		int growth = -Math.getExponent(smallest);
		if (largestExponent + growth <= LARGEST_EXPONENT) {
			return largestExponent + growth;
		}
		// the sum of the bounds is too large: look at the real cells
		PotentialTable table = clique.getProbabilityFunction();
		int size = table.tableSize();
		float largest = 0;
		for (int i = 0; i < size; i++) {
			largest = Math.max(largest, table.getValue(i));
		}
		if (largest == 0 || Float.isNaN(largest) || Float.isInfinite(largest)) {
			return largestExponent;	// nothing to save
		}
		int exponent = Math.getExponent(largest) + 1;	// every cell is below 2 to this power
		if (exponent + growth > LARGEST_EXPONENT) {
			int shift = exponent - Math.min(RESCALED_EXPONENT, LARGEST_EXPONENT - growth);
			lostDigits = lostDigits || (holdsProbabilities() && Math.scalb(smallestCell(table), -shift) < Float.MIN_NORMAL);
			clique.smallestCell = 0;	// not known any more
			scaledDown += Math.max(0, shift);
			for (int i = 0; i < size; i++) {
				table.setValue(i, Math.scalb(table.getValue(i), -shift));
			}
			totalExponent += shift;
			floatTotal = Float.NaN;
			exponent -= shift;
		}
		return exponent + growth;
	}

	/**
	 * @param clique : a clique that has absorbed messages.
	 * @return true if a cell that is not 0 is so small that the next messages may turn it into 0.
	 */
	private static boolean hasTinyCell(Clique clique) {
		PotentialTable table = clique.getProbabilityFunction();
		for (int i = table.tableSize() - 1; i >= 0; i--) {
			float cell = table.getValue(i);
			if (cell > 0 && cell < SMALLEST_SAFE_CELL) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Simply delegates to {@link #distributeEvidences(Clique, boolean)}
	 * @param clique
	 * @deprecated use {@link #distributeEvidences(Clique, boolean)} instead
	 */
	@Deprecated
	protected void distributeEvidences(Clique clique) {
		this.distributeEvidences(clique, true);
	}
	/**
	 * Processes the distribution of evidences.
	 * It distributes potentials to child cliques
	 *@param  clique  clique.
	 */
	protected void distributeEvidences(Clique clique, boolean isToContinueOnEmptySep) {
		for (Clique auxClique : clique.getChildren()) {
			
			absorb(auxClique, clique);
			
			if (isToContinueOnEmptySep) {
				// call recursive regardless of separator
				distributeEvidences(auxClique,isToContinueOnEmptySep);
			} else {
				// call recursive only if separator can propagate evidence (non-empty and more than 1 state)
				Separator sep = getSeparator(clique, auxClique); 
				if (sep.getProbabilityFunction().tableSize() > 1) {
					distributeEvidences(auxClique,isToContinueOnEmptySep);
				}
			}
		}
	}
	
	/**
	 * Propagates the probabilities from clique2 to clique1.
	 * @param clique1
	 * @param clique2
	 */
	protected void absorb(Clique clique1, Clique clique2) {
		Separator sep = getSeparator(clique1, clique2);
		if (sep == null) {
//			Debug.println(getClass(), clique1 + " and " + clique2 + " are disconnected.");
			return;
		}
		PotentialTable sepTab = sep.getProbabilityFunction();
		if (sepTab.tableSize() <= 0) {
//			Debug.println(getClass(), clique1 + " and " + clique2 + " has empty separator.");
			return;
		}
		
		List<Node> nodesInClique2NotInSeparator = null;
		PotentialTable dummyTable = null;
		if (isToUseSingletonListsInAbsorb) {
			if (reusableListForAbsorb == null) {
				reusableListForAbsorb = new ArrayList<Node>(7);
			}
			nodesInClique2NotInSeparator = reusableListForAbsorb;
			nodesInClique2NotInSeparator.clear();
			nodesInClique2NotInSeparator.addAll(clique2.getNodesList());
			nodesInClique2NotInSeparator.removeAll(sep.getNodes());
			dummyTable = (PotentialTable) clique2.getProbabilityFunction().getTemporaryClone();
		} else {
			nodesInClique2NotInSeparator = new ArrayList<Node>(clique2.getNodesList());
			nodesInClique2NotInSeparator.removeAll(sep.getNodes());
			dummyTable = (PotentialTable) clique2.getProbabilityFunction().clone();
		}

		
		for (Node nodeToRemove : nodesInClique2NotInSeparator) {
			dummyTable.removeVariable(nodeToRemove);
		}
		

//		PotentialTable originalSeparatorTable = (PotentialTable) sepTab.clone();
		// TODO the following only works because PotentialTable#getTemporaryClone() returns 2 different reusable instances alternately (per thread, #816)
		PotentialTable originalSeparatorTable = (PotentialTable) sepTab.getTemporaryClone();
		if (originalSeparatorTable == dummyTable) {
			// PotentialTable#getTemporaryClone() stopped working as desired. Use normal clone, instead of temporary clones.
			Debug.println(getClass(), "[CAUTION] PotentialTable#getTemporaryClone() is not returning 2 singleton instances alternately.");
			
			// needs to re-create dummyTable, because it was overwritten
			dummyTable = (PotentialTable) clique2.getProbabilityFunction().clone();
			for (Node nodeToRemove : nodesInClique2NotInSeparator) {
				dummyTable.removeVariable(nodeToRemove);
			}
		}

//		for (int i = sepTab.tableSize() - 1; i >= 0; i--) {
//			// this is not a safe operation, because it is assuming that variables in clique tables and separator tables follow the same ordering. fix it
//			sepTab.setValue(i, dummyTable.getValue(i));
//		}
		// the above loop was substituted with the following code, in order to keep safety regarding the order of variables
		boolean isSameOrder = isUsingSafeOrdering;	// if true, assume we will not have problems regarding ordering of variables
		if (!isSameOrder) {
			// we may have cliques with variables not ordered in same way, so we need to check such ordering
			isSameOrder = true; // becomes false if there is any variable not in the same order
			int numVars = sepTab.variableCount();
			// check if dummyTable and sepTab has same ordering of variables
			for (int i = 0; i < numVars; i++) {
				if (!sepTab.getVariableAt(i).equals(dummyTable.getVariableAt(i))) {
					isSameOrder = false;
					break;
				}
			}
		}
		if (isSameOrder) {
			// same order of variables: cell k of one table is cell k of the other, so use the fast cell-by-cell operations
			System.arraycopy(dummyTable.getValues(), 0, sepTab.getValues(), 0, sepTab.tableSize());
			
			// message = new separator / old separator (directOpTab maps x/0 to 0)
			dummyTable.directOpTab(
					originalSeparatorTable,
					PotentialTable.DIVISION_OPERATOR);
			
			checkProduct(clique1, dummyTable);
			clique1.getProbabilityFunction().opTab(dummyTable, PotentialTable.PRODUCT_OPERATOR);
		} else {
			// The separator lists its variables in another order than clique2 (and dummyTable), so
			// cell k of one table is not cell k of the other: directOpTab, which works cell by
			// cell, would mix up the cells (#815). opTab matches cells by variable and state.
			
			// filling the separator with 1 (neutral value in products) and then multiplying with dummyTable
			// copies dummyTable into it, in the separator's own order
			sepTab.fillTable(1f);
			sepTab.opTab(dummyTable, PotentialTable.PRODUCT_OPERATOR);
			
			// message = new separator / old separator. Both are now in the separator's order, so the division
			// can stay cell by cell, which keeps directOpTab's rule x/0 = 0: a cell that evidence set to 0
			// stays 0. opTab's division has no such rule and would give 0/0 = NaN.
			// This branch is only taken when isUsingSafeOrdering is false and the orders differ, so the
			// allocation of the clone is acceptable.
			PotentialTable message = (PotentialTable) sepTab.clone();
			message.directOpTab(originalSeparatorTable, PotentialTable.DIVISION_OPERATOR);
			
			checkProduct(clique1, message);
			clique1.getProbabilityFunction().opTab(message, PotentialTable.PRODUCT_OPERATOR);
		}
		
		// The reused list and the reusable temporary clones would otherwise keep
		// the nodes of the last absorbed cliques, hence their network (and the GUI objects
		// the network references, such as a closed NetworkWindow), reachable for as long as
		// the tree or the thread lives (#53).
		if (isToUseSingletonListsInAbsorb && reusableListForAbsorb != null) {
			reusableListForAbsorb.clear();
		}
		ProbabilisticTable.releaseTemporaryClone(dummyTable);
		ProbabilisticTable.releaseTemporaryClone(originalSeparatorTable);
    }
	
	/**
	 * This method also updates the {@link IRandomVariable#getInternalIdentificator()}
	 * and {@link #isInitialized()}
	 * @see unbbayes.prs.bn.IJunctionTree#initBeliefs()
	 */
	public void initBeliefs() throws Exception {
		if (!isInitialized()) {
			lostDigits = false;
			Clique auxClique;
	
			int sizeCliques = cliques.size();
			for (int k = 0; k < sizeCliques; k++) {
				auxClique = cliques.get(k);
				// also, update the internal id, for fast comparison
				// TODO internal id should be updated in this.updateCliqueAndSeparatorInternalIdentificators() only, but it's here just for fast execution
				auxClique.setInternalIdentificator(k);
				this.initBelief(auxClique);
			}
	
			int separatorId = -1;
			for (Separator auxSep : getSeparators()) {
				// also, update the internal id, for fast comparison
				// TODO internal id should be updated in this.updateCliqueAndSeparatorInternalIdentificators() only, but it's here just for fast execution
				auxSep.setInternalIdentificator(separatorId--);
				this.initBelief(auxSep);
			}
			
			this.initConsistency();
			copyTableData();
			compiledLostDigits = lostDigits;
			compiledWithFindings = false;
			logForLimitAtCopy = 0;
			// TODO uncomment the following after replacing the routine for updating the internal ids
//			this.updateCliqueAndSeparatorInternalIdentificators();
			setInitialized(true);
		} else {
			restoreTableData();						
		}
		lostDigits = false;
		repeated = false;
		changedOutside = false;
		logSinceCompiled = 0;
		logForLimit = logForLimitAtCopy;
	}
	
	/**
	 * Initializes the probability potential of a random variable. Particularly, it
	 * initializes potentials of either a {@link Separator} or a {@link Clique}
	 * @param rv
	 * @see #initBelief(Separator)
	 * @see #initBelief(Clique)
	 */
	public void initBelief(IRandomVariable rv) {
		if (rv instanceof Clique) {
			this.initBelief((Clique)rv);
			return;
		} else if (rv instanceof Separator) {
			this.initBelief((Separator)rv);
			return;
		}
		throw new IllegalArgumentException(rv + " != " + Clique.class.getName() + " && " + rv + " != " + Separator.class.getName());
	}
	
	/**
	 * Initializes the probability potential of a separator
	 * @param auxSep
	 */
	public void initBelief(Separator auxSep) {
		// initialize table related to probabilistic nodes
		PotentialTable auxTabPot = auxSep.getProbabilityFunction();
//		int sizeDados = auxTabPot.tableSize();
//		for (int c = 0; c < sizeDados; c++) {
//			auxTabPot.setValue(c, 1);
//		}
		// the above code was substituted by the following
		auxTabPot.fillTable(1f);

		// initialize table related to utility nodes
		PotentialTable auxUtilTab = auxSep.getUtilityTable();
//		int utilTableSize = auxUtilTab.tableSize();
//		for (int i = 0; i < utilTableSize; i++) {
//			auxUtilTab.setValue(i, 0);
//		}
		// the above code was substituted by the following
		auxUtilTab.fillTable(0f);
		
	}

	/**
	 * Initializes the probability potential of a clique
	 * @param clique
	 */
	public void initBelief(Clique clique) {
		PotentialTable auxTabPot = clique.getProbabilityFunction();
		PotentialTable auxUtilTab = clique.getUtilityTable();

		int tableSize = auxTabPot.tableSize();
		for (int c = 0; c < tableSize; c++) {
			auxTabPot.setValue(c, 1);
		}
		clique.smallestCell = 1;

		ProbabilisticNode auxVP;
		int sizeAssociados = clique.getAssociatedProbabilisticNodes().size();
		for (int c = 0; c < sizeAssociados; c++) {
			auxVP = (ProbabilisticNode) clique.getAssociatedProbabilisticNodes().get(c);
			checkProduct(clique, auxVP.getProbabilityFunction());
			auxTabPot.opTab(auxVP.getProbabilityFunction(), PotentialTable.PRODUCT_OPERATOR);
		}

		tableSize = auxUtilTab.tableSize();
		for (int i = 0; i < tableSize; i++) {
			auxUtilTab.setValue(i, 0);
		}
		UtilityNode utilNode;
		sizeAssociados = clique.getAssociatedUtilityNodes().size();
		for (int i = 0; i < sizeAssociados; i++) {
			utilNode = (UtilityNode) clique.getAssociatedUtilityNodes().get(i);
			auxUtilTab.opTab(utilNode.getProbabilityFunction(), PotentialTable.PLUS_OPERATOR, utilNode); // the node itself is only in its own table
		}
	}

	private void restoreTableData() {
		int sizeCliques = cliques.size();
		for (int k = 0; k < sizeCliques; k++) {
			Clique auxClique = (Clique) cliques.get(k);
			auxClique.getProbabilityFunction().restoreData();
			auxClique.smallestCell = auxClique.smallestCopiedCell;
			auxClique.getUtilityTable().restoreData();
		}
		
		for (Separator auxSep : getSeparators()) {
			auxSep.getProbabilityFunction().restoreData();
			auxSep.getUtilityTable().restoreData();
		}
	}
	
	private void copyTableData() {
		int sizeCliques = cliques.size();
		for (int k = 0; k < sizeCliques; k++) {
			Clique auxClique = (Clique) cliques.get(k);
			auxClique.getProbabilityFunction().copyData();
			auxClique.smallestCopiedCell = smallestCell(auxClique.getProbabilityFunction());
			auxClique.smallestCell = auxClique.smallestCopiedCell;
			auxClique.getUtilityTable().copyData();
		}
		
		for (Separator auxSep : getSeparators()) {
			auxSep.getProbabilityFunction().copyData();
			auxSep.getUtilityTable().copyData();
		}
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getSeparator(unbbayes.prs.bn.Clique, unbbayes.prs.bn.Clique)
	 */
	public Separator getSeparator(Clique clique1, Clique clique2) {
		Set<Separator> seps = separatorsMap.get(clique1);	// separators reachable from clique 1
		if (seps == null) {
			seps = Collections.emptySet();	// make sure we use non-null collections
		}
		
		Clique theOtherClique = clique2;	// the clique other that the one used to extract separator
		
		// compare with size of separators reachable from clique 2, because we will do linear search in case of multiple separators
		Set<Separator> seps2 = separatorsMap.get(clique2);	// separators reachable from clique 2
		if (seps2 == null) {
			seps2 = Collections.emptySet();	// make sure we use non-null collections
		}
		
		if (seps2.size() < seps.size()) {
			// use separators reachable from clique 2, because it's smaller, and set the other clique as clique 1
			seps = seps2;
			theOtherClique = clique1;	
		}
		
		for (Separator separator : seps) {
//			if (separator.getClique2().equals(clique2) || separator.getClique1().equals(clique2)) {
			if (separator.getClique2().getInternalIdentificator() == theOtherClique.getInternalIdentificator()
					|| separator.getClique1().getInternalIdentificator() == theOtherClique.getInternalIdentificator()) {
				return separator;
			}
		}
//		if (seps != null) {
//			for (Separator separator : seps) {
////				if (separator.getClique2().equals(clique2) || separator.getClique1().equals(clique2)) {
//				if (separator.getClique2().getInternalIdentificator() == clique2.getInternalIdentificator()
//						|| separator.getClique1().getInternalIdentificator() == clique2.getInternalIdentificator()) {
//					return separator;
//				}
//			}
//		}
//		seps = separatorsMap.get(clique2);
//		if (seps != null) {
//			for (Separator separator : seps) {
//				if (separator.getClique2().equals(clique1)) {
//					return separator;
//				}
//			}
//		}
//		int sizeSeparadores = separatorsMap.size();
//		for (int indSep = 0; indSep < sizeSeparadores; indSep++) {
//			Separator separator = (Separator) separatorsMap.get(indSep);
//			if (((separator.getClique1() == clique1) && (separator.getClique2() == clique2))
//				|| ((separator.getClique2() == clique1) && (separator.getClique1() == clique2))) {
//				return separator;
//			}
//		}
		return null;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getSeparators()
	 */
	public Collection<Separator> getSeparators() {
		return separators;
	}
	
	/**
	 * This is just for subclasses to be able to customize the behavior of {@link #getSeparators()}
	 * @param separators
	 */
	protected void setSeparators(Collection<Separator> separators) {
		this.separators = separators;
	}
	
	/**
	 *  Finds all paths between two cliques.
	 *  If the clique structure is a tree, then this method should be equivalent to {@link #getPath(Clique, Clique)}.
	 *  If the clique structure is a graph (i.e. it has loops), then this method finds all paths connecting the two cliques.
     * @param from : a clique to start from. This needs to be a clique in this junction tree.
     * @param to : a clique to finish search. This also needs to be in this junction tree.
     * @return : a collection of lists representing the sequence of cliques that forms a path between the two cliques provided in the arguments.
     * The first element should be the "from" argument, and the last element shall be the "to" argument.
     * @see #getParents(Clique)
     * @see Clique#getChildren()
	 */
	public Collection<List<Clique>> getPaths(Clique from, Clique to) {
		// basic assertions
		if (from == null || to == null) {
			return Collections.emptySet();
		}
		// don't search for a path if the two cliques are the same
		if (from.equals(to)) {
			return Collections.singleton(Collections.singletonList(from));
		}
		
		// initiate a recursive call
		return this.getRoutesRec(from, to, new ArrayList<Clique>(), new HashSet<Clique>());
	}
	
	/**
	 * This is used in {@link #getPaths(Clique, Clique)}
	 * It makes a recursive visit to the cliques in this junction tree.
	 * @param processingPath (input): registers the cliques already visited, in order to prevent cycles. This must be non null.
	 * The initial call to this recursive method shall set this argument as an empty, modifiable list.
	 * @param deadCliques : nodes that we are certain that there is no route to to. The initial call to this recursive method shall set
	 * this argument as an empty, modifiable set.
	 * @return a set of all path from "from" to "to". The path is represented as a list containing all
	 * cliques included in the path.
	 */
	protected Collection<List<Clique>> getRoutesRec(Clique from, Clique to, List<Clique> processingPath, Set<Clique> deadCliques) {
		
		Collection<List<Clique>> ret = new HashSet<List<Clique>>(); // Initialize the collection (of paths) to return
		
		
		// mark the current clique as "evaluated", but don't use processingPath directly, since we don't want it to be an output parameter
		List<Clique> processingPathCurrentScope = new ArrayList<Clique>(processingPath);
		processingPathCurrentScope.add(from);
		
		
		// initialize a set of dead clique for my scope
		// note that if a node is dead for my scope (currently processing path), it may not be dead for my upper scope (another path)
		// that's why I must create deadNodes for my scope
		Set<Clique> deadNodesForMyScope = new HashSet<Clique>(deadCliques);
		
		// iterate on parents
		for (Clique parent : getParents(from)) {
			
			if (deadCliques.contains(parent)) {
				// we know dead cliques have no path to the "to" clique... So ignore
				continue;
			}
			if (processingPathCurrentScope.contains(parent)) {
				// this is a cycle. Ignore this sub-path
				continue;
			}
			if (to.equals(parent)) {
				// path found!
				List<Clique> path = new ArrayList<Clique>(processingPathCurrentScope);
				path.add(parent);
				ret.add(path);
				
				// we should find more routes, so lets continue 
				continue;	 // no need to make recursive call
			}
			
			// recursive call
			Collection<List<Clique>> rec = this.getRoutesRec(parent, to, processingPathCurrentScope, deadNodesForMyScope);
			if (rec.isEmpty()) {
				// we recursively know that there is no path from adjacent to setTo, so, it is dead
				deadNodesForMyScope.add(parent);
			} // else, we found some path
			ret.addAll(rec);
		}
		
		// iterate on children;
		for (Clique child : from.getChildren()) {
			
			if (deadCliques.contains(child)) {
				// we know dead cliques have no path to the "to" clique... So ignore
				continue;
			}
			if (processingPathCurrentScope.contains(child)) {
				// this is a cycle. Ignore this sub-path
				continue;
			}
			if (to.equals(child)) {
				// path found!
				List<Clique> path = new ArrayList<Clique>(processingPathCurrentScope);
				path.add(child);
				ret.add(path);
				
				// we should find more routes, so lets continue 
				continue;	 // no need to make recursive call
			}
			
			// recursive call
			Collection<List<Clique>> rec = this.getRoutesRec(child, to, processingPathCurrentScope, deadNodesForMyScope);
			if (rec.isEmpty()) {
				// we recursively know that there is no path from adjacent to setTo, so, it is dead
				deadNodesForMyScope.add(child);
			} // else, we found some path
			ret.addAll(rec);
		}
		
		return ret;
	}
	
    /**
     * Finds the shortest path between two cliques.
     * This method assumes that both cliques have a common root
     * (i.e. the junction tree is actually a single tree, with a path present between all pairs of cliques).
     * This method should work faster than {@link #getPaths(Clique, Clique)},
     * because it uses several assumptions, like unique path assumption between cliques.
     * @param from : a clique to start from. This needs to be a clique in this junction tree.
     * @param to : a clique to finish search. This also needs to be in this junction tree.
     * @return : a list of sequence of cliques that forms a path between two cliques in this junction tree.
     * @see #getPaths(Clique, Clique)
     */
    public List<Clique> getPath(Clique from, Clique to) {
    	
    	// build path from the clique "to" to the root of junction tree
    	List<Clique> pathToRoot = new ArrayList<Clique>();
    	pathToRoot.add(to);
    	if (to.equals(from)) {
    		// they were the same clique, so path only contains the clique itself. Return.
    		return pathToRoot;
    	}
    	while (to.getParent() != null) {
    		to = to.getParent();
    		pathToRoot.add(to);
    		if (to.equals(from)) {
    			// we just found the correct path, so just return it, but in reverse order (because we started from the "to" clique)
    			Collections.reverse(pathToRoot);
    			return pathToRoot;
    		}
    	}
    	
    	// now go from the clique "from" to the root of junction tree.
    	// if we found any clique we visited previously (i.e. it's in pathToRoot), then we found a path.
    	List<Clique> ret = new ArrayList<Clique>();
    	int indexOfFirstMatchInPath = -1;	// this will contain the position in pathToRoot where there is a clique in common between the two paths to the root
    	do { 
    		// the 1st iteration will never match any of the cliques in path, and clique "to" is never a root of junction tree anyway,
    		// because if there is a match (or it's a root), the method should have returned already.
    		ret.add(from);
    		from = from.getParent();
		} while ((from != null) && ((indexOfFirstMatchInPath = pathToRoot.indexOf(from)) < 0));
    	if (from == null || indexOfFirstMatchInPath < 0) { // note that checking indexOfFirstMatchInPath is redundant, but we do it here just for value safety
    		// we found a root, but was not in pathToRoot (so the cliques did not share the same root) 
    		throw new IllegalArgumentException("The junction tree is expected to be a single tree (possibly with empty separators), but cliques " + from + " and " + to + " did not have a common root.");
    	}
    	
    	// Now we have ret = ["from" -> ... -> "child of common clique"], 
    	// and pathToRoot = ["to" -> ... -> "common clique" -> ... -> "root"] (note: "common clique" can be the "root" too).
    	// The path ["from" -> ... -> "child of common clique" -> "common clique" -> ... -> "to"] is the path we want to return, 
    	// and it can be obtained by getting a sublist of pathToRoot (ending at the common clique), reversing its order, and appending it at the end of ret.
    	pathToRoot = pathToRoot.subList(0, indexOfFirstMatchInPath+1);	// +1 because the common clique needs to be included
    	Collections.reverse(pathToRoot);
    	ret.addAll(pathToRoot);
    	
    	return ret;
    }

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getCliquesContainingAllNodes(java.util.Collection, int)
	 */
	public List<Clique> getCliquesContainingAllNodes(Collection<INode> nodes, int maxCount) {
		if (maxCount <= 0) {
			return new ArrayList<Clique>();
		}
		if (nodes == null || nodes.isEmpty()) {
			return new ArrayList<Clique>(this.getCliques());
		}
		List<Clique> ret = new ArrayList<Clique>();
//		for (Clique clique : this.getCliques()) {
//			if (clique.getNodes() != null && clique.getNodes().containsAll(nodes)) {
//				ret.add(clique);
//				if (ret.size() >= maxCount) {
//					return ret;
//				}
//			}
//		}
		// visit nodes in the junction tree starting from pivot
		TreeVariable pivot = (TreeVariable) nodes.iterator().next();	// use 1st node as pivot
		
		// get clique/separator connected to pivot
//		if (cliqueOrSeparatorPivot == null) {
//			cliqueOrSeparatorPivot = pivot.getAssociatedClique();
//		}
		IRandomVariable cliqueOrSeparatorPivot = pivot.getAssociatedClique();
		
		// from pivot, visit adjacent cliques in looking for the cliques containing all nodes
		if (cliqueOrSeparatorPivot instanceof Separator) {
			HashSet<Clique> visited = new HashSet<Clique>();
			// visit clique 1
			maxCount -= this.visitCliquesSeparatorsContainingAllNodesRecursive(
					((Separator)cliqueOrSeparatorPivot).getClique1(), nodes, maxCount, (List)ret, false, visited
				);
			// we do not need to visit second clique, because the above call has visited it recursively
//			// visit clique 2 if we added less than maxCount cliques into ret
//			if (maxCount > 0) {
//				this.visitCliquesSeparatorsContainingAllNodesRecursive(
//						((Separator)cliqueOrSeparator).getClique2(), nodes, maxCount, (List)ret, false, visited
//					);
//			}
		} else if (cliqueOrSeparatorPivot instanceof Clique) {
			// recursively visit clique and adjacents
			this.visitCliquesSeparatorsContainingAllNodesRecursive((Clique)cliqueOrSeparatorPivot, nodes, maxCount, (List)ret, false, new HashSet<Clique>());
		}
		return ret;
	}
	
	/**
	 * Runs the junction tree recursively looking for cliques/separators containing all nodes.
	 * @param pivot : current clique in iteration
	 * @param nodesToContain : cliques/separators shall contain all these nodes in order to be considered
	 * @param maxCount : max number of cliques to be included in output
	 * @param output : this list will be modified and contain the cliques/separators containing all nodes
	 * in nodesToContain.
	 * @param isToVisitSeparators : if true, output will be filled with separators. If false, output will be
	 * filled with cliques.
	 * @param visitedCliques : this will be used in order to track which cliques were already visited.
	 * @return how many cliques/separators were visited and added to output
	 */
	protected int visitCliquesSeparatorsContainingAllNodesRecursive(Clique pivot, Collection<INode> nodesToContain, 
			int maxCount, List<IRandomVariable> output, boolean isToVisitSeparators, Set<Clique> visitedCliques) {
		if (maxCount <= 0) {
			return 0;
		}
		
		// mark current clique as visited
		if (!visitedCliques.add(pivot)) {
			// return immediately if visitedCliques already contained pivot (in such case, Set#add() will return false)
			return 0;
		}
		
		// get the intersection between the nodes in pivot and nodesToContain
		// by name, here and below: the nodes can be of another network, such as a copy of this one
		List<INode> intersection = SameName.intersection(nodesToContain, pivot.getNodes());
		
		// if pivot contains nothing about nodesToContain, then no separators and adjacent nodes can contain all nodesToContain
		if (intersection.isEmpty()) {
			return 0;
		}
		int addedQuantity = 0;
		if (isToVisitSeparators) { // we are only considering separators
			// visit parent if its not null and not visited yet
			if (pivot.getParent() != null && !visitedCliques.contains(pivot.getParent())) {
				Separator separator = getSeparator(pivot, pivot.getParent());
				// do not re-visit it if it's in output already
				if (separator!= null && !SetToolkit.containsExact(output, separator)) {
					if (SameName.containsAll(separator.getNodes(), nodesToContain)) {
						output.add(separator);
						addedQuantity++;
						// do not visit other cliques if we reached maxCount
						if (maxCount - addedQuantity <= 0) {
							return addedQuantity;
						}
					}
					// visit parent
					addedQuantity += this.visitCliquesSeparatorsContainingAllNodesRecursive(
							pivot.getParent(), nodesToContain, maxCount-addedQuantity, output, isToVisitSeparators, visitedCliques
						);
					// do not visit other cliques if we reached maxCount
					if (maxCount - addedQuantity <= 0) {
						return addedQuantity;
					}
				}
			}
			// visit children
			if (pivot.getChildren() != null) {
				for (Clique child : pivot.getChildren()) {
					if (visitedCliques.contains(child)) {
						// do not visit cliques if it was visited already
						continue;
					}
					Separator separator = getSeparator(pivot, child);
					// visit child if its not null and not visited yet
					if (separator!= null && !SetToolkit.containsExact(output, separator)) {
						if (SameName.containsAll(separator.getNodes(), nodesToContain)) {
							output.add(separator);
							addedQuantity++;
							// do not visit other cliques if we reached maxCount
							if (maxCount - addedQuantity <= 0) {
								return addedQuantity;
							}
						}
						// visit child
						addedQuantity += this.visitCliquesSeparatorsContainingAllNodesRecursive(
								child, nodesToContain, maxCount-addedQuantity, output, isToVisitSeparators, visitedCliques
							);
						// do not visit other cliques if we reached maxCount
						if (maxCount - addedQuantity <= 0) {
							return addedQuantity;
						}
					}
				}
			}
		} else { // we are only considering cliques
			// check pivot
			if (pivot.getNodes() != null && SameName.containsAll(pivot.getNodes(), nodesToContain)) {
				// add pivot to output
				output.add(pivot);
				addedQuantity++;
				// do not visit other cliques if we reached maxCount
				if (maxCount - addedQuantity <= 0) {
					return addedQuantity;
				}
			}
			// visit parent if its not null, not visited yet, and not in output
			if (pivot.getParent() != null && !visitedCliques.contains(pivot.getParent()) && !SetToolkit.containsExact(output, pivot.getParent())) {
				addedQuantity += this.visitCliquesSeparatorsContainingAllNodesRecursive(
						pivot.getParent(), nodesToContain, maxCount-addedQuantity, output, isToVisitSeparators, visitedCliques
					);
				// do not visit other cliques if we reached maxCount
				if (maxCount - addedQuantity <= 0) {
					return addedQuantity;
				}
			}
			// visit children
			if (pivot.getChildren() != null) {
				for (Clique child : pivot.getChildren()) {
					if (visitedCliques.contains(child)) {
						// do not visit cliques if it was visited already
						continue;
					}
					if (!SetToolkit.containsExact(output, child)) {
						addedQuantity += this.visitCliquesSeparatorsContainingAllNodesRecursive(
								child, nodesToContain, maxCount-addedQuantity, output, isToVisitSeparators,visitedCliques
							);
						// do not visit other cliques if we reached maxCount
						if (maxCount - addedQuantity <= 0) {
							return addedQuantity;
						}
					}
				}
			}
		}
		return addedQuantity;
	}
	
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getSeparatorsContainingAllNodes(java.util.Collection, int)
	 */
	public List<Separator> getSeparatorsContainingAllNodes(Collection<INode> nodes, int maxCount) {
		if (maxCount <= 0) {
			return new ArrayList<Separator>();
		}
		if (nodes == null || nodes.isEmpty()) {
			return new ArrayList<Separator>(this.getSeparators());
		}
		List<Separator> ret = new ArrayList<Separator>();
		
		// visit nodes in the junction tree starting from pivot
		TreeVariable pivot = (TreeVariable) nodes.iterator().next();	// use 1st node as pivot
		
		// get clique/separator connected to pivot
		IRandomVariable cliqueOrSeparator = pivot.getAssociatedClique();
		
		// from pivot, visit adjacent cliques in looking for the cliques containing all nodes
		if (cliqueOrSeparator instanceof Separator) {
			// visit clique 1
			maxCount -= this.visitCliquesSeparatorsContainingAllNodesRecursive(
					((Separator)cliqueOrSeparator).getClique1(), nodes, maxCount, (List)ret, true, new HashSet<Clique>()
				);
			// visit clique 2 if we added less than maxCount cliques into ret
			if (maxCount > 0) {
				this.visitCliquesSeparatorsContainingAllNodesRecursive(
						((Separator)cliqueOrSeparator).getClique2(), nodes, maxCount, (List)ret, true, new HashSet<Clique>()
					);
			}
		} else if (cliqueOrSeparator instanceof Clique) {
			// recursively visit clique and adjacents
			this.visitCliquesSeparatorsContainingAllNodesRecursive((Clique)cliqueOrSeparator, nodes, maxCount, (List)ret, true, new HashSet<Clique>());
		}
		return ret;
	}

	/**
	 * This is available just to allow subclasses to personalize map's behavior
	 * @return the separatorsMap
	 */
	protected Map<Clique, Set<Separator>> getSeparatorsMap() {
		return this.separatorsMap;
	}

	/**
	 * This is available just to allow subclasses to personalize map's behavior
	 * @param separatorsMap the separatorsMap to set
	 */
	protected void setSeparatorsMap(Map<Clique, Set<Separator>> separatorsMap) {
		this.separatorsMap = separatorsMap;
	}

	/**
	 * If true, {@link #absorb(Clique, Clique)} will reuse a temporary list (one per tree) in order to reduce garbage
	 * @return the isToUseSingletonListsInAbsorb
	 * @deprecated the reused list is no longer shared between trees (#816), so switching it
	 * off is no longer needed to propagate different networks concurrently. The switch still
	 * works (false makes each absorption allocate its own list).
	 */
	@Deprecated
	public static boolean isToUseSingletonListsInAbsorb() {
		return isToUseSingletonListsInAbsorb;
	}

	/**
	 * If true, {@link #absorb(Clique, Clique)} will reuse a temporary list (one per tree) in order to reduce garbage.
	 * @param isToUseSingletonListsInAbsorb the isToUseSingletonListsInAbsorb to set
	 * @deprecated the reused list is no longer shared between trees (#816), so switching it
	 * off is no longer needed to propagate different networks concurrently. The switch still
	 * works (false makes each absorption allocate its own list).
	 */
	@Deprecated
	public static void setToUseSingletonListsInAbsorb(
			boolean isToUseSingletonListsInAbsorb) {
		JunctionTree.isToUseSingletonListsInAbsorb = isToUseSingletonListsInAbsorb;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#getCliquesContainingMostOfNodes(java.util.Collection)
	 */
	public List<Clique> getCliquesContainingMostOfNodes(Collection<INode> nodes) {
		// initial assertions
		if (nodes == null || nodes.isEmpty() || this.getCliques() == null ){	// no node was specified
			return Collections.emptyList();
		}
		
		// the variable to return
		List<Clique> ret = new ArrayList<Clique>();	
		int sizeOfIntersection = 0;	// try to find clique which maximizes this variable
		
		// simply do a linear search on cliques and use the clique having the largest intersection
		// TODO find if there is a more efficient way
		for (Clique clique : this.getCliques()) {
			// extract intersection between argument and the nodes in current clique
			List<INode> intersection = SameName.intersection(nodes, clique.getNodesList()); // the nodes can be of another network
			
			// check whether this has maximum size
			if (intersection.size() >= sizeOfIntersection) {
				if (intersection.size() > sizeOfIntersection) {
					// strictly greater, so do not consider the cliques previously added to ret
					ret.clear();
				}
				// NOTE: by starting sizeOfIntersection at zero, and by using ">" for comparison, we are ignoring empty intersections
				ret.add(clique);
				sizeOfIntersection = intersection.size(); 
			}
		}
		
		// NOTE: if ret is null at this point, then nodes were not present in the junction tree
		return ret;
	}

	/**
	 * This is here only for backward compatibility.
	 * @see unbbayes.prs.bn.IJunctionTree#getSeparatorsSize()
	 * @deprecated use {@link #getSeparators()} and then {@link Collection#size()} instead.
	 */
	public int getSeparatorsSize() {
		return this.getSeparators().size();
	}

	/**
	 * This is here only for backward compatibility.
	 * @see unbbayes.prs.bn.IJunctionTree#getSeparatorAt(int)
	 * @deprecated use {@link #getSeparator(Clique, Clique)}, {@link #getSeparatorsContainingAllNodes(Collection, int)}, or 
	 * {@link #getSeparators()} (the latter is for iteration).
	 */
	public Separator getSeparatorAt(int index) {
		if (separators instanceof List) {
			return (Separator) ((List)separators).get(index);
		}
		// Treat index as if it were the internal id to find. Find separator whose internal id is index
		for (Separator separator : separators) {
			int id = separator.getInternalIdentificator();
			if (id >= 0 && id == index) {
				// in this case, ids of the separators start from 0, and then goes 1, 2, 3...
				return separator;
			}
			if (id < 0 && -(id+1) == index) {
				// in this case, ids of the separators start from -1, and then goes -2, -3, -4...
				// so, if id == -1, then -(id+1) ==0. If id == -2, then -(id+1) == 1, and so on. By doing this, we can compare with index.
				return separator;
			}
		}
		// iterate to index, if this is a non-indexed collection.
		int i = 0;
		for (Separator separator : separators) {
			if (i == index) {
				return separator;
			}
			i++;
		}
		return null;
	}

	/**
	 * Reorganizes the junction tree hierarchy so that the given cluster becomes the root of the tree it belongs.
	 * The root of the tree it belongs is the nearest clique that we obtain by iteratively visiting {@link Clique#getParent()} 
	 * until we get {@link Clique#getParent()} == null.
	 * It will recursively move {@link Clique#getParent()} to {@link Clique#getChildren()} until
	 * the clique becomes a root clique.
	 * {@link #getSeparators()} and {@link #getSeparatorsMap()} may get changed, because
	 * some algorithms expects {@link Separator#getClique1()} to be a parent clique 
	 * (and this method may reverse such hierarchy).
	 * @param cliqueToBecomeRoot : this clique will become the root of the tree it belongs.
	 * @see Clique#getChildren()
	 */
	public void moveCliqueToRoot(Clique cliqueToBecomeRoot) {
		// basic assertion and stop condition
		if (cliqueToBecomeRoot == null || cliqueToBecomeRoot.getParent() == null) {
			return;	// there is nothing to do
		}
		
		// extract the parent clique, so that we can set it as a child of current clique
		Clique parentClique = cliqueToBecomeRoot.getParent();
		
		// call recursive first, so that my immediate parent becomes the root of the tree
		moveCliqueToRoot(parentClique);
		
		// at this point, parentClique is the root of the tree this clique belongs
		
		// convert parent clique to child of current clique
		parentClique.removeChild(cliqueToBecomeRoot);
		cliqueToBecomeRoot.addChild(parentClique);
		parentClique.setParent(cliqueToBecomeRoot);
		
		// some of the algorithms expects the 1st clique of separator to be a parent, and the other to be a child, 
		// so we need to revert order in separator too. Separator does not allow such changes, so we need to substitute separator
		Separator oldSeparator = getSeparator(parentClique, cliqueToBecomeRoot);	// this represents the link parentClique->cliqueToBecomeRoot
		removeSeparator(oldSeparator);	// delete this separator, so that we can include a new one
		
		// create a new separator. This represents the link cliqueToBecomeRoot->parentClique (the direction is the inverse of old separator)
		Separator newSeparator = new Separator(cliqueToBecomeRoot, parentClique, false);	// false means that the constructor shall not change Clique#getParent and Clique#getChildren
		// copy content from old separator
		newSeparator.setInternalIdentificator(oldSeparator.getInternalIdentificator());
		newSeparator.setNodes(oldSeparator.getNodes());
		newSeparator.setProbabilityFunction(oldSeparator.getProbabilityFunction());	// we can reuse same instance of separator table, because old separator will not be used anymore
		addSeparator(newSeparator);	// include the new separator, and now we finished replacing the separator.
		
		// if any node is pointing to the old separator (with TreeVariable#getAssociatedClique()), then point to the new separator instead
		for (Node node : newSeparator.getNodes()) {
			if ((node instanceof TreeVariable)
					&& ((TreeVariable)node).getAssociatedClique() == oldSeparator) {	// use exact instance equality, instead of Object#equal
				((TreeVariable)node).setAssociatedClique(newSeparator);
			}
		}
		
		
		// become the new root
		cliqueToBecomeRoot.setParent(null);
		
	}

	/**
     * This method moves the root clique to 1st index, and then updates {@link IRandomVariable#getInternalIdentificator()}
     * accordingly to its order of appearance in {@link IJunctionTree#getCliques()} and {@link IJunctionTree#getSeparators()}.
     * This is necessary because some implementations assumes that {@link IRandomVariable#getInternalIdentificator()} is synchronized with indexes.
	 */
	public void updateCliqueAndSeparatorInternalIdentificators() {
    	if (cliques != null && !cliques.isEmpty()) {
    		// move the new root clique to the 1st entry in the list of cliques in junction tree, because some algorithms assume the 1st element is the root;
    		Clique root = cliques.get(0);
    		while (root.getParent() != null) { 
    			root = root.getParent(); // go up in hierarchy until we find the root
    		}
    		int indexOfRoot = cliques.indexOf(root);
    		if (indexOfRoot > 0) {
    			// move root to the beginning (index 0) of the list
    			Collections.swap(cliques, 0, indexOfRoot);
    		}
    		
    		// redistribute internal identifications accordingly to indexes
    		for (int i = 0; i < cliques.size(); i++) {
    			cliques.get(i).setIndex(i);
    			cliques.get(i).setInternalIdentificator(i);
    		}
    	}
    	// do the same for separators
    	int separatorIndex = -1;
    	for (Separator sep : separators) {
    		sep.setInternalIdentificator(separatorIndex--);
    	}
	}
	
	/**
	 * Simply updates {@link Clique#getParent()}
	 * @param parent : the clique to become parent
	 * @param child : the clique to become child
	 * @return true if there was some change. False otherwise.
	 * @see #getParents(Clique)
	 */
	public boolean addParent(Clique parent, Clique child) {
		Clique oldParent = child.getParent();
		child.setParent(parent);
		return parent == oldParent;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#removeCliques(java.util.Collection)
	 */
	public boolean removeCliques(Collection<Clique> cliques) {
		return this.removeCliques(cliques, true);
	}
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#removeCliques(java.util.Collection)
	 */
	public boolean removeCliques(Collection<Clique> cliques, boolean isToUpdateIndexes) {
		// basic assertion
		if (cliques == null || cliques.isEmpty()) {
			return false;	// there was nothing to remove
		}
		
		boolean ret = false;
		
		// keep track of cliques that were removed already, so that we don't have problems when there are duplicate cliques in the argument
		Set<Clique> removedCliques = new HashSet<Clique>();
		
		// we need to remove each clique and connect children to parent
		for (Clique cliqueToRemove : cliques) {
			if (cliqueToRemove == null) {
				continue;
			}
			if (removedCliques.contains(cliqueToRemove)) {
				continue;	// ignore cliques that were already removed by this method 
			}
			// extract children
			List<Clique> children = cliqueToRemove.getChildren();
			if (children == null) {	// just make sure the list of children is never null
				children = Collections.emptyList();
			}
			
			// handle parent
			List<Clique> parents = new ArrayList(getParents(cliqueToRemove));
			for (Clique parent : parents) {
				if (parent == null || removedCliques.contains(parent)) {
					continue;	// ignore null or cliques that were already removed by this method 
				}
				// disconnect from parent
				parent.removeChild(cliqueToRemove);
				// delete separator between empty clique to delete and its parent
				this.removeSeparator(this.getSeparator(parent, cliqueToRemove));
				
				if (!children.isEmpty()) {
					// make each children to point to parent, instead of to the clique that will be deleted
					for (Clique child : children) {
						if (child == null || removedCliques.contains(child)) {
							continue;	// ignore null or cliques that were already removed by this method 
						}
						// extract/create the old/new separators in advance
						Separator separatorToRemove = this.getSeparator(cliqueToRemove, child);
						if (separatorToRemove == null) {
							if (getParents(child).contains(cliqueToRemove)) {
								// this is an inconsistent state
								throw new NullPointerException("Unable to find separator from + " + cliqueToRemove + " and " + child);
							}
							// otherwise, it is inconsistent, but still tolerable.
							System.err.println("Unable to find separator from " + cliqueToRemove + " and " + child);
							continue;
						}
						
						// this is the new separator to replace the old one
						Separator separatorToInclude = null;
						// check if separator between the cliques already exists, because when loopy we may have connected them already;
						if (!isUsingApproximation() || this.getSeparator(parent, child) == null) {  // if not using approximation, we can immediately create new one, because there is no multiple path between two cliques
							separatorToInclude = new Separator(parent, child, false);	// false:=don't update relationship between child and parent
							separatorToInclude.setInternalIdentificator(separatorToRemove.getInternalIdentificator());	// reuse ID
//							separatorToInclude.setNodes(separatorToRemove.getNodesList());
//							separatorToInclude.setProbabilityFunction(separatorToRemove.getProbabilityFunction());
						}
						
						// delete separators between empty clique and its children
						this.removeSeparator(separatorToRemove);	// need to remove separator before adding new one, because we are reusing ids

						// create empty separators from parent clique to children
						if (separatorToInclude != null) {
							// update the references of parent/child
							this.addParent(parent, child);
							parent.addChild(child);
							this.addSeparator(separatorToInclude);
						}
					}
				} // or else, there was no children. Empty clique was a leaf, so no need to process children.
			}
			
			// handle case when clique to delete is a root
			if ( (parents.isEmpty())
					&& !children.isEmpty()) {
				// parent is null, and there are children
				
				// the empty clique was a root (but it will be removed), so pick one children to become a new root
				Clique newRoot = null;
				// pick a children which is guaranteed to have only 1 parent (the old root), because that's easier to handle
				for (Clique candidateForRoot : children) {
					if (candidateForRoot == null || removedCliques.contains(candidateForRoot)) {
						continue;	// ignore null or cliques that were already removed by this method 
					}
					// Even when the clique structure is loopy, if the junction tree has only 1 root, then there must be a child with only 1 parent.
					if (getParents(candidateForRoot).size() <= 1) {
						newRoot = candidateForRoot;
						break;
					}
				}
				if (newRoot == null) {
					throw new NullPointerException(cliqueToRemove + " was expected to be a unique a root, but all its children had more than 1 parent: " + children);
				}
				this.clearParents(newRoot); // this will make sure the new parent is a root, and also disconnect it from empty clique.
				
				// also make sure the separator between the new root and empty clique is removed
				this.removeSeparator(this.getSeparator(cliqueToRemove, newRoot));
				
				// get the remaining children
//				if (children.size() > 1) {
//					children = children.subList(1, children.size());  // don't modify original list
//				} else {	// there was only 1 child, and it became a parent
//					children = Collections.emptyList();	// there is no remaining children
//				}
				
				// connect remaining children (i.e. brothers) to new root, by using empty separators
				for (Clique child : children) {
					if (child == null || removedCliques.contains(child)) {
						continue;	// ignore null or cliques that were already removed by this method 
					}
//					// create separator from parent to children. 
//					// Separator(Clique,Clique) will also update Clique#getParent() of child clique, and Clique#getChildren() of parent clique
//					this.addSeparator(new Separator(parent, child));
//					// also make sure the separator between this child and empty clique is removed
//					this.removeSeparator(this.getSeparator(cliqueToRemove, child));
					
					if (child == newRoot) {
						continue;	// don't consider the new root, because we removed the separator to/from it already
					}
					
					// extract/create the old/new separators in advance
					Separator separatorToRemove = this.getSeparator(cliqueToRemove, child);
					if (separatorToRemove == null) {
						throw new NullPointerException("Unable to find separator from + " + cliqueToRemove + " and " + child);
					}
					
					// the separator to substitute the old one
					Separator separatorToInclude = null;
					// check if separator between the cliques already exists, because when loopy we may have connected them already;
					if (!isUsingApproximation() || this.getSeparator(newRoot, child) == null) { // if not using approximation, we can immediately create new one, because there is no multiple path between two cliques
						separatorToInclude = new Separator(newRoot, child, false);	// false:=don't update relationship between child and parent
						separatorToInclude.setInternalIdentificator(separatorToRemove.getInternalIdentificator());	// reuse ID
//						separatorToInclude.setNodes(separatorToRemove.getNodesList());
//						separatorToInclude.setProbabilityFunction(separatorToRemove.getProbabilityFunction());
					}
					
					// delete separators between empty clique and its children
					this.removeSeparator(separatorToRemove);	// need to remove separator before including new one, because we are reusing ids.
					

					// create empty separators from parent clique to children
					if (separatorToInclude != null) {
						// update the references of parent/child
						this.addParent(newRoot, child);
						newRoot.addChild(child);
						this.addSeparator(separatorToInclude);
					}
				}
				
				// some algorithms require the root clique to be the 1st in list, so reorder
				int indexOfNewRoot = this.getCliques().indexOf(newRoot);
				if (indexOfNewRoot > 0) {
					// swap with clique at index 0 (probably, this will swap with empty clique)
					Collections.swap(this.getCliques(), 0, indexOfNewRoot);	
				}
				
			}	// or else, the empty clique was the only clique in the junction tree
			
			// remove connection from child to parent
			if (children != null) {
				for (Clique child : children) {
					this.removeParent(cliqueToRemove, child);
				}
			}
			
			// finally, remove the empty clique from the list of cliques in junction tree
			if (this.getCliques().remove(cliqueToRemove)) {
				ret = true;
			}
			removedCliques.add(cliqueToRemove);
		}	// end of for each empty clique
		
		// rebuild indexes, because some methods assumes that internal identificators and indexes are the same
		if (isToUpdateIndexes) {
			this.updateCliqueAndSeparatorInternalIdentificators();
		}
		
		return ret;
		
	}
	

	/**
	 * Disconnect a parent clique from its child.
	 * It does not update separators.
	 * This is equivalent to calling {@link Clique#setParent(Clique)} to null if the parent to be removed is really a parent,
	 * but classes extending this class may also include other special routines, so call this method instead of
	 * {@link Clique#setParent(Clique)}.
	 * @param parent : the parent clique to be removed
	 * @param child : clique whose parent will be removed.
	 * @return true if there were any changes. False otherwise.
	 * @see #clearParents(Clique)
	 * @see #addParent(Clique, Clique)
	 * @see #getParents(Clique)
	 * @see Clique#getParent()
	 * @see Clique#setParent(Clique)
	 */
	public boolean removeParent(Clique parent, Clique child) {
		if (child != null) {
			if (child.getParent().equals(parent)) {
				child.setParent(null);
				return true;
			}
		}
		return false;
	}
	
	/**
	 * Clears the list of parents of the provided child.
	 * It will also set {@link Clique#getParent()} to null.
	 * It does not update separators.
	 * @param child : clique to have list of parents cleared.
	 * @see #addParent(Clique, Clique)
	 */
	public void clearParents(Clique child) {
		// basic assertion
		if (child == null) {
			return;
		}
		
		// make sure this reference is also cleared
		child.setParent(null);
	}
	
	/**
	 * This method will look for predecessor by recursively checking {@link #getParents(Clique)}.
	 * @see unbbayes.prs.bn.IJunctionTree#isPredecessor(unbbayes.prs.bn.Clique, unbbayes.prs.bn.Clique)
	 */
	public boolean isPredecessor(Clique predecessorToTest, Clique clique) {
		
		// basic assertions
		if (clique == null || predecessorToTest == null) {
			return false;
		}
		
		// check for parents
		List<Clique> parents = getParents(clique);	// this is empty if current clique is a root
		if (parents != null) {	// this check should not be necessary, but I'm doing it just for precaution (because classes extending getParents may return null here)
			for (Clique parent : parents) {
				
				// if it is a parent, then it is also a predecessor
				if (parent.equals(predecessorToTest)) {
					return true;
				}
				
				// check predecessors recursively
				if (isPredecessor(predecessorToTest, parent)) {
					// predecessorToTest is a predecessor of my parent, so it is also my predecessor
					return true;
				}
			}
		}
		
		// at this point, we did not find predecessorToTest in the set of all predecessors of clique
		return false;
	}

	/**
	 * Extracts the parent of the provided clique.
	 * This is useful when the {@link IJunctionTree} structure
	 * allows multiple parents (e.g. loopy clique structures)
	 * @param clique : parents of this clique will be searched.
	 * @return parents of the clique. In a tree structure, this will contain only 1 element.
	 * @see Clique#getParent()
	 */
	public List<Clique> getParents(Clique clique) {
		if (clique == null || clique.getParent() == null) {
			return Collections.emptyList();
		}
		return Collections.singletonList(clique.getParent());
	}

	/**
	 * @return true if {@link #absorb(Clique, Clique)} should assume that ordering of variables in cliques follow same ordering, 
	 * so we can copy contents of clique tables (of same set of nodes) without being concerned about the ordering of variables
	 * (and thus use quick array copy).
	 * False otherwise.
	 * <br/> <br/>
	 * For example, if cliques are {A,B,C}, and {B,C,D}, they are using safe ordering (because common variables follows the same order),
	 * and thus this attribute must be set to true. 
	 * If the same cliques are {A,C,B}, and {B,C,D}, then nodes B and C are not following the same order in the two cliques,
	 * and thus this attribute must be set to false.
	 */
	public boolean isUsingSafeOrdering() {
		return isUsingSafeOrdering;
	}

	/**
	 * @param isUsingSafeOrdering : true if {@link #absorb(Clique, Clique)} should assume that ordering of variables in cliques follow same ordering, 
	 * so we can copy contents of clique tables (of same set of nodes) without being concerned about the ordering of variables
	 * (and thus use quick array copy).
	 * False otherwise.
	 * <br/> <br/>
	 * For example, if cliques are {A,B,C}, and {B,C,D}, they are using safe ordering (because common variables follows the same order),
	 * and thus this attribute must be set to true. 
	 * If the same cliques are {A,C,B}, and {B,C,D}, then nodes B and C are not following the same order in the two cliques,
	 * and thus this attribute must be set to false.
	 */
	public void setUsingSafeOrdering(boolean isUsingSafeOrdering) {
		this.isUsingSafeOrdering = isUsingSafeOrdering;
	}

	/**
	 * This value indicates whether the belief tables of this junction tree were initialized or not.
	 * If they were initialized already, implementations can use cached values instead of re-initializing beliefs again.
	 * @return if true, {@link #initBeliefs()} will simply call {@link #restoreTableData()} to get beliefs from cache.
	 * If false, then {@link #initBeliefs()} will  perform the full initialization process: 
	 * call {@link #initBelief(Clique)}, call {@link #initBelief(Separator)}, call {@link #initConsistency()}, 
	 * and {@link #copyTableData()}.
	 */
	public boolean isInitialized() {
		return initialized;
	}

	/**
	 * This value indicates whether the belief tables of this junction tree were initialized or not.
	 * If they were initialized already, implementations can use cached values instead of re-initializing beliefs again.
	 * @param initialized : if true, {@link #initBeliefs()} will simply call {@link #restoreTableData()} to get beliefs from cache.
	 * If false, then {@link #initBeliefs()} will  perform the full initialization process: 
	 * call {@link #initBelief(Clique)}, call {@link #initBelief(Separator)}, call {@link #initConsistency()}, 
	 * and {@link #copyTableData()}.
	 */
	protected void setInitialized(boolean initialized) {
		this.initialized = initialized;
	}

	/**
	 * @see unbbayes.prs.bn.IJunctionTree#getCliquesConnectedToNodes(java.util.Collection, java.util.Collection)
	 * @see Collection#contains(Object)
	 */
	public Collection<Clique> getCliquesConnectedToNodes( Collection<INode> nodes, Collection<Clique> cliquesToIgnore) {
		// TODO this method is sub-optimal due to recursive calls, although recursive procedures are usually easier to analyze/maintain
		
		// basic assertion
		if (nodes == null || nodes.isEmpty()) {
			return Collections.EMPTY_SET;
		}
		
		// make sure the collection of cliques to ignore is non-null, because we'll use it as a common context between searches for each node.
		if (cliquesToIgnore == null) {
			cliquesToIgnore = Collections.EMPTY_SET;
		}
		
		// this will be the set to be returned by this method
		Collection<Clique> ret = new HashSet<Clique>();
		
		if (nodes.size() == 1) {
			// first, search for a clique containing the node, 
			
			// this is the node to look for
			INode node = nodes.iterator().next();
			
			// find 1st clique containing node, so that we can use it as a pivot
			Clique pivot = null;
			// don't use TreeVariable#getAssociatedClique, because we don't know if this node is associated with a clique in this junction tree
			// #getCliquesContainingAllNodes(nodes, maxCount) uses TreeVariable#getAssociatedClique internally, so I don't want to use it.
			for (Clique clique : getCliques()) {
				if (SameName.contains(clique.getNodesList(), node)) { // it can be of another network
					pivot = clique;
					break;
				}
			}
			
			// ret will be used as an input/output argument for the next method. 
			// The input is the cliquesToIgnore, and the output will be the new cliques inserted to ret.
			ret.addAll(cliquesToIgnore);
			
			// visit neighbor cliques recursively. Stop if we reached any clique in cliquesToIgnore;
			// insert connected cliques (those that can be reached without passing through empty separator) into the collection to return;
			this.visitConnectedCliquesRecursive(pivot, ret); 
			
			// we don't want cliquesToIgnore to be in the collection to return
			ret.removeAll(cliquesToIgnore);
			
		} else {
			// for multiple nodes, just run this method for each node, but incrementing cliquesToIgnore
			// use a copy, because we'll modify the content, but we don't want to change the original
			cliquesToIgnore = new HashSet<Clique>(cliquesToIgnore);
			
			for (INode node : nodes) {
				Collection<Clique> cliquesCurrentIteration = this.getCliquesConnectedToNodes(Collections.singletonList(node), cliquesToIgnore);
				// the value to return is the aggregation of cliques returned by calling this method for each node
				ret.addAll(cliquesCurrentIteration);
				// don't consider these cliques in next iteration, because they were considered already and don't need to be re-added
				cliquesToIgnore.addAll(cliquesCurrentIteration);	
			}
		}
		
		return ret;
	}

	/**
	 * Obtains a collection of cliques that can be reached from a pivot
	 * without passing through an empty separator.
	 * @param pivot : the clique to start recursive search
	 * @param visitedCliques : this is an input/output argument that will be filled
	 * with the cliques that could be reached from pivot without reaching an empty separator.
	 * If a clique in this collection was reached, the recursive search will stop
	 * (thus this can also avoid double-visiting the same subtree).
	 */
	private void visitConnectedCliquesRecursive(Clique pivot, Collection<Clique> visitedCliques) {
		// basic assertion
		if (pivot == null) {
			return;
		}
		
		// stop condition
		if (visitedCliques == null || visitedCliques.contains(pivot)) {
			return; // visited already, or cannot fill output argument anyway, so stop
		}
		
		// mark pivot as visited already, so that recursive calls to parent/children won't visit this again
		visitedCliques.add(pivot);
		
		// recursively visit parent(s)
		List<Clique> parents = getParents(pivot);
		if (parents != null) {
			// This list will have more than 1 element if instance of JunctionTree is not actually a tree 
			// (e.g. when the instance is actually a directed graph of cliques).
			for (Clique parent : parents) {
				// check separator between the cliques
				Separator separator = getSeparator(parent, pivot);
				if (separator == null || separator.getNodesList() == null || separator.getNodesList().isEmpty()) {
					// don't consider path that contains an empty separator (i.e. don't consider subtree of junction tree disconnected from pivot)
					continue;
				}
				// this will fill visitedCliques with all cliques that we can reach from parent, without passing through empty separators
				visitConnectedCliquesRecursive(parent, visitedCliques);
			}
		}
		
		// recursively visit children too
		List<Clique> children = pivot.getChildren();
		if (children != null) {
			for (Clique child : children) {
				// check separator between the cliques
				Separator separator = getSeparator(pivot , child);
				if (separator == null || separator.getNodesList() == null || separator.getNodesList().isEmpty()) {
					// don't consider path that contains an empty separator (i.e. don't consider subtree of junction tree disconnected from pivot)
					continue;
				}
				// this will fill visitedCliques with all cliques that we can reach from parent, without passing through empty separators
				visitConnectedCliquesRecursive(child, visitedCliques);
			}
		}
		
	}
	
	/**
	 * Checks whether there is a path between two cliques in current junction tree
	 * whose all separators in the path contains the specified node.
	 * @param from : the clique to start search from
	 * @param to : the clique to search. If this is equal to the clique to start search from,
	 * then this method will immediately return the list <code> [from,to] </code>.
	 * @param nodesInPath : all the separators between the two cliques must contain these nodes.
	 * If null or empty, then the separators can be arbitrary.
	 * They can be of another network: their names count.
	 * @return The path if it exists. Empty otherwise.
	 */
	public List<Clique> getPathContainingNodes(Clique from, Clique to, Collection<INode> nodesInPath) {
		// basic assertions
//		if (from == null || to == null) {
//			return Collections.emptyList();
//		}
//		if (from.equals(to)) {
//			return Collections.singletonList(from);
//		}
//		
		// the above code was migrated to recursive search
		
		// make sure nodesInPath is non-null
		if (nodesInPath == null) {
			nodesInPath = Collections.emptyList();
		}
		
		// do a recursive search
		List<Clique> path = new ArrayList<Clique>();
		if (hasPathContainingNodesRecursive(from, to, nodesInPath, path)) {
			// found path
			return path;
		}
		
		// did not find path
		return Collections.emptyList();
	}
	
	/**
	 * This is a recursive search used in {@link #getPathContainingNodes(Clique, Clique, Collection)}
	 */
	protected boolean hasPathContainingNodesRecursive(Clique from, Clique to, Collection<INode> nodesInPath, List<Clique> currentPath) {
		// basic assertions
		if (from == null || to == null) {
			return false;
		}
		
		// make current clique as visited
		currentPath.add(from);
		
		if (from.equals(to)) {
			return true;
		}
		
		// call recursive for parents
		for (Clique parent : this.getParents(from)) {
			Separator separator = this.getSeparator(parent, from);
			if (separator == null || !SameName.containsAll(separator.getNodesList(), nodesInPath)) {
				continue;	// ignore path not containing nodes
			}
			if (currentPath.contains(parent)) {
				continue;	// ignore path we already visited
			}
			
			List<Clique> newPath = new ArrayList<Clique>(currentPath);
			if (hasPathContainingNodesRecursive(parent, to, nodesInPath, newPath)) {
				// add all new cliques we found in newPath to currentPath
				currentPath.addAll(newPath.subList(currentPath.size(), newPath.size()));
				return true;
			}
		}
		
		// call recursive for children
		List<Clique> newPath = new ArrayList<Clique>();
		for (Clique child : from.getChildren()) {
			Separator separator = this.getSeparator(from, child);
			if (separator == null || !SameName.containsAll(separator.getNodesList(), nodesInPath)) {
				continue;	// ignore path not containing nodes
			}
			if (currentPath.contains(child)) {
				continue;	// ignore path we already visited
			}
			
			newPath.clear();
			newPath.addAll(currentPath);
			if (hasPathContainingNodesRecursive(child, to, nodesInPath, newPath)) {
				// add all new cliques we found in newPath to currentPath
				currentPath.addAll(newPath.subList(currentPath.size(), newPath.size()));
				return true;
			}
		}
		
		return false;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.IJunctionTree#isUsingApproximation()
	 */
	public boolean isUsingApproximation() {
		return false;
	}

//	/**
//	 * @param separatorsMap the separatorsMap to set
//	 */
//	public void setSeparators(List<Separator> separatorsMap) {
//		this.separators = separatorsMap;
//	}

//	/*
//	 * (non-Javadoc)
//	 * @see unbbayes.prs.bn.IJunctionTree#removeSeparator(unbbayes.prs.bn.Separator)
//	 */
//	public void removeSeparator(Separator sep) {
//		this.separators.remove(sep);
//	}
}