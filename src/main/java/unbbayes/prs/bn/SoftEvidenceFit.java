package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * New probabilities (soft evidence by Jeffrey's rule) on one or more nodes: finds the answer in which <b>every</b> node has
 * the numbers that were given, and that changes the network the least (#3494).
 * <p>
 * The method is iterative proportional fitting (Valtorta, Kim and Vomlel 2002; Peng, Zhang and Pan 2010). The other findings
 * go in first. Then each node in turn has its likelihood vector multiplied by <i>given / current</i>, with a propagation
 * after each step, until all nodes are on their numbers. The order of the nodes doesn't change the answer. One node alone needs
 * one step, which is Jeffrey's rule. The answer is {@link #getVector}: these vectors, entered as likelihoods together with the
 * other findings, give the fitted network.
 * <p>
 * The rules for stopping are the Research lead's, on #3487 and #3494:
 * <ul>
 * <li>done when each number is within {@link #EXACT};</li>
 * <li>given up after {@link #MAX_ROUNDS} rounds, or as soon as the largest miss hasn't become 1% smaller in {@link #WINDOW}
 * rounds <b>and</b> the total change is above {@link #LARGEST_CHANGE};</li>
 * <li>then the answer is still given if each number is within {@link #CLOSE} ({@link #isExact()} is false), else refused.</li>
 * </ul>
 * It uses the tables of the network's junction tree to calculate. Afterwards they hold numbers of no use: reset the algorithm
 * before the next propagation. If the fit is refused or canceled, everything is put back as it was before.
 */
public final class SoftEvidenceFit {

	/** A node is on its numbers if each probability is at most this far from the one given. */
	public static final double EXACT = 1e-5;
	/** If the numbers only just fit together, an answer this close is given, with a note. */
	public static final double CLOSE = 1e-3;
	/** One round is one step for each node. */
	static final int MAX_ROUNDS = 1000;
	/** The rounds over which progress is measured. */
	static final int WINDOW = 50;
	/** For numbers that fit, the total change is never more than the one the answer needs; above this, it needs something very improbable. */
	static final double LARGEST_CHANGE = 20;

	private final SingleEntityNetwork network;
	private final List<Target> targets = new ArrayList<Target>();
	private final BooleanSupplier canceled;
	/** Virtual nodes whose vector this fit replaces. Without a finding they change nothing, so they can stay until it is done. */
	private final Collection<? extends INode> replaced;
	private int rounds;
	/** The largest miss of all nodes after the last propagation. */
	private double lastMiss;
	private float probability;
	private double logProbability;

	/** One node with new probabilities. */
	private static final class Target {
		private final TreeVariable node;
		/** What was given; adds up to 1. */
		private final double[] given;
		/** The likelihood of each state, the largest one 1. */
		private final double[] vector;
		/** The largest miss in this round, and the state that had it. */
		private double worst;
		private int worstState;
		/** The same of the round before. */
		private double worstBefore;
		private int worstStateBefore;

		private Target(TreeVariable node, double[] given) {
			this.node = node;
			this.given = given;
			this.vector = new double[given.length];
			Arrays.fill(vector, 1);
		}

		/** @return the largest difference between a probability and the one given, now; NaN if there are no probabilities */
		private double miss() {
			double largest = 0;
			for (int i = 0; i < given.length; i++) {
				double miss = Math.abs(node.getMarginalAt(i) - given[i]);
				largest = Math.max(largest, miss); // it keeps NaN; a comparison would lose it at the next state (#4423)
				if (!(miss <= worst + 1e-6)) { // of two states equally far off, the first one
					worst = miss;
					worstState = i;
				}
			}
			return largest;
		}

		private NewProbabilitiesException.Number number(int state) {
			return new NewProbabilitiesException.Number(node.getName(), node.getStateAt(state), given[state]);
		}
	}

	private SoftEvidenceFit(SingleEntityNetwork network, Collection<? extends INode> replaced, BooleanSupplier canceled) {
		this.network = network;
		this.replaced = replaced;
		this.canceled = canceled;
	}

	/**
	 * Finds the vectors.
	 *
	 * @param network  a compiled network with the other findings entered in its nodes. They needn't be propagated. A finding or
	 *                 vector on one of the nodes in <code>given</code> is not used
	 * @param given    the new probabilities of each node, one for each state; they needn't add up to 1
	 * @param canceled asked before each propagation: true stops the fit. May be null
	 * @return the fit, or null if the other findings alone have no answer: {@link JunctionTreeAlgorithm#checkEvidence} says
	 *         why after they are propagated
	 * @throws NewProbabilitiesException if no probabilities fit all numbers, or a state that was given a probability can't happen
	 * @throws CancellationException     if it was canceled
	 */
	public static SoftEvidenceFit of(SingleEntityNetwork network, Map<? extends TreeVariable, double[]> given,
			BooleanSupplier canceled) {
		return of(network, given, Collections.<INode>emptySet(), canceled);
	}

	/** @param replaced virtual nodes with older vectors of the same nodes: their findings are left out */
	static SoftEvidenceFit of(SingleEntityNetwork network, Map<? extends TreeVariable, double[]> given,
			Collection<? extends INode> replaced, BooleanSupplier canceled) {
		SoftEvidenceFit fit = new SoftEvidenceFit(network, replaced, canceled);
		for (Map.Entry<? extends TreeVariable, double[]> each : given.entrySet()) {
			double[] numbers = each.getValue();
			double total = 0;
			for (double number : numbers) {
				total += number;
			}
			if (numbers.length != each.getKey().getStatesSize() || !(total > 0) || Double.isInfinite(total)) {
				throw new IllegalArgumentException("One probability for each state of " + each.getKey().getName() + " is needed");
			}
			double[] normalized = new double[numbers.length];
			for (int i = 0; i < numbers.length; i++) {
				normalized[i] = numbers[i] / total;
			}
			fit.targets.add(new Target(each.getKey(), normalized));
		}
		Runnable putBack = fit.remember();
		boolean isDone = false;
		try {
			SoftEvidenceFit result = fit.calculate() ? fit : null;
			isDone = true;
			return result;
		} finally {
			if (!isDone) {
				putBack.run();
			}
		}
	}

	/** @return true if every node is on its numbers; false if they only just fit, so that some are up to {@link #CLOSE} away */
	public boolean isExact() {
		return lastMiss <= EXACT;
	}

	/** @return the likelihood of each state that puts this node on its numbers, together with the other vectors. They add up to 1 */
	public float[] getVector(TreeVariable node) {
		for (Target target : targets) {
			if (target.node == node) {
				double total = 0;
				for (double value : target.vector) {
					total += value;
				}
				float[] vector = new float[target.vector.length];
				for (int i = 0; i < vector.length; i++) {
					vector[i] = (float) (target.vector[i] / total);
				}
				return vector;
			}
		}
		return null;
	}

	/** @return the probability of the other findings. New probabilities have none of their own */
	public float getProbabilityOfEvidence() {
		return probability;
	}

	/** @return the natural logarithm of {@link #getProbabilityOfEvidence()}, which can be too small for a float */
	public double getLogProbabilityOfEvidence() {
		return logProbability;
	}

	/** @return how many times each node was set to its numbers */
	int getRounds() {
		return rounds;
	}

	private boolean calculate() {
		List<Finding> others = otherFindings();
		propagate(others, false);
		if (hasNoAnswer()) {
			return false;
		}
		probability = network.PET();
		logProbability = network.getJunctionTree().getLogN();
		for (Target target : targets) {
			for (int i = 0; i < target.given.length; i++) {
				if (target.given[i] > 0 && !(target.node.getMarginalAt(i) > 0)) {
					throw NewProbabilitiesException.impossibleState(target.number(i));
				}
			}
		}
		double[] misses = new double[MAX_ROUNDS + 1];
		misses[0] = lastMiss = measure();
		double change = 0;
		while (!(lastMiss <= EXACT)) {
			rounds++;
			for (Target target : targets) {
				target.worstBefore = target.worst;
				target.worstStateBefore = target.worstState;
				target.worst = 0;
			}
			for (Target target : targets) {
				change += step(target);
				propagate(others, true);
				lastMiss = hasNoAnswer() ? Double.NaN : measure();
				if (lastMiss <= EXACT) {
					return true;
				}
				if (Double.isNaN(lastMiss)) {
					throw refused(!others.isEmpty());
				}
			}
			misses[rounds] = lastMiss;
			boolean isStuck = rounds >= WINDOW && lastMiss > 0.99 * misses[rounds - WINDOW] && change > LARGEST_CHANGE;
			if (isStuck || rounds == MAX_ROUNDS) {
				if (lastMiss <= CLOSE) {
					return true;
				}
				throw refused(!others.isEmpty());
			}
		}
		return true;
	}

	/** Multiplies the node's vector by given / current. A state given as 0 stays at 0. @return how much this changes the network */
	private double step(Target target) {
		double change = 0;
		double largest = 0;
		for (int i = 0; i < target.given.length; i++) {
			double now = target.node.getMarginalAt(i);
			double wanted = target.given[i];
			target.vector[i] = wanted > 0 ? target.vector[i] * (wanted / now) : 0;
			largest = Math.max(largest, target.vector[i]);
			if (wanted > 0) {
				change += wanted * Math.log(wanted / now);
			}
		}
		for (int i = 0; i < target.vector.length; i++) {
			target.vector[i] /= largest;
		}
		return change;
	}

	/** @return the largest miss of all nodes now; NaN if there are no probabilities */
	private double measure() {
		double largest = 0;
		for (Target target : targets) {
			largest = Math.max(largest, target.miss()); // it keeps NaN; a comparison would lose it at the next node (#4423)
		}
		return largest;
	}

	/**
	 * The last node that was set is always on its numbers, so the message names every node that was off at any time in the last
	 * round. One that always fitted isn't named. If the tables ran down to 0 in the middle of a round, not every node was measured
	 * in it, so the round before counts too.
	 */
	private NewProbabilitiesException refused(boolean withOthers) {
		boolean isCut = Double.isNaN(lastMiss);
		List<NewProbabilitiesException.Number> off = new ArrayList<NewProbabilitiesException.Number>();
		for (Target target : targets) {
			if (!(target.worst <= CLOSE)) {
				off.add(target.number(target.worstState));
			} else if (isCut && !(target.worstBefore <= CLOSE)) {
				off.add(target.number(target.worstStateBefore));
			}
		}
		return NewProbabilitiesException.noFit(off, withOthers);
	}

	/** A finding on another node, as it is entered before each propagation. */
	private static final class Finding {
		private final TreeVariable node;
		private final int state;
		private final boolean isNegative;
		private final float[] vector;

		private Finding(TreeVariable node) {
			this.node = node;
			this.state = node.getEvidence();
			this.isNegative = node.isNegativeFinding();
			this.vector = node.getVectorFinding();
		}

		private void enter() {
			if (vector != null) {
				node.addVectorFinding(vector);
			} else {
				node.addFinding(state, isNegative);
			}
		}
	}

	private List<Finding> otherFindings() {
		List<Finding> others = new ArrayList<Finding>();
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasEvidence() && !isTarget(node) && !replaced.contains(node)) {
				if (((TreeVariable) node).hasLikelihood()) {
					throw new IllegalStateException("The likelihood of " + node.getName() + " must be propagated first");
				}
				others.add(new Finding((TreeVariable) node));
			}
		}
		return others;
	}

	private boolean isTarget(Node node) {
		for (Target target : targets) {
			if (target.node == node) {
				return true;
			}
		}
		return false;
	}

	/** Every step starts again from the compiled tables: rounding errors don't add up over the rounds. */
	private void propagate(List<Finding> others, boolean withVectors) {
		if (canceled != null && canceled.getAsBoolean()) {
			throw new CancellationException();
		}
		try {
			network.initialize();
			for (Finding other : others) {
				other.enter();
			}
			if (withVectors) {
				for (Target target : targets) {
					float[] vector = new float[target.vector.length];
					for (int i = 0; i < vector.length; i++) {
						vector[i] = (float) target.vector[i];
					}
					target.node.addVectorFinding(vector);
				}
			}
			network.updateEvidences(null, false); // the other nodes' probabilities aren't needed yet
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		for (Target target : targets) {
			target.node.updateMarginal();
		}
	}

	private boolean hasNoAnswer() {
		IJunctionTree tree = network.getJunctionTree();
		return tree instanceof JunctionTree
				&& (((JunctionTree) tree).isEvidenceImpossible() || ((JunctionTree) tree).isEvidenceTooImprobable());
	}

	/** @return puts the findings, the probabilities and the tables back as they are now */
	private Runnable remember() {
		List<Runnable> all = new ArrayList<Runnable>();
		for (Node node : network.getNodesCopy()) {
			if (node instanceof TreeVariable) {
				all.add(((TreeVariable) node).rememberFinding());
			}
		}
		IJunctionTree tree = network.getJunctionTree();
		for (Clique clique : tree.getCliques()) {
			all.add(remember(clique.getProbabilityFunction()));
			all.add(remember(clique.getUtilityTable()));
		}
		for (Separator separator : tree.getSeparators()) {
			all.add(remember(separator.getProbabilityFunction()));
			all.add(remember(separator.getUtilityTable()));
		}
		return () -> all.forEach(Runnable::run);
	}

	private static Runnable remember(PotentialTable table) {
		if (table == null) {
			return () -> { };
		}
		float[] values = Arrays.copyOf(table.getValues(), table.tableSize());
		return () -> System.arraycopy(values, 0, table.getValues(), 0, values.length);
	}
}
