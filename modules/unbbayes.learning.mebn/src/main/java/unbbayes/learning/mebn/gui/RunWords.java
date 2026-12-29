package unbbayes.learning.mebn.gui;

import java.text.DateFormat;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import org.json.JSONObject;

/** Says in the user's language what a run was and how it ended (#3017). Every number comes from the run folder. */
final class RunWords {

	private final ResourceBundle words;
	private final Locale locale;

	RunWords(ResourceBundle words, Locale locale) {
		this.words = words;
		this.locale = locale;
	}

	/** @return the same words and numbers, for the user's own tables */
	DataWords data() {
		return new DataWords(words, locale);
	}

	/** @return for example <i>Check: 60 rows of Object, seed 7</i> */
	String learnedFrom(RunFolders.Run run, RunModel model) {
		if (run.getPath() == LearningPaths.CHECK) {
			JSONObject sizes = run.getRecord().optJSONObject("sizes");
			String largest = null;
			if (sizes != null) {
				for (String type : new java.util.TreeSet<String>(sizes.keySet())) { // sorted, so that a tie always gives the same one
					// a pair of types has more rows than either, and says less
					if (!isPair(type, sizes) && (largest == null || sizes.optInt(type) > sizes.optInt(largest))) {
						largest = type;
					}
				}
			}
			return largest == null ? words.getString("fromCheck")
					: format("fromCheckSizes", number(sizes.optInt(largest)), largest, String.valueOf(run.getRecord().optLong("seed")));
		}
		JSONObject read = model == null ? new JSONObject() : model.programStep("check").getDetail();
		// the usual prior isn't said (#3399)
		RunRequest asked = run.getRequest();
		String prior = asked instanceof OwnDataRequest && LearnSettings.CELL1.equals(((OwnDataRequest) asked).getSettings().getPrior()) ? " \u00b7 " + LearnSettings.CELL1 : "";
		return (read.has("tables") && read.has("rows") ? format("fromOwnSizes", number(read.optInt("tables")), number(read.optInt("rows")))
				: words.getString("fromOwn")) + prior;
	}

	/** @return whether a name in run.json's sizes is two other names joined, as {@code Object_TimeStep} */
	private static boolean isPair(String type, JSONObject sizes) {
		for (int i = type.indexOf('_'); i > 0; i = type.indexOf('_', i + 1)) {
			if (sizes.has(type.substring(0, i))) {
				return true;
			}
		}
		return false;
	}

	/** @return for example <i>4 of 6 arcs recovered</i>, or where and why it stopped */
	String result(RunModel model) {
		switch (model.stateOf(model.getPath().learnStep())) {
		case DONE:
			JSONObject compared = model.programStep("compare").getDetail();
			if (compared.has("recovered") && compared.has("of")) {
				return format("resultRecovered", number(compared.optInt("recovered")), number(compared.optInt("of")));
			}
			JSONObject learned = model.programStep("learn").getDetail();
			return !learned.has("arcs") ? words.getString("resultDone")
					: learned.optInt("arcs") == 1 ? words.getString("resultOneArc") : format("resultArcs", number(learned.optInt("arcs")));
		case CANCELLED:
			return words.getString("resultCancelled");
		case RUNNING:
			return words.getString("resultRunning");
		default:
			String step = model.getStoppedIn() == null ? null : optional("program." + model.getStoppedIn());
			String why = model.getReason() == null ? null : optional("reason." + model.getReason());
			return step == null ? words.getString("resultUnfinished") : why == null ? format("resultStopped", step) : format("resultFailed", step, why);
		}
	}

