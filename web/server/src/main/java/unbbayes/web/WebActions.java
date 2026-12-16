package unbbayes.web;

import java.util.HashSet;
import java.util.Set;

import unbbayes.actions.ActionRegistry;
import unbbayes.web.network.NetworkService;

/**
 * The actions this web server offers (#2188): the core's actions without the ones the service refuses
 * ({@link NetworkService#REFUSED}) and, unless the hosting turned them on, without the learning actions.
 * <p>
 * {@link ActionRegistry#standard()} registers {@code load_data}, {@code learn_network} and
 * {@code fit_cpts} whenever the Learning plug-in is on the class path (#1088). Learning is CPU-heavy, so a
 * public copy must not offer it just because a build happens to bundle the plug-in: it needs its own limits
 * and a privacy note first. The setting {@code UNBBAYES_WEB_LEARNING=on} (environment) or
 * {@code -Dunbbayes.web.learning=on} (system property) turns the actions on; the default is off.
 */
public final class WebActions {

	/** The learning actions of the core ({@code LearningActions}), left out unless the setting is on. */
	public static final Set<String> LEARNING = Set.of("load_data", "learn_network", "fit_cpts");

	private WebActions() {
	}

	/** True when the hosting turned learning on: {@code UNBBAYES_WEB_LEARNING} or {@code unbbayes.web.learning} is "on", "true" or "1". */
	public static boolean learningEnabled() {
		return on(System.getProperty("unbbayes.web.learning")) || on(System.getenv("UNBBAYES_WEB_LEARNING"));
	}

	private static boolean on(String value) {
		return value != null && Set.of("on", "true", "1").contains(value.trim().toLowerCase(java.util.Locale.ROOT));
	}

	/** The action names this server leaves out, for the current setting. */
	public static Set<String> removed() {
		return removed(learningEnabled());
	}

	/** The action names this server leaves out when learning is {@code learning}. */
	public static Set<String> removed(boolean learning) {
		Set<String> ret = new HashSet<>(NetworkService.REFUSED);
		if (!learning) {
			ret.addAll(LEARNING);
		}
		return ret;
	}

	/** The registry every part of the server uses: the core's actions minus {@link #removed()}. */
	public static ActionRegistry registry() {
		return filter(ActionRegistry.standard(), learningEnabled());
	}

	/**
	 * {@code full} without the actions this server leaves out when learning is {@code learning}. {@link #registry()}
	 * applies it to the core's registry; a test applies it to a registry that has a learner's actions.
	 */
	public static ActionRegistry filter(ActionRegistry full, boolean learning) {
		return ActionRegistry.without(full, removed(learning));
	}
}
