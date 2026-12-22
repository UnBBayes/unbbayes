package unbbayes.learning.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.learning.LearningBudget;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.score.DecomposableScore;

/**
 * What hill climbing and tabu search share (issue #829): the settings, the legal moves (add, delete
 * or reverse one arc, keeping the graph acyclic) and their score changes. Only the one or two
 * families a move changes are rescored, through the score's cache.
 * <p>
 * Settings, all optional:
 * <ul>
 * <li>{@link #setConstraints(StructureConstraints)}: required and forbidden arcs and an order (#737).
 * The search starts from the required arcs and never deletes or reverses them; it never adds a
 * forbidden arc or one against the order. Required arcs do not count against the parent limit.</li>
 * <li>{@link #setMaxParents(int)}: a limit on each variable's parents; none by default.</li>
 * <li>{@link #setStart(int[][])}: the structure to start from; none by default. Its forbidden arcs,
 * and its arcs past a variable's parent limit, are dropped.</li>
 * <li>{@link #setCandidateParents(boolean[][])}: only these arcs may be added, e.g. MMHC's
 * candidate parents.</li>
 * <li>{@link #setMaxMoves(int)}: a safety limit on the number of moves.</li>
 * <li>{@link #setBudget(LearningBudget)}: a time limit and a cancel switch (#1090). When the time
 * runs out the search stops and returns the best structure so far, and
 * {@link SearchResult#isStoppedEarly()} says so; a cancel throws {@link LearningCancelledException}.
 * Unlimited by default.</li>
 * </ul>
 * Settings return the search, so they chain. A search object can run more than once.
 *
 * @param <S> the concrete search, which the settings return.
 */
public abstract class LocalSearch<S extends LocalSearch<S>> {

	/** Smallest score gain that counts as an improvement, against floating-point noise. */
	public static final double MIN_GAIN = 1e-9;

	/**
	 * Whether a move's gain beats the best so far by more than {@link #MIN_GAIN} (#883). Moves are
	 * offered in a fixed order, so among gains within the tolerance of each other the first one is
	 * kept: floating-point noise in a score (a score-equivalent score gives equivalent networks
	 * the same value only in exact arithmetic) cannot decide which move a search takes.
	 *
	 * @param gain the candidate's gain.
	 * @param best the best gain so far.
	 * @return true if the candidate should replace the best.
	 */
	public static boolean clearlyBetter(double gain, double best) {
		return gain > best + MIN_GAIN;
	}

	/** The default {@link #setMaxMoves(int)}. */
	public static final int DEFAULT_MAX_MOVES = 100000;

	/** The score being maximized. */
	protected final DecomposableScore score;

	/** The number of variables. */
	protected final int n;

	private StructureConstraints constraints;
	private final int[] maxParents;
	private int[][] start;
	private boolean[][] candidateParents;
	private int maxMoves = DEFAULT_MAX_MOVES;
	private LearningBudget budget = LearningBudget.unlimited();

	/** Whether the current run hit its time limit; reset by {@link #prepare()}. */
	private boolean stoppedEarly;

	// derived from the settings by prepare()
	private boolean[][] allowed;
	private boolean[][] required;

	/**
	 * @param score the score to maximize.
	 */
	protected LocalSearch(DecomposableScore score) {
		if (score == null) {
			throw new IllegalArgumentException("a score is required");
		}
		this.score = score;
		this.n = score.getVariableCount();
		this.maxParents = new int[n];
		Arrays.fill(maxParents, Integer.MAX_VALUE);
	}

	/**
	 * Runs the search.
	 *
	 * @return the best structure found.
	 * @throws IllegalArgumentException if the constraints are invalid (see
	 *         {@link StructureConstraints#check}) or the start and the required arcs make a cycle.
	 */
	public abstract SearchResult search();

	/** @return this search, as its concrete type. */
	@SuppressWarnings("unchecked")
	private S self() {
		return (S) this;
	}

	/** @return the score being maximized. */
	public DecomposableScore getScore() {
		return score;
	}

	/**
	 * @param constraints required and forbidden arcs and an order, by variable name; null for none.
	 * @return this search.
	 */
	public S setConstraints(StructureConstraints constraints) {
		this.constraints = constraints == null || constraints.isEmpty() ? null : constraints;
		return self();
	}

	/**
	 * @param limit the most parents any variable may get, not counting required ones.
	 * @return this search.
	 */
	public S setMaxParents(int limit) {
		if (limit < 0) {
			throw new IllegalArgumentException("negative parent limit " + limit);
		}
		Arrays.fill(maxParents, limit);
		return self();
	}

