package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Tests of junction_tree (issue #965): the desktop's compilation log and the tree. */
public class JunctionTreeViewTest extends ActionTestSupport {

	private static final File ASIA = new File("examples/bn/net/asia.net");

	/** The log is the desktop's, character for character, for Asia. */
	@Test
	public void logMatchesTheDesktopForAsia() throws Exception {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		JSONObject data = ok("junction_tree", null);

		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(ASIA);
		net.setCreateLog(true);
		new JunctionTreeAlgorithm(net).run();
		// the desktop finishes its log (cliques, separators) in a background thread
		String desktop = net.getLog();
		for (int i = 0; i < 100; i++) {
			Thread.sleep(50);
			String now = net.getLog();
			if (now.equals(desktop) && i > 4) {
				break;
			}
			desktop = now;
		}
		assertEquals(desktop, data.getString("log"));
		assertTrue(data.getString("log").length() > 100);
		assertFalse(data.getBoolean("logTruncated"));
		new File(net.getId() + ".txt").delete(); // the desktop path writes its log file; the action must not
	}

	/** Unlike the desktop, the action writes no log file named after the network. */
	@Test
	public void writesNoFile() {
		buildDiseaseTest();
		File file = new File(session.getNetwork().getId() + ".txt");
		file.delete();
		ok("junction_tree", null);
		assertFalse(file + " was written", file.exists());
		assertTrue(session.getNetwork().isWriteLogToDisk());
	}

	/** Asia's tree: 6 cliques of 2-3 nodes, 5 separators linking them, every node in a clique. */
	@Test
	public void listsCliquesAndSeparators() {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		JSONObject data = ok("junction_tree", null);
		JSONArray cliques = data.getJSONArray("cliques");
		JSONArray separators = data.getJSONArray("separators");
		assertEquals(cliques.length() - 1, separators.length());
		java.util.Set<String> covered = new java.util.HashSet<String>();
		for (int i = 0; i < cliques.length(); i++) {
			JSONObject clique = cliques.getJSONObject(i);
			assertEquals(i, clique.getInt("index"));
			JSONArray nodes = clique.getJSONArray("nodes");
			assertEquals(1 << nodes.length(), clique.getInt("entries"));
			for (int n = 0; n < nodes.length(); n++) {
				covered.add(nodes.getString(n));
			}
		}
		assertEquals(8, covered.size());
		JSONObject separator = separators.getJSONObject(0);
		assertTrue(separator.getInt("from") >= 0 && separator.getInt("to") >= 0);
	}

	/** It leaves the network's log option as it was, and queries still work after it. */
	@Test
	public void changesNothing() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		ok("junction_tree", null);
		assertFalse(session.getNetwork().isCreateLog());
		assertEquals(0.009 / 0.0585, posterior(ok("query", "{}"), "Disease")[0], 1e-5);
	}
}
