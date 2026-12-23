package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * The round trip of #1756: five worlds generated with the Python package, a theory learned from each with
 * {@code aggregators=(VALUE, ANY)}, exported here, the data loaded as findings, and a sample of entities queried through a
 * real SSBN. The learner's own row (computed in Python from its own aggregate columns, see {@code mebn_learning.roundtrip})
 * is the expected answer; the tolerance is 1e-4.
 */
public class RoundTripTest {

	/** Each test's time limit, from test-timeouts.properties (#2600): a hang fails fast and names the world and query it was on. */
	@Rule
	public final TimeoutBudget budget = TimeoutBudget.of(RoundTripTest.class);

	static final double TOLERANCE = 1e-4;
	/**
	 * The largest table the test builds, in cells, fixed here before any run (the research lead's ruling on #1756, R3). An SSBN has
	 * one parent node per related instance, so a family whose entity has c related instances of a parent with r states gets a table
	 * of states * r^c cells, in an array of floats. A query over the limit is skipped: it is listed, never a match and never an
	 * export failure.
	 */
	static final long MAX_CELLS = 1L << 20;
	/** The five worlds: every family of each is checked on a built query. */
	static final String[] WORLDS = { "world-a", "world-b", "world-c", "world-d", "world-e" };
	/** The five worlds and one with the default fan-in, where some queries are beyond MAX_CELLS. */
	static final String[] ALL_WORLDS = { "world-a", "world-b", "world-c", "world-d", "world-e", "world-big" };

