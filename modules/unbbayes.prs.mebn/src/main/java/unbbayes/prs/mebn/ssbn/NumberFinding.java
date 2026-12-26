package unbbayes.prs.mebn.ssbn;

import unbbayes.prs.mebn.entity.Entity;

/** The value that was observed of a node that stands for a number (#2595). */
public final class NumberFinding {

	private NumberFinding() {
	}

	/**
	 * @param state what a finding of a number has as its state: an entity with the number as its name
	 * @return the number, or null if there is no finding
	 * @throws IllegalArgumentException if it isn't a number
	 */
	public static Double valueOf(Entity state) {
		return state == null ? null : Double.valueOf(state.getName()) + 0.0; // -0.0 is 0
	}
}
