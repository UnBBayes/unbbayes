package unbbayes.prs.id;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.ResourceController;

/**
 * Why a decision has no expected utilities yet (#3528). Everything that shows expected utilities asks {@link #of(Network)} first.
 * <p>
 * The engine's numbers for a decision D can be wrong, even larger than any utility of the network, if for <b>another</b> decision E
 * that is still open:
 * <ol>
 * <li>there is a finding below E, and</li>
 * <li>a chance node that is known when E is made isn't entered.</li>
 * </ol>
 * The best choice at E then depends on the node that isn't entered, and it also changes how probable each of its states is, given the
 * finding. The engine chooses for each state separately, which leaves that out. The condition only looks at the arcs and at what is
 * entered, never at the size of a number, so some right numbers are left out too.
 * <p>
 * A later decision also has none in a network where calculating them would take too long, until the earlier ones are made
 * ({@link OptionValues#areTooMany}). {@link #getUnknown()} and {@link #getFindings()} are empty then.
 * <p>
 * <b>What the numbers mean that are left,</b> all with the findings that are entered:
 * <table border="1">
 * <caption>Expected utility of an option of D</caption>
 * <tr><th>Case</th><th>Meaning</th></tr>
 * <tr><td>No finding below another open decision</td><td>The other decisions follow the best rule: they know the findings and whatever
 * will be seen by then.</td></tr>
 * <tr><td>A finding below another open decision E, and everything known at E is entered</td><td>The largest number that this option
 * gets with any option of E. Options that the findings rule out don't count.</td></tr>
 * </table>
 * For D itself, a finding below it makes its numbers a what-if: see {@link #findingsBelow}.
 */
public final class MissingUtilities {

	private final DecisionNode decision;
	private final List<Node> unknown;
	private final List<Node> findings;

	private MissingUtilities(DecisionNode decision, List<Node> unknown, List<Node> findings) {
		this.decision = decision;
		this.unknown = Collections.unmodifiableList(unknown);
		this.findings = Collections.unmodifiableList(findings);
	}

	/**
	 * @param network has its findings, propagated or not; it is only read
	 * @return the reason for each decision that has no expected utilities, in the order in which they are made. A decision that is made can be
	 *         one of them: then the number of its chosen option is missing. If two decisions are in the way, the reason is the earlier one
	 */
	public static Map<DecisionNode, MissingUtilities> of(Network network) {
		List<MissingUtilities> inTheWay = new ArrayList<MissingUtilities>();
		for (Node node : network.getNodes()) {
			if (node instanceof DecisionNode && !((DecisionNode) node).isMade()) {
				List<Node> findings = findingsBelow((DecisionNode) node);
				List<Node> unknown = findings.isEmpty() ? findings : unknownAt((DecisionNode) node);
				if (!unknown.isEmpty()) {
					inTheWay.add(new MissingUtilities((DecisionNode) node, unknown, findings));
				}
			}
		}
		Map<DecisionNode, MissingUtilities> result = new LinkedHashMap<DecisionNode, MissingUtilities>();
		// the order of the calculation, also where UnBBayes chose it (#4120); without one, before compiling, by what the arcs say
		List<DecisionNode> order = DecisionOrder.of(network.getNodes()).getDecisions();
		Comparator<DecisionNode> asMade = order.isEmpty() ? Comparator.comparing(node -> earlier(node).size())
				: Comparator.comparing(order::indexOf);
		inTheWay.sort(Comparator.comparing(reason -> reason.decision, asMade));
		List<DecisionNode> decisions = network.getNodes().stream().filter(DecisionNode.class::isInstance).map(DecisionNode.class::cast)
				.sorted(asMade).collect(Collectors.toList());
		for (DecisionNode node : decisions) {
			Optional<MissingUtilities> reason = inTheWay.stream().filter(other -> other.decision != node).findFirst();
			if (!reason.isPresent() && OptionValues.areTooMany(node)) {
				reason = decisions.stream().filter(other -> !other.isMade()).findFirst()
						.map(first -> new MissingUtilities(first, Collections.emptyList(), Collections.emptyList()));
			}
			reason.ifPresent(found -> result.put(node, found));
		}
		return result;
	}