	private static JSONObject read(String world, String file) throws Exception {
		File f = new File("src/test/resources/roundtrip/" + world + "/" + file);
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	/** The cells of the table of a query with its ANY slots over the instances: states * the product over the related slots of states^count. */
	static java.math.BigInteger cells(JSONObject query) throws Exception {
		java.math.BigInteger c = java.math.BigInteger.valueOf(query.getInt("states"));
		JSONArray related = query.getJSONArray("related");
		for (int j = 0; j < related.length(); j++) {
			c = c.multiply(java.math.BigInteger.valueOf(related.getJSONObject(j).getInt("states")).pow(related.getJSONObject(j).getInt("count")));
		}
		return c;
	}

	private static int largestCount(JSONObject query) throws Exception {
		int most = 0;
		JSONArray related = query.getJSONArray("related");
		for (int j = 0; j < related.length(); j++) {
			most = Math.max(most, related.getJSONObject(j).getInt("count"));
		}
		return most;
	}

	@Test
	public void everyExportedFamilyOfTheSixWorldsAnswersLikeTheLearner() throws Exception {
		StringBuilder report = new StringBuilder();
		StringBuilder skippedList = new StringBuilder();
		StringBuilder families = new StringBuilder();
		int compared = 0, skippedTotal = 0, queriesTotal = 0;
		double lowest = 1, highest = 0;
		for (String world : ALL_WORLDS) {
			JSONObject theory = read(world, "theory.json");
			JSONObject fx = read(world, "roundtrip.json");
			JSONArray order = fx.getJSONObject("states").getJSONArray("order");
			TheoryExporter probe = new TheoryExporter();
			probe.export(theory, world);
			double worst = 0;
			int n = 0;
			int skipped = 0;
			Map<String, Integer> checkedAt = new LinkedHashMap<String, Integer>(); // family -> largest c of a built, compared query
			JSONArray queries = fx.getJSONArray("queries");
			for (int q = 0; q < queries.length(); q++) {
				JSONObject query = queries.getJSONObject(q);
				String attr = query.getString("attr");
				if (probe.getNotExported().toString().contains(attr + ":")) {
					continue;
				}
				queriesTotal++;
				java.math.BigInteger size = cells(query);
				if (size.compareTo(java.math.BigInteger.valueOf(MAX_CELLS)) > 0) {
					skipped++;
					skippedTotal++;
					skippedList.append(String.format("  %s %s(%s): c = %d, %d states x r^c = %s cells: not built: engine limit (R3)%n", world, attr,
							query.getString("entity"), largestCount(query), query.getInt("states"), size));
					continue;
				}
				List<String> before = new ArrayList<String>();
				for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
					before.add(order.getString(k));
				}
				TimeoutBudget.at(world + " " + attr + "(" + query.getString("entity") + "), query " + q);
				TheoryExporter exporter = new TheoryExporter();
				MultiEntityBayesianNetwork mebn = exporter.export(theory, world);
				Findings.load(mebn, fx, before);
				RoundTrip.Result result = RoundTrip.query(mebn, exporter, attr, query.getString("entity"));
				JSONArray expected = query.getJSONArray("expected");
				lowest = Math.min(lowest, expected.getDouble(0));
				highest = Math.max(highest, expected.getDouble(0));
				for (int i = 0; i < expected.length(); i++) {
					double err = Math.abs(expected.getDouble(i) - result.marginals[i]);
					worst = Math.max(worst, err);
					assertEquals(world + " " + attr + "(" + query.getString("entity") + ") state " + i, expected.getDouble(i),
							result.marginals[i], TOLERANCE);
				}
				assertTrue(result.warnings.toString(), result.warnings.isEmpty());
				n++;
				Integer c = checkedAt.get(attr);
				checkedAt.put(attr, Math.max(c == null ? 0 : c, largestCount(query)));
			}
			compared += n;
			int viaContext = 0, viaInput = 0, any = 0;
			for (String route : probe.getGateAs().values()) {
				viaContext += TheoryExporter.GATE_AS_CONTEXT_NODE.equals(route) ? 1 : 0;
				viaInput += TheoryExporter.GATE_AS_INPUT_NODE.equals(route) ? 1 : 0;
			}
			for (String attr : theory.getJSONObject("families").keySet()) {
				JSONObject map = theory.getJSONObject("families").getJSONObject(attr).getJSONObject("map");
				JSONArray features = map.getJSONArray("features");
				boolean toMany = false;
				for (int j = 0; j < features.length(); j++) {
					any += "ANY".equals(features.getJSONObject(j).getJSONArray("agg").getString(0)) ? 1 : 0;
					JSONArray path = features.getJSONObject(j).getJSONArray("path");
					for (int k = 0; k < path.length(); k++) {
						toMany |= !path.getJSONObject(k).getBoolean("fwd");
					}
				}
				if (probe.getNotExported().toString().contains(attr + ":")) {
					continue;
				}
				Integer c = checkedAt.get(attr);
				families.append(String.format("  %s %s: exact, checked on %s%s%n", world, attr, c == null ? "no built query" : "a built query",
						c == null ? "" : ", largest c = " + c + (toMany ? " (to-many slot)" : "")));
				if (Arrays.asList(WORLDS).contains(world)) { // the five worlds: every family on a built query, c >= 2 for a to-many slot
					assertTrue(world + " " + attr + " has no built query", c != null);
					assertTrue(world + " " + attr + " is to-many but was checked only at c = " + c, !toMany || c >= 2);
				}
			}
			report.append(String.format("%s: %d queries compared, %d skipped (engine limit), not exported: %d, worst error %.2e; gates as "
					+ "context node %d, as input node %d; ANY features %d%n", world, n, skipped, probe.getNotExported().size(), worst,
					viaContext, viaInput, any));
		}
		System.out.println("ROUNDTRIP>>\nlargest table built: " + MAX_CELLS + " cells (2^" + Long.numberOfTrailingZeros(MAX_CELLS) + ")\n" + report
				+ String.format("skipped: %d of %d queries (%.1f%%)%n", skippedTotal, queriesTotal, 100.0 * skippedTotal / queriesTotal)
				+ "skipped queries:\n" + skippedList + "families:\n" + families + "<<ROUNDTRIP");
		assertTrue(compared > 150);
		// not a vacuous comparison: the learner's answers differ a lot from one query to another
		assertTrue("spread " + lowest + ".." + highest, highest - lowest > 0.3);
		assertTrue("world-big must exercise the skip path", skippedTotal > 0);
	}