	/**
	 * @param variable a variable.
	 * @param limit the most parents it may get, not counting required ones.
	 * @return this search.
	 */
	public S setMaxParents(int variable, int limit) {
		if (limit < 0) {
			throw new IllegalArgumentException("negative parent limit " + limit);
		}
		maxParents[variable] = limit;
		return self();
	}

	/**
	 * @param parents {@code parents[i]} holds the start parents of variable {@code i}; null to start
	 *        from no arcs.
	 * @return this search.
	 */
	public S setStart(int[][] parents) {
		if (parents != null && parents.length != n) {
			throw new IllegalArgumentException("start has " + parents.length + " variables, not " + n);
		}
		this.start = parents;
		return self();
	}

	/**
	 * @param candidates {@code candidates[from][to]}: whether the search may add {@code from -> to}
	 *        (by an addition or a reversal); null for every arc.
	 * @return this search.
	 */
	public S setCandidateParents(boolean[][] candidates) {
		this.candidateParents = candidates;
		return self();
	}

	/**
	 * @param limit the most moves a run applies.
	 * @return this search.
	 */
	public S setMaxMoves(int limit) {
		if (limit < 0) {
			throw new IllegalArgumentException("negative move limit " + limit);
		}
		this.maxMoves = limit;
		return self();
	}

	/** @return the most moves a run applies. */
	public int getMaxMoves() {
		return maxMoves;
	}

	/**
	 * @param budget the time limit and cancel switch of each run; null for unlimited. The deadline is
	 *        fixed when the budget is made, so make a fresh budget for each run.
	 * @return this search.
	 */
	public S setBudget(LearningBudget budget) {
		this.budget = budget == null ? LearningBudget.unlimited() : budget;
		return self();
	}

	/** @return the time limit and cancel switch; never null. */
	public LearningBudget getBudget() {
		return budget;
	}

	/**
	 * The check made once per candidate move. Once it returns true it keeps doing so for the rest of
	 * the run, and the run's result is marked as stopped early.
	 *
	 * @return true if the time is up and the search should stop with what it has.
	 * @throws LearningCancelledException if the run was cancelled.
	 */
	protected boolean outOfTime() {
		budget.checkCancelled();
		if (!stoppedEarly && budget.isExpired()) {
			stoppedEarly = true;
		}
		return stoppedEarly;
	}

	/** @return whether the current (or last) run stopped because its time ran out. */
	protected boolean stoppedEarly() {
		return stoppedEarly;
	}

	/**
	 * Checks the settings and builds the start structure: the start's arcs that are allowed or
	 * required, plus every required arc. A child's allowed start arcs past its parent limit are
	 * dropped, keeping the first ones in the start's order.
	 *
	 * @return the start structure.
	 */
	protected Dag prepare() {
		stoppedEarly = false;
		String[] names = new String[n];
		for (int i = 0; i < n; i++) {
			names[i] = score.getVariableName(i);
		}
		if (constraints != null) {
			constraints.check(Arrays.asList(names));
		}
		allowed = new boolean[n][n];
		required = new boolean[n][n];
		for (int from = 0; from < n; from++) {
			for (int to = 0; to < n; to++) {
				if (from == to) {
					continue;
				}
				required[from][to] = constraints != null && constraints.isRequired(names[from], names[to]);
				allowed[from][to] = (constraints == null || constraints.isAllowed(names[from], names[to]))
						&& (candidateParents == null || candidateParents[from][to]);
			}
		}
		Dag dag = new Dag(n);
		if (start != null) {
			for (int child = 0; child < n; child++) {
				int limited = 0;
				for (int parent : start[child]) {
					if (required[parent][child]) {
						dag.addArc(parent, child);
					} else if (allowed[parent][child] && limited < maxParents[child]) {
						dag.addArc(parent, child);
						limited++;
					}
				}
			}
		}
		for (int from = 0; from < n; from++) {
			for (int to = 0; to < n; to++) {
				if (required[from][to]) {
					dag.addArc(from, to);
				}
			}
		}
		if (!dag.isAcyclic()) {
			throw new IllegalArgumentException("The start structure and the required arcs together make a cycle");
		}
		return dag;
	}

	/**
	 * @param dag a structure.
	 * @return each family's score.
	 */
	protected double[] familyScores(Dag dag) {
		double[] scores = new double[n];
		for (int i = 0; i < n; i++) {
			scores[i] = score.familyScore(i, dag.getParents(i));
		}
		return scores;
	}

	/**
	 * @param familyScores the family scores.
	 * @return their sum.
	 */
	protected static double total(double[] familyScores) {
		double sum = 0;
		for (double s : familyScores) {
			sum += s;
		}
		return sum;
	}

	/** @return how many of the variable's parents count against its limit: required ones do not. */
	private int limitedParents(Dag dag, int child) {
		int count = dag.getParentCount(child);
		for (int from = 0; from < n; from++) {
			if (required[from][child] && dag.hasArc(from, child)) {
				count--;
			}
		}
		return count;
	}

