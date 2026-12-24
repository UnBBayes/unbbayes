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
		JSONObject read = model == null ? new JSONObject() : model.programStep("import").getDetail();
		return read.has("tables") && read.has("rows") ? format("fromOwnSizes", number(read.optInt("tables")), number(read.optInt("rows")))
				: words.getString("fromOwn");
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
		default:
			String step = model.getStoppedIn() == null ? null : optional("program." + model.getStoppedIn());
			String why = model.getReason() == null ? null : optional("reason." + model.getReason());
			return step == null ? words.getString("resultUnfinished") : why == null ? format("resultStopped", step) : format("resultFailed", step, why);
		}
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
