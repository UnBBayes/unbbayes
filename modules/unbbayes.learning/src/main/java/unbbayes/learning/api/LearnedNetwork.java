package unbbayes.learning.api;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.Node;
import unbbayes.io.CountCompatibleNetIO;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import unbbayes.learning.LearnedFromFileNote;
import unbbayes.learning.ParameterFitter;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.GraphLayoutUtil;

/** Makes the network of some arcs, for {@link LearningResult} and {@link ReviewModel}. */
final class LearnedNetwork {

	private LearnedNetwork() {
	}

	/**
	 * @param arcs arcs that make no circle; the parents of a variable are in the order of its table
	 * @return the network, with tables from every row, also those with gaps, and one case added to each cell
	 */
	static ProbabilisticNetwork of(LearningRequest request, Collection<LearnedArc> arcs) {
		LearningData data = request.getData();
		List<String> names = request.getVariables();
		ProbabilisticNetwork network = new ProbabilisticNetwork("learned net");
		for (String name : names) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.setDescription(name);
			for (String state : data.getStates(name)) {
				node.appendState(state);
			}
			node.getProbabilityFunction().addVariable(node);
			network.addNode(node);
		}
		for (LearnedArc arc : arcs) {
			try {
				network.addEdge(new Edge(network.getNode(arc.getFrom()), network.getNode(arc.getTo())));
			} catch (InvalidParentException e) {
				throw new IllegalStateException(e);
			}
		}
		List<String[]> rows = new ArrayList<String[]>();
		int[] counts = new int[data.getRowCount()];
		for (int r = 0; r < counts.length; r++) {
			String[] row = new String[names.size()];
			for (int c = 0; c < row.length; c++) {
				row[c] = data.getValue(r, names.get(c)).orElse(null);
			}
			rows.add(row);
			counts[r] = data.getCount(r);
		}
		keepCounts(network, new ParameterFitter(network).fit(names.toArray(new String[0]), rows,
				data.hasCounts() ? counts : null));
		new GraphLayoutUtil(network).doLayout();
		if (data.isFromFile()) {
			List<String> columns = new ArrayList<String>();
			for (String name : names) {
				columns.add(data.getNamesInFile().get(data.indexOf(name)));
			}
			LearnedFromFileNote.write(network, columns); // last: a change of the arcs can clear it
		}
		return network;
	}

	/**
	 * Keeps beside each table the counts that its probabilities are the shares of, the added case included: its Dirichlet
	 * parameters. So a plain .net saves them too, which it does only when the two agree.
	 */
	private static void keepCounts(ProbabilisticNetwork network, ParameterFitter.Report report) {
		for (Node node : network.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			double[] found = report.getCounts(node.getName());
			PotentialTable counts = (PotentialTable) table.clone();
			for (int cell = 0; cell < counts.tableSize(); cell++) {
				counts.setValue(cell, (float) (found[cell] + 1));
			}
			network.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName(), counts);
		}
	}
}
