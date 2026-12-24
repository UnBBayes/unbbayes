package unbbayes.prs.mebn.ssbn;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Tells whether a propagated SSBN has an answer for its findings, for a window that shows its numbers (#3185). When the findings can't all be true,
 * the junction tree leaves only zeros and gives no warning. {@link HeadlessMebn} refuses such findings with an error; a window keeps them, says so,
 * and shows other numbers than zeros.
 *
 * <p>Both ask the same double-precision pass, {@link LogPosterior}. The core's own check, new in 4.51.1, isn't used: MEBN also runs on older cores.
 *
 * <pre>
 * Set&lt;Node&gt; negative = FindingsCheck.negativeFindings(net); // before propagate(), which overwrites what tells them apart
 * algorithm.propagate();
 * Outcome outcome = FindingsCheck.check(algorithm, net, negative);
 * </pre>
 */
public final class FindingsCheck {

	/** What {@link FindingsCheck#check} found. */
	public enum Outcome {
		/** The network shows an answer, or there is no telling: another algorithm than the junction tree computed it. */
		ANSWERED,
		/** The findings have probability exactly 0: they can't all be true. */
		IMPOSSIBLE,
		/** The findings are possible, or that can't be told, but the junction tree's floats can't hold the numbers. */
		TOO_IMPROBABLE
	}

	private FindingsCheck() {
	}

	/**
	 * The nodes whose finding is "not this state". Only the marginals tell them from "this state", and only until the next propagation, on every core
	 * before 4.51.1.
	 *
	 * @param net the network, with its findings entered and not yet propagated
	 * @return those nodes; empty for findings of the knowledge base, which are never of this kind
	 */
	public static Set<Node> negativeFindings(ProbabilisticNetwork net) {
		Set<Node> negative = new HashSet<Node>();
		for (Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode) {
				ProbabilisticNode p = (ProbabilisticNode) n;
				if (p.hasEvidence() && !p.hasLikelihood() && p.getMarginalAt(p.getEvidence()) == 0) {
					negative.add(n);
				}
			}
		}
		return negative;
	}

	/**
	 * To call after a propagation. If there is no answer, this also puts back numbers that can be shown: the nodes with a finding show it, and the
	 * others show their probabilities without any findings. The findings themselves stay, so that removing one and propagating again works.
	 *
	 * @param algorithm the algorithm that propagated
	 * @param net       the network it propagated
	 * @param negative  what {@link #negativeFindings} gave before the propagation; null for none
	 * @return whether the network shows an answer for its findings
	 */
	public static Outcome check(IInferenceAlgorithm algorithm, ProbabilisticNetwork net, Set<Node> negative) {
		if (!(algorithm instanceof JunctionTreeAlgorithm)) {
			return Outcome.ANSWERED; // a sampler's zeros say nothing about the findings
		}
		ProbabilisticNode unanswered = firstWithoutNumbers(net);
		if (unanswered == null) {
			return Outcome.ANSWERED; // nearly always: the pass below runs only when the window would show zeros
		}
		Set<Node> not = negative == null ? Collections.<Node>emptySet() : negative;
		Outcome outcome = Outcome.TOO_IMPROBABLE;
		try {
			if (LogPosterior.of(net, unanswered, not).logWeight == Double.NEGATIVE_INFINITY) {
				outcome = Outcome.IMPOSSIBLE;
			}
		} catch (RuntimeException e) {
			// the pass can't run here, so "can't all be true" would be a guess
		} catch (OutOfMemoryError e) {
			// the same
		}
		showWithoutFindings(net, not);
		return outcome;
	}

	/** @return a node whose probabilities add up to 0 or are not numbers; null if there is none */
	private static ProbabilisticNode firstWithoutNumbers(ProbabilisticNetwork net) {
		for (Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode && n.getStatesSize() > 0) {
				double sum = 0;
				for (int i = 0; i < n.getStatesSize(); i++) {
					sum += ((ProbabilisticNode) n).getMarginalAt(i);
				}
				if (!(sum > 0)) { // also true for NaN
					return (ProbabilisticNode) n;
				}
			}
		}
		return null;
	}

	/** Cores before 4.51.1 also read a finding from the marginals when they propagate again, so zeros left there would stay for good. */
	private static void showWithoutFindings(ProbabilisticNetwork net, Set<Node> negative) {
		for (Node n : net.getNodes()) {
			if (!(n instanceof ProbabilisticNode)) {
				continue;
			}
			ProbabilisticNode p = (ProbabilisticNode) n;
			p.restoreMarginal();
			if (p.hasEvidence() && !p.hasLikelihood()) {
				p.addFinding(p.getEvidence(), negative.contains(p));
			}
		}
	}
}
