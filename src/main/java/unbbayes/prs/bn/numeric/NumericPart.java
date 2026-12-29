package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * What a node of a network knows beyond its states and its table, if its table comes from a distribution: the distribution
 * and, for a numeric node, its type and its bins. A discrete child of numeric nodes has only the distribution.
 * <p>
 * It says how the table is computed; it doesn't compute it, and nothing recomputes a table by itself when an arc or a state
 * changes. Immutable, so a node and its copies can share it.
 * @see unbbayes.prs.bn.ProbabilisticNode#getNumericPart()
 */
public final class NumericPart {

	/** How many bins a numeric node gets if nobody says otherwise. */
	public static final int DEFAULT_BINS = 32;

	private final NodeDistribution distribution;
	private final NumericType type;
	private final List<Double> userEdges;
	private final int wantedBins;
	private final BinEdges edges;
	/** the wanted number of bins when the edges were chosen; 0 without edges */
	private final int edgesFor;

	private NumericPart(NodeDistribution distribution, NumericType type, List<Double> userEdges, int wantedBins, BinEdges edges,
			int edgesFor) {
		this.distribution = distribution;
		this.type = type;
		this.userEdges = userEdges;
		this.wantedBins = wantedBins;
		this.edges = edges;
		this.edgesFor = edgesFor;
	}

	/**
	 * A numeric node whose bins aren't chosen yet.
	 * @param userEdges edges the user asked for, which are never moved; empty for none
	 * @param wantedBins fill up with automatic edges to this number of bins; at least 1
	 */
	public static NumericPart numeric(NumericType type, NodeDistribution distribution, Collection<Double> userEdges, int wantedBins) {
		if (type == null || distribution == null) {
			throw new NumericModelException("A numeric node needs a type and a distribution.");
		}
		if (distribution.isDiscrete()) {
			throw new NumericModelException(distribution + " is for a node with states, not for a number.");
		}
		if (wantedBins < 1) {
			throw new NumericModelException("A numeric node needs at least 1 bin, not " + wantedBins + ".");
		}
		BinEdges.of(type, Collections.<Double>emptyList(), userEdges, Collections.<Double>emptyList()); // refuses a bad edge now
		return new NumericPart(distribution, type, Collections.unmodifiableList(new ArrayList<Double>(userEdges)), wantedBins, null, 0);
	}

	/** A node with states of its own, whose table is computed from its numeric parents. */
	public static NumericPart discrete(NodeDistribution distribution) {
		if (distribution == null) {
			throw new NumericModelException("The node needs a distribution.");
		}
		if (!distribution.isDiscrete()) {
			throw new NumericModelException(distribution + " is for a numeric node, not for one with states.");
		}
		return new NumericPart(distribution, null, Collections.<Double>emptyList(), 0, null, 0);
	}

	/** @return the same numeric node with these bins; this object itself if it has them already */
	public NumericPart withEdges(BinEdges chosen) {
		if (!isNumeric() || !type.equals(chosen.getType())) {
			throw new NumericModelException("Bins of type " + chosen.getType() + " don't fit "
					+ (isNumeric() ? "a node of type " + type : "a node with states") + ".");
		}
		for (double edge : userEdges) {
			if (!chosen.isEdge(edge)) {
				throw new NumericModelException("The bins must keep the edge " + Numbers.text(edge) + ", which the user asked for."
						+ " Their edges are " + chosen + ".");
			}
		}
		return chosen.equals(edges) && edgesFor == wantedBins ? this
				: new NumericPart(distribution, type, userEdges, wantedBins, chosen, wantedBins);
	}

	/** @return whether the present edges were chosen for the number of bins that is wanted now */
	boolean hasEdgesForWantedBins() {
		return edges != null && edgesFor == wantedBins;
	}

	/** @return this part, with the bins that the node has now: a child's hand-written table may need them to stay */
	NumericPart after(NumericPart present) {
		return edges != null || present == null || present.edges == null || !present.type.equals(type) ? this
				: new NumericPart(distribution, type, userEdges, wantedBins, present.edges, present.edgesFor);
	}

	/** @return the same node with another distribution of the same kind; a numeric node keeps its bins until they are chosen again */
	public NumericPart withDistribution(NodeDistribution changed) {
		if (changed.isDiscrete() == isNumeric()) {
			throw new NumericModelException(changed + " is for " + (isNumeric() ? "a node with states, not for a number."
					: "a numeric node, not for one with states."));
		}
		return new NumericPart(changed, type, userEdges, wantedBins, edges, edgesFor);
	}

	/** @return whether the node is a number; if not, it has states of its own and only its table is computed */
	public boolean isNumeric() {
		return type != null;
	}

	public NodeDistribution getDistribution() {
		return distribution;
	}

	/** @return the type, or null if the node isn't numeric */
	public NumericType getType() {
		return type;
	}

	/** @return the edges the user asked for; it can't be changed */
	public List<Double> getUserEdges() {
		return userEdges;
	}

	/** @return the number of bins to fill up to; 0 if the node isn't numeric */
	public int getWantedBins() {
		return wantedBins;
	}

	/** @return the bins that the node's states stand for, or null if they aren't chosen yet or the node isn't numeric */
	public BinEdges getEdges() {
		return edges;
	}

	/** The same type, distribution, wanted bins and present bins. */
	@Override
	public boolean equals(Object other) {
		if (!(other instanceof NumericPart)) {
			return false;
		}
		NumericPart part = (NumericPart) other;
		return Objects.equals(type, part.type) && distribution.equals(part.distribution) && userEdges.equals(part.userEdges)
				&& wantedBins == part.wantedBins && Objects.equals(edges, part.edges) && edgesFor == part.edgesFor;
	}

	@Override
	public int hashCode() {
		return Objects.hash(type, distribution, userEdges, wantedBins, edges, edgesFor);
	}
}
