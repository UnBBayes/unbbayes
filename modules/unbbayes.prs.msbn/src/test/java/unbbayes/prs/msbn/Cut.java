package unbbayes.prs.msbn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/** A network and how it is cut: the nodes are numbers, and a node has its table in the section {@code owner}. */
class Cut {
	final int[] states;
	final int[][] parents;
	final int[] owner;
	final int[][] sections;
	final float[][] tables;
	/** what is known about each node: a weight for each state, or null */
	final float[][] findings;
	/** another weight for each state, of a likelihood, or null */
	final float[][] likelihoods;
	/** Whether an arc between two shared nodes is only in the section with the table, as in an OOBN (#4406). */
	boolean isArcInOneSection;
	private double total;

	Cut(int[][] sections, int[][] parents, int[] owner, int[] states, Random random) {
		this.sections = sections;
		this.parents = parents;
		this.owner = owner;
		this.states = states;
		this.tables = new float[states.length][];
		this.findings = new float[states.length][];
		this.likelihoods = new float[states.length][];
		for (int node = 0; node < states.length; node++) {
			int columns = 1;
			for (int parent : parents[node]) {
				columns *= states[parent];
			}
			float[] table = new float[columns * states[node]];
			for (int start = 0; start < table.length; start += states[node]) {
				float sum = 0;
				for (int i = 0; i < states[node]; i++) {
					table[start + i] = 0.05f + random.nextFloat();
					sum += table[start + i];
				}
				for (int i = 0; i < states[node]; i++) {
					table[start + i] /= sum;
				}
			}
			tables[node] = table;
		}
	}

