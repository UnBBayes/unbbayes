package unbbayes.learning.gui.page;

import unbbayes.learning.StructureConstraints;
import java.util.function.Function;
import java.util.function.Supplier;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningProblem;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningScore;
import unbbayes.learning.api.LearningSetting;

/**
 * What the person chose in step 3, <i>Learn</i>, with no window: the method, the score, the text of each setting as it
 * was typed, and the order for K2. {@link #applyTo(LearningRequest.Builder)} puts them into a request.
 */
public class LearnChoices {

	/** What a text field takes. */
	enum Takes {
		WHOLE_FROM_0, WHOLE_FROM_1, EMPTY_OR_WHOLE, ANY_WHOLE, MORE_THAN_0, FROM_0, BETWEEN_0_AND_1, PERCENT
	}

	/** Why a text can't be used: a key of the page's words and the number that goes into it. */
	static final class Wrong {
		final String key;
		final Object argument;

		Wrong(String key, Object argument) {
			this.key = key;
			this.argument = argument;
		}
	}

	/** The settings under <i>More settings</i>, in the order they show; the others stand in the card of the method. */
	static final List<LearningSetting> MORE = Collections.unmodifiableList(Arrays.asList(LearningSetting.MOST_PARENTS,
			LearningSetting.MOST_STEPS, LearningSetting.RESAMPLES, LearningSetting.SEED, LearningSetting.TURNING,
			LearningSetting.TABU_LENGTH, LearningSetting.STEPS_WITHOUT_GAIN, LearningSetting.RESTARTS,
			LearningSetting.CHANGES_AT_RESTART, LearningSetting.MOST_CONDITIONS, LearningSetting.EQUIVALENT_ROWS));

	private static final BigInteger MOST = BigInteger.valueOf(Integer.MAX_VALUE);

	LearningMethod method = LearningMethod.GES;
	LearningScore score = LearningScore.BIC;
	/** <i>Check how often each arc comes back</i>. */
	boolean checkShares = true;
	/** <i>Also try turning arcs</i>. */
	boolean turning = true;
	/** <i>No limit (may be slow)</i>, for sparse tests. */
	boolean noLimit;
	/** Null until somebody moves a variable or says that the order is right. */
	private List<String> order;
	private final Map<LearningSetting, String> typed = new EnumMap<LearningSetting, String>(LearningSetting.class);
	/** The averaged method has its own number of resamples: there it says how often it learns. */
	private String averagedResamples;

	/** @return the score that the request gets: the chosen one, or BIC where the chosen one doesn't suit the method */
	LearningScore score() {
		return scores(method).contains(score) ? score : LearningScore.BIC;
	}

	/** GES shows directions as open, which only a score that rates both equally can do; K2 is offered those too. */
	static List<LearningScore> scores(LearningMethod method) {
		List<LearningScore> scores = new ArrayList<LearningScore>();
		if (!method.getSettings().contains(LearningSetting.SCORE)) {
			return scores;
		}
		boolean equalOnly = method == LearningMethod.GES || method == LearningMethod.K2;
		for (LearningScore score : LearningScore.values()) {
			if (!equalOnly || score.ratesBothDirectionsEqually()) {
				scores.add(score);
			}
		}
		return scores;
	}

	/** @return whether the method has this setting on the page now */
	boolean uses(LearningSetting setting) {
		if (!method.getSettings().contains(setting)) {
			return false;
		}
		// for a classifier only the averaged method resamples
		if (setting == LearningSetting.RESAMPLES && fixed != null && !method.isAveraged()) {
			return false;
		}
		if (setting == LearningSetting.EQUIVALENT_ROWS) {
			return score() == LearningScore.BDEU;
		}
		if (setting == LearningSetting.CHANGES_AT_RESTART) {
			return wrong(LearningSetting.RESTARTS) == null && whole(LearningSetting.RESTARTS) > 0;
		}
		return true;
	}

