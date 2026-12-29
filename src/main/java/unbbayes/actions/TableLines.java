package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.StateLine;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;

/**
 * Reads a table that somebody typed as lines with limits (#2804, docs/design/numeric-nodes.md). Steps of the number above that have
 * the same chances are one step of the lines, so the lines say exactly what the table says.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it.
 */
public final class TableLines {

	/** More lines than this are no easier to read than the table. */
	public static final int MOST = 40;

	/** Why lines can't show a table. */
	public enum Obstacle {
		/** the chances differ by two or more numbers */
		SEVERAL_NUMBERS,
		/** the chances of a column don't add up to 100 % */
		NOT_FULL,
		/** more than {@link TableLines#MOST} lines */
		TOO_MANY
	}

	private final CaseLines lines;
	private final Obstacle obstacle;

	private TableLines(CaseLines lines, Obstacle obstacle) {
		this.lines = lines;
		this.obstacle = obstacle;
	}

	/** @return the lines, or null if there is an obstacle */
	public CaseLines getLines() {
		return lines;
	}

	/** @return why there are no lines, or null */
	public Obstacle getObstacle() {
		return obstacle;
	}

	/** @return the numbers above whose steps have different chances in this table; empty if the table is calculated */
	public static List<Node> numbersIn(Node node) {
		return node.getParents().stream().filter(each -> NumericNodes.isNumber(each) && NumberOrStates.depends(node, each))
				.collect(Collectors.toList());
	}

	/**
	 * @param node a node with states whose table isn't calculated
	 * @param parents the nodes above, as the lines name them
	 */
	public static TableLines of(ProbabilisticNode node, List<Parent> parents, Locale locale) {
		List<Node> numbers = numbersIn(node);
		if (numbers.size() > 1) {
			return new TableLines(null, Obstacle.SEVERAL_NUMBERS);
		}
		PotentialTable table = node.getProbabilityFunction();
		List<String> states = NetworkSession.states(node);
		for (int column = 0; column < table.tableSize(); column += states.size()) {
			if (Math.abs(Arrays.stream(column(table, column, states.size())).sum() - 1) > 1e-6) { // as the engine does
				return new TableLines(null, Obstacle.NOT_FULL);
			}
		}
		List<Node> choosing = node.getParents().stream().filter(each -> !NumericNodes.isNumber(each) && NumberOrStates.depends(node, each))
				.collect(Collectors.toList());
		Node number = numbers.isEmpty() ? null : numbers.get(0);
		Map<List<Condition>, List<StateLine>> cases = new LinkedHashMap<List<Condition>, List<StateLine>>();
		if (!addCases(table, states, choosing, number, new ArrayList<Condition>(), 0, cases, locale)) {
			return new TableLines(null, Obstacle.TOO_MANY);
		}
		List<StateLine> lines = join(new ArrayList<List<StateLine>>(cases.values()), new ArrayList<List<Condition>>(cases.keySet()));
		return lines.size() > MOST ? new TableLines(null, Obstacle.TOO_MANY)
				: new TableLines(CaseLines.ofStates(states, lines, parents, locale), null);
	}

	/** @return the probabilities, with the digits that were typed: 0.07 and not 0.07000000029802322 */
	private static double[] column(PotentialTable table, int cell, int states) {
		double[] column = new double[states];
		for (int i = 0; i < states; i++) {
			column[i] = Double.parseDouble(Float.toString(table.getValue(cell + i)));
		}
		return column;
	}

	/**
	 * Adds the steps of each case.
	 * @param cell the first cell of the case that has been chosen so far
	 * @return false if there are too many
	 */
	private static boolean addCases(PotentialTable table, List<String> states, List<Node> choosing, Node number, List<Condition> when,
			int cell, Map<List<Condition>, List<StateLine>> cases, Locale locale) {
		if (when.size() < choosing.size()) {
			Node next = choosing.get(when.size());
			for (int state = 0; state < next.getStatesSize(); state++) {
				List<Condition> longer = new ArrayList<Condition>(when);
				longer.add(Condition.state(next.getName(), Relation.IS, next.getStateAt(state)));
				if (!addCases(table, states, choosing, number, longer, cell + state * step(table, next), cases, locale)) {
					return false;
				}
			}
			return true;
		}
		List<StateLine> steps = new ArrayList<StateLine>();
		if (number != null) {
			BinEdges edges = ((ProbabilisticNode) number).getNumericPart().getEdges();
			for (int bin = 0; bin < number.getStatesSize() - 1; bin++) {
				double[] here = column(table, cell + bin * step(table, number), states.size());
				if (!Arrays.equals(here, column(table, cell + (bin + 1) * step(table, number), states.size()))) {
					steps.add(new StateLine(Collections.singletonList(Condition.number(number.getName(), Relation.BELOW, "",
							CaseLines.write(edges.getEdge(bin + 1), locale))), here));
				}
			}
			cell += (number.getStatesSize() - 1) * step(table, number);
		}
		steps.add(new StateLine(Collections.<Condition>emptyList(), column(table, cell, states.size())));
		cases.put(when, steps);
		return steps.size() <= MOST && cases.size() <= MOST * MOST;
	}

	private static int step(PotentialTable table, Node parent) {
		return NumberOrStates.step(table, table.requireVariableIndex(parent));
	}

	/** The steps that most cases have become the last case, for all of them. */
	private static List<StateLine> join(List<List<StateLine>> cases, List<List<Condition>> when) {
		Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
		cases.forEach(each -> counts.merge(said(each), 1, Integer::sum));
		int most = Collections.max(counts.values());
		String rest = null; // of several, the last one
		for (Map.Entry<String, Integer> each : counts.entrySet()) {
			rest = each.getValue() == most ? each.getKey() : rest;
		}
		List<StateLine> lines = new ArrayList<StateLine>();
		List<StateLine> last = null;
		for (int i = 0; i < cases.size(); i++) {
			if (said(cases.get(i)).equals(rest)) {
				last = cases.get(i);
				continue;
			}
			for (StateLine step : cases.get(i)) {
				List<Condition> all = new ArrayList<Condition>(when.get(i));
				all.addAll(step.when);
				lines.add(new StateLine(all, step.chances));
			}
		}
		lines.addAll(last);
		return lines;
	}

	private static String said(List<StateLine> steps) {
		return steps.stream().map(each -> (each.when.isEmpty() ? "" : each.when.get(0).getHigh()) + Arrays.toString(each.chances))
				.collect(Collectors.joining(";"));
	}
}
