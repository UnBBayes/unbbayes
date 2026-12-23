package unbbayes.learning.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import unbbayes.learning.score.DecomposableScore;

/**
 * Greedy hill climbing with random restarts (issue #829). It applies the best improving move (add,
 * delete or reverse one arc) until none improves the score. Then, for each restart, it perturbs the
 * best structure found so far with a few random legal moves and climbs again, keeping the best local
 * optimum, as bnlearn's {@code hc(restart, perturb)}. With no restarts it is plain hill climbing.
 * <pre>
 * SearchResult result = new HillClimbingSearch(new DataScore(data, new BicScore()))
 *         .setRestarts(10).setPerturbation(3).setSeed(1)
 *         .setConstraints(constraints).search();
 * </pre>
 * Restarts are reproducible: the same seed gives the same result. With a time budget
 * ({@link #setBudget}) the search keeps the best structure of the climbs and restarts it finished, plus
 * the climb it was in when the time ran out.
 */
public class HillClimbingSearch extends LocalSearch<HillClimbingSearch> {

	/** The default {@link #setPerturbation(int)}, as bnlearn. */
	public static final int DEFAULT_PERTURBATION = 1;

	private int restarts;
	private int perturbation = DEFAULT_PERTURBATION;
	private long seed;

	/**
	 * @param score the score to maximize.
	 */
	public HillClimbingSearch(DecomposableScore score) {
		super(score);
	}

	/**
	 * @param restarts how many times to perturb the best structure and climb again; 0 by default.
	 * @return this search.
	 */
	public HillClimbingSearch setRestarts(int restarts) {
		if (restarts < 0) {
			throw new IllegalArgumentException("negative restarts " + restarts);
		}
		this.restarts = restarts;
		return this;
	}

	/**
	 * @param moves how many random legal moves each restart applies before climbing; at least 1.
	 * @return this search.
	 */
	public HillClimbingSearch setPerturbation(int moves) {
		if (moves < 1) {
			throw new IllegalArgumentException("a perturbation needs at least one move: " + moves);
		}
		this.perturbation = moves;
		return this;
	}

	/**
	 * @param seed the random seed of the perturbations; 0 by default.
	 * @return this search.
	 */
	public HillClimbingSearch setSeed(long seed) {
		this.seed = seed;
		return this;
	}

	/** @return the number of restarts. */
	public int getRestarts() {
		return restarts;
	}

	/** @return the random moves per restart. */
	public int getPerturbation() {
		return perturbation;
	}

	@Override
	public SearchResult search() {
		Random random = new Random(seed);
		Dag dag = prepare();
		double[] familyScores = familyScores(dag);
		List<Double> trace = new ArrayList<Double>();
		trace.add(total(familyScores));
		int moves = climb(dag, familyScores, trace, getMaxMoves());
		Dag best = dag.copy();
		double bestScore = total(familyScores);
		int ran = 0;
		for (; ran < restarts && moves < getMaxMoves() && !outOfTime(); ran++) {
			Dag current = best.copy();
			double[] currentScores = familyScores(current);
			for (int p = 0; p < perturbation && moves < getMaxMoves(); p++) {
				List<Candidate> legal = legalMoves(current, currentScores);
				if (legal.isEmpty()) {
					break;
				}
				apply(current, currentScores, legal.get(random.nextInt(legal.size())));
				moves++;
				trace.add(total(currentScores));
			}
			moves += climb(current, currentScores, trace, getMaxMoves() - moves);
			double currentScore = total(currentScores);
			if (currentScore > bestScore + MIN_GAIN) {
				best = current;
				bestScore = currentScore;
			}
		}
		return new SearchResult(restarts > 0 ? "hill climbing with restarts" : "hill climbing", score, best,
				bestScore, trace, moves, ran, stoppedEarly());
	}
}
