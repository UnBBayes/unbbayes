package unbbayes.learning.constraint;

import java.util.List;

import unbbayes.learning.StructureConstraints;

/** Which directions of a network are sure, when some are already known (#3130, #3131). */
public final class KnownDirections {

	private KnownDirections() {
	}

	/**
	 * The directions that the data and the facts fix (Meek 1995): the network's equivalence class, then the facts, then all
	 * four of Meek's rules. {@link PCStable#applyMeekRules} has the first three. The fourth is needed only with facts.
	 *
	 * @param network a network that obeys the facts
	 * @return the same connections; those that could point either way are undirected
	 */
	public static Pdag of(Pdag network, StructureConstraints facts) {
		Pdag sure = network.toCpdag();
		if (facts.isEmpty()) {
			return sure;
		}
		List<String> names = sure.getNames();
		for (String from : names) {
			for (String to : names) {
				if (!from.equals(to) && sure.isUndirected(from, to)
						&& (facts.isRequired(from, to) || !facts.isAllowed(to, from))) {
					sure.addDirected(from, to);
				}
			}
		}
		applyAllRules(sure);
		return sure;
	}

	/** Gives a direction to each connection where the sure ones leave only one (Meek's four rules). */
	public static void applyAllRules(Pdag graph) {
		do {
			PCStable.applyMeekRules(graph);
		} while (applyFourthRule(graph));
	}

	/** a - b becomes a -> b if there are c and d with a - c -> d -> b, a joined to d, and b not joined to c. */
	private static boolean applyFourthRule(Pdag graph) {
		int n = graph.size();
		for (int a = 0; a < n; a++) {
			for (int b = 0; b < n; b++) {
				if (a == b || !graph.isUndirected(a, b)) {
					continue;
				}
				for (int c = 0; c < n; c++) {
					if (c == a || c == b || !graph.isUndirected(a, c) || graph.isAdjacent(b, c)) {
						continue;
					}
					for (int d = 0; d < n; d++) {
						if (d != a && d != b && d != c && graph.isAdjacent(a, d) && graph.isDirected(c, d)
								&& graph.isDirected(d, b) && !graph.hasDirectedPath(b, a)) {
							graph.addDirected(a, b);
							return true;
						}
					}
				}
			}
		}
		return false;
	}
}
