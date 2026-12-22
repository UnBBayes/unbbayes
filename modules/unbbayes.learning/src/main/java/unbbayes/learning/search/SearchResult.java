package unbbayes.learning.search;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.learning.score.CachedDecomposableScore;
import unbbayes.learning.score.DecomposableScore;

/**
 * What a structure search found (issue #829): the best structure, its score, and the score trace,
 * the network's score after every applied move.
 */
public class SearchResult {

	private final String algorithm;
	private final String scoreName;
	private final String[] names;
	private final Dag dag;
	private final double score;
	private final double[] trace;
	private final int moves;
	private final int restarts;
	private final long cacheHits;
	private final long cacheMisses;
	private final boolean stoppedEarly;

	SearchResult(String algorithm, DecomposableScore score, Dag dag, double bestScore, List<Double> trace,
			int moves, int restarts) {
		this(algorithm, score, dag, bestScore, trace, moves, restarts, false);
	}

	SearchResult(String algorithm, DecomposableScore score, Dag dag, double bestScore, List<Double> trace,
			int moves, int restarts, boolean stoppedEarly) {
		this.stoppedEarly = stoppedEarly;
		this.algorithm = algorithm;
		this.scoreName = score.getName();
		this.names = new String[score.getVariableCount()];
		for (int i = 0; i < names.length; i++) {
			names[i] = score.getVariableName(i);
		}
		this.dag = dag.copy();
		this.score = bestScore;
		this.trace = new double[trace.size()];
		for (int i = 0; i < this.trace.length; i++) {
			this.trace[i] = trace.get(i);
		}
		this.moves = moves;
		this.restarts = restarts;
		if (score instanceof CachedDecomposableScore) {
			cacheHits = ((CachedDecomposableScore) score).getCacheHits();
			cacheMisses = ((CachedDecomposableScore) score).getCacheMisses();
		} else {
			cacheHits = -1;
			cacheMisses = -1;
		}
	}

	/**
	 * @return whether the search stopped because its time budget ran out (#1090): the structure is the
	 *         best found by then, valid but perhaps not a local optimum.
	 */
	public boolean isStoppedEarly() {
		return stoppedEarly;
	}

	/** @return the search's name, e.g. {@code "tabu"}. */
	public String getAlgorithm() {
		return algorithm;
	}

	/** @return the score's name, e.g. {@code "BIC"}. */
	public String getScoreName() {
		return scoreName;
	}

	/** @return a copy of the best structure found. */
	public Dag getDag() {
		return dag.copy();
	}

	/** @return {@code parents[i]}, the parents of each variable in the best structure. */
	public int[][] getParents() {
		return dag.toParents();
	}

	/** @return the best structure's score. */
	public double getScore() {
		return score;
	}

	/**
	 * @return the score of the structure the search held before its first move and after each move,
	 *         across restarts; a tabu search's trace goes down when it leaves a local optimum.
	 */
	public double[] getTrace() {
		return trace.clone();
	}

	/** @return how many moves the search applied, perturbations included. */
	public int getMoves() {
		return moves;
	}

	/** @return how many random restarts ran. */
	public int getRestarts() {
		return restarts;
	}

	/** @return family scores served from the score's cache during and before the search, or -1. */
	public long getCacheHits() {
		return cacheHits;
	}

	/** @return family scores computed during and before the search, or -1. */
	public long getCacheMisses() {
		return cacheMisses;
	}

	/** @return the arcs as {@code {parent name, child name}}, by parent then child index. */
	public List<String[]> getArcs() {
		List<String[]> arcs = new ArrayList<String[]>();
		for (int[] arc : dag.getArcs()) {
			arcs.add(new String[] { names[arc[0]], names[arc[1]] });
		}
		return Collections.unmodifiableList(arcs);
	}

	@Override
	public String toString() {
		StringBuilder text = new StringBuilder(algorithm).append(" with ").append(scoreName)
				.append(": score ").append(score).append(", ").append(dag.getArcCount()).append(" arcs, ")
				.append(moves).append(" moves");
		if (restarts > 0) {
			text.append(", ").append(restarts).append(" restarts");
		}
		if (stoppedEarly) {
			text.append(", stopped early");
		}
		text.append(" [");
		boolean first = true;
		for (String[] arc : getArcs()) {
			text.append(first ? "" : ", ").append(arc[0]).append(" -> ").append(arc[1]);
			first = false;
		}
		return text.append(']').toString();
	}
}
