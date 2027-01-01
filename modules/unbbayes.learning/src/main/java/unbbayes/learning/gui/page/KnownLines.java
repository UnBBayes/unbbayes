package unbbayes.learning.gui.page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import unbbayes.learning.StructureConstraints;

/**
 * The lines of <i>What you already know</i> ({@code docs/design/learning-2.md}), each a sentence: one variable <i>must
 * point to</i>, <i>can't point to</i> or <i>comes before</i> another.
 */
class KnownLines {

	/** Either side of a line can be this: <i>every other variable</i>. Not a name that a column can have. */
	static final String EVERY_OTHER = "\u0000every other";

	enum Kind {
		MUST, CANT, BEFORE
	}

	/** One line. A side that nobody chose yet is null, and the line says nothing until both are chosen. */
	static final class Line {
		String first, second;
		Kind kind = Kind.MUST;

		Line() {
		}

		Line(String first, Kind kind, String second) {
			this.first = first;
			this.kind = kind;
			this.second = second;
		}

		/** @return the pairs of variables that the line is about, {@link #EVERY_OTHER} spelled out */
		List<String[]> pairs(List<String> variables) {
			List<String[]> pairs = new ArrayList<String[]>();
			if (first == null || second == null) {
				return pairs;
			}
			for (String from : side(first, variables)) {
				for (String to : side(second, variables)) {
					if (!from.equals(to)) {
						pairs.add(new String[] { from, to });
					}
				}
			}
			return pairs;
		}

		private static List<String> side(String name, List<String> variables) {
			return EVERY_OTHER.equals(name) ? variables : Arrays.asList(name);
		}
	}

	final List<Line> lines = new ArrayList<Line>();

	/**
	 * @param variables the variables that are learned, for <i>every other variable</i>
	 * @return what the learner has to obey. <i>Comes before</i> is kept for each pair, never as tiers, which would also
	 *         say something about variables that no line puts together.
	 */
	StructureConstraints constraints(List<String> variables) {
		StructureConstraints known = new StructureConstraints();
		for (Line line : lines) {
			for (String[] pair : line.pairs(variables)) {
				if (line.kind == Kind.MUST) {
					known.require(pair[0], pair[1]);
				} else if (line.kind == Kind.CANT) {
					known.forbid(pair[0], pair[1]);
				} else {
					known.comesBefore(pair[0], pair[1]);
				}
			}
		}
		return known;
	}

	/** Takes what a settings file knows, one line a pair. */
	void fill(StructureConstraints known, List<String> variables) {
		lines.clear();
		for (String[] arc : known.getRequiredArcs()) {
			lines.add(new Line(arc[0], Kind.MUST, arc[1]));
		}
		for (String[] arc : known.getForbiddenArcs()) {
			lines.add(new Line(arc[0], Kind.CANT, arc[1]));
		}
		for (String first : variables) {
			for (String later : variables) {
				if (!first.equals(later) && known.isBefore(first, later)) {
					lines.add(new Line(first, Kind.BEFORE, later));
				}
			}
		}
	}

	/** @return how many different pairs the lines of this kind are about */
	int count(Kind kind, List<String> variables) {
		Set<List<String>> pairs = new LinkedHashSet<List<String>>();
		for (Line line : lines) {
			if (line.kind == kind) {
				for (String[] pair : line.pairs(variables)) {
					pairs.add(Arrays.asList(pair));
				}
			}
		}
		return pairs.size();
	}

	/**
	 * @param circle variables that lines put each before the next, and the last before the first
	 * @return whether the line is one of those that make the circle
	 */
	static boolean inCircle(Line line, List<String> variables, List<String> circle) {
		if (line.kind == Kind.CANT) {
			return false;
		}
		for (String[] pair : line.pairs(variables)) {
			int at = circle.indexOf(pair[0]);
			if (at >= 0 && circle.get((at + 1) % circle.size()).equals(pair[1])) {
				return true;
			}
		}
		return false;
	}
}
