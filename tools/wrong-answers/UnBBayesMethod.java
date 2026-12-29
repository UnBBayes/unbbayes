import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/** What the methods for an ordinary network have in common: the network N0, N1, ... with the tables of the case. */
abstract class UnBBayesMethod implements Method {

	private final String name;
	protected ProbabilisticNetwork network;
	protected RandomCase of;
	protected Random random;

	protected UnBBayesMethod(String name) {
		this.name = name;
	}

	@Override
	public String name() {
		return name;
	}

	/** Makes an algorithm for {@link #network}, and compiles. */
	protected abstract void compile() throws Exception;

	/** Compiles the same network again, with the same algorithm. */
	protected abstract void compileAgain() throws Exception;

	@Override
	public void open(RandomCase newCase, Random newRandom) throws Exception {
		of = newCase;
		random = newRandom;
		network = new ProbabilisticNetwork("random");
		for (int i = 0; i < of.states.length; i++) {
			Node node = create(i);
			node.setName("N" + i);
			for (int s = 0; s < of.states[i]; s++) {
				node.appendState("s" + s);
			}
			if (node instanceof ProbabilisticNode) {
				((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
			}
			network.addNode(node);
		}
		for (int i = 0; i < of.states.length; i++) {
			for (int parent : of.parents[i]) {
				network.addEdge(new Edge(variable(parent), variable(i)));
			}
			fill(i);
		}
		addMore();
		compile();
	}

	protected Node create(int number) {
		return new ProbabilisticNode();
	}

	/** For a method whose network has more than the nodes of the case. */
	protected void addMore() throws Exception {
	}

	protected ProbabilisticNode node(int number) {
		return (ProbabilisticNode) network.getNode("N" + number);
	}

	/** The same as {@link #node(int)}, also for a node that isn't a chance node. */
	protected TreeVariable variable(int number) {
		return (TreeVariable) (Node) network.getNode("N" + number);
	}

	/** Every cell is found by the names of its variables, so the order in UnBBayes's table doesn't matter. */
	protected void fill(int number) {
		fill(node(number).getProbabilityFunction(), number, of.tables[number]);
	}

	protected void fill(PotentialTable table, int number, float[] values) {
		int[] coordinate = new int[of.parents[number].length + 1];
		for (int cell = 0; cell < values.length; cell++) {
			int rest = cell;
			coordinate[table.indexOfVariable(variable(number))] = rest % of.states[number];
			rest /= of.states[number];
			for (int parent : of.parents[number]) {
				coordinate[table.indexOfVariable(variable(parent))] = rest % of.states[parent];
				rest /= of.states[parent];
			}
			table.setValue(coordinate, values[cell]);
		}
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) throws Exception {
		if (kind == Kind.STATE || kind == Kind.NOT) {
			variable(node).addFinding(state, kind == Kind.NOT);
		} else {
			variable(node).addLikeliHood(numbers.clone());
		}
	}

	@Override
	public void takeBack(int node) throws Exception {
		variable(node).resetLikelihood();
		variable(node).resetEvidence();
	}

	@Override
	public void change(RandomCase to) throws Exception {
		RandomCase from = of;
		of = to;
		for (int i = 0; i < to.states.length; i++) {
			List<Integer> before = list(from.parents[i]);
			List<Integer> after = list(to.parents[i]);
			for (int parent : before) {
				if (!after.contains(parent)) {
					network.removeEdge(network.getEdge(variable(parent), variable(i)));
				}
			}
			for (int parent : after) {
				if (!before.contains(parent)) {
					network.addEdge(new Edge(variable(parent), variable(i)));
				}
			}
			if (!before.equals(after) || !java.util.Arrays.equals(from.tables[i], to.tables[i])) {
				fill(i);
			}
		}
		compileAgain();
	}

	private static List<Integer> list(int[] numbers) {
		List<Integer> ret = new ArrayList<>();
		for (int each : numbers) {
			ret.add(each);
		}
		return ret;
	}

	@Override
	public void saveAndOpen() throws Exception {
		File file = File.createTempFile("wrong-answers", ".net");
		try {
			new NetIO().save(file, network);
			network = (ProbabilisticNetwork) new NetIO().load(file);
		} finally {
			file.delete();
		}
		compile();
	}

	protected double[][] marginals() {
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[of.states[i]];
			for (int s = 0; s < ret[i].length; s++) {
				ret[i][s] = variable(i).getMarginalAt(s);
			}
		}
		return ret;
	}
}