	SingleAgentMSBN build() throws Exception {
		SingleAgentMSBN msbn = new SingleAgentMSBN("msbn");
		for (int s = 0; s < sections.length; s++) {
			SubNetwork section = new SubNetwork("section " + s);
			Map<Integer, ProbabilisticNode> nodes = new HashMap<Integer, ProbabilisticNode>();
			for (int number : sections[s]) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("N" + number);
				for (int i = 0; i < states[number]; i++) {
					node.appendState("s" + i);
				}
				node.getProbabilityFunction().addVariable(node);
				section.addNode(node);
				nodes.put(number, node);
			}
			for (int number : sections[s]) {
				for (int parent : parents[number]) {
					if (nodes.containsKey(parent) && (owner[number] == s || !isArcInOneSection)) {
						section.addEdge(new Edge(nodes.get(parent), nodes.get(number)));
					}
				}
			}
			for (int number : sections[s]) {
				PotentialTable table = nodes.get(number).getProbabilityFunction();
				for (int i = 0; i < table.tableSize(); i++) {
					table.setValue(i, owner[number] == s ? tables[number][i] : 1f / states[number]);
				}
			}
			msbn.addNetwork(section);
		}
		return msbn;
	}

	/** Enters a state, or that it isn't this one. */
	void find(SubNetwork section, int node, int state, boolean isNegative) throws Exception {
		findings[node] = new float[states[node]];
		Arrays.fill(findings[node], isNegative ? 1 : 0);
		findings[node][state] = isNegative ? 0 : 1;
		((TreeVariable) section.getNode("N" + node)).addFinding(state, isNegative);
		section.updateEvidences();
	}

	/** Makes some states impossible. */
	void addZeros(Random random) {
		for (int node = 0; node < states.length; node++) {
			for (int start = 0; start < tables[node].length; start += states[node]) {
				if (random.nextInt(3) == 0) {
					int zero = start + random.nextInt(states[node]);
					float rest = 1 - tables[node][zero];
					tables[node][zero] = 0;
					for (int i = start; i < start + states[node]; i++) {
						tables[node][i] /= rest;
					}
				}
			}
		}
	}

	double probabilityOfFindings() {
		sumOverAllStates();
		return total;
	}

	double[][] sumOverAllStates() {
		double[][] ret = new double[states.length][3];
		int[] state = new int[states.length];
		total = 0;
		int changed = 0;
		while (changed < states.length) {
			double p = 1;
			for (int node = 0; node < states.length && p > 0; node++) {
				int cell = state[node];
				int size = states[node];
				for (int parent : parents[node]) {
					cell += state[parent] * size;
					size *= states[parent];
				}
				p *= tables[node][cell] * (findings[node] == null ? 1 : findings[node][state[node]])
						* (likelihoods[node] == null ? 1 : likelihoods[node][state[node]]);
			}
			total += p;
			for (int node = 0; node < states.length; node++) {
				ret[node][state[node]] += p;
			}
			changed = 0;
			while (changed < states.length && ++state[changed] == states[changed]) {
				state[changed++] = 0;
			}
		}
		for (double[] node : ret) {
			for (int i = 0; i < node.length; i++) {
				node[i] /= total;
			}
		}
		return ret;
	}

	void assertRight(String when, SubNetwork section) {
		double[][] right = sumOverAllStates();
		for (Node node : section.getNodes()) {
			if (section.isEvidenceNode(node)) {
				continue; // added for a likelihood
			}
			int number = Integer.parseInt(node.getName().substring(1));
			for (int i = 0; i < states[number]; i++) {
				assertEquals(when + ", " + section.getId() + ", " + node.getName() + " = s" + i + " in " + this, right[number][i],
						((TreeVariable) node).getMarginalAt(i), 1e-4);
			}
		}
	}

	/** Compiles, and then enters findings in the first and in another section, and goes from one to the other. */
	void assertRight(Random random) throws Exception {
		SingleAgentMSBN msbn = build();
		msbn.compile();
		for (int s = 0; s < sections.length; s++) {
			assertRight("compiled", msbn.getNetAt(s));
		}
		SubNetwork first = msbn.getNetAt(0);
		int node = sections[0][random.nextInt(sections[0].length)];
		find(first, node, random.nextInt(states[node]), random.nextInt(3) == 0);
		assertRight("after a finding on N" + node, first);
		for (int s = 1; s < sections.length; s++) {
			msbn.shiftAttention(msbn.getNetAt(s));
			assertRight("after going there", msbn.getNetAt(s));
			int second = sections[s][random.nextInt(sections[s].length)];
			if (findings[second] == null) {
				find(msbn.getNetAt(s), second, random.nextInt(states[second]), random.nextInt(3) == 0);
				assertRight("after a finding on N" + second, msbn.getNetAt(s));
			}
		}
		msbn.shiftAttention(first);
		assertRight("back in the first", first);
	}

	@Override
	public String toString() {
		return (isArcInOneSection ? "arcs in one section, " : "") + "sections " + Arrays.deepToString(sections) + ", parents " + Arrays.deepToString(parents);
	}

	/** @param shape 0 for sections in a row, 1 for all of them around the first, 2 for any tree */
	static Cut random(Random random, int count, int shape) {
		List<int[]> parents = new ArrayList<int[]>();
		List<Integer> owner = new ArrayList<Integer>();
		List<List<Integer>> sections = new ArrayList<List<Integer>>();
		for (int s = 0; s < count; s++) {
			List<Integer> section = new ArrayList<Integer>();
			if (s > 0) {
				section.addAll(sections.get(shape == 0 ? s - 1 : shape == 1 ? 0 : random.nextInt(s)));
				Collections.shuffle(section, random);
				section = new ArrayList<Integer>(section.subList(0, 1 + random.nextInt(Math.min(4, section.size()))));
			}
			int added = count == 1 ? 2 + random.nextInt(6) : s == 0 ? 2 + random.nextInt(3) : 1 + random.nextInt(2);
			for (int i = 0; i < added; i++) {
				List<Integer> possible = new ArrayList<Integer>(section);
				Collections.shuffle(possible, random);
				int[] chosen = new int[Math.min(possible.size(), random.nextInt(3))];
				for (int p = 0; p < chosen.length; p++) {
					chosen[p] = possible.get(p);
				}
				section.add(parents.size());
				parents.add(chosen);
				owner.add(s);
			}
			// a shared node may have its parent and its table in the later section
			for (int node : section) {
				int parent = section.get(random.nextInt(section.size()));
				if (owner.get(node) != s && owner.get(parent) == s && parents.get(node).length == 0 && !isAbove(node, parent, parents)
						&& random.nextInt(3) == 0) {
					parents.set(node, new int[] {parent});
					owner.set(node, s);
				}
			}
			sections.add(section);
		}
		int[] states = new int[parents.size()];
		int[] owners = new int[states.length];
		for (int i = 0; i < states.length; i++) {
			states[i] = 2 + random.nextInt(2);
			owners[i] = owner.get(i);
		}
		int[][] cut = new int[count][];
		for (int s = 0; s < count; s++) {
			cut[s] = sections.get(s).stream().mapToInt(Integer::intValue).toArray();
		}
		return new Cut(cut, parents.toArray(new int[0][]), owners, states, random);
	}

	private static boolean isAbove(int node, int other, List<int[]> parents) {
		if (node == other) {
			return true;
		}
		for (int parent : parents.get(other)) {
			if (isAbove(node, parent, parents)) {
				return true;
			}
		}
		return false;
	}
}
