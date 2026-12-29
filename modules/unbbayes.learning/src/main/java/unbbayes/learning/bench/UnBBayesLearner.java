package unbbayes.learning.bench;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.learning.AlgorithmController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Runs one of the Learning plug-in's structure learners (K2, B, hill climbing, tabu, GES, MMHC, PC-stable,
 * CBL-A, CBL-B) through
 * {@link AlgorithmController}, the way the learning window and {@code TextModeLearningToolkit} do,
 * and returns the parents it chose (issue #828). Only the structure search is run: no parameter
 * learning, no network object.
 * <p>
 * The variables are handed over in the task's presentation order (a seeded random permutation),
 * or in the true topological order for {@link #k2TrueOrder()}. K2 depends on that order; the
 * others should not.
 */
public class UnBBayesLearner implements StructureLearner {

	private final String name;
	private final String[] pamp;
	private final boolean trueOrder;

	/**
	 * @param name      the name in the results.
	 * @param pamp      paradigm, algorithm, metric and parameter, as {@link AlgorithmController}
	 *                  reads them, e.g. {@code {"Scoring", "K2", "MDL", ""}}.
	 * @param trueOrder whether to give the variables in the true topological order.
	 */
	public UnBBayesLearner(String name, String[] pamp, boolean trueOrder) {
		this.name = name;
		this.pamp = pamp.clone();
		this.trueOrder = trueOrder;
	}

	/** K2 with MDL, the plug-in's default, in a random variable order. */
	public static UnBBayesLearner k2RandomOrder() {
		return new UnBBayesLearner("UnBBayes K2 (MDL; random order)", new String[] { "Scoring", "K2", "MDL", "" }, false);
	}

	/**
	 * K2 with the MDL metric in the order the task presents the variables: the learning window's
	 * default. {@link unbbayes.learning.bootstrap.BootstrapArcStrength} presents them in the data's
	 * column order, as the learning window does.
	 */
	public static UnBBayesLearner k2() {
		return new UnBBayesLearner("UnBBayes K2 (MDL)", new String[] { "Scoring", "K2", "MDL", "" }, false);
	}

	/** K2 with MDL in the true topological order: an upper bound no user gets without the answer. */
	public static UnBBayesLearner k2TrueOrder() {
		return new UnBBayesLearner("UnBBayes K2 (MDL; true order)", new String[] { "Scoring", "K2", "MDL", "" }, true);
	}

	/** Algorithm B (greedy arc addition, no order) with MDL. */
	public static UnBBayesLearner b() {
		return new UnBBayesLearner("UnBBayes B (MDL)", new String[] { "Scoring", "B", "MDL", "" }, false);
	}

	/** Hill climbing (add, delete, reverse) with BDeu, equivalent sample size 10 (#377). */
	public static UnBBayesLearner hillClimbingBdeu() {
		return new UnBBayesLearner("UnBBayes HC (BDeu 10)", new String[] { "Scoring", "HillClimbing", "BDEU:10", "" },
				false);
	}

	/** Tabu search (#829) with BDeu, equivalent sample size 10: hill climbing that goes past local optima. */
	public static UnBBayesLearner tabuBdeu() {
		return new UnBBayesLearner("UnBBayes Tabu (BDeu 10)", new String[] { "Scoring", "Tabu", "BDEU:10", "" }, false);
	}

	/**
	 * Greedy equivalence search (#830) with BDeu, equivalent sample size 10. The equivalence class is
	 * returned with undirected edges as pairs of opposite arcs.
	 */
	public static UnBBayesLearner gesBdeu() {
		return new UnBBayesLearner("UnBBayes GES (BDeu 10)", new String[] { "Scoring", "GES", "BDEU:10", "" }, false);
	}

	/** Greedy equivalence search (#830) with BIC in natural logarithms, as pgmpy's and causal-learn's GES. */
	public static UnBBayesLearner gesBic() {
		return new UnBBayesLearner("UnBBayes GES (BIC)", new String[] { "Scoring", "GES", "BIC", "" }, false);
	}

	/** Tabu search (#829) with BIC in natural logarithms, as bnlearn's {@code tabu} with {@code score = "bic"}. */
	public static UnBBayesLearner tabuBic() {
		return new UnBBayesLearner("UnBBayes Tabu (BIC)", new String[] { "Scoring", "Tabu", "BIC", "" }, false);
	}

	/** MMHC (#832): the max-min skeleton at alpha 0.05, then hill climbing with BDeu 10 inside it. */
	public static UnBBayesLearner mmhcBdeu() {
		return new UnBBayesLearner("UnBBayes MMHC (BDeu 10)", new String[] { "Scoring", "MMHC", "BDEU:10", "" }, false);
	}

	/** MMHC (#832) with BIC, as bnlearn's {@code mmhc} with its defaults. */
	public static UnBBayesLearner mmhcBic() {
		return new UnBBayesLearner("UnBBayes MMHC (BIC)", new String[] { "Scoring", "MMHC", "BIC", "" }, false);
	}

	/**
	 * PC-stable (#378) with a G-squared test at alpha 0.01, the same significance level as the pgmpy
	 * PC-stable baseline (issue #1080). The equivalence class is returned with undirected edges as
	 * pairs of opposite arcs, as for {@link #gesBdeu()}.
	 */
	public static UnBBayesLearner pcStable() {
		return new UnBBayesLearner("UnBBayes PC-stable (G2 0.01)",
				new String[] { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE, "", "0.01" }, false);
	}

	/** CBL-A (Cheng, Bell and Liu, given an order) with mutual-information threshold 0.01. */
	public static UnBBayesLearner cblA() {
		return new UnBBayesLearner("UnBBayes CBL-A (0.01)",
				new String[] { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLA, "", "0.01" }, false);
	}

	/** CBL-B (Cheng, Bell and Liu, no order) with mutual-information threshold 0.01. */
	public static UnBBayesLearner cblB() {
		return new UnBBayesLearner("UnBBayes CBL-B (0.01)",
				new String[] { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLB, "", "0.01" }, false);
	}

	/**
	 * Called with the variables just before the search, after they were made from the task's data
	 * (issue #1863). Does nothing here; a subclass may give them options of the learning window, such
	 * as each variable's maximum number of parents or arcs to start from.
	 *
	 * @param variables the variables in the order the search sees them, with no parents yet.
	 */
	protected void beforeSearch(List<Node> variables) {
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public Dag learn(LearningTask task) {
		Dataset data = task.getData();
		int[] order = trueOrder ? task.getTrueOrder() : task.getPresentationOrder();
		// The matrix columns are permuted too, so that list index and data position agree: CBL-A and
		// CBL-B assume they do (as in the learning window) and fail otherwise.
		List<Node> variables = new ArrayList<Node>();
		for (int k = 0; k < order.length; k++) {
			LearningNode node = new LearningNode(data.getName(order[k]), k);
			node.setParticipa(true);
			node.removeStates();
			for (String state : data.getStates(order[k])) {
				node.appendState(state);
			}
			variables.add(node);
		}
		int[][] matrix = new int[data.size()][order.length];
		for (int r = 0; r < matrix.length; r++) {
			int[] row = data.getRows()[r];
			for (int k = 0; k < order.length; k++) {
				matrix[r][k] = row[order[k]];
			}
		}
		boolean counted = data.getCounts() != null;
		int[] repetitions = counted ? data.getCounts() : new int[data.size()];
		if (!counted) {
			Arrays.fill(repetitions, 1);
		}
		beforeSearch(variables);
		new AlgorithmController(variables, matrix, repetitions, data.size(), pamp.clone(), counted);
		Dag ret = new Dag(data.getNames());
		for (int k = 0; k < order.length; k++) {
			for (Node parent : variables.get(k).getParents()) {
				ret.addArc(order[((LearningNode) parent).getPos()], order[k]);
			}
		}
		return ret;
	}
}
