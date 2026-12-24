import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * How far a chain of numeric nodes is from the closed form, for a number of bins (issue #2803). X0 is normal(0, 1), and each next
 * number is normal(factor * the one before, sd). The closed form is the Kalman filter. Writes CSV; run.sh runs it, tables.py reads it.
 */
public class NumericChains {

	private static ProbabilisticNetwork network;

	private static ProbabilisticNode number(String name, String text, int bins, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("not computed");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		network.addNode(node);
		Map<String, NumericType> types = new LinkedHashMap<String, NumericType>();
		for (ProbabilisticNode parent : parents) {
			network.addEdge(new Edge(parent, node));
			types.put(parent.getName(), NumericType.REAL);
		}
		ParentTypes parentTypes = ParentTypes.of(types, Collections.<String, List<String>>emptyMap());
		node.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL, parentTypes),
				Collections.<Double>emptyList(), bins));
		return node;
	}

	/** The normal distribution function by its series, so that the reference doesn't use UnBBayes. */
	private static double phi(double z) {
		if (Math.abs(z) > 7) {
			return z > 0 ? 1 : 0;
		}
		double term = z;
		double sum = z;
		for (int i = 3; Math.abs(term) > 1e-18; i += 2) {
			term *= z * z / i;
			sum += term;
		}
		return 0.5 + sum * Math.exp(-z * z / 2) / Math.sqrt(2 * Math.PI);
	}

	/**
	 * @param question prior: the last number, with nothing observed; start: the first one, when the last is observed one standard
	 *                 deviation up; readings: the last one, when each has a reading with an error of sd 1, from a path drawn with the seed
	 */
	private static void run(String chain, double factor, double sd, int steps, String question, int bins, int seed) throws Exception {
		network = new ProbabilisticNetwork("chain");
		Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		List<ProbabilisticNode> x = new ArrayList<ProbabilisticNode>();
		x.add(number("X0", "normal(0, 1)", bins));
		double mean = 0;
		double variance = 1;
		double covariance = 1; // of X0 and the last one
		for (int i = 1; i <= steps; i++) {
			x.add(number("X" + i, "normal(" + factor + " * X" + (i - 1) + ", " + sd + ")", bins, x.get(i - 1)));
			variance = factor * factor * variance + sd * sd;
			covariance *= factor;
		}
		ProbabilisticNode query = x.get(steps);
		if (question.equals("start")) {
			double value = Math.sqrt(variance);
			findings.put(query, NumericFinding.value(value));
			query = x.get(0);
			mean = covariance / variance * value;
			variance = 1 - covariance * covariance / variance;
		} else if (question.equals("readings")) {
			Random random = new Random(seed);
			double truth = random.nextGaussian();
			variance = 1;
			for (int i = 0; i <= steps; i++) {
				if (i > 0) {
					truth = factor * truth + sd * random.nextGaussian();
					mean *= factor;
					variance = factor * factor * variance + sd * sd;
				}
				double value = Math.rint((truth + random.nextGaussian()) * 100) / 100;
				findings.put(number("Y" + i, "normal(X" + i + ", 1)", bins, x.get(i)), NumericFinding.value(value));
				double gain = variance / (variance + 1);
				mean += gain * (value - mean);
				variance *= 1 - gain;
			}
		}
		NumericTables.compute(network);
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		algorithm.propagate();
		evidence.check(algorithm);

		double[] beliefs = evidence.beliefs(query);
		NumericSummary summary = evidence.summary(query);
		BinEdges edges = query.getNumericPart().getEdges();
		double below = 0;
		double worst = 0; // the largest error of the probability of being below an edge
		for (int i = 0; i < beliefs.length - 1; i++) {
			below += beliefs[i];
			worst = Math.max(worst, Math.abs(below - phi((edges.getEdge(i + 1) - mean) / Math.sqrt(variance))));
		}
		int largest = 0;
		for (Node node : network.getNodes()) {
			largest = Math.max(largest, ((ProbabilisticNode) node).getProbabilityFunction().tableSize());
		}
		long cliques = 0;
		for (Clique clique : evidence.getNetwork().getJunctionTree().getCliques()) {
			cliques += clique.getProbabilityFunction().tableSize();
		}
		System.out.println(String.format(Locale.ROOT, "%s,%d,%s,%d,%d,%.6f,%.6f,%s,%d,%d", chain, steps, question, bins, seed, worst,
				Math.abs(summary.average() - mean) / Math.sqrt(variance), summary.getWideStep() != null, largest, cliques));
	}

	/** Arguments: the chain (walk, steady or fine) and the number of bins. */
	public static void main(String[] args) throws Exception {
		double factor = args[0].equals("steady") ? 0.8 : 1;
		double sd = args[0].equals("steady") ? 0.6 : args[0].equals("fine") ? 0.1 : 1;
		int bins = Integer.parseInt(args[1]);
		for (int steps : new int[] { 10, 40 }) {
			run(args[0], factor, sd, steps, "prior", bins, 0);
			run(args[0], factor, sd, steps, "start", bins, 0);
			for (int seed = 1; seed <= 20; seed++) {
				run(args[0], factor, sd, steps, "readings", bins, seed);
			}
		}
	}
}