	/**
	 * Lists the legal moves and their score changes, in a fixed order: by tail, then head; for an
	 * existing arc its deletion, then its reversal; else its addition. A move is legal if the
	 * constraints, candidate parents and parent limits allow it and the graph stays acyclic.
	 *
	 * @param dag the current structure.
	 * @param familyScores its family scores.
	 * @return the moves; none once the time budget has run out ({@link #outOfTime()}).
	 * @throws LearningCancelledException if the run was cancelled.
	 */
	protected List<Candidate> legalMoves(Dag dag, double[] familyScores) {
		boolean[][] reach = dag.reachability();
		int[] limited = new int[n];
		for (int i = 0; i < n; i++) {
			limited[i] = limitedParents(dag, i);
		}
		List<Candidate> moves = new ArrayList<Candidate>();
		for (int from = 0; from < n; from++) {
			for (int to = 0; to < n; to++) {
				if (from == to) {
					continue;
				}
				if (outOfTime()) {
					// a partial list could offer a worse move than the full one: offer none
					return new ArrayList<Candidate>();
				}
				if (dag.hasArc(from, to)) {
					if (required[from][to]) {
						continue; // a required arc is neither deleted nor reversed
					}
					double toScore = score.familyScore(to, dag.getParentsWithout(to, from));
					double deleteGain = toScore - familyScores[to];
					moves.add(new Candidate(new Move(Move.Type.DELETE, from, to), deleteGain, toScore, Double.NaN));
					// reversal: no other path from ~> to, or the new arc would close a cycle
					if (allowed[to][from] && limited[from] < maxParents[from] && !hasOtherPath(dag, reach, from, to)) {
						double fromScore = score.familyScore(from, dag.getParentsWith(from, to));
						moves.add(new Candidate(new Move(Move.Type.REVERSE, from, to),
								deleteGain + fromScore - familyScores[from], toScore, fromScore));
					}
				} else if (allowed[from][to] && limited[to] < maxParents[to] && !reach[to][from]) {
					double toScore = score.familyScore(to, dag.getParentsWith(to, from));
					moves.add(new Candidate(new Move(Move.Type.ADD, from, to), toScore - familyScores[to], toScore,
							Double.NaN));
				}
			}
		}
		return moves;
	}

	/** @return whether a path from ~> to exists other than the arc from -> to itself. */
	private boolean hasOtherPath(Dag dag, boolean[][] reach, int from, int to) {
		for (int child = 0; child < n; child++) {
			if (child != to && dag.hasArc(from, child) && reach[child][to]) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Applies a move and updates the family scores.
	 *
	 * @param dag the structure.
	 * @param familyScores its family scores.
	 * @param candidate the move, as {@link #legalMoves} scored it.
	 */
	protected static void apply(Dag dag, double[] familyScores, Candidate candidate) {
		Move move = candidate.getMove();
		move.applyTo(dag);
		familyScores[move.getTo()] = candidate.newToScore;
		if (move.getType() == Move.Type.REVERSE) {
			familyScores[move.getFrom()] = candidate.newFromScore;
		}
	}

	/**
	 * Climbs: applies the best improving move until none improves the score by more than
	 * {@link #MIN_GAIN}, the move budget runs out or the time budget does ({@link #outOfTime()}).
	 *
	 * @param dag the structure, changed in place.
	 * @param familyScores its family scores, kept up to date.
	 * @param trace receives the score after each move.
	 * @param budget the most moves to apply.
	 * @return how many moves were applied.
	 */
	protected int climb(Dag dag, double[] familyScores, List<Double> trace, int budget) {
		int applied = 0;
		while (applied < budget) {
			Candidate best = null;
			for (Candidate candidate : legalMoves(dag, familyScores)) {
				if (candidate.gain > MIN_GAIN && (best == null || clearlyBetter(candidate.gain, best.gain))) {
					best = candidate;
				}
			}
			if (best == null) {
				break;
			}
			apply(dag, familyScores, best);
			applied++;
			trace.add(total(familyScores));
		}
		return applied;
	}

	/** A legal move with its score change and the new scores of the families it changes. */
	protected static final class Candidate {
		private final Move move;
		private final double gain;
		private final double newToScore;
		private final double newFromScore;

		Candidate(Move move, double gain, double newToScore, double newFromScore) {
			this.move = move;
			this.gain = gain;
			this.newToScore = newToScore;
			this.newFromScore = newFromScore;
		}

		/** @return the move. */
		public Move getMove() {
			return move;
		}

		/** @return how much the move changes the network's score. */
		public double getGain() {
			return gain;
		}
	}
}
