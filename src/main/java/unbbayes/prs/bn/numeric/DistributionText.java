package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import unbbayes.prs.bn.numeric.Tokens.Kind;
import unbbayes.prs.bn.numeric.Tokens.Token;

/**
 * A number's distribution as the text that a user reads and types (#2804, docs/design/numeric-nodes.md, <i>As text</i>). The
 * language is that of {@link NumericParser}; this class writes one case per line, lets the text follow the ends of the scale, and
 * says what lines can't show.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class DistributionText {

	/** Why {@link DistributionLine#of} can't take a distribution apart. */
	public enum Obstacle {
		/** an <i>or</i> in a condition */
		OR,
		/** a case inside a case */
		CASE_INSIDE,
		/** <code>bins { ... }</code> */
		PROBABILITIES,
		/** a <code>truncate</code> that isn't a normal kept between the ends of the scale */
		TRUNCATE,
		/** a formula in the chances of a node with states */
		FORMULA,
		/** any other condition than the ones of {@link DistributionLine.Relation} */
		CONDITION
	}

	/** What stands at a place of a text that can't be read. */
	public static final class Place {
		private final String name;
		private final int end;
		private final String compared;
		private final boolean distribution;

		private Place(String name, int end, String compared, boolean distribution) {
			this.name = name;
			this.end = end;
			this.compared = compared;
			this.distribution = distribution;
		}

		/** @return the name there, without back-quotes, or null if there is something else */
		public String getName() {
			return name;
		}

		/** @return where the name ends in the text */
		public int getEnd() {
			return end;
		}

		/** @return the node that is compared with this name, as in <code>Type = press</code>, or null */
		public String getCompared() {
			return compared;
		}

		/** @return whether a distribution has to stand there */
		public boolean isDistribution() {
			return distribution;
		}
	}

	/** A longer case has its distribution on the next line, so that its numbers are seen without scrolling. */
	public static final int WIDTH = 60;

	/** @return whether a line has <code>bins { ... }</code>: steps that somebody wrote, so that UnBBayes doesn't choose them */
	public static boolean hasBins(NodeDistribution distribution) {
		boolean[] found = new boolean[1];
		distribution.eachBody(body -> found[0] |= body instanceof NodeDistribution.Bins);
		return found[0];
	}

	/** @return whether it is a word of the language itself, such as <code>or</code>, and not the name of a distribution or function */
	public static boolean isKeyword(String word) {
		return Tokens.isKeyword(word);
	}

	private DistributionText() {
	}

	/** @return the text, with each case on a line or two of its own; {@link NumericParser#numeric} reads the same distribution from it */
	public static String write(NodeDistribution distribution) {
		return write(distribution, "\n");
	}

	private static String write(NodeDistribution distribution, String newLine) {
		if (!(distribution instanceof NodeDistribution.Case)) {
			return distribution.toString();
		}
		NodeDistribution.Case cases = (NodeDistribution.Case) distribution;
		String inside = newLine + "  ";
		StringBuilder text = new StringBuilder("case {");
		for (int i = 0; i < cases.conditions.size(); i++) {
			text.append(arm(cases.conditions.get(i).toString(), cases.bodies.get(i), inside)).append(';');
		}
		return text.append(arm("else", cases.bodies.get(cases.conditions.size()), inside)).append(newLine).append('}').toString();
	}

	private static String arm(String condition, NodeDistribution body, String newLine) {
		String line = newLine + condition + " -> " + write(body, newLine);
		boolean fits = body instanceof NodeDistribution.Case || line.length() <= WIDTH; // the new line counts for the ; at the end
		return fits ? line : newLine + condition + " ->" + newLine + "  " + write(body, newLine);
	}

	/**
	 * Lets each normal distribution end where the scale does, as the lines do: a normal without ends gets those of the scale, and
	 * one that ended where the scale did before ends where it does now. One that is cut off elsewhere stays as it is.
	 * @param before the scale for which the text was written
	 * @param now the scale it is for
	 */
	public static NodeDistribution withEnds(NodeDistribution distribution, NumericType before, NumericType now) {
		if (distribution instanceof NodeDistribution.Case) {
			NodeDistribution.Case cases = (NodeDistribution.Case) distribution;
			List<NodeDistribution> bodies = new ArrayList<NodeDistribution>();
			cases.bodies.forEach(each -> bodies.add(withEnds(each, before, now)));
			return new NodeDistribution.Case(cases.conditions, bodies);
		}
		NodeDistribution inner = distribution;
		if (distribution instanceof NodeDistribution.Truncate) {
			NodeDistribution.Truncate kept = (NodeDistribution.Truncate) distribution;
			if (!DistributionLine.isAt(kept, before)) {
				return distribution;
			}
			inner = kept.inner;
		}
		if (!(inner instanceof NodeDistribution.Normal)) {
			return distribution;
		}
		boolean open = Double.isInfinite(now.getLow()) && Double.isInfinite(now.getHigh());
		return open ? inner : new NodeDistribution.Truncate(inner, new Expression.Constant(now.getLow(), -1),
				new Expression.Constant(now.getHigh(), -1));
	}

	/** @return the first thing in the text that lines can't show, or null if they can show all of it */
	public static Obstacle obstacle(NodeDistribution distribution, NumericType type) {
		return DistributionLine.of(distribution, type) != null ? null : obstacle(distribution, body ->
				DistributionLine.line(Collections.<DistributionLine.Part>emptyList(), body, type) != null ? null
						: body instanceof NodeDistribution.Bins ? Obstacle.PROBABILITIES : Obstacle.TRUNCATE);
	}

	/** As {@link #obstacle(NodeDistribution, NumericType)}, for a node with these states. */
	public static Obstacle obstacle(NodeDistribution distribution, List<String> states) {
		return DistributionLine.of(distribution, states) != null ? null : obstacle(distribution, body -> body.getParents().isEmpty() ? null
				: Obstacle.FORMULA);
	}

	private static Obstacle obstacle(NodeDistribution distribution, Function<NodeDistribution, Obstacle> inBody) {
		List<Condition> conditions = Collections.emptyList();
		List<NodeDistribution> bodies = Collections.singletonList(distribution);
		if (distribution instanceof NodeDistribution.Case) {
			conditions = ((NodeDistribution.Case) distribution).conditions;
			bodies = ((NodeDistribution.Case) distribution).bodies;
		}
		for (int i = 0; i < bodies.size(); i++) {
			if (i < conditions.size() && !DistributionLine.addParts(conditions.get(i), new ArrayList<DistributionLine.Part>())) {
				return hasOr(conditions.get(i)) ? Obstacle.OR : Obstacle.CONDITION;
			}
			NodeDistribution body = bodies.get(i);
			Obstacle obstacle = body instanceof NodeDistribution.Case ? Obstacle.CASE_INSIDE : inBody.apply(body);
			if (obstacle != null) {
				return obstacle;
			}
		}
		throw new IllegalStateException(distribution.toString()); // of() looks at the same parts
	}

	private static boolean hasOr(Condition condition) {
		if (condition instanceof Condition.Not) {
			return hasOr(((Condition.Not) condition).inner);
		}
		return condition instanceof Condition.Both && (!((Condition.Both) condition).and || hasOr(((Condition.Both) condition).left)
				|| hasOr(((Condition.Both) condition).right));
	}

	/** @param position where the text can't be read, from {@link NumericModelException#getPosition()} */
	public static Place place(String text, int position) {
		List<Token> before = Tokens.split(text.substring(0, position)); // it was read so far
		int count = before.size() - 1; // the last one is the end
		Token last = count > 0 ? before.get(count - 1) : null;
		Token beforeLast = count > 1 ? before.get(count - 2) : null;
		boolean distribution = last == null || last.is("->") || last.is("lpd2")
				|| last.is("(") && beforeLast != null && beforeLast.is("truncate");
		boolean compared = last != null && (last.is("=") || last.is("!=")) && beforeLast != null
				&& (beforeLast.kind == Kind.NAME || beforeLast.kind == Kind.QUOTED);
		int end = position;
		String name = null;
		if (position < text.length() && text.charAt(position) == '`') {
			end = text.indexOf('`', position + 1) + 1;
			name = end > 0 ? text.substring(position + 1, end - 1) : null;
		} else if (position < text.length() && Character.isLetter(text.charAt(position))) {
			while (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')) {
				end++;
			}
			name = text.substring(position, end);
		}
		return new Place(name, end, compared ? beforeLast.text : null, distribution);
	}
}
