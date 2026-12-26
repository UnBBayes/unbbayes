package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import java.util.function.UnaryOperator;

import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Line;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;

/**
 * The lines of a distribution as a table with one row for each case, which is a combination of the states above (issue #2804,
 * docs/design/numeric-nodes.md). The lines stay what the network has: a change in some cases gives other {@link CaseLines}. So a
 * table that nobody changed has exactly the lines from before. The last node above changes fastest from row to row. It knows no
 * window. Instances can't be changed.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class CaseTable {

	/** Why there is no table. */
	public enum Obstacle {
		/** no node with states is above, so there is one case */
		ONE_CASE,
		/** lines can't show the distribution, or a condition names something that isn't there */
		NO_LINES,
		/** a line has a condition on a number, which isn't about whole cases */
		CONDITION_ON_NUMBER,
		/** more than {@link CaseTable#MOST_CASES} */
		TOO_MANY
	}

	/** A table has at most so many cases. */
	public static final int MOST_CASES = CaseLines.MOST_COUNTED;

	private final CaseLines lines;
	/** the nodes above that have states */
	private final List<Parent> parents;
	/** after how many cases the state of each node changes */
	private final int[] steps;
	/** the line of each case */
	private final int[] lineOf;

	private CaseTable(CaseLines lines, List<Parent> parents) {
		this.lines = lines;
		this.parents = parents;
		this.steps = new int[parents.size()];
		int count = 1;
		for (int i = parents.size() - 1; i >= 0; i--) {
			steps[i] = count;
			count *= parents.get(i).getStates().size();
		}
		this.lineOf = new int[count];
		Arrays.fill(lineOf, -1);
		for (int line = 0; line < lines.getLines().size(); line++) {
			int now = line;
			new Box(lines.getWhen(line)).all(each -> {
				if (lineOf[each] < 0) {
					lineOf[each] = now;
				}
				return true;
			});
		}
	}

	/** @return why these lines have no table, or null if they have one */
	public static Obstacle obstacle(CaseLines lines) {
		if (lines.getLines().isEmpty()) {
			return Obstacle.NO_LINES;
		}
		if (lines.getCaseCount() < 2) {
			return Obstacle.ONE_CASE;
		}
		for (Line line : lines.getLines()) {
			for (Condition each : line.when) {
				Parent parent = lines.getParents().stream().filter(one -> one.getName().equals(each.getParent())).findFirst().orElse(null);
				if (parent == null || each.isState() == parent.isNumber() || each.isState() && !parent.getStates().contains(each.getState())) {
					return Obstacle.NO_LINES;
				}
			}
		}
		if (lines.getLines().stream().anyMatch(line -> line.when.stream().anyMatch(each -> !each.isState()))) {
			return Obstacle.CONDITION_ON_NUMBER;
		}
		return lines.getCaseCount() > CaseLines.MOST_COUNTED ? Obstacle.TOO_MANY : null;
	}

	/** @return the cases of these lines, or null if there is an {@link #obstacle}; a formula in them may be wrong */
	public static CaseTable of(CaseLines lines) {
		if (obstacle(lines) != null) {
			return null;
		}
		List<Parent> parents = new ArrayList<Parent>(lines.getParents());
		parents.removeIf(Parent::isNumber);
		return new CaseTable(lines, Collections.unmodifiableList(parents));
	}

	/** @return the lines that the table shows */
	public CaseLines getLines() {
		return lines;
	}

	/** @return the nodes above that have states; each has a column */
	public List<Parent> getParents() {
		return parents;
	}

	public int getCaseCount() {
		return lineOf.length;
	}

	/** @return the state that this node, by its place in {@link #getParents()}, has in the case */
	public String getState(int which, int parent) {
		return parents.get(parent).getStates().get(state(which, parent));
	}

	private int state(int which, int parent) {
		return which / steps[parent] % parents.get(parent).getStates().size();
	}

	/** @return the line that the case uses */
	public int getLine(int which) {
		return lineOf[which];
	}

	/** @param cases these get another average or start, for example, and may be wrong then */
	public CaseLines with(Collection<Integer> cases, Field field, String text) {
		return with(cases, each -> each.with(field, text.trim()));
	}

	/** @return the lines with another shape in these cases; the numbers follow as in {@link CaseLines#withShape(int, Shape)} */
	public CaseLines withShape(Collection<Integer> cases, Shape shape) {
		Map<Integer, Line> now = new HashMap<Integer, Line>(); // for each line that has another shape there
		return change(cases, which -> now.computeIfAbsent(lineOf[which],
				line -> lines.getShape(line) == shape ? lines.getLines().get(line) : lines.withShape(line, shape).getLines().get(line)));
	}

	private CaseLines with(Collection<Integer> cases, UnaryOperator<Line> change) {
		return change(cases, which -> change.apply(lines.getLines().get(lineOf[which])));
	}

	/**
	 * Changes several cells at once, as a paste does.
	 * @param cells the new texts of each case
	 * @param shapes the new shape of each case that gets one
	 */
	public CaseLines with(Map<Integer, Map<Field, String>> cells, Map<Integer, Shape> shapes) {
		Set<Integer> cases = new TreeSet<Integer>(cells.keySet());
		cases.addAll(shapes.keySet());
		Map<List<Object>, Line> shaped = new HashMap<List<Object>, Line>(); // for each line and its new shape
		return change(cases, which -> {
			int from = lineOf[which];
			Shape shape = shapes.getOrDefault(which, lines.getShape(from));
			Line line = shaped.computeIfAbsent(Arrays.<Object>asList(from, shape), each -> lines.withShape(from, shape).getLines().get(from));
			for (Map.Entry<Field, String> each : cells.getOrDefault(which, Collections.<Field, String>emptyMap()).entrySet()) {
				line = line.with(each.getKey(), each.getValue().trim());
			}
			return line;
		});
	}

	// ---- from cases to lines

	/** What the lines say for their cases, without the conditions: each different thing has a number. */
	private static final class Sayings {
		private final List<Line> all = new ArrayList<Line>();
		private final Map<List<Object>, Integer> numbers = new HashMap<List<Object>, Integer>();

		int numberOf(Line line) {
			return numbers.computeIfAbsent(Arrays.<Object>asList(line.shape, line.first, line.second), each -> {
				all.add(line);
				return all.size() - 1;
			});
		}
	}

	private interface Change {
		Line of(int which);
	}

	/** @return the lines with something else in these cases */
	private CaseLines change(Collection<Integer> cases, Change change) {
		Sayings says = new Sayings();
		int[] ofLines = lines.getLines().stream().mapToInt(says::numberOf).toArray();
		int[] wanted = Arrays.stream(lineOf).map(line -> ofLines[line]).toArray();
		boolean changed = false;
		for (int which : cases) {
			int now = says.numberOf(change.of(which));
			changed |= now != wanted[which];
			wanted[which] = now;
		}
		if (!changed) {
			return lines;
		}
		List<Said> kept = keepingLines(says, ofLines, wanted);
		List<Said> anew = kept.size() > 3 && wanted.length <= MOST_ANEW ? anew(wanted, kept.size() / 2) : null;
		List<Line> result = new ArrayList<Line>();
		for (Said each : anew == null ? kept : anew) {
			Line line = says.all.get(each.says);
			result.add(new Line(each.when, line.shape, line.first, line.second, line.read));
		}
		return lines.withLines(result);
	}

	/** With more cases, finding short lines anew would take too long. */
	private static final int MOST_ANEW = 2000;

	/** A line while it is made. */
	private static final class Said {
		final Box box;
		final List<Condition> when;
		int says;
		/** whether it can go if the cases don't need it */
		boolean optional;

		Said(Box box, List<Condition> when, int says) {
			this.box = box;
			this.when = when;
			this.says = says;
			this.optional = true;
		}
	}

	/**
	 * The lines stay as the user has them. A line whose cases all changed alike says the new thing. For other changes there are
	 * new lines above them, as few as are found by widening their conditions. A new or changed line that says what the lines below
	 * it say anyway goes away, so that a change back leaves nothing behind.
	 */
	private List<Said> keepingLines(Sayings says, int[] ofLines, int[] wanted) {
		List<Said> old = new ArrayList<Said>();
		for (int line = 0; line < lines.getLines().size(); line++) {
			old.add(new Said(new Box(lines.getWhen(line)), lines.getWhen(line), ofLines[line])); // with the user's own conditions
		}
		int[][] counts = new int[old.size()][];
		for (int i = 0; i < wanted.length; i++) {
			int line = lineOf[i];
			counts[line] = counts[line] == null ? new int[says.all.size()] : counts[line];
			counts[line][wanted[i]]++;
		}
		for (int line = 0; line < counts.length; line++) {
			Said said = old.get(line);
			if (counts[line] != null && counts[line][said.says] == 0) { // none of its cases says that any more
				int most = 0;
				for (int i = 1; i < says.all.size(); i++) {
					most = counts[line][i] > counts[line][most] ? i : most;
				}
				said.says = most;
			}
			said.optional = counts[line] != null; // a line that was never used is the user's own affair
		}
		List<Said> all = new ArrayList<Said>();
		BitSet taken = new BitSet();
		for (int i = 0; i < wanted.length; i++) {
			if (!taken.get(i) && old.get(lineOf[i]).says != wanted[i]) {
				Box box = widest(i, wanted, taken);
				all.add(new Said(box, box.when(), wanted[i]));
				box.all(each -> {
					taken.set(each);
					return true;
				});
			}
		}
		int added = all.size();
		all.addAll(old);
		prune(all, added, wanted.length, ofLines);
		return all;
	}

	/** Takes out the lines that no case needs: new ones, and old ones that say something else now or lost all their cases. */
	private void prune(List<Said> all, int added, int size, int[] ofLines) {
		List<Said> gone = new ArrayList<Said>();
		int[] by = new int[size];
		Arrays.fill(by, -1);
		List<List<Integer>> cases = new ArrayList<List<Integer>>();
		for (int line = 0; line < all.size(); line++) {
			List<Integer> own = new ArrayList<Integer>();
			int now = line;
			all.get(line).box.all(each -> {
				if (by[each] < 0) {
					by[each] = now;
					own.add(each);
				}
				return true;
			});
			cases.add(own);
		}
		for (int line = 0; line < all.size() - 1; line++) {
			Said said = all.get(line);
			boolean changed = line < added || said.says != ofLines[line - added];
			if (!said.optional || !changed && !cases.get(line).isEmpty()) {
				continue;
			}
			int[] next = new int[cases.get(line).size()];
			boolean needed = false;
			for (int i = 0; i < next.length && !needed; i++) {
				int below = line + 1;
				while (!all.get(below).box.contains(cases.get(line).get(i))) {
					below++;
				}
				next[i] = below;
				needed = all.get(below).says != said.says;
			}
			if (!needed) {
				gone.add(said);
				for (int i = 0; i < next.length; i++) {
					cases.get(next[i]).add(cases.get(line).get(i));
				}
			}
		}
		all.removeAll(gone);
	}

	/**
	 * Makes lines as if there were none: always the one next that takes the most cases.
	 * @return null if there are more than so many
	 */
	private List<Said> anew(int[] wanted, int most) {
		List<Said> all = new ArrayList<Said>();
		BitSet taken = new BitSet();
		while (true) {
			Map<Integer, Integer> first = new LinkedHashMap<Integer, Integer>(); // where each thing is said first
			for (int i = taken.nextClearBit(0); i < wanted.length; i = taken.nextClearBit(i + 1)) {
				first.putIfAbsent(wanted[i], i);
			}
			if (all.size() + first.size() > most) {
				return null;
			}
			if (first.size() == 1) {
				List<Condition> none = Collections.emptyList();
				all.add(new Said(new Box(none), none, first.keySet().iterator().next()));
				return all;
			}
			Box best = null;
			int bestCount = 0;
			int says = 0;
			for (Map.Entry<Integer, Integer> each : first.entrySet()) {
				Box box = widest(each.getValue(), wanted, taken);
				int[] count = new int[1];
				box.all(one -> {
					count[0] += taken.get(one) ? 0 : 1;
					return true;
				});
				if (count[0] > bestCount) {
					best = box;
					bestCount = count[0];
					says = each.getKey();
				}
			}
			all.add(new Said(best, best.when(), says));
			best.all(one -> {
				taken.set(one);
				return true;
			});
		}
	}

	/** @return conditions around this case that hold only where the same is wanted, or where a line above takes the case */
	private Box widest(int seed, int[] wanted, BitSet taken) {
		IntPredicate fits = each -> taken.get(each) || wanted[each] == wanted[seed];
		Box best = null;
		int bestCount = 0;
		for (int start = 0; start < parents.size(); start++) { // which node is widened first makes a difference
			Box box = new Box(seed);
			for (int i = 0; i < parents.size(); i++) {
				box.widen((start + i) % parents.size(), fits);
			}
			int count = box.size();
			if (count > bestCount) {
				best = box;
				bestCount = count;
			}
		}
		return best;
	}

	/** Conditions as the states that they leave to each node. */
	private final class Box {
		private final boolean[][] allowed = new boolean[parents.size()][];

		/** all cases for which the conditions hold */
		Box(List<Condition> when) {
			for (int i = 0; i < allowed.length; i++) {
				List<String> states = parents.get(i).getStates();
				allowed[i] = new boolean[states.size()];
				for (int state = 0; state < allowed[i].length; state++) {
					boolean fits = true;
					for (Condition each : when) {
						fits &= !each.getParent().equals(parents.get(i).getName())
								|| each.getState().equals(states.get(state)) == (each.getRelation() == Relation.IS);
					}
					allowed[i][state] = fits;
				}
			}
		}

		/** this case alone */
		Box(int which) {
			for (int i = 0; i < allowed.length; i++) {
				allowed[i] = new boolean[parents.get(i).getStates().size()];
				allowed[i][state(which, i)] = true;
			}
		}

		boolean contains(int which) {
			for (int i = 0; i < allowed.length; i++) {
				if (!allowed[i][state(which, i)]) {
					return false;
				}
			}
			return true;
		}

		int size() {
			int size = 1;
			for (boolean[] each : allowed) {
				size *= count(each);
			}
			return size;
		}

		private int count(boolean[] some) {
			int count = 0;
			for (boolean each : some) {
				count += each ? 1 : 0;
			}
			return count;
		}

		/** @return whether all cases in it pass; it stops at the first one that doesn't */
		boolean all(IntPredicate test) {
			return all(0, 0, test);
		}

		private boolean all(int parent, int before, IntPredicate test) {
			if (parent == allowed.length) {
				return test.test(before);
			}
			for (int state = 0; state < allowed[parent].length; state++) {
				if (allowed[parent][state] && !all(parent + 1, before + state * steps[parent], test)) {
					return false;
				}
			}
			return true;
		}

		/** Leaves this node every state, or every one but one, if all cases then still fit. */
		void widen(int parent, IntPredicate fits) {
			boolean[] own = allowed[parent];
			allowed[parent] = new boolean[own.length];
			Arrays.fill(allowed[parent], true);
			if (all(fits)) {
				return;
			}
			for (int without = own.length - 1; without >= 0 && own.length > 2; without--) {
				if (!own[without]) {
					allowed[parent][without] = false;
					if (all(fits)) {
						return;
					}
					allowed[parent][without] = true;
				}
			}
			allowed[parent] = own;
		}

		/** @return the conditions; a node that was named twice in a line may need several */
		List<Condition> when() {
			List<Condition> when = new ArrayList<Condition>();
			for (int i = 0; i < allowed.length; i++) {
				List<String> states = parents.get(i).getStates();
				int count = count(allowed[i]);
				for (int state = 0; state < allowed[i].length; state++) {
					if (count == 1 && allowed[i][state]) {
						when.add(Condition.state(parents.get(i).getName(), Relation.IS, states.get(state)));
					} else if (count != 1 && !allowed[i][state]) {
						when.add(Condition.state(parents.get(i).getName(), Relation.IS_NOT, states.get(state)));
					}
				}
			}
			return when;
		}
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof CaseTable && lines.equals(((CaseTable) other).lines) && Arrays.equals(lineOf, ((CaseTable) other).lineOf);
	}

	@Override
	public int hashCode() {
		return Objects.hash(lines);
	}
}