	/**
	 * #1759: with {@code setAnyChain(true)} the queries of world-big that the tables over the instances cannot be built (the skipped ones) are
	 * built, as chains of two-parent nodes, and agree with the learner (pruning is off for such a model, see {@link RoundTrip#usesChain}).
	 */
	@Test
	public void theChainBuildsTheQueriesTheTablesCannot() throws Exception {
		JSONObject theory = read("world-big", "theory.json");
		JSONObject fx = read("world-big", "roundtrip.json");
		JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		JSONArray queries = fx.getJSONArray("queries");
		int built = 0;
		for (int q = 0; q < queries.length(); q++) {
			JSONObject query = queries.getJSONObject(q);
			String attr = query.getString("attr");
			if (cells(query).compareTo(java.math.BigInteger.valueOf(MAX_CELLS)) <= 0) {
				continue;
			}
			List<String> before = new ArrayList<String>();
			for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
				before.add(order.getString(k));
			}
			TheoryExporter exporter = new TheoryExporter();
			exporter.setAnyChain(true);
			MultiEntityBayesianNetwork mebn = exporter.export(theory, "big");
			Findings.load(mebn, fx, before);
			assertTrue(RoundTrip.usesChain(mebn));
			double[] got = RoundTrip.query(mebn, exporter, attr, query.getString("entity")).marginals;
			for (int i = 0; i < got.length; i++) {
				assertEquals(attr + "(" + query.getString("entity") + ") state " + i, query.getJSONArray("expected").getDouble(i), got[i],
						TOLERANCE);
			}
			built++;
		}
		assertTrue("the queries the tables cannot build: " + built, built >= 3);
	}

	/**
	 * The engine's chain option (#1218) for Boolean nodes, tried on the families of the exported theories: it is refused, because
	 * an exported attribute has the states A_s0, A_s1, ... and never "true" and "false" (an attribute with two states is not
	 * a Boolean node). So the option does not build the skipped queries; recorded as the finding of the research lead's point 2.
	 */
	@Test
	public void theChainOptionIsRefusedForTheExportedFamilies() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(read("world-big", "theory.json"), "big");
		int twoStates = 0;
		for (String attr : read("world-big", "theory.json").getJSONObject("families").keySet()) {
			ResidentNode node = mebn.getDomainResidentNode(attr);
			if (node == null || node.getPossibleValueList().size() != 2) {
				continue;
			}
			twoStates++;
			try {
				node.setToLimitQuantityOfParentsInstances(true);
				org.junit.Assert.fail(attr + ": the chain option was accepted");
			} catch (IllegalStateException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("boolean"));
			}
		}
		System.out.println("CHAIN>> " + twoStates + " two-state families tried: setToLimitQuantityOfParentsInstances(true) refused (not a Boolean node) <<CHAIN");
	}

	/** Every script of every exported theory compiles, after a save and a load of the UBF too. */
	@Test
	public void everyScriptOfTheFiveWorldsCompilesAfterSaveAndLoad() throws Exception {
		int scripts = 0;
		for (String world : WORLDS) {
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(read(world, "theory.json"), world);
			File ubf = new File(tmp.newFolder(), world + ".ubf");
			exporter.save(mebn, ubf);
			MultiEntityBayesianNetwork loaded = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf);
			for (unbbayes.prs.mebn.MFrag mfrag : loaded.getDomainMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					if (node.getTypeOfStates() == unbbayes.prs.mebn.IResidentNode.OBJECT_ENTITY) {
						continue; // a relation has no table
					}
					TheoryExporter.checkScript(node);
					scripts++;
				}
			}
		}
		assertTrue(scripts > 50);
	}

	@org.junit.Rule
	public org.junit.rules.TemporaryFolder tmp = new org.junit.rules.TemporaryFolder();

	/** The saved MTheories open in the MEBN editor of this UnBBayes (in-process; needs a display, so skipped when headless). */
	@Test
	public void theFiveWorldsOpenInTheMebnEditor() throws Exception {
		org.junit.Assume.assumeFalse("needs a display (use xvfb-run)", java.awt.GraphicsEnvironment.isHeadless());
		for (String world : WORLDS) {
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(read(world, "theory.json"), world);
			File ubf = new File(tmp.newFolder(), world + ".ubf");
			exporter.save(mebn, ubf);
			MultiEntityBayesianNetwork loaded = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf);
			unbbayes.controller.mebn.MEBNController controller = new unbbayes.controller.mebn.MEBNController(loaded,
					new unbbayes.gui.mebn.MEBNNetworkWindow(loaded));
			assertTrue(controller.getMebnEditionPane() != null);
			assertSameMFrags(world, mebn, controller.getMultiEntityBayesianNetwork()); // #2485: what the editor opened is the export
			String shots = System.getProperty("mebn.screenshots");
			if (shots != null) { // every world, painted with printAll, never a screen capture
				unbbayes.prs.mebn.MFrag largest = null; // shown in the graph: the MFrag with the most nodes (#2485)
				for (unbbayes.prs.mebn.MFrag m : loaded.getMFragList()) {
					if (largest == null || m.getNodeList().size() > largest.getNodeList().size()) {
						largest = m;
					}
				}
				controller.setCurrentMFrag(largest);
				controller.getScreen().getGraphPane().update(); // the node shapes; the window is never shown, so nothing else makes them
				// the edition pane that holds the graph (the network window's own), not a second one from getMebnEditionPane()
				java.awt.Component pane = javax.swing.SwingUtilities.getAncestorOfClass(unbbayes.gui.mebn.MEBNEditionPane.class,
						controller.getScreen().getGraphPane());
				java.awt.Dimension size = new java.awt.Dimension(1100, 700);
				pane.setSize(size);
				layoutAll(pane);
				java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(size.width, size.height,
						java.awt.image.BufferedImage.TYPE_INT_RGB);
				java.awt.Graphics2D g = img.createGraphics();
				g.setColor(java.awt.Color.WHITE);
				g.fillRect(0, 0, size.width, size.height);
				pane.printAll(g);
				g.dispose();
				javax.imageio.ImageIO.write(img, "png", new File(shots, "mebn-editor-" + world + ".png"));
			}
		}
	}

	/**
	 * #2485: the exporter lays out every MFrag, so no two of its nodes share a position (they were all at (0, 0)), and the UBF
	 * keeps the layout. Headless, so CI runs it.
	 */
	@Test
	public void noTwoNodesOfAnMFragShareAPositionAndTheUbfKeepsThem() throws Exception {
		for (String world : WORLDS) {
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(read(world, "theory.json"), world);
			assertTrue(world, mebn.getMFragList().size() > 1);
			for (unbbayes.prs.mebn.MFrag mfrag : mebn.getMFragList()) {
				java.util.Set<String> seen = new java.util.HashSet<String>();
				for (unbbayes.prs.Node node : mfrag.getNodeList()) {
					String at = node.getPosition().x + "," + node.getPosition().y;
					assertTrue(world + " " + mfrag.getName() + ": " + node.getName() + " shares " + at, seen.add(at));
				}
				assertTrue(world + " " + mfrag.getName(), mfrag.getNodeList().size() > 1);
			}
			File ubf = new File(tmp.newFolder(), world + ".ubf");
			exporter.save(mebn, ubf);
			assertSameMFrags(world, mebn, unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf));
		}
	}

	/**
	 * The same MFrags by name, each with the same number of nodes of every kind, and the same nodes at the same positions. A node is
	 * matched by its class, name and arguments ({@link #nodeKey}), and a key must be unique in each MFrag, so no node can stand in for
	 * another (#2503).
	 */
	static void assertSameMFrags(String world, MultiEntityBayesianNetwork exported, MultiEntityBayesianNetwork other) {
		assertEquals(world + ": MFrag count", exported.getMFragList().size(), other.getMFragList().size());
		for (unbbayes.prs.mebn.MFrag m : exported.getMFragList()) {
			unbbayes.prs.mebn.MFrag o = other.getMFragByName(m.getName());
			assertTrue(world + ": no MFrag " + m.getName(), o != null);
			String at = world + " " + m.getName() + ": ";
			assertEquals(at + "nodes", m.getNodeList().size(), o.getNodeList().size());
			assertEquals(at + "resident nodes", m.getResidentNodeList().size(), o.getResidentNodeList().size());
			assertEquals(at + "input nodes", m.getInputNodeList().size(), o.getInputNodeList().size());
			assertEquals(at + "context nodes", m.getContextNodeList().size(), o.getContextNodeList().size());
			assertEquals(at + "ordinary variables", m.getOrdinaryVariableList().size(), o.getOrdinaryVariableList().size());
			Map<String, unbbayes.prs.Node> mine = byKey(at, m), theirs = byKey(at, o);
			assertEquals(at + "nodes by class, name and arguments", new java.util.TreeSet<String>(mine.keySet()),
					new java.util.TreeSet<String>(theirs.keySet()));
			for (Map.Entry<String, unbbayes.prs.Node> e : mine.entrySet()) {
				assertEquals(at + e.getKey(), e.getValue().getPosition(), theirs.get(e.getKey()).getPosition());
			}
		}
	}

	/** The nodes of an MFrag by {@link #nodeKey}; fails if two share a key. */
	private static Map<String, unbbayes.prs.Node> byKey(String at, unbbayes.prs.mebn.MFrag mfrag) {
		Map<String, unbbayes.prs.Node> out = new java.util.HashMap<String, unbbayes.prs.Node>();
		for (unbbayes.prs.Node n : mfrag.getNodeList()) {
			String key = nodeKey(n);
			assertTrue(at + "two nodes are " + key, out.put(key, n) == null);
		}
		return out;
	}

	/**
	 * A node's class, name and arguments: the ordinary variables of a resident or input node, the formula of a context node, the type of
	 * an ordinary variable.
	 */
	static String nodeKey(unbbayes.prs.Node n) {
		StringBuilder key = new StringBuilder(n.getClass().getSimpleName()).append(' ').append(n.getName());
		List<unbbayes.prs.mebn.OrdinaryVariable> args = n instanceof unbbayes.prs.mebn.ResidentNode
				? ((unbbayes.prs.mebn.ResidentNode) n).getOrdinaryVariableList()
				: n instanceof unbbayes.prs.mebn.InputNode ? ((unbbayes.prs.mebn.InputNode) n).getOrdinaryVariableList() : null;
		if (args != null) {
			key.append('(');
			for (int i = 0; i < args.size(); i++) {
				key.append(i == 0 ? "" : ",").append(args.get(i).getName());
			}
			key.append(')');
		} else if (n instanceof unbbayes.prs.mebn.ContextNode) {
			key.append(' ').append(((unbbayes.prs.mebn.ContextNode) n).getFormula());
		} else if (n instanceof unbbayes.prs.mebn.OrdinaryVariable) {
			key.append(" : ").append(((unbbayes.prs.mebn.OrdinaryVariable) n).getValueType());
		}
		return key.toString();
	}

	/** #2503: the comparison of the editor check can fail: on a moved node, and on a node whose argument changed. */
	@Test
	public void theMFragComparisonFailsOnAMovedNodeOrAChangedArgument() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(read("world-a", "theory.json"), "world-a");
		File ubf = new File(tmp.newFolder(), "world-a.ubf");
		exporter.save(mebn, ubf);
		assertSameMFrags("world-a", mebn, unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf));

		MultiEntityBayesianNetwork moved = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf);
		unbbayes.prs.Node node = moved.getMFragList().get(moved.getMFragList().size() - 1).getNodeList().get(0);
		node.setPosition(node.getPosition().x + 1, node.getPosition().y);
		assertComparisonFails("a moved node", mebn, moved);

		MultiEntityBayesianNetwork renamed = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf);
		unbbayes.prs.mebn.ResidentNode resident = null;
		for (unbbayes.prs.mebn.MFrag m : renamed.getMFragList()) {
			for (unbbayes.prs.mebn.ResidentNode r : m.getResidentNodeList()) {
				if (resident == null && !r.getOrdinaryVariableList().isEmpty()) {
					resident = r;
				}
			}
		}
		assertTrue(resident != null);
		String before = nodeKey(resident);
		resident.getOrdinaryVariableList().get(0).setName("oRenamed");
		assertTrue(before + " vs " + nodeKey(resident), !before.equals(nodeKey(resident)));
		assertComparisonFails("a changed argument", mebn, renamed);
	}

	private static void assertComparisonFails(String what, MultiEntityBayesianNetwork exported, MultiEntityBayesianNetwork other) {
		try {
			assertSameMFrags("world-a", exported, other);
		} catch (AssertionError expected) {
			return;
		}
		throw new AssertionError("the comparison passed with " + what);
	}

	/** The export report puts every family in a class, and says which tables UnBBayes can build on the training data. */
	@Test
	public void theExportReportClassifiesEveryFamilyOfTheFiveWorlds() throws Exception {
		StringBuilder out = new StringBuilder();
		for (String world : WORLDS) {
			JSONObject theory = read(world, "theory.json");
			TheoryExporter exporter = new TheoryExporter();
			exporter.export(theory, world);
			JSONObject report = exporter.getReport();
			JSONObject families = report.getJSONObject("families");
			assertEquals(theory.getJSONObject("families").length(), families.length());
			int exact = 0, unbuildable = 0;
			for (String attr : families.keySet()) {
				JSONObject f = families.getJSONObject(attr);
				assertEquals(world + " " + attr, "exact", f.getString("fidelity"));
				exact++;
				if (!f.getBoolean("buildable_on_training_data")) {
					unbuildable++;
				}
			}
			assertEquals(false, report.getBoolean("approximated"));
			assertEquals(world, unbuildable == 0, report.getBoolean("counts"));
			out.append(String.format("%s: %d families exact, %d of them with a table UnBBayes cannot build on some training entity "
					+ "(counts: %b)%n", world, exact, unbuildable, report.getBoolean("counts")));
		}
		System.out.println("REPORT>>\n" + out + "<<REPORT");
	}

	/** The theory without subclass_shares still exports: 0.5 for each subclass, said to be assumed. And world-e as learned carries shares. */
	@Test
	public void aTheoryWithoutSubclassSharesGetsTheAssumedHalfAndSaysSo() throws Exception {
		JSONObject theory = read("world-c", "theory.json"); // gated by T0_s, whose share is not 0.5
		assertTrue(theory.has("subclass_shares"));
		TheoryExporter learned = new TheoryExporter();
		learned.export(theory, "c");
		for (String n : learned.getExportNotes()) {
			assertTrue(n, !n.contains("assumed"));
		}
		MultiEntityBayesianNetwork withShares = learned.export(theory, "c");
		assertTrue(withShares.getDomainResidentNode("T0_s").getTableFunction().contains("true = 0.611111111"));
		theory.remove("subclass_shares");
		TheoryExporter assumed = new TheoryExporter();
		assumed.export(theory, "c");
		boolean said = false;
		for (String n : assumed.getExportNotes()) {
			said |= n.contains("0.5, assumed");
		}
		assertTrue(said);
		MultiEntityBayesianNetwork without = assumed.export(theory, "c");
		assertTrue(without.getDomainResidentNode("T0_s").getTableFunction().contains("true = 0.500000000"));
	}

	/** The hand-checked A0 of world-e (VALUE(A2) on its own entity, gate T0_s positive, three rows) against a golden script. */
	@Test
	public void a0OfWorldEIsTheHandCheckedScript() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(read("world-e", "theory.json"), "e");
		ResidentNode a0 = mebn.getDomainResidentNode("A0");
		String golden = new String(Files.readAllBytes(new File("src/test/resources/golden/A0-world-e.lpd").toPath()),
				StandardCharsets.UTF_8).replace("\r\n", "\n").trim();
		assertEquals(golden, a0.getTableFunction().replace("\r\n", "\n").trim());
		assertEquals(1, a0.getMFrag().getContextNodeList().size());
		assertEquals("T0_s(oT0)", a0.getMFrag().getContextNodeList().get(0).toString());
		assertEquals("context_node", exporter.getGateAs().get("A0"));
	}

	private static void layoutAll(java.awt.Component c) {
		c.doLayout();
		if (c instanceof java.awt.Container) {
			for (java.awt.Component k : ((java.awt.Container) c).getComponents()) {
				layoutAll(k);
			}
		}
	}
}