	/**
	 * The findings that an open decision can still change. If there are any, its expected utilities answer a what-if and don't say which
	 * option to choose: each counts only the cases that end with these findings, so an option can look good because its bad cases are left
	 * out.
	 * @return the chance nodes below the decision with a finding or a likelihood, except those behind a decision that is made; none if
	 *         this decision itself is made
	 */
	public static List<Node> findingsBelow(DecisionNode decision) {
		List<Node> findings = new ArrayList<Node>();
		Set<Node> seen = new LinkedHashSet<Node>();
		List<Node> queue = new ArrayList<Node>();
		if (!decision.isMade()) {
			queue.add(decision);
		}
		while (!queue.isEmpty()) {
			for (INode child : queue.remove(0).getChildNodes()) {
				Node node = (Node) child;
				boolean made = node instanceof DecisionNode && ((DecisionNode) node).isMade();
				if (!made && seen.add(node)) {
					queue.add(node);
					if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).hasEvidence()) { // a likelihood counts too
						findings.add(node);
					}
				}
			}
		}
		return findings;
	}

	/** @return the chance nodes known when the decision is made, as nothing known before is forgotten, that have no certain state */
	private static List<Node> unknownAt(DecisionNode decision) {
		Set<Node> unknown = new LinkedHashSet<Node>();
		for (Node made : earlier(decision)) {
			for (INode parent : made.getParentNodes()) {
				if (parent instanceof ProbabilisticNode && !isEntered((ProbabilisticNode) parent)) {
					unknown.add((Node) parent);
				}
			}
		}
		return new ArrayList<Node>(unknown);
	}

	/** @return the decisions above this one, and this one */
	private static Set<Node> earlier(DecisionNode decision) {
		Set<Node> above = new LinkedHashSet<Node>(Collections.singleton(decision));
		List<Node> queue = new ArrayList<Node>(above);
		while (!queue.isEmpty()) {
			for (INode parent : queue.remove(0).getParentNodes()) {
				if (above.add((Node) parent)) {
					queue.add((Node) parent);
				}
			}
		}
		above.removeIf(node -> !(node instanceof DecisionNode));
		return above;
	}

	private static boolean isEntered(TreeVariable node) {
		return node.hasEvidence() && !node.hasLikelihood() && !node.isNegativeFinding() && node.getVectorFinding() == null;
	}

	/** @return the open decision that is in the way */
	public DecisionNode getDecision() {
		return decision;
	}

	/** @return what is known when that decision is made and isn't entered; none if the network is too large */
	public List<Node> getUnknown() {
		return unknown;
	}

	/** @return the findings that depend on that decision; none if the network is too large */
	public List<Node> getFindings() {
		return findings;
	}

	/**
	 * @param without the decision without numbers
	 * @param nameOf how to write a node
	 * @param locale {@link Locale#ROOT} for English, whatever the language of the computer is
	 * @return a sentence that says what the user can do about it
	 */
	public String getText(DecisionNode without, Function<Node, String> nameOf, Locale locale) {
		String name = nameOf.apply(decision);
		if (findings.isEmpty()) {
			return text("utilitiesTooMany", locale, nameOf.apply(without), name);
		}
		return text("utilitiesMissing", locale, nameOf.apply(without), name,
				unknown.size() > 2 ? text("utilitiesMissingEnterAll", locale, name)
						: text("utilitiesMissingEnter", locale, names(unknown, nameOf, locale)),
				findings.size() > 2 ? text("utilitiesMissingRemoveAll", locale, name)
						: text("utilitiesMissingRemove", locale, names(findings, nameOf, locale)));
	}

	/**
	 * @param findings {@link #findingsBelow} the decision; at least one
	 * @return why no option of this decision is the best
	 */
	public static String getNoBestText(DecisionNode decision, List<Node> findings, Function<Node, String> nameOf, Locale locale) {
		return text("noBestOption", locale, nameOf.apply(decision), findings.size() > 2 ? text("noBestOptionSome", locale)
				: text("noBestOptionOn", locale, names(findings, nameOf, locale)));
	}

	private static String names(List<Node> nodes, Function<Node, String> nameOf, Locale locale) {
		String first = nameOf.apply(nodes.get(0));
		return nodes.size() == 1 ? first : text("twoNames", locale, first, nameOf.apply(nodes.get(1)));
	}

	private static String text(String key, Locale locale, Object... values) {
		ResourceBundle texts = ResourceController.newInstance().getBundle(BnResources.class.getName(), locale,
				MissingUtilities.class.getClassLoader());
		return MessageFormat.format(texts.getString(key), values);
	}
}
