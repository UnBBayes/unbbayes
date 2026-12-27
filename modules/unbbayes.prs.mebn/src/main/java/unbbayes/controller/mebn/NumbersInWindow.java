package unbbayes.controller.mebn;

import java.util.Locale;
import java.util.Map;

import unbbayes.actions.CaseLines;
import unbbayes.controller.SENController;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ssbn.NumberNetwork;
import unbbayes.prs.mebn.ssbn.SSBN;

/**
 * The answer to a question whose network has numbers, for the MEBN window (#2595). The core's cards and list of nodes show the curve, the average and
 * the sign \u2248 of a number. They take them from the {@link SENController} of their window, so such a network gets one.
 */
final class NumbersInWindow {

	private final SSBN ssbn;
	private final SENController controller;

	private NumbersInWindow(SSBN ssbn, NetworkWindow window) {
		this.ssbn = ssbn;
		this.controller = new SENController((ProbabilisticNetwork) ssbn.getNetwork(), window);
		this.controller.setInferenceAlgorithm(ssbn.getAlgorithm());
	}

	/**
	 * Calculates the network without its findings, for the picture of a number before them, and then with them again.
	 * @return null for a network without a number
	 */
	static NumbersInWindow of(SSBN ssbn, NetworkWindow window) {
		if (ssbn == null || ssbn.getNumbers() == null || !(ssbn.getAlgorithm() instanceof JunctionTreeAlgorithm)) {
			return null;
		}
		NumbersInWindow numbers = new NumbersInWindow(ssbn, window);
		try {
			numbers.controller.runCompilation();
			numbers.nameStates(); // afterwards, because the scripts of the helper nodes have the old names
			ssbn.reinitializeSSBN();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e); // the same calculation has just worked
		}
		return numbers;
	}

	boolean isAbout(Network network) {
		return ssbn.getNetwork() == network;
	}

	SENController getController() {
		return controller;
	}

	/** @param counts false if the nodes show the probabilities without any finding */
	void show(boolean counts) {
		controller.showFindings(counts);
	}

	/** @return whether a number was observed. Then the network has no probability of its findings, because a number has a density */
	boolean isAnyObserved() {
		return ssbn.getNumbers().hasObservedNumber();
	}

	/**
	 * Enters the observed numbers again if somebody took one back or chose another state of it in the window. The formulas of its children have its
	 * value already, so without it the answer would be wrong.
	 * @return what to tell the user, or null if nobody did that
	 */
	String keepObserved() {
		String changed = null;
		for (Map.Entry<ProbabilisticNode, NumericType> each : ssbn.getNumbers().getObservedNumbers().entrySet()) {
			ProbabilisticNode node = each.getKey();
			if (!node.hasEvidence() || node.getEvidence() != 0 || node.isNegativeFinding() || node.hasLikelihood()) {
				node.resetLikelihood();
				node.resetEvidence();
				node.addFinding(0);
				changed = changed == null ? NumberNetwork.text("ObservedNumberStays", node.getStateAt(0)) : changed;
			}
		}
		return changed;
	}

	/** The states that the core and {@link NumberNetwork} gave to an observed number and to a helper node, in words. */
	private void nameStates() {
		for (Map.Entry<ProbabilisticNode, NumericType> each : ssbn.getNumbers().getObservedNumbers().entrySet()) {
			Node node = each.getKey();
			node.setStateAt(write(Double.parseDouble(node.getStateAt(0))) + unit(each.getValue()), 0);
			node.setStateAt(NumberNetwork.text("AnyOtherValue"), 1);
		}
		for (Map.Entry<Node, BinEdges> each : ssbn.getNumbers().getHelperRanges().entrySet()) {
			for (int i = 0; i < each.getKey().getStatesSize(); i++) {
				each.getKey().setStateAt(range(each.getValue(), i), i);
			}
		}
	}

	/**
	 * @return such as "30 or less", "above 20 to 30" or "above 30". For real numbers it doesn't matter to which side 30 itself belongs, because it alone
	 * has no probability, and the core doesn't keep it apart
	 */
	static String range(BinEdges edges, int range) {
		NumericType type = edges.getType();
		boolean whole = type.isWhole();
		double from = edges.getEdge(range);
		double to = whole ? edges.getEdge(range + 1) - 1 : edges.getEdge(range + 1);
		if (range == 0) {
			return NumberNetwork.text("OrLess", write(to) + unit(type));
		}
		if (range == edges.getBinCount() - 1) {
			return NumberNetwork.text(whole ? "OrMore" : "Above", write(from) + unit(type));
		}
		return whole && from == to ? write(from) + unit(type) : NumberNetwork.text(whole ? "FromTo" : "AboveTo", write(from), write(to) + unit(type));
	}

	private static String write(double value) {
		return CaseLines.write(value, Locale.getDefault());
	}

	private static String unit(NumericType type) {
		return type.getUnit() == null ? "" : " " + type.getUnit();
	}
}
