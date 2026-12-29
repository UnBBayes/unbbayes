import java.io.File;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Random;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;

/**
 * Subjective Bayesian networks ({@code IterativeJunctionTreeSBNAlgorithm}). Its answers come from drawn tables, so an exact answer
 * exists only where the counts leave nothing to draw: each column here has a hundred million cases, in the proportions of the
 * case's table. The answers then have to be those of the ordinary network. The network is a NET file with its counts.
 */
final class SbnMethod implements Method {

	private static final double CASES = 1e8;

	private ProbabilisticNetwork network;
	private IterativeJunctionTreeSBNAlgorithm algorithm;
	private RandomCase of;

	@Override
	public String name() {
		return "sbn";
	}

	@Override
	public boolean takes(Kind kind) {
		return kind == Kind.STATE;
	}

	/** No {@code CONTRADICTION}: SBN adds one to every count, so no finding is impossible in its model. */
	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING || situation == Situation.STATE || situation == Situation.SEVERAL || situation == Situation.CLEARED;
	}

	@Override
	public void open(RandomCase newCase, Random random) throws Exception {
		of = newCase;
		File file = File.createTempFile("wrong-answers", ".net");
		try {
			try (PrintWriter out = new PrintWriter(file, "UTF-8")) {
				StringBuilder names = new StringBuilder();
				for (int i = 0; i < of.states.length; i++) {
					names.append(i == 0 ? "" : ",").append('N').append(i);
				}
				out.println("net\n{\n node_size = (0 0);\n name = \"random\";\n UnBBayes_Count_Tables = \"" + names + "\";\n}");
				for (int i = 0; i < of.states.length; i++) {
					out.print("node N" + i + "\n{\n label = \"N" + i + "\";\n position = (" + 100 * i + " 0);\n states = (");
					for (int s = 0; s < of.states[i]; s++) {
						out.print("\"s" + s + "\" ");
					}
					out.println(");\n}");
				}
				for (int i = 0; i < of.states.length; i++) {
					out.print("potential (N" + i);
					// the first parent's state changes slowest in a NET file
					for (int p = 0; p < of.parents[i].length; p++) {
						out.print((p == 0 ? " | " : " ") + "N" + of.parents[i][p]);
					}
					out.print(")\n{\n data = (");
					int columns = of.tables[i].length / of.states[i];
					for (int column = 0; column < columns; column++) {
						int rest = column;
						int index = 0;
						int stride = columns;
						// the column of the case, whose first parent changes fastest, for this column of the file
						int[] state = new int[of.parents[i].length];
						for (int p = state.length - 1; p >= 0; p--) {
							state[p] = rest % of.states[of.parents[i][p]];
							rest /= of.states[of.parents[i][p]];
						}
						stride = 1;
						for (int p = 0; p < state.length; p++) {
							index += state[p] * stride;
							stride *= of.states[of.parents[i][p]];
						}
						for (int s = 0; s < of.states[i]; s++) {
							out.print(Math.round(of.tables[i][index * of.states[i] + s] * CASES) + ".0 ");
						}
					}
					out.println(");\n}");
				}
			}
			network = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		} finally {
			file.delete();
		}
		algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setNet(network);
		algorithm.run();
	}

	private TreeVariable node(int number) {
		return (TreeVariable) network.getNode("N" + number);
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) {
		node(node).addFinding(state);
	}

	@Override
	public void takeBack(int node) {
		throw new UnsupportedOperationException();
	}

	@Override
	public void clear() {
		algorithm.reset();
	}

	@Override
	public void change(RandomCase to) {
		throw new UnsupportedOperationException();
	}

	@Override
	public void saveAndOpen() {
		throw new UnsupportedOperationException();
	}

	@Override
	public Shown calculate(long samples) throws Refused {
		try {
			algorithm.propagate();
		} catch (Exception error) {
			throw new Refused(error);
		}
		return shown();
	}

	@Override
	public Shown shown() {
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[of.states[i]];
			for (int s = 0; s < ret[i].length; s++) {
				ret[i][s] = node(i).getMarginalAt(s);
			}
		}
		return new Shown(ret, null, 0);
	}

	@Override
	public String describe() {
		return "";
	}
}