	/** @return the line under one of the four steps: what it is doing, its result, or what went wrong */
	String about(RunModel model, LearningPath.Phase phase) {
		StepState state = model.stateOf(phase);
		if (state == StepState.LOCKED) {
			return words.getString(model.getRun() == StepState.RUNNING ? "phaseWaiting" : "phaseNotRun");
		}
		if (state == StepState.CANCELLED) {
			return words.getString("phaseCancelled");
		}
		if (state == StepState.FAILED) {
			String why = model.getReason() == null ? null : optional("reason." + model.getReason());
			return why == null ? words.getString("phaseFailed") : why;
		}
		JSONObject report = model.programStep("report").getDetail();
		if (phase.getProgramSteps().contains("test") && report.has("better")) { // what the test found is counted only for the report
			return format("phaseBetter", report.optInt("better"));
		}
		String result = null;
		for (String s : phase.getProgramSteps()) { // the last one that has something to say
			RunModel.ProgramStep step = model.programStep(s);
			String now = step.getState() == StepState.RUNNING ? progress(s, step.getDetail()) : result(s, step.getDetail());
			result = now == null ? result : now;
		}
		return result != null ? result : words.getString(state == StepState.RUNNING ? "phaseRunning" : "phaseDone");
	}

	private String result(String step, JSONObject detail) {
		if (("import".equals(step) || "check".equals(step)) && detail.has("tables") && detail.has("rows") && detail.has("columns")) {
			return format("phaseTables", number(detail.optInt("tables")), number(detail.optInt("rows")), number(detail.optInt("columns")));
		}
		if ("learn".equals(step) && detail.has("arcs")) {
			int arcs = detail.optInt("arcs");
			return arcs == 0 ? words.getString("phaseNoArcs") : arcs == 1 ? words.getString("phaseOneArc") : format("phaseArcs", number(arcs));
		}
		if ("compare".equals(step) && detail.has("recovered") && detail.has("of")) {
			return format("resultRecovered", number(detail.optInt("recovered")), number(detail.optInt("of")));
		}
		return "export".equals(step) ? "learned.ubf" : null;
	}

	/** How far a running step is, and how long it still takes, as far as it says. */
	private String progress(String step, JSONObject detail) {
		String of = !detail.has("of") ? null : number(detail.optInt("of")), at = null;
		if (of != null && detail.has("round")) {
			at = format(detail.optInt("of") == 5 ? "phaseRoundOfFive" : "phaseRound", number(detail.optInt("round")), of);
		} else if (of != null && detail.has("half")) {
			at = format("phaseHalf", number(detail.optInt("half")), of);
		} else if (of != null && detail.has("question")) {
			at = format("phaseQuestion", number(detail.optInt("question")), of);
		} else if (of != null && detail.has("column")) {
			at = format("phaseColumn", number(detail.optInt("column")), of);
		}
		if (!detail.has("seconds_left")) {
			return at;
		}
		String left = left(detail.optDouble("seconds_left"));
		return at == null ? left : at + ". " + left;
	}

	private String left(double seconds) {
		long minutes = (long) Math.ceil(seconds / 60);
		return seconds < 60 ? words.getString("leftUnderAMinute") : minutes < 120 ? format("leftMinutes", number(minutes)) : format("leftHours", number(Math.round(seconds / 3600)));
	}

	/** @return for example <i>0.01 s</i> or <i>3 min 12 s</i>; empty when it isn't known */
	String took(double seconds) {
		if (seconds < 0) {
			return "";
		}
		long whole = Math.round(seconds);
		return seconds < 1 ? String.format(locale, "%.2f s", seconds) : seconds < 10 ? String.format(locale, "%.1f s", seconds)
				: whole < 60 ? whole + " s" : whole < 3600 ? whole / 60 + " min " + whole % 60 + " s" : whole / 3600 + " h " + whole % 3600 / 60 + " min";
	}

	/** @return for example <i>Today, 11:52</i> */
	String when(long millis, long now) {
		Calendar then = Calendar.getInstance(), today = Calendar.getInstance();
		then.setTimeInMillis(millis);
		today.setTimeInMillis(now);
		String time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(new Date(millis));
		boolean sameDay = then.get(Calendar.YEAR) == today.get(Calendar.YEAR) && then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR);
		return sameDay ? format("whenToday", time) : DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(new Date(millis)) + ", " + time;
	}

	/** A later mebn-learning may have steps and reasons this window has no words for. */
	private String optional(String key) {
		try {
			return words.getString(key);
		} catch (MissingResourceException e) {
			return null;
		}
	}

	private String number(long n) {
		return NumberFormat.getIntegerInstance(locale).format(n);
	}

	private String format(String key, Object... values) {
		return new MessageFormat(words.getString(key), locale).format(values);
	}
}
