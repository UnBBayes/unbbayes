package unbbayes.learning.api;

import static unbbayes.learning.api.LearningSetting.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningProblem.Kind;

/**
 * What to learn, from which data and how. It can't change; {@link #toBuilder()} makes another one from it. Whatever isn't
 * set has the recommended value, which {@link LearningSetting} names.
 *
 * <pre>
 * LearningRequest request = LearningRequest.of(data).method(LearningMethod.TABU).score(LearningScore.BDEU).build();
 * </pre>
 *
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningRequest {

	/** The most cells a table may get from required arcs alone: its states times those of its required parents. */
	public static final int MOST_CELLS = 1 << 20;

	private final LearningData data;
	private final List<String> variables;
	private final LearningMethod method;
	/** Only the settings that somebody set. */
	private final Map<LearningSetting, Object> settings;
	private final Map<String, Integer> mostParentsOf;
	private final StructureConstraints knowledge;

	private LearningRequest(Builder from) {
		data = from.data;
		variables = Collections.unmodifiableList(new ArrayList<String>(from.variables));
		method = from.method;
		settings = new EnumMap<LearningSetting, Object>(from.settings);
		mostParentsOf = Collections.unmodifiableMap(new LinkedHashMap<String, Integer>(from.mostParentsOf));
		knowledge = from.knowledge.copy();
	}

	/** @return a request to fill in, for all the variables of the data */
	public static Builder of(LearningData data) {
		return new Builder(data);
	}

	/** @return a new request to change, which starts as this one */
	public Builder toBuilder() {
		Builder builder = new Builder(data);
		builder.variables = new ArrayList<String>(variables);
		builder.method = method;
		builder.settings.putAll(settings);
		builder.mostParentsOf.putAll(mostParentsOf);
		builder.knowledge = knowledge.copy();
		return builder;
	}

	/** @return the data */
	public LearningData getData() {
		return data;
	}

	/** @return the variables to learn, in the order of the data */
	public List<String> getVariables() {
		return variables;
	}

	/** @return how the arcs are found */
	public LearningMethod getMethod() {
		return method;
	}

	/** @return a copy of the facts that the arcs must obey; empty if there are none */
	public StructureConstraints getKnowledge() {
		return knowledge.copy();
	}

	/** @return whether somebody set it; otherwise its getter gives the recommended value */
	public boolean isSet(LearningSetting setting) {
		return settings.containsKey(setting) || setting == MOST_PARENTS && !mostParentsOf.isEmpty();
	}

	/** @see LearningSetting#SCORE */
	public LearningScore getScore() {
		return get(SCORE, LearningScore.BIC);
	}

	/** @see LearningSetting#EQUIVALENT_ROWS */
	public double getEquivalentRows() {
		return get(EQUIVALENT_ROWS, 1.0);
	}

	/** @see LearningSetting#MOST_PARENTS */
	public int getMostParents() {
		return get(MOST_PARENTS, 10);
	}

	/** @return the most parents for one variable: its own limit, or else the one for all of them */
	public int getMostParents(String variable) {
		Integer own = mostParentsOf.get(variable);
		return own == null ? getMostParents() : own;
	}

	/** @return the order that was set, or else the order of the data */
	public List<String> getOrder() {
		return get(ORDER, variables);
	}

	/** @see LearningSetting#LEAST_GAIN */
	public double getLeastGain() {
		return get(LEAST_GAIN, 1.0);
	}

	/** @see LearningSetting#SIGNIFICANCE */
	public double getSignificance() {
		return get(SIGNIFICANCE, 0.05);
	}

	/** @see LearningSetting#LIMIT_SPARSE_TESTS */
	public boolean isLimitSparseTests() {
		return get(LIMIT_SPARSE_TESTS, true);
	}

	/** @return empty for no limit
	 * @see LearningSetting#MOST_CONDITIONS */
	public OptionalInt getMostConditions() {
		return whole(MOST_CONDITIONS);
	}

	/** @return empty for the method's own limit, if it has one
	 * @see LearningSetting#MOST_STEPS */
	public OptionalInt getMostSteps() {
		return whole(MOST_STEPS);
	}

	/** @see LearningSetting#TURNING */
	public boolean isTurning() {
		return get(TURNING, true);
	}

	/** @see LearningSetting#TABU_LENGTH */
	public int getTabuLength() {
		return get(TABU_LENGTH, 10);
	}

	/** @see LearningSetting#STEPS_WITHOUT_GAIN */
	public int getStepsWithoutGain() {
		return get(STEPS_WITHOUT_GAIN, 10);
	}

	/** @see LearningSetting#RESTARTS */
	public int getRestarts() {
		return get(RESTARTS, 0);
	}

	/** @see LearningSetting#CHANGES_AT_RESTART */
	public int getChangesAtRestart() {
		return get(CHANGES_AT_RESTART, 1);
	}

	/** @see LearningSetting#RESAMPLES */
	public int getResamples() {
		return get(RESAMPLES, method.isAveraged() ? 50 : 200);
	}

	/** @see LearningSetting#SHARE_TO_KEEP */
	public double getShareToKeep() {
		return get(SHARE_TO_KEEP, 0.5);
	}

	/** @see LearningSetting#SEED */
	public long getSeed() {
		return get(SEED, 1L);
	}

	@SuppressWarnings("unchecked") // each setter of the builder puts the type that the getter asks for
	private <T> T get(LearningSetting setting, T recommended) {
		Object value = settings.get(setting);
		return value == null ? recommended : (T) value;
	}

	private OptionalInt whole(LearningSetting setting) {
		Object value = settings.get(setting);
		return value == null ? OptionalInt.empty() : OptionalInt.of((Integer) value);
	}

	/**
	 * Looks for problems with the data, the method and the facts. {@link LearningRun#learn()} does it too.
	 *
	 * @return the problems, first those that stop the run; empty if there are none
	 */
	public List<LearningProblem> check() {
		List<LearningProblem> problems = new ArrayList<LearningProblem>();
		checkData(problems);
		checkMethod(problems);
		checkKnowledge(problems);
		if (method == LearningMethod.K2) {
			checkOrder(problems);
		}
		List<LearningProblem> sorted = new ArrayList<LearningProblem>();
		for (boolean stops : new boolean[] { true, false }) {
			for (LearningProblem problem : problems) {
				if (problem.stopsRun() == stops) {
					sorted.add(problem);
				}
			}
		}
		return Collections.unmodifiableList(sorted);
	}

	private void checkData(List<LearningProblem> problems) {
		if (variables.isEmpty()) {
			report(problems, Kind.NO_VARIABLES);
		}
		if (data.getCaseCount() == 0) { // no rows, or every count is 0
			report(problems, Kind.NO_ROWS);
			return;
		}
		if (data.getCaseCount() > Integer.MAX_VALUE) {
			report(problems, Kind.TOO_MANY_CASES);
		}
		for (String variable : variables) {
			int states = data.getStates(variable).size();
			if (data.getMissingCount(variable) == data.getRowCount()) {
				report(problems, Kind.NO_VALUES, variable);
			} else if (states == 1) {
				report(problems, Kind.ONE_STATE, variable);
			}
		}
		Optional<String> count = data.getSuggestedCountColumn();
		if (count.isPresent() && variables.contains(count.get())) {
			report(problems, Kind.COUNT_COLUMN, count.get());
		}
	}

	private void checkMethod(List<LearningProblem> problems) {
		for (LearningSetting setting : LearningSetting.values()) {
			boolean used = method.getSettings().contains(setting)
					&& (setting != EQUIVALENT_ROWS || getScore() == LearningScore.BDEU)
					&& (setting != CHANGES_AT_RESTART || getRestarts() > 0);
			if (isSet(setting) && !used) {
				problems.add(new LearningProblem(Kind.SETTING_NOT_USED, Collections.<String>emptyList(), setting));
			}
		}
		if (!knowledge.isEmpty() && !method.obeysKnowledge()) {
			report(problems, Kind.KNOWLEDGE_NOT_OBEYED);
		}
		if (method.isAveraged() && getResamples() == 0) {
			report(problems, Kind.NO_RESAMPLES);
		}
		List<String> withGaps = new ArrayList<String>();
		for (String variable : variables) {
			if (data.getMissingCount(variable) > 0) {
				withGaps.add(variable);
			}
		}
		if (!withGaps.isEmpty() && !method.learnsWithGaps()) {
			report(problems, Kind.GAPS, withGaps.toArray(new String[0]));
		}
	}

	/** Whether the parents that are required give the variable a table of more than {@link #MOST_CELLS}. */
	private boolean tooLarge(String variable) {
		long cells = 0;
		for (String[] arc : knowledge.getRequiredArcs()) {
			if (arc[1].equals(variable) && variables.contains(arc[0]) && variables.contains(variable)) {
				cells = (cells == 0 ? data.getStates(variable).size() : cells) * data.getStates(arc[0]).size();
				if (cells > MOST_CELLS) {
					return true; // before the product can grow past what a long holds
				}
			}
		}
		return false;
	}

	private void checkKnowledge(List<LearningProblem> problems) {
		Set<String> mentioned = new LinkedHashSet<String>();
		for (List<String> tier : knowledge.getTiers()) {
			mentioned.addAll(tier);
		}
		for (String[] arc : knowledge.getForbiddenArcs()) {
			mentioned.addAll(Arrays.asList(arc));
		}
		for (String[] arc : knowledge.getRequiredArcs()) {
			mentioned.addAll(Arrays.asList(arc));
			if (!knowledge.isAllowed(arc[0], arc[1])) {
				report(problems, Kind.REQUIRED_AND_FORBIDDEN, arc);
			}
		}
		for (String variable : variables) {
			if (tooLarge(variable)) {
				report(problems, Kind.TABLE_TOO_LARGE, variable);
			}
		}
		mentioned.removeAll(variables);
		for (String unknown : mentioned) {
			report(problems, Kind.UNKNOWN_VARIABLE, unknown);
		}
		List<String> circle = knowledge.getRequiredCircle();
		if (!circle.isEmpty()) {
			report(problems, Kind.CIRCLE, circle.toArray(new String[0]));
			return;
		}
		circle = knowledge.getCircle();
		boolean known = circle.size() == 2 && (knowledge.isRequired(circle.get(0), circle.get(1))
				|| knowledge.isRequired(circle.get(1), circle.get(0))); // reported above as required and forbidden
		if (!circle.isEmpty() && !known) {
			report(problems, Kind.CIRCLE_WITH_ORDER, circle.toArray(new String[0]));
		}
	}

	private void checkOrder(List<LearningProblem> problems) {
		if (!isSet(ORDER)) {
			report(problems, Kind.ORDER_NOT_SET);
		}
		List<String> missing = new ArrayList<String>(variables);
		missing.removeAll(getOrder());
		if (!missing.isEmpty()) {
			report(problems, Kind.ORDER_INCOMPLETE, missing.toArray(new String[0]));
			return;
		}
		List<String> order = orderToUse();
		for (int first = 0; first < order.size(); first++) {
			for (int second = first + 1; second < order.size(); second++) {
				String earlier = order.get(first), later = order.get(second);
				if (knowledge.isRequired(later, earlier) || knowledge.isBefore(later, earlier)
						|| isInEarlierTier(later, earlier)) {
					report(problems, Kind.ORDER_AGAINST_KNOWLEDGE, later, earlier);
				}
			}
		}
	}

	private boolean isInEarlierTier(String one, String other) {
		boolean seen = false;
		for (List<String> tier : knowledge.getTiers()) {
			if (seen && tier.contains(other)) {
				return true;
			}
			seen |= tier.contains(one);
		}
		return false;
	}

	/**
	 * @return the learned variables in the order for K2. An order that somebody set is used as it is. Otherwise the tiers of
	 *         the facts come first, as {@link StructureConstraints#orderVariables} puts them
	 */
	List<String> orderToUse() {
		List<String> order = new ArrayList<String>();
		if (!isSet(ORDER)) {
			for (List<String> tier : knowledge.getTiers()) {
				for (String variable : variables) {
					if (tier.contains(variable)) {
						order.add(variable);
					}
				}
			}
		}
		for (String variable : getOrder()) {
			if (variables.contains(variable) && !order.contains(variable)) {
				order.add(variable);
			}
		}
		return order;
	}

	/** @return whether a learned variable has a missing value */
	boolean hasGaps() {
		for (String variable : variables) {
			if (data.getMissingCount(variable) > 0) {
				return true;
			}
		}
		return false;
	}

	/** The request's own facts, without a copy, for the run. */
	StructureConstraints knowledge() {
		return knowledge;
	}

	private static void report(List<LearningProblem> problems, Kind kind, String... variables) {
		problems.add(new LearningProblem(kind, Arrays.asList(variables), null));
	}

	@Override
	public String toString() {
		return method + " on " + variables.size() + " variables, " + data.getRowCount() + " rows, seed " + getSeed();
	}

	/**
	 * Fills in a request. A value that is never right, such as a negative number of resamples, is an
	 * {@link IllegalArgumentException} at once. Everything else is told by {@link LearningRequest#check()}.
	 * <p>
	 * <b>Preview: may change until Learning 2.0.</b>
	 */
	public static final class Builder {

		private final LearningData data;
		private List<String> variables;
		private LearningMethod method = LearningMethod.GES;
		private final Map<LearningSetting, Object> settings = new EnumMap<LearningSetting, Object>(LearningSetting.class);
		private final Map<String, Integer> mostParentsOf = new LinkedHashMap<String, Integer>();
		private StructureConstraints knowledge = new StructureConstraints();

		private Builder(LearningData data) {
			require(data != null, "There are no data");
			this.data = data;
			variables = new ArrayList<String>(data.getNames());
		}

		/** @param names the variables to learn; the others are left out. By default, all of them */
		public Builder variables(Collection<String> names) {
			for (String name : names) {
				data.indexOf(name);
			}
			variables = new ArrayList<String>(data.getNames());
			variables.retainAll(names);
			return this;
		}

		/** @param method how to find the arcs; {@link LearningMethod#GES} by default */
		public Builder method(LearningMethod method) {
			require(method != null, "There is no method");
			this.method = method;
			return this;
		}

		/** @param facts the arcs that must or can't be there, and any order; a copy is kept */
		public Builder knowledge(StructureConstraints facts) {
			knowledge = facts == null ? new StructureConstraints() : facts.copy();
			return this;
		}

		/** @see LearningSetting#SCORE */
		public Builder score(LearningScore score) {
			require(score != null, "There is no score");
			return set(SCORE, score);
		}

		/** @see LearningSetting#EQUIVALENT_ROWS */
		public Builder equivalentRows(double rows) {
			require(rows > 0 && !Double.isInfinite(rows), "The equivalent rows must be more than 0");
			return set(EQUIVALENT_ROWS, rows);
		}

		/** @see LearningSetting#MOST_PARENTS */
		public Builder mostParents(int number) {
			return setWhole(MOST_PARENTS, number, 0);
		}

		/** Sets the limit for one variable, instead of the one for all of them. */
		public Builder mostParents(String variable, int number) {
			data.indexOf(variable);
			require(number >= 0, MOST_PARENTS + " must be at least 0");
			mostParentsOf.put(variable, number);
			return this;
		}

		/** @param names every learned variable, from first to last. Names that aren't learned are passed over
		 * @see LearningSetting#ORDER */
		public Builder order(List<String> names) {
			for (String name : names) {
				data.indexOf(name);
			}
			require(new LinkedHashSet<String>(names).size() == names.size(), "The order has a variable twice");
			return set(ORDER, Collections.unmodifiableList(new ArrayList<String>(names)));
		}

		/** @see LearningSetting#LEAST_GAIN */
		public Builder leastGain(double gain) {
			require(gain >= 0 && !Double.isInfinite(gain), "The least gain must be at least 0");
			return set(LEAST_GAIN, gain);
		}

		/** @see LearningSetting#SIGNIFICANCE */
		public Builder significance(double level) {
			require(level > 0 && level < 1, "The significance level must be between 0 and 1");
			return set(SIGNIFICANCE, level);
		}

		/** @see LearningSetting#LIMIT_SPARSE_TESTS */
		public Builder limitSparseTests(boolean yes) {
			return set(LIMIT_SPARSE_TESTS, yes);
		}

		/** @see LearningSetting#MOST_CONDITIONS */
		public Builder mostConditions(int number) {
			return setWhole(MOST_CONDITIONS, number, 0);
		}

		/** @see LearningSetting#MOST_STEPS */
		public Builder mostSteps(int number) {
			return setWhole(MOST_STEPS, number, 0);
		}

		/** @see LearningSetting#TURNING */
		public Builder turning(boolean yes) {
			return set(TURNING, yes);
		}

		/** @see LearningSetting#TABU_LENGTH */
		public Builder tabuLength(int number) {
			return setWhole(TABU_LENGTH, number, 0);
		}

		/** @see LearningSetting#STEPS_WITHOUT_GAIN */
		public Builder stepsWithoutGain(int number) {
			return setWhole(STEPS_WITHOUT_GAIN, number, 1);
		}

		/** @see LearningSetting#RESTARTS */
		public Builder restarts(int number) {
			return setWhole(RESTARTS, number, 0);
		}

		/** @see LearningSetting#CHANGES_AT_RESTART */
		public Builder changesAtRestart(int number) {
			return setWhole(CHANGES_AT_RESTART, number, 1);
		}

		/** @param number 0 for only the arcs, which is much faster
		 * @see LearningSetting#RESAMPLES */
		public Builder resamples(int number) {
			return setWhole(RESAMPLES, number, 0);
		}

		/** @see LearningSetting#SHARE_TO_KEEP */
		public Builder shareToKeep(double share) {
			require(share >= 0 && share < 1, "The share to keep must be at least 0 and less than 1");
			return set(SHARE_TO_KEEP, share);
		}

		/** @see LearningSetting#SEED */
		public Builder seed(long seed) {
			return set(SEED, seed);
		}

		/** Goes back to the recommended value of a setting. */
		public Builder reset(LearningSetting setting) {
			settings.remove(setting);
			if (setting == MOST_PARENTS) {
				mostParentsOf.clear();
			}
			return this;
		}

		/** @return the request */
		public LearningRequest build() {
			return new LearningRequest(this);
		}

		private Builder set(LearningSetting setting, Object value) {
			settings.put(setting, value);
			return this;
		}

		private Builder setWhole(LearningSetting setting, int value, int least) {
			require(value >= least, setting + " must be at least " + least);
			return set(setting, value);
		}

		private static void require(boolean right, String otherwise) {
			if (!right) {
				throw new IllegalArgumentException(otherwise);
			}
		}
	}
}
