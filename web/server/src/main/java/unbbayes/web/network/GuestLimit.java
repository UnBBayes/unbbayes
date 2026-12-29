package unbbayes.web.network;

import java.util.Locale;
import java.util.regex.Pattern;

import unbbayes.actions.ActionException;

/**
 * A limit on a guest that signing in lifts (login ADR docs/design/web-login.md §4, #1348). The answer is
 * {@link NetworkService#LOGIN_REQUIRED} for each of them, and this says which it was, so that the editor can say what
 * signing in changes.
 */
public enum GuestLimit {
	/** As many networks as a guest keeps. */
	NETWORKS,
	/** As many nodes as a guest's network may have. */
	NODES,
	/** More table cells than a guest may compile. */
	COMPILE,
	/** A larger file than a guest may import. */
	IMPORT;

	/**
	 * The action layer has one code, {@code too_large}, for every size it refuses, so its words tell which it was.
	 * GuestLimitsTest runs each of these refusals through the real action layer, and fails if the words change.
	 */
	private static final Pattern TOO_MANY_NODES = Pattern.compile("\\b\\d+ nodes[;,] the limit here");
	private static final Pattern TOO_MANY_CELLS = Pattern
			.compile("more than \\d+ table cells|\\d+ clique table entries; the limit here");

	/** The limit's name in an answer. */
	public String wire() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** The limit an action on a guest's network met; null if it failed for another reason. */
	static GuestLimit metBy(ActionException error) {
		if (error == null || !ActionException.TOO_LARGE.equals(error.getCode()) || error.getMessage() == null) {
			return null;
		}
		if (TOO_MANY_NODES.matcher(error.getMessage()).find()) {
			return NODES;
		}
		return TOO_MANY_CELLS.matcher(error.getMessage()).find() ? COMPILE : null;
	}
}
