package unbbayes.learning.search;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import unbbayes.learning.score.DecomposableScore;

/**
 * Tabu search over add, delete and reverse moves (Glover 1989; issue #829). Each step applies the
 * best legal move that is not tabu, even when it lowers the score, so the search can walk out of a
 * local optimum. The inverse of each applied move becomes tabu for the next
 * {@link #setTabuSize(int) tabu size} moves, so the search does not walk straight back. A tabu move is
 * still taken if it would beat the best score so far (aspiration). The search stops after
 * {@link #setMaxNoImprovement(int)} moves in a row without a new best, and returns the best structure
 * it saw.
 * <pre>
 * SearchResult result = new TabuSearch(new DataScore(data, Scores.parse("BDEU:10")))
 *         .setTabuSize(10).setMaxNoImprovement(10).setConstraints(constraints).search();
 * </pre>
 * Until the first local optimum it makes the same moves as {@link HillClimbingSearch} without
 * restarts, so its result never scores below hill climbing's from the same start. Deterministic.
 */
public class TabuSearch extends LocalSearch<TabuSearch> {

	/** The default {@link #setTabuSize(int)}, as bnlearn's {@code tabu}. */
	public static final int DEFAULT_TABU_SIZE = 10;

	/** The default {@link #setMaxNoImprovement(int)}, as bnlearn's {@code max.tabu}. */
	public static final int DEFAULT_MAX_NO_IMPROVEMENT = 10;

	private int tabuSize = DEFAULT_TABU_SIZE;
	private int maxNoImprovement = DEFAULT_MAX_NO_IMPROVEMENT;

	/**
	 * @param score the score to maximize.
	 */
	public TabuSearch(DecomposableScore score) {
		super(score);
	}

	/**
	 * @param size how many recent moves stay tabu (their inverses may not be applied); 0 for none.
	 * @return this search.
	 */
	public TabuSearch setTabuSize(int size) {
		if (size < 0) {
			throw new IllegalArgumentException("negative tabu size " + size);
		}
		this.tabuSize = size;
		return this;
	}

	/**
	 * @param moves how many moves in a row without a new best score end the search; at least 1.
	 * @return this search.
	 */
	public TabuSearch setMaxNoImprovement(int moves) {
		if (moves < 1) {
			throw new IllegalArgumentException("the search needs at least one move without improvement: " + moves);
		}
		this.maxNoImprovement = moves;
		return this;
	}

	/** @return the tabu list's length. */
	public int getTabuSize() {
		return tabuSize;
	}

	/** @return the moves without a new best that end the search. */
	public int getMaxNoImprovement() {
		return maxNoImprovement;
	}

	@Override
	public SearchResult search() {
		Dag dag = prepare();
		double[] familyScores = familyScores(dag);
		double current = total(familyScores);
		List<Double> trace = new ArrayList<Double>();
		trace.add(current);
		Dag best = dag.copy();
		double bestScore = current;
		Deque<Move> tabu = new ArrayDeque<Move>();
		int moves = 0;
		int sinceBest = 0;
		while (moves < getMaxMoves() && sinceBest < maxNoImprovement) {
			Candidate chosen = null;
			for (Candidate candidate : legalMoves(dag, familyScores)) {
				boolean aspires = current + candidate.getGain() > bestScore + MIN_GAIN;
				if ((aspires || !tabu.contains(candidate.getMove()))
						&& (chosen == null || clearlyBetter(candidate.getGain(), chosen.getGain()))) {
					chosen = candidate;
				}
			}
			if (chosen == null) {
				break;
			}
			apply(dag, familyScores, chosen);
			moves++;
			current = total(familyScores);
			trace.add(current);
			if (tabuSize > 0) {
				tabu.addLast(chosen.getMove().inverse());
				while (tabu.size() > tabuSize) {
					tabu.removeFirst();
				}
			}
			if (current > bestScore + MIN_GAIN) {
				best = dag.copy();
				bestScore = current;
				sinceBest = 0;
			} else {
				sinceBest++;
			}
		}
		return new SearchResult("tabu", score, best, bestScore, trace, moves, 0, stoppedEarly());
	}
}