	String recommended(LearningSetting setting) {
		switch (setting) {
			case MOST_PARENTS:
				return "10";
			case RESAMPLES:
				return method.isAveraged() ? "50" : "200";
			case SEED:
			case EQUIVALENT_ROWS:
			case CHANGES_AT_RESTART:
			case LEAST_GAIN:
				return "1";
			case TABU_LENGTH:
			case STEPS_WITHOUT_GAIN:
				return "10";
			case RESTARTS:
				return "0";
			case SIGNIFICANCE:
				return "0.05";
			case SHARE_TO_KEEP:
				return "50%";
			default:
				return "";
		}
	}

	static Takes takes(LearningSetting setting) {
		switch (setting) {
			case MOST_PARENTS:
			case TABU_LENGTH:
			case RESTARTS:
				return Takes.WHOLE_FROM_0;
			case RESAMPLES:
			case STEPS_WITHOUT_GAIN:
			case CHANGES_AT_RESTART:
				return Takes.WHOLE_FROM_1;
			case MOST_STEPS:
			case MOST_CONDITIONS:
				return Takes.EMPTY_OR_WHOLE;
			case SEED:
				return Takes.ANY_WHOLE;
			case EQUIVALENT_ROWS:
				return Takes.MORE_THAN_0;
			case LEAST_GAIN:
				return Takes.FROM_0;
			case SIGNIFICANCE:
				return Takes.BETWEEN_0_AND_1;
			case SHARE_TO_KEEP:
				return Takes.PERCENT;
			default:
				throw new IllegalArgumentException(setting + " is not typed");
		}
	}

	/** @return what the field shows */
	String text(LearningSetting setting) {
		String text = typed(setting);
		return text == null ? recommended(setting) : text;
	}

	void type(LearningSetting setting, String text) {
		String kept = text.equals(recommended(setting)) ? null : text;
		if (setting == LearningSetting.RESAMPLES && method.isAveraged()) {
			averagedResamples = kept;
		} else if (kept == null) {
			typed.remove(setting);
		} else {
			typed.put(setting, kept);
		}
	}

	/** @return what was typed, or null while the setting is as recommended */
	private String typed(LearningSetting setting) {
		return setting == LearningSetting.RESAMPLES && method.isAveraged() ? averagedResamples : typed.get(setting);
	}

	/** @return how often the averaged method learns, as far as it is known */
	String averagedResamples() {
		String text = averagedResamples == null ? "50" : averagedResamples.trim();
		return text.matches("[1-9]\\d{0,9}") ? text : "50";
	}

	/** @return why the field's text can't be used, or null */
	Wrong wrong(LearningSetting setting) {
		String text = text(setting).trim();
		Takes takes = takes(setting);
		// a thousand written with its separator would be refused without saying why, or read as 1
		String thousands = pointSeparatesThousands ? "[ ,.]" : "[ ,]";
		String typed = takes == Takes.PERCENT && text.endsWith("%") ? text.substring(0, text.length() - 1).trim() : text;
		if (typed.matches("[+-]?[1-9]\\d{0,2}(" + thousands + "\\d{3})+")) {
			// where the separator typed is the decimal one, the number meant is not known: none is proposed
			return pointSeparatesThousands && typed.indexOf(',') >= 0 ? new Wrong("takesNoSeparatorAtAll", null)
					: new Wrong("takesNoSeparator", typed.replaceAll("[ ,.]", ""));
		}
		switch (takes) {
			case WHOLE_FROM_0:
			case WHOLE_FROM_1:
			case EMPTY_OR_WHOLE:
			case ANY_WHOLE: {
				int least = takes == Takes.WHOLE_FROM_1 ? 1 : 0;
				String key = takes == Takes.ANY_WHOLE ? "takesAnyWhole"
						: takes == Takes.EMPTY_OR_WHOLE ? "takesEmptyOrWhole" : "takesWhole";
				if (text.isEmpty()) {
					return takes == Takes.EMPTY_OR_WHOLE ? null : new Wrong(key, least);
				}
				BigInteger value;
				try {
					value = new BigInteger(text);
				} catch (NumberFormatException e) {
					return new Wrong(key, least);
				}
				if (takes == Takes.ANY_WHOLE) {
					return value.bitLength() < 64 ? null : new Wrong(key, least);
				}
				if (value.compareTo(BigInteger.valueOf(least)) < 0) {
					return new Wrong(key, least);
				}
				return value.compareTo(MOST) > 0 ? new Wrong("takesAtMost", Integer.MAX_VALUE) : null;
			}
			case PERCENT: {
				Double value = number(text.endsWith("%") ? text.substring(0, text.length() - 1) : text);
				return value != null && value >= 0 && value < 100 ? null : new Wrong("takesPercent", null);
			}
			default: {
				Double value = number(text);
				boolean right = value != null && (takes == Takes.FROM_0 ? value >= 0
						: value > 0 && (takes == Takes.MORE_THAN_0 || value < 1));
				return right ? null : new Wrong(takes == Takes.FROM_0 ? "takesFrom0"
						: takes == Takes.MORE_THAN_0 ? "takesMoreThan0" : "takesBetween0And1", null);
			}
		}
	}

