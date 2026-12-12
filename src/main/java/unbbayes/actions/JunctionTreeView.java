package unbbayes.actions;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.Separator;

/**
 * {@code junction_tree} (issue #965): the desktop's compilation log
 * ({@code NetworkCompilationLogManager}, shown by the compile pane's log button) and the junction
 * tree it describes: cliques and separators with their nodes and table sizes. It compiles with
 * the log on, as the desktop does when "create log" is set, and changes nothing else.
 */
final class JunctionTreeView extends AbstractAction {

	/** The longest log returned, in characters; a big network's log lists every table value. */
	static final int MAX_LOG = 200000;

	JunctionTreeView() {
		super("junction_tree",
				"Compiles the network and returns the desktop's compilation log (moralization, "
						+ "triangulation, elimination order, cliques, separators and their tables) and the "
						+ "junction tree: each clique and separator with its nodes and table size. Changes "
						+ "nothing; the evidence is not in it.",
				Schema.object(), true);
	}

	@Override
	protected ActionResult run(NetworkSession session, Args args) throws ActionException {
		ProbabilisticNetwork net = session.requireNetwork();
		String log = session.compileWithLog();
		IJunctionTree tree = net.getJunctionTree();
		JSONArray cliques = new JSONArray();
		List<Clique> list = tree.getCliques();
		for (int i = 0; i < list.size(); i++) {
			Clique clique = list.get(i);
			cliques.put(new JSONObject().put("index", i).put("nodes", names(clique.getNodesList()))
					.put("entries", clique.getProbabilityFunction().tableSize()));
		}
		JSONArray separators = new JSONArray();
		for (Separator separator : tree.getSeparators()) {
			separators.put(new JSONObject().put("from", list.indexOf(separator.getClique1()))
					.put("to", list.indexOf(separator.getClique2())).put("nodes", names(separator.getNodesList()))
					.put("entries", separator.getProbabilityFunction().tableSize()));
		}
		boolean truncated = log.length() > MAX_LOG;
		JSONObject data = new JSONObject().put("log", truncated ? log.substring(0, MAX_LOG) : log)
				.put("logTruncated", truncated).put("cliques", cliques).put("separators", separators);
		return ok("Compiled " + net.getName() + ": " + cliques.length() + " cliques, " + separators.length()
				+ " separators.", data, false);
	}

	private static JSONArray names(List<Node> nodes) {
		JSONArray ret = new JSONArray();
		for (Node node : nodes) {
			ret.put(node.getName());
		}
		return ret;
	}
}
