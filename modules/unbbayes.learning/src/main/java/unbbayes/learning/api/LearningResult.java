package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * What a run learned, in the same form for every method. It can't change.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningResult {

	/** Why the arcs have no shares. */
	public enum NoShares {
		/** The request has 0 resamples. */
		NOT_ASKED_FOR,
		/** A learned variable has missing values, and resamples need complete rows. */
		GAPS,
		/** {@link LearningRun#stopAndKeep()} came before the first resample was done. */
		STOPPED,
		/** The search failed on every resample: {@link LearningResult#getFirstFailure()}. */
		ALL_FAILED,
		/** The run is still working on them: {@link LearningListener#arcsFound(LearningResult)}. */
		NOT_READY
	}

	private final LearningRun run;
	private final List<LearnedArc> arcs;
	/** Every two variables that a resample or an arc connects, the most frequent first; empty without shares. */
	private final List<LeftOutPair> pairs;
	private final NoShares noShares;
	private final int resamplesUsed;
	private final int resamplesFailed;
	private final String firstFailure;

	/** A result without shares. */
	LearningResult(LearningRun run, List<LearnedArc> arcs, NoShares noShares, int resamplesFailed, String firstFailure) {
		this.run = run;
		this.arcs = Collections.unmodifiableList(new ArrayList<LearnedArc>(arcs));
		this.pairs = Collections.emptyList();
		this.noShares = noShares;
		this.resamplesUsed = 0;
		this.resamplesFailed = resamplesFailed;
		this.firstFailure = firstFailure;
	}

	/** A result with shares. */
	LearningResult(LearningRun run, List<LearnedArc> arcs, ArcStrengths strengths) {
		this.run = run;
		this.noShares = null;
		this.resamplesUsed = strengths.getReplicates();
		this.resamplesFailed = strengths.getFailed();
		this.firstFailure = strengths.getFirstFailure();
		List<LearnedArc> withShares = new ArrayList<LearnedArc>();
		for (LearnedArc arc : arcs) {
			withShares.add(arc.withStrength(OptionalDouble.of(strengths.getStrength(arc.getFrom(), arc.getTo()))));
		}
		this.arcs = Collections.unmodifiableList(withShares);
		this.pairs = pairs(strengths);
	}

	private List<LeftOutPair> pairs(ArcStrengths strengths) {
		List<LeftOutPair> pairs = new ArrayList<LeftOutPair>();
		List<String> names = getRequest().getVariables();
		for (int one = 0; one < names.size(); one++) {
			for (int other = one + 1; other < names.size(); other++) {
				String from = names.get(one), to = names.get(other);
				double strength = strengths.getStrength(from, to);
				LearnedArc arc = LearnedArc.find(arcs, from, to);
				if (strength == 0 && arc == null) {
					continue;
				}
				boolean backwards = strength == 0 ? arc.getFrom().equals(to) : strengths.getDirection(from, to) < 0.5;
				pairs.add(backwards ? new LeftOutPair(to, from, strength) : new LeftOutPair(from, to, strength));
			}
		}
		Collections.sort(pairs, Comparator.comparingDouble(LeftOutPair::getStrength).reversed());
		return Collections.unmodifiableList(pairs);
	}

	/** @return what was asked for, with the seed and every other setting */
	public LearningRequest getRequest() {
		return run.getRequest();
	}

	/**
	 * @return the arcs, which make no circle: by the variable they point to, in the request's order, and then in the order
	 *         in which its probability table has them
	 */
	public List<LearnedArc> getArcs() {
		return arcs;
	}

	/** @return the pairs that at least one resample connected but that have no arc, the most frequent first */
	public List<LeftOutPair> getLeftOut() {
		return LearnedArc.without(pairs, arcs);
	}

	/** @return why there are no shares and no pairs left out; empty if there are */
	public Optional<NoShares> getNoShares() {
		return Optional.ofNullable(noShares);
	}

	/** @return how many resamples the shares come from; fewer than asked for after a stop, or if some failed */
	public int getResamplesUsed() {
		return resamplesUsed;
	}

	/** @return how many resamples don't count, because the search failed on them */
	public int getResamplesFailed() {
		return resamplesFailed;
	}

	/** @return why the first of them failed, in English; empty if none did */
	public Optional<String> getFirstFailure() {
		return Optional.ofNullable(firstFailure);
	}

	/** The run that it comes from. */
	LearningRun run() {
		return run;
	}

	/** Every pair with a share, also those with an arc. */
	List<LeftOutPair> pairs() {
		return pairs;
	}

	/**
	 * Makes the network, with tables from every row, also those with gaps. If the data came from a person's file, the
	 * network has a note that says so ({@link unbbayes.learning.LearnedFromFileNote}).
	 *
	 * @return a new network each time, not compiled
	 */
	public ProbabilisticNetwork createNetwork() {
		return LearnedNetwork.of(getRequest(), arcs);
	}

	@Override
	public String toString() {
		return getRequest() + ": " + arcs;
	}
}
