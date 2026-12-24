package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * What a run learned, in the same form for every method. It can't change.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningResult {

	private final LearningRequest request;
	private final List<LearnedArc> arcs;

	LearningResult(LearningRequest request, List<LearnedArc> arcs) {
		this.request = request;
		this.arcs = Collections.unmodifiableList(new ArrayList<LearnedArc>(arcs));
	}

	/** @return what was asked for, with the seed and every other setting */
	public LearningRequest getRequest() {
		return request;
	}

	/**
	 * @return the arcs, which make no circle: by the variable they point to, in the request's order, and then in the order
	 *         in which its probability table has them
	 */
	public List<LearnedArc> getArcs() {
		return arcs;
	}

	/**
	 * Makes the network, with tables from every row, also those with gaps. If the data came from a person's file, the
	 * network has a note that says so ({@link unbbayes.learning.LearnedFromFileNote}).
	 *
	 * @return a new network each time, not compiled
	 */
	public ProbabilisticNetwork createNetwork() {
		return LearnedNetwork.of(request, arcs);
	}

	@Override
	public String toString() {
		return request + ": " + arcs;
	}
}
