package unbbayes.controller;

import java.util.LinkedHashSet;
import java.text.MessageFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import unbbayes.actions.CaseLines;
import unbbayes.actions.NumberAnswer;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.NewProbabilitiesException;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.TableTooLargeException;
import unbbayes.prs.id.DecisionNode;
import unbbayes.util.ResourceController;

/** Why something that was observed of a number can't be used, in words for the user (#4031, docs/design/numeric-nodes.md). */
final class NumberRefusals {

	private NumberRefusals() {
	}

	private static String word(String key, Object... values) {
		return MessageFormat.format(ResourceController.RS_GUI.getString(key), values);
	}

	private static String written(double value) {
		return CaseLines.write(value, Locale.getDefault());
	}

	/** @return why the finding can't be used, before anything is calculated; null if nothing speaks against it yet */
	static String check(ProbabilisticNode number, NumericFinding finding, WindowAnswer answer) {
		DecisionNode open = openDecisionAbove(number);
		if (open != null) {
			return word("observeDecideFirst", open.getLabel());
		}
		NumericType type = number.getNumericPart().getType();
		double low = finding.getLow();
		double high = finding.getHigh();
		if (type.isWhole() && (isBroken(low) || isBroken(high))) {
			return word("numberProblem.NOT_WHOLE");
		}
		if (finding.isValue() ? !type.contains(low) : high < type.getLow() || low > type.getHigh()) {
			return outside(number, type);
		}
		NumberAnswer before = answer.getNumberBefore(number);
		if (!finding.isValue() && before != null && before.getLikelyStep() != null) { // nothing is known inside its steps
			double end = type.isWhole() ? high + 1 : high;
			if (low > type.getLow() && !isEdge(number, low) || high < type.getHigh() && !isEdge(number, end)) {
				return stepsOnly(number, type);
			}
		}
		return null;
	}

	private static boolean isBroken(double value) {
		return !Double.isInfinite(value) && value != Math.rint(value);
	}

	private static boolean isEdge(ProbabilisticNode number, double value) {
		return number.getNumericPart().getEdges().isEdge(value);
	}

	private static String outside(ProbabilisticNode number, NumericType type) {
		if (Double.isInfinite(type.getLow()) || Double.isInfinite(type.getHigh())) {
			return Double.isInfinite(type.getHigh()) ? word("observeBelowLowest", number.getLabel(), written(type.getLow()) + unit(type))
					: word("observeAboveHighest", number.getLabel(), written(type.getHigh()) + unit(type));
		}
		return word("observeOutside", number.getLabel(), written(type.getLow()), written(type.getHigh()) + unit(type));
	}

	private static String unit(NumericType type) {
		return type.getUnit() == null ? "" : " " + type.getUnit();
	}

	/** @return which ends a range can have in a number that has only the probability of each of its steps */
	private static String stepsOnly(ProbabilisticNode number, NumericType type) {
		List<String> begins = edges(number, type, 0);
		if (begins.isEmpty()) {
			return word("observeOneStep", number.getLabel());
		}
		if (type.isWhole()) { // the next step begins at 20, so this one ends with 19
			return word(begins.size() == 1 ? "observeWholeStepsOne" : "observeWholeSteps", number.getLabel(), together("observeOr", begins),
					together("observeOr", edges(number, type, 1)));
		}
		return word(begins.size() == 1 ? "observeStepsOne" : "observeStepsOnly", number.getLabel(), together("observeAnd", begins));
	}

	/** @return <i>20, 50 and 80</i> */
	private static String together(String key, List<String> all) {
		int last = all.size() - 1;
		return last == 0 ? all.get(0) : word(key, String.join(", ", all.subList(0, last)), all.get(last));
	}

	/** @return where the steps of a number begin or end, without the ends of its scale, less so much */
	private static List<String> edges(ProbabilisticNode number, NumericType type, int less) {
		List<String> all = new ArrayList<String>();
		BinEdges steps = number.getNumericPart().getEdges();
		for (int i = 0; i <= steps.getBinCount(); i++) {
			double edge = steps.getEdge(i);
			if (!Double.isInfinite(edge) && edge > type.getLow() && edge < type.getHigh()) {
				all.add(written(edge - less));
			}
		}
		return all;
	}

	/**
	 * @throws NumericModelException if a decision above the number is open. A finding below an open decision has another probability under
	 *             each option, so there is no single belief to show
	 */
	static void checkDecided(ProbabilisticNode number) {
		DecisionNode open = openDecisionAbove(number);
		if (open != null) {
			throw new NumericModelException(word("observeDecideFirst", open.getLabel()));
		}
	}

	/** @return the nearest open decision that the number depends on, by a way that no made decision interrupts; or null */
	private static DecisionNode openDecisionAbove(Node number) {
		Deque<Node> next = new ArrayDeque<Node>();
		Set<Node> seen = new LinkedHashSet<Node>();
		next.add(number);
		while (!next.isEmpty()) {
			for (INode each : next.remove().getParentNodes()) {
				Node parent = (Node) each;
				if (parent instanceof DecisionNode) {
					if (!((DecisionNode) parent).hasEvidence()) {
						return (DecisionNode) parent;
					}
				} else if (seen.add(parent)) {
					next.add(parent);
				}
			}
		}
		return null;
	}

	/** @return what to say if the calculation with the finding refused it */
	static String textOf(RuntimeException refusal, ProbabilisticNode number, NumericFinding finding) {
		if (refusal instanceof TableTooLargeException && finding != null) {
			String name = ((TableTooLargeException) refusal).getNodeName();
			name = name.equals(number.getName()) ? number.getLabel() : name;
			double low = finding.getLow();
			double high = finding.getHigh();
			boolean both = !Double.isInfinite(low) && !Double.isInfinite(high) && !finding.isValue();
			return both ? word("observeTooLargeEnds", written(low), written(high), name)
					: word("observeTooLargeEnd", written(Double.isInfinite(low) ? high : low), name);
		}
		return textOf(refusal);
	}

	/** @return what to say if there is no answer for the evidence of a window */
	static String textOf(Exception refusal) {
		if (refusal instanceof ImpossibleEvidenceException && !(refusal instanceof NewProbabilitiesException)) {
			// the engine's own words can name what it calculates with
			return ((ImpossibleEvidenceException) refusal).isTooImprobable() ? word("observeTooUnlikely")
					: ResourceController.newInstance().getBundle(unbbayes.prs.bn.resources.BnResources.class.getName())
							.getString("impossibleEvidence");
		}
		return refusal.getMessage();
	}
}
