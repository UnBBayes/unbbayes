package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONObject;

/** What <i>Learning settings…</i> holds (#3019), with the program's own defaults. It is saved with the run. Immutable. */
final class LearnSettings {

	static final int FEWEST_PARENTS = 2, MOST_PARENTS = 3;
	/** Instead of a column of dates: the test hides random rows. */
	static final String RANDOM_ROWS = "none";
	/** The priors of {@code --prior} (#3399). Without the option the program uses the first. */
	static final String BDEU1 = "BDeu1", CELL1 = "CELL1";
	/** The first version of the program that knows {@code --prior}. */
	static final String PRIOR_SINCE = "0.5.0";
	static final LearnSettings USUAL = new LearnSettings(FEWEST_PARENTS, true, BDEU1, 20, 0, null, null, 0);

	private final int parents;
	private final boolean mostCommon;
	private final String prior;
	private final int fewestCases;
	private final long seed;
	private final String date;
	private final String period;
	private final int testPeriods;

	private LearnSettings(int parents, boolean mostCommon, String prior, int fewestCases, long seed, String date, String period, int testPeriods) {
		this.parents = parents;
		this.mostCommon = mostCommon;
		this.prior = prior;
		this.fewestCases = fewestCases;
		this.seed = seed;
		this.date = date;
		this.period = period;
		this.testPeriods = testPeriods;
	}

	int getParents() {
		return parents;
	}

	/** @return whether the most common value of linked rows is tried, too (#3684) */
	boolean isMostCommon() {
		return mostCommon;
	}

	/** @return how small counts are treated: {@link #BDEU1} or {@link #CELL1} */
	String getPrior() {
		return prior;
	}

	/** @return a warning is shown for a table row that was learned from fewer cases */
	int getFewestCases() {
		return fewestCases;
	}

	long getSeed() {
		return seed;
	}

	/** @return the column that orders the rows, as {@code Table.column}, {@link #RANDOM_ROWS}, or null when the user hasn't said */
	String getDate() {
		return date;
	}

	/** @return {@code month}, {@code week} or {@code day}, or null for what fits the dates */
	String getPeriod() {
		return period;
	}

	/** @return how many periods are the test, or 0 for the usual part */
	int getTestPeriods() {
		return testPeriods;
	}

	LearnSettings withParents(int n) {
		return new LearnSettings(n, mostCommon, prior, fewestCases, seed, date, period, testPeriods);
	}

	LearnSettings withMostCommon(boolean tried) {
		return new LearnSettings(parents, tried, prior, fewestCases, seed, date, period, testPeriods);
	}

	LearnSettings withPrior(String name) {
		return new LearnSettings(parents, mostCommon, name, fewestCases, seed, date, period, testPeriods);
	}

	LearnSettings withCasesAndSeed(int cases, long newSeed) {
		return new LearnSettings(parents, mostCommon, prior, cases, newSeed, date, period, testPeriods);
	}

	/** Another date has other periods. */
	LearnSettings withDate(String column) {
		return column == null ? date == null ? this : new LearnSettings(parents, mostCommon, prior, fewestCases, seed, null, null, 0)
				: column.equals(date) ? this : new LearnSettings(parents, mostCommon, prior, fewestCases, seed, column, null, 0);
	}

	/** The periods are those of {@link #getDate()}: with {@link #withDate} first, so that they aren't used for other dates. */
	LearnSettings withPeriods(String unit, int test) {
		return new LearnSettings(parents, mostCommon, prior, fewestCases, seed, date, unit, unit == null ? 0 : test);
	}

	/** @return the options of {@code learn-data} that decide how long it takes */
	List<String> plan() {
		List<String> argv = new ArrayList<String>(Arrays.asList("--max-parents", Integer.toString(parents), mostCommon ? "--most-common" : "--no-most-common"));
		if (date != null) {
			argv.addAll(Arrays.asList("--date", date));
		}
		if (period != null && !RANDOM_ROWS.equals(date)) {
			argv.addAll(Arrays.asList("--period", period));
			if (testPeriods > 0) {
				argv.addAll(Arrays.asList("--test-periods", Integer.toString(testPeriods)));
			}
		}
		return argv;
	}

	/** @return all the options of {@code learn-data}. The usual prior isn't said, so that a program from before {@link #PRIOR_SINCE} still learns with it */
	List<String> argv() {
		List<String> argv = plan();
		argv.addAll(Arrays.asList("--seed", Long.toString(seed), "--min-support", Integer.toString(fewestCases)));
		if (!BDEU1.equals(prior)) {
			argv.addAll(Arrays.asList("--prior", prior));
		}
		return argv;
	}

	JSONObject toJson() {
		return new JSONObject().put("parents", parents).put("most_common", mostCommon).put("prior", prior).put("fewest_cases", fewestCases).put("seed", seed).putOpt("date", date).putOpt("period", period)
				.put("test_periods", testPeriods);
	}

	/**
	 * @return the settings that {@link #toJson} wrote; what is missing or can't be is as usual. Only a run from before there was a choice about the most
	 *         common value was learned without it, and stays so when it is learned again. A run that names no prior was learned with {@link #BDEU1}
	 */
	static LearnSettings fromJson(JSONObject json) {
		if (json == null) {
			return USUAL;
		}
		String period = json.optString("period", null);
		int parents = json.optInt("parents", USUAL.parents), cases = json.optInt("fewest_cases", USUAL.fewestCases);
		return new LearnSettings(parents == MOST_PARENTS ? parents : USUAL.parents, json.optBoolean("most_common"), CELL1.equals(json.optString("prior")) ? CELL1 : BDEU1, cases < 0 ? USUAL.fewestCases : cases, Math.max(0, json.optLong("seed", USUAL.seed)),
				json.optString("date", null), Arrays.asList("month", "week", "day").contains(period) ? period : null, Math.max(0, json.optInt("test_periods")));
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof LearnSettings && ((LearnSettings) o).toJson().similar(toJson());
	}

	@Override
	public int hashCode() {
		return parents * 31 + (int) seed;
	}
}
