package unbbayes.prs.mebn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;

/**
 * What a resident node has in place of states if it stands for a number, such as a temperature (#2595). The steps that a network calculates
 * with aren't here: Core chooses them when the network of a question is built. Immutable, so a node and its copies can share it.
 * @see ResidentNode#getNumber()
 */
public final class NodeNumber {

	private final NumericType type;
	private final int wantedBins;
	private final List<Double> ownEdges;

	/** A number with Core's number of steps and no edges of its own. */
	public NodeNumber(NumericType type) {
		this(type, NumericPart.DEFAULT_BINS, Collections.<Double>emptyList());
	}

	/**
	 * @param type with its lowest and highest value and its unit
	 * @param wantedBins fill up with automatic edges to this number of steps; at least 1
	 * @param ownEdges edges that the author asked for, which are never moved; empty for none
	 * @throws NumericModelException if Core can't use one of them
	 */
	public NodeNumber(NumericType type, int wantedBins, Collection<Double> ownEdges) {
		if (type == null) {
			throw new NumericModelException("A number needs a type.");
		}
		if (wantedBins < 1) {
			throw new NumericModelException("A number needs at least 1 step, not " + wantedBins + ".");
		}
		BinEdges.of(type, Collections.<Double>emptyList(), ownEdges, Collections.<Double>emptyList()); // refuses a bad edge now
		this.type = type;
		this.wantedBins = wantedBins;
		this.ownEdges = Collections.unmodifiableList(new ArrayList<Double>(ownEdges));
	}

	public NumericType getType() {
		return type;
	}

	public int getWantedBins() {
		return wantedBins;
	}

	/** @return the edges that the author asked for, in their order; it can't be changed */
	public List<Double> getOwnEdges() {
		return ownEdges;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof NodeNumber && type.equals(((NodeNumber) other).type) && wantedBins == ((NodeNumber) other).wantedBins
				&& ownEdges.equals(((NodeNumber) other).ownEdges);
	}

	@Override
	public int hashCode() {
		return Objects.hash(type, wantedBins, ownEdges);
	}

	@Override
	public String toString() {
		return type + ", " + wantedBins + " steps" + (ownEdges.isEmpty() ? "" : ", edges " + ownEdges);
	}
}
