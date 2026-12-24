package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Whether the directions in a review fit the data as well as the ones that were learned, see
 * {@link ReviewModel#checkDirections()}.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class DirectionCheck {

	private final boolean fitting;
	private final List<String> inTheWay;
	private final List<LearnedArc> directions;

	DirectionCheck(boolean fitting, Collection<String> inTheWay, List<LearnedArc> directions) {
		this.fitting = fitting;
		this.inTheWay = Collections.unmodifiableList(new ArrayList<String>(inTheWay));
		this.directions = Collections.unmodifiableList(new ArrayList<LearnedArc>(directions));
	}

	/** @return whether the directions fit as they are */
	public boolean isFitting() {
		return fitting;
	}

	/**
	 * @return the variables of the chosen directions that can't all fit, in the order of the request. Leaving out any one of
	 *         these directions would let the others fit. Empty if every chosen direction can stay
	 */
	public List<String> getInTheWay() {
		return inTheWay;
	}

	/**
	 * @return all the arcs, with directions that fit. If the arcs fit already, these are the same. Otherwise the
	 *         directions that are in the way are turned round, and the others stay where they can. Empty if no such set was
	 *         found, which only happens when an arc that the person drew would close a circle with it
	 */
	public List<LearnedArc> getDirections() {
		return directions;
	}
}
