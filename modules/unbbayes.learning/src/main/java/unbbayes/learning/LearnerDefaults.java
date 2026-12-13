package unbbayes.learning;

import javax.swing.JComboBox;

/**
 * The Learning dialog's default learner, and when K2 needs a warning (#1083; decisions D2 and D4 of
 * {@code docs/design/learning-dialog.md}).
 *
 * <p><b>D2, the default.</b> GES with BIC is the best single learner of the plug-in on the benchmark
 * ({@code docs/developer/learning-benchmark.md}, finding 1): at 10,000 cases it is within 1 of the true-order upper
 * bound on four of the five networks and beats both pgmpy baselines on every one. K2 with MDL on an unchosen
 * (random) variable order scored worse than no arcs at all on four of the five; the old default ran K2 with MDL on
 * the file's column order, which nobody chose either.
 *
 * <p><b>D4, the warning.</b> K2 is only as good as the variable order it is given. On an order the user never
 * chose, such as the file's column order, it risks the benchmark's random-order result, so the dialog says so
 * before the run and offers
 * the recommended learner in one click. It does not block K2: with a known order K2 is the right tool.
 *
 * <p>Plain logic with no window, so tests can check it headless; {@link OrdenationWindow} and
 * {@link OrdenationInterationController} apply it.
 */
public final class LearnerDefaults {

	/** The default paradigm: score-based search. */
	public static final String PARADIGM = AlgorithmController.PARADIGMS.Scoring.name();

	/** The default algorithm: greedy equivalence search (D2). */
	public static final String ALGORITHM = AlgorithmController.SCORING_ALGORITHMS.GES.name();

	/** The default score: BIC (D2). */
	public static final String METRIC = AlgorithmController.METRICS.BIC.name();

	private LearnerDefaults() {
	}

	/**
	 * Selects the default algorithm and score in the dialog's combo boxes, when they offer them (they do while the
	 * paradigm is score-based search).
	 *
	 * @param algorithms the algorithm combo box
	 * @param metrics    the score combo box
	 */
	public static void select(JComboBox algorithms, JComboBox metrics) {
		selectIfPresent(algorithms, ALGORITHM);
		selectIfPresent(metrics, METRIC);
	}

	private static void selectIfPresent(JComboBox box, String item) {
		for (int i = 0; i < box.getItemCount(); i++) {
			if (item.equals(box.getItemAt(i))) {
				box.setSelectedIndex(i);
				return;
			}
		}
	}

	/**
	 * @param algorithm    the chosen algorithm's name
	 * @param orderChanged whether the user moved any variable in the order list
	 * @return whether the run needs the K2 warning: K2 on the file's own column order
	 */
	public static boolean needsOrderWarning(String algorithm, boolean orderChanged) {
		return AlgorithmController.SCORING_ALGORITHMS.K2.name().equalsIgnoreCase(algorithm) && !orderChanged;
	}

	/** What the user answers to the K2 warning. */
	public enum OrderWarningChoice {
		/** Run the recommended learner (GES with BIC) instead. */
		USE_RECOMMENDED,
		/** Run K2 on the file's order anyway. */
		KEEP_K2,
		/** Go back to the dialog to set the order. */
		CANCEL
	}

	/** Asks the user about K2 without an order; the dialog shows a message box, a test answers directly. */
	public interface OrderWarningPrompt {
		/** @return the user's answer */
		OrderWarningChoice ask();
	}

	/**
	 * The paradigm, algorithm, metric and parameter to run, after the K2 warning if it applies.
	 *
	 * @param paradigm     the chosen paradigm
	 * @param algorithm    the chosen algorithm
	 * @param metric       the chosen score
	 * @param parameter    the parameter text
	 * @param orderChanged whether the user changed the variable order
	 * @param prompt       asked only when {@link #needsOrderWarning(String, boolean)} holds
	 * @return the four strings {@link AlgorithmController} takes, or null when the user cancels to set the order
	 */
	public static String[] resolve(String paradigm, String algorithm, String metric, String parameter,
			boolean orderChanged, OrderWarningPrompt prompt) {
		if (needsOrderWarning(algorithm, orderChanged)) {
			switch (prompt.ask()) {
			case USE_RECOMMENDED:
				// K2's parameter text means nothing to GES: start it clean
				return new String[] { PARADIGM, ALGORITHM, METRIC, "" };
			case CANCEL:
				return null;
			default:
				break; // KEEP_K2: the user's choice stands
			}
		}
		return new String[] { paradigm, algorithm, metric, parameter };
	}
}