	/** A finite number with a point or a comma, or null; "1,000" too, since it may be a thousand or one. */
	private static Double number(String text) {
		String plain = text.trim().replace(',', '.');
		if (!plain.matches("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?")) {
			return null;
		}
		double value = Double.parseDouble(plain);
		return Double.isInfinite(value) ? null : value;
	}

	private int whole(LearningSetting setting) {
		return Integer.parseInt(text(setting).trim());
	}

	/** @return the first field on the page that can't be used, or null */
	LearningSetting firstWrong() {
		for (LearningSetting setting : LearningSetting.values()) {
			if (isTyped(setting) && uses(setting) && isOn(setting) && wrong(setting) != null) {
				return setting;
			}
		}
		return null;
	}

	private static boolean isTyped(LearningSetting setting) {
		return setting != LearningSetting.SCORE && setting != LearningSetting.ORDER && setting != LearningSetting.TURNING
				&& setting != LearningSetting.LIMIT_SPARSE_TESTS;
	}

	/** <i>Resamples</i> is off while nothing is checked. */
	boolean isOn(LearningSetting setting) {
		// a classifier has no Review step, where the share of each arc would show
		return setting != LearningSetting.RESAMPLES || method.isAveraged()
				|| checkShares && !gapsStopTheCheck && fixed == null;
	}

	/** Set from the data: with missing values the arcs can't be checked. */
	boolean gapsStopTheCheck;

	/** @return how many of the settings under <i>More settings</i> are not as recommended */
	int changedCount() {
		int count = 0;
		for (LearningSetting setting : MORE) {
			if (uses(setting) && isChanged(setting)) {
				count++;
			}
		}
		return count;
	}

	private boolean isChanged(LearningSetting setting) {
		switch (setting) {
			case TURNING:
				return !turning;
			case LIMIT_SPARSE_TESTS:
				return noLimit;
			default:
				return typed(setting) != null;
		}
	}

	/** @return whether a setting that the method has isn't as recommended, in its card or under <i>More settings</i> */
	boolean hasChangedSettings() {
		for (LearningSetting setting : LearningSetting.values()) {
			if (uses(setting) && isChanged(setting)) {
				return true;
			}
		}
		return false;
	}

	/** @return whether everything is as the page set it, or the check is off only because of missing values */
	boolean isRecommended() {
		return method == LearningMethod.GES && score() == LearningScore.BIC && !hasChangedSettings()
				&& (checkShares || gapsStopTheCheck);
	}

	/** @return everything the person can choose here, to tell whether any of it changed */
	String state() {
		StringBuilder state = new StringBuilder().append(method).append(score()).append(checkShares).append(turning)
				.append(noLimit).append(order).append(typed).append(averagedResamples);
		for (KnownLines.Line line : known.lines) {
			if (line.first == null && line.second == null) {
				continue; // opening the window and going back leaves one
			}
			state.append(line.kind).append(line.first).append('>').append(line.second);
		}
		return state.toString();
	}

