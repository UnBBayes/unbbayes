package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionNode;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
 * Issue #2693: {@link JunctionTreeAlgorithm#associateCliques(ProbabilisticNetwork, IJunctionTree)} and the
 * clique filter of {@link JunctionTreeAlgorithm#cliques(ProbabilisticNetwork, List, IJunctionTree)} look up the
 * cliques and separators that hold a node in an index instead of scanning every one, a speed-up only.
 *
 * <p>{@link Legacy} keeps the code as it was before, copied unchanged, so each test compiles the same network with
 * both and compares the junction trees: the same cliques in the same order, the same nodes associated with each
 * clique, and the same clique or separator associated with each node.</p>
 */
public class AssociateCliquesIndexTest {

	/** The junction tree algorithm with associateCliques and cliques as they were before #2693. */
	static class Legacy extends JunctionTreeAlgorithm {
		Legacy(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		protected void associateCliques(ProbabilisticNetwork net,
				IJunctionTree junctionTree) {

			// TODO clean the code and stop using auxiliary variables reused along
			// the entire method for different purposes.
			int min;
			Node auxNode;
			Clique auxClique;
			Clique smallestClique = null;

			// reset the lists {@link Clique#getAssociatedUtilityNodesList()} and
			// {@link Clique#getAssociatedProbabilisticNodesList()}
			for (Clique clique : junctionTree.getCliques()) {
				clique.getAssociatedProbabilisticNodesList().clear();
				clique.getAssociatedUtilityNodesList().clear();
			}

			int numNodes = net.getNodeCount();
			for (int n = 0; n < numNodes; n++) {
				if (net.getNodes().get(n).getType() == Node.DECISION_NODE_TYPE) {
					continue;
				}

				min = Integer.MAX_VALUE;
				auxNode = net.getNodes().get(n);

				int numCliques = junctionTree.getCliques().size();
				for (int c = 0; c < numCliques; c++) {
					auxClique = (Clique) junctionTree.getCliques().get(c);

					if (auxClique.getProbabilityFunction().tableSize() < min
							&& SetToolkit.containsAllExact(auxClique.getNodesList(),
									auxNode.getParents())) {
						if (auxNode.getType() == Node.PROBABILISTIC_NODE_TYPE
								&& !SetToolkit.containsExact(
										auxClique.getNodesList(), auxNode)) {
							continue;
						}
						smallestClique = auxClique;
						min = smallestClique.getProbabilityFunction().tableSize();
					}
				}
				// insert to proper list
				if (auxNode instanceof ProbabilisticNode) {
					smallestClique.getAssociatedProbabilisticNodesList()
							.add(auxNode);
				} else {
					smallestClique.getAssociatedUtilityNodesList().add(auxNode);
				}
			}

			// also build the inverse link (from node to cliques)
			for (Node node : net.getNodesCopy()) {
				// this code will associate nodes with clique/separator with
				// smallest table size.
				int smallestTableSize = Integer.MAX_VALUE;

				// find smallest separator containing the node (because separators
				// are likely to have smaller table size than cliques)
				if (node instanceof ProbabilisticNode) {
					for (Separator separator : junctionTree.getSeparators()) {
						if (separator.getNodesList().contains(node)
								&& (separator.getProbabilityFunction()
										.tableSize() < smallestTableSize)) {
							if (!separator.getClique1().getNodesList()
									.contains(node)
									|| !separator.getClique2().getNodesList()
											.contains(node)) {
	//							throw new IllegalStateException("Separator " + separator + " is not an intersection between the cliques it connects.");
								Debug.println(getClass(), "Separator " + separator
										+ " is not an intersection between the cliques it connects.");
								// ignore this separator, because it is in some
								// inconsistent state
								continue;
							}
							((ProbabilisticNode) node)
									.setAssociatedClique(separator);
							smallestTableSize = separator.getProbabilityFunction()
									.tableSize();
						}
					}
				}

				// if node was not present in any separator, then associate it with
				// smallest clique.
				if (smallestTableSize == Integer.MAX_VALUE) {
					for (Clique clique : junctionTree.getCliques()) {
						if (clique.getNodesList().contains(node)
								&& (clique.getProbabilityFunction()
										.tableSize() < smallestTableSize)) {
							if (node instanceof ProbabilisticNode) {
								((ProbabilisticNode) node)
										.setAssociatedClique(clique);
							} else {
								// note: decision nodes should only be associated
								// with cliques, not separators
								((DecisionNode) node).setAssociatedClique(clique);
								break; // no need to be in the smallest clique
							}
							smallestTableSize = clique.getProbabilityFunction()
									.tableSize();
						}
					}
				}

			} // end of for each node

		}

		@Override
		protected void cliques(ProbabilisticNetwork net,
				List<INode> nodeEliminationOrder, IJunctionTree junctionTree) {

			// this will be filled with cliques instantiated so far
			List<Clique> generatedCliques = new ArrayList<Clique>();

			for (Node node : net.getNodesCopy()) {
				int eliminationOrderIndex = nodeEliminationOrder.indexOf(node);
				Clique newClique = new Clique();
				newClique.getNodesList().add(node);

				for (Node adjacentNode : node.getAdjacents()) {
					if (nodeEliminationOrder
							.indexOf(adjacentNode) > eliminationOrderIndex) {
						newClique.getNodesList().add(adjacentNode);
					}
				}
				generatedCliques.add(newClique);
			}

			if (!generatedCliques.isEmpty()) {
	//			boolean hasSwapped = true; 
	//			while (hasSwapped) {
	//				hasSwapped = false;
	//				for (int i = 0; i < generatedCliques.size() - 1; i++) {
	//					Clique clique1 = generatedCliques.get(i);
	//					Clique clique2 = generatedCliques.get(i + 1);
	//					if (clique1.getNodesList().size() > clique2.getNodesList().size()) {
	//						generatedCliques.set(i + 1, clique1);
	//						generatedCliques.set(i, clique2);
	//						hasSwapped = true;
	//					}
	//				}
	//			}
				// the above code was an sub-optimal bubble sort, so it was
				// substituted by the sorting method below (which is supposedly a
				// modified merge sort)
				Collections.sort(generatedCliques, new Comparator<Clique>() {
					/**
					 * This shall sort by clique size (larger cliques at the end)
					 */
					public int compare(Clique clique1, Clique clique2) {
						return clique1.getNodesList().size()
								- clique2.getNodesList().size();
					}
				});
			}

			int numCliques = generatedCliques.size();

			// only consider cliques that are not entirely contained in another
			// clique (e.g. if there are clique {A,B} and {A,B,C}, consider only
			// {A,B,C} and discard {A,B})
			for1: for (int i = 0; i < numCliques; i++) {
				Clique clique1 = generatedCliques.get(i);
				for (int j = i + 1; j < numCliques; j++) {
					Clique clique2 = generatedCliques.get(j);

					if (clique2.getNodesList()
							.containsAll(clique1.getNodesList())) {
						continue for1;
					}
				}
				junctionTree.getCliques().add(clique1);
			}

			// dispose the list
	//		generatedCliques.clear();
		}
	}

	private static final String[] NETS = { "examples/bn/net/asia.net", "examples/bn/net/alarm.net",
			"examples/bn/net/Pathfinder.net", "examples/bn/net/ChestClinic.net", "examples/bn/net/Cardio7Final4.net",
			"examples/bn/net/car_buyer.net", "examples/bn/net/mildew3.net", "examples/bn/net/mildew3-2.net",
			"examples/bn/net/oil-wildcatter.net", "src/test/resources/RegularID.net",
			"testdata/parity/networks/two-components.net" };

	private static ProbabilisticNetwork load(String path) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(new File("."), path));
	}

	/** The names of a list of nodes, in order. */
	private static List<String> names(List<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	/** Everything associateCliques and cliques decide, as text: cliques in order, their nodes, the links both ways. */
	private static List<String> shape(ProbabilisticNetwork net) {
		IJunctionTree tree = net.getJunctionTree();
		List<String> out = new ArrayList<String>();
		List<Clique> cliques = tree.getCliques();
		List<Separator> separators = new ArrayList<Separator>(tree.getSeparators());
		for (int c = 0; c < cliques.size(); c++) {
			Clique clique = cliques.get(c);
			out.add("clique " + c + " " + names(clique.getNodesList()) + " p=" + names(clique.getAssociatedProbabilisticNodesList())
					+ " u=" + names(clique.getAssociatedUtilityNodesList()));
		}
		for (Separator separator : separators) {
			out.add("separator " + cliques.indexOf(separator.getClique1()) + "-" + cliques.indexOf(separator.getClique2()) + " "
					+ names(separator.getNodesList()));
		}
		for (Node node : net.getNodes()) {
			Object holder = (node instanceof TreeVariable) ? ((TreeVariable) node).getAssociatedClique() : null;
			String where;
			if (holder == null) {
				where = "none";
			} else if (holder instanceof Separator) {
				where = "separator " + separators.indexOf(holder);
			} else {
				where = "clique " + cliques.indexOf(holder);
			}
			out.add("node " + node.getName() + " -> " + where);
		}
		return out;
	}

	private static void assertSameShape(String label, ProbabilisticNetwork old, ProbabilisticNetwork now) throws Exception {
		new Legacy(old).run();
		new JunctionTreeAlgorithm(now).run();
		List<String> expected = shape(old);
		assertTrue(label + ": a junction tree with cliques", expected.size() > old.getNodeCount());
		assertEquals(label, expected, shape(now));
	}

	@Test
	public void bundledNetworksAndInfluenceDiagramsGiveTheSameJunctionTree() throws Exception {
		boolean debug = Debug.isDebugMode();
		Debug.setDebug(false);
		try {
			for (String path : NETS) {
				assertSameShape(path, load(path), load(path));
			}
		} finally {
			Debug.setDebug(debug);
		}
	}

	@Test
	public void randomNetworksGiveTheSameJunctionTree() throws Exception {
		boolean debug = Debug.isDebugMode();
		Debug.setDebug(false);
		try {
			for (long seed = 1; seed <= 40; seed++) {
				int nodes = 5 + (int) (seed * 37 % 150);	// sparse and up to 150 nodes: many cliques, small tables
				int maxParents = 1 + (int) (seed % 2);
				assertSameShape("seed " + seed, MinFillTriangulationTest.randomNet(seed, nodes, maxParents, 3),
						MinFillTriangulationTest.randomNet(seed, nodes, maxParents, 3));
			}
		} finally {
			Debug.setDebug(debug);
		}
	}
}