	/** <i>Use the recommended settings</i>: every setting goes back; the method, score and order stay. */
	void useRecommended() {
		typed.clear();
		averagedResamples = null;
		turning = true;
		noLimit = false;
	}

	/** @return the order for K2: the person's, or else the order of the variables */
	List<String> order(List<String> all) {
		List<String> variables = toOrder(all);
		List<String> result = new ArrayList<String>();
		if (order != null) {
			result.addAll(order);
			result.retainAll(variables);
		}
		for (String variable : variables) {
			if (!result.contains(variable)) {
				result.add(variable);
			}
		}
		return result;
	}

	/** @return whether the person's order says where each of these variables goes: one set for other data doesn't */
	boolean isOrderSet(List<String> variables) {
		return order != null && order.containsAll(toOrder(variables));
	}

	/** <i>This order is right</i>, or a variable was moved. */
	void setOrder(List<String> names) {
		order = new ArrayList<String>(names);
	}

	/** The lines of <i>What you already know</i> */
	final KnownLines known = new KnownLines();

	/** Whether a thousand is written <i>1.000</i>, as in Portuguese */
	boolean pointSeparatesThousands;
	/** For a classifier: what the arcs from the predicted variable require, in place of what the person knows. */
	Function<List<String>, StructureConstraints> fixed;
	/** For a classifier: what is predicted, which K2 takes first. The person orders only the others. */
	Supplier<String> first;

	private List<String> toOrder(List<String> variables) {
		List<String> result = new ArrayList<String>(variables);
		if (first != null) {
			result.remove(first.get());
		}
		return result;
	}

	/** Puts the choices into the request. A field that can't be used is left out; see {@link #firstWrong()}. */
	LearningRequest.Builder applyTo(LearningRequest.Builder builder) {
		for (LearningSetting setting : LearningSetting.values()) {
			builder.reset(setting);
		}
		builder.method(method);
		List<String> variables = builder.build().getVariables();
		builder.knowledge(fixed != null ? fixed.apply(variables) : known.constraints(variables));
		LearningRequest before = builder.build();
		if (method.getSettings().contains(LearningSetting.SCORE)) {
			builder.score(score());
		}
		for (LearningSetting setting : LearningSetting.values()) {
			if (isTyped(setting) && typed(setting) != null && uses(setting) && wrong(setting) == null
					&& !text(setting).trim().isEmpty()) {
				set(builder, setting);
			}
		}
		if (uses(LearningSetting.TURNING) && !turning) {
			builder.turning(false);
		}
		if (uses(LearningSetting.LIMIT_SPARSE_TESTS) && noLimit) {
			builder.limitSparseTests(false);
		}
		if (method.getSettings().contains(LearningSetting.RESAMPLES) && !isOn(LearningSetting.RESAMPLES)) {
			builder.resamples(0);
		}
		// a classifier's predicted variable goes first even before the person has set an order
		if (method == LearningMethod.K2 && (first != null || isOrderSet(before.getVariables()))) {
			List<String> names = order(before.getVariables());
			if (first != null) {
				names.add(0, first.get());
			}
			builder.order(names);
		}
		return builder;
	}

	private void set(LearningRequest.Builder builder, LearningSetting setting) {
		String text = text(setting).trim();
		switch (setting) {
			case MOST_PARENTS:
				builder.mostParents(Integer.parseInt(text));
				break;
			case MOST_STEPS:
				builder.mostSteps(Integer.parseInt(text));
				break;
			case MOST_CONDITIONS:
				builder.mostConditions(Integer.parseInt(text));
				break;
			case RESAMPLES:
				builder.resamples(Integer.parseInt(text));
				break;
			case SEED:
				builder.seed(Long.parseLong(text));
				break;
			case TABU_LENGTH:
				builder.tabuLength(Integer.parseInt(text));
				break;
			case STEPS_WITHOUT_GAIN:
				builder.stepsWithoutGain(Integer.parseInt(text));
				break;
			case RESTARTS:
				builder.restarts(Integer.parseInt(text));
				break;
			case CHANGES_AT_RESTART:
				builder.changesAtRestart(Integer.parseInt(text));
				break;
			case EQUIVALENT_ROWS:
				builder.equivalentRows(number(text));
				break;
			case LEAST_GAIN:
				builder.leastGain(number(text));
				break;
			case SIGNIFICANCE:
				builder.significance(number(text));
				break;
			case SHARE_TO_KEEP:
				builder.shareToKeep(number(text.endsWith("%") ? text.substring(0, text.length() - 1) : text) / 100);
				break;
			default:
				throw new IllegalArgumentException(setting + " is not typed");
		}
	}

	/** @return whether the window has a control for all of what this asks: the API can ask for more */
	public static boolean canShow(LearningRequest request) {
		if (request.getMethod().getSettings().contains(LearningSetting.SCORE) && request.isSet(LearningSetting.SCORE)
				&& !scores(request.getMethod()).contains(request.getScore())) {
			return false;
		}
		for (String name : request.getVariables()) {
			if (request.getMostParents(name) != request.getMostParents()) {
				return false;
			}
		}
		return true;
	}

	/** Takes the choices of a request, as of a settings file that was opened. */
	void fill(LearningRequest request) {
		method = request.getMethod();
		if (method.getSettings().contains(LearningSetting.SCORE)) {
			score = request.getScore();
		}
		typed.clear();
		averagedResamples = null;
		order = null;
		turning = !uses(LearningSetting.TURNING) || request.isTurning();
		noLimit = method.getSettings().contains(LearningSetting.LIMIT_SPARSE_TESTS) && !request.isLimitSparseTests();
		checkShares = !method.getSettings().contains(LearningSetting.RESAMPLES) || method.isAveraged()
				|| request.getResamples() > 0;
		for (LearningSetting setting : LearningSetting.values()) {
			if (!request.isSet(setting)) {
				continue;
			}
			Object value = null;
			switch (setting) {
				case MOST_PARENTS: value = request.getMostParents(); break;
				case MOST_STEPS: value = request.getMostSteps().getAsInt(); break;
				case MOST_CONDITIONS: value = request.getMostConditions().getAsInt(); break;
				case RESAMPLES: value = request.getResamples() > 0 ? request.getResamples() : null; break;
				case SEED: value = request.getSeed(); break;
				case TABU_LENGTH: value = request.getTabuLength(); break;
				case STEPS_WITHOUT_GAIN: value = request.getStepsWithoutGain(); break;
				case RESTARTS: value = request.getRestarts(); break;
				case CHANGES_AT_RESTART: value = request.getChangesAtRestart(); break;
				case EQUIVALENT_ROWS: value = plain(request.getEquivalentRows()); break;
				case LEAST_GAIN: value = plain(request.getLeastGain()); break;
				case SIGNIFICANCE: value = plain(request.getSignificance()); break;
				case SHARE_TO_KEEP: value = plain(request.getShareToKeep() * 100) + "%"; break;
				case ORDER: setOrder(request.getOrder()); break;
				default: break;
			}
			if (value != null) {
				type(setting, value.toString());
			}
		}
		known.fill(request.getKnowledge(), request.getVariables());
	}

	private static String plain(double number) {
		// fifteen digits, so that 0.55 doesn't come back as 55.000000000000007 percent
		return new BigDecimal(number).round(new MathContext(15)).stripTrailingZeros().toPlainString();
	}

	/** @return the first problem that stops the run, or null */
	static LearningProblem stops(LearningRequest request) {
		for (LearningProblem problem : request.check()) {
			if (problem.stopsRun()) {
				return problem;
			}
		}
		return null;
	}
}
