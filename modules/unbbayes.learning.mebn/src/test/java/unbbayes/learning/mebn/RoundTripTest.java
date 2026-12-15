package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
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

	static final double TOLERANCE = 1e-4;
	/**
	 * An SSBN has one parent node per related instance, so a family whose entity has c related instances of a parent with r
	 * states gets a table of states * r^c cells. Above 2^MAX_BITS cells UnBBayes cannot build it (the table is an array of
	 * floats); the query is then beyond the cap K and is counted, not compared.
	 */
	static final int MAX_BITS = TheoryExporter.CELL_LIMIT_BITS;
	static final String[] WORLDS = { "world-a", "world-b", "world-c", "world-d", "world-e" };

	private static JSONObject read(String world, String file) throws Exception {
		File f = new File("src/test/resources/roundtrip/" + world + "/" + file);
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	/** Loads the data as findings: every entity and relation, every subclass, and the states of the templates in {@code observed}. */
	static void load(MultiEntityBayesianNetwork mebn, JSONObject fx, List<String> observed) throws Exception {
		JSONObject entities = fx.getJSONObject("entities");
		for (String type : entities.keySet()) {
			JSONArray names = entities.getJSONArray(type);
			for (int i = 0; i < names.length(); i++) {
				ObjectEntityInstance e = mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(names.getString(i));
				mebn.getObjectEntityContainer().addEntityInstance(e);
			}
		}
		JSONObject relations = fx.getJSONObject("relations");
		for (String fk : relations.keySet()) {
			ResidentNode node = mebn.getDomainResidentNode(fk);
			JSONArray pairs = relations.getJSONArray(fk);
			for (int i = 0; i < pairs.length(); i++) {
				ObjectEntityInstance src = instance(mebn, pairs.getJSONArray(i).getString(0));
				ObjectEntityInstance dst = instance(mebn, pairs.getJSONArray(i).getString(1));
				node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { src }, dst, mebn));
			}
		}
		JSONObject subs = fx.getJSONObject("subclasses");
		for (String sub : subs.keySet()) {
			ResidentNode node = mebn.getDomainResidentNode(sub);
			if (node == null) {
				continue; // a subclass no exported family is gated by
			}
			String type = typeOf(mebn, node);
			JSONArray flags = subs.getJSONArray(sub);
			JSONArray names = entities.getJSONArray(type);
			for (int i = 0; i < flags.length(); i++) {
				Entity truth = flags.getBoolean(i) ? mebn.getBooleanStatesEntityContainer().getTrueStateEntity()
						: mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
				node.addRandomVariableFinding(new RandomVariableFinding(node,
						new ObjectEntityInstance[] { instance(mebn, names.getString(i)) }, truth, mebn));
			}
		}
		JSONObject values = fx.getJSONObject("states").getJSONObject("values");
		for (String attr : observed) {
			ResidentNode node = mebn.getDomainResidentNode(attr);
			if (node == null) {
				continue; // not exported
			}
			JSONArray names = entities.getJSONArray(typeOf(mebn, node));
			JSONArray states = values.getJSONArray(attr);
			for (int i = 0; i < states.length(); i++) {
				Entity state = null;
				for (Entity s : node.getPossibleValueList()) {
					if (s.getName().equals(attr + "_s" + states.getInt(i))) {
						state = s;
					}
				}
				node.addRandomVariableFinding(new RandomVariableFinding(node,
						new ObjectEntityInstance[] { instance(mebn, names.getString(i)) }, state, mebn));
			}
		}
	}

	private static String typeOf(MultiEntityBayesianNetwork mebn, ResidentNode node) {
		String label = node.getOrdinaryVariableList().get(0).getValueType().getName();
		return label.substring(0, label.length() - "_label".length());
	}

	private static ObjectEntityInstance instance(MultiEntityBayesianNetwork mebn, String name) {
		for (ObjectEntityInstance e : mebn.getObjectEntityContainer().getListEntityInstances()) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		throw new IllegalArgumentException(name);
	}

	@Test
	public void everyExportedFamilyOfTheFiveWorldsAnswersLikeTheLearner() throws Exception {
		StringBuilder report = new StringBuilder();
		int compared = 0;
		double lowest = 1, highest = 0;
		for (String world : WORLDS) {
			JSONObject theory = read(world, "theory.json");
			JSONObject fx = read(world, "roundtrip.json");
			JSONArray order = fx.getJSONObject("states").getJSONArray("order");
			TheoryExporter probe = new TheoryExporter();
			probe.export(theory, world);
			double worst = 0;
			int n = 0;
			int beyond = 0;
			JSONArray queries = fx.getJSONArray("queries");
			for (int q = 0; q < queries.length(); q++) {
				JSONObject query = queries.getJSONObject(q);
				String attr = query.getString("attr");
				if (probe.getNotExported().toString().contains(attr + ":")) {
					continue;
				}
				double bits = Math.log(query.getInt("states")) / Math.log(2);
				JSONArray related = query.getJSONArray("related");
				for (int j = 0; j < related.length(); j++) {
					bits += related.getJSONObject(j).getInt("count") * Math.log(related.getJSONObject(j).getInt("states")) / Math.log(2);
				}
				if (bits > MAX_BITS) {
					beyond++;
					continue;
				}
				List<String> before = new ArrayList<String>();
				for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
					before.add(order.getString(k));
				}
				TheoryExporter exporter = new TheoryExporter();
				MultiEntityBayesianNetwork mebn = exporter.export(theory, world);
				load(mebn, fx, before);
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
			}
			compared += n;
			int viaContext = 0, viaInput = 0, any = 0, gatedQueries = 0;
			for (String route : probe.getGateAs().values()) {
				viaContext += TheoryExporter.GATE_AS_CONTEXT_NODE.equals(route) ? 1 : 0;
				viaInput += TheoryExporter.GATE_AS_INPUT_NODE.equals(route) ? 1 : 0;
			}
			for (String attr : theory.getJSONObject("families").keySet()) {
				JSONArray features = theory.getJSONObject("families").getJSONObject(attr).getJSONObject("map").getJSONArray("features");
				for (int j = 0; j < features.length(); j++) {
					any += "ANY".equals(features.getJSONObject(j).getJSONArray("agg").getString(0)) ? 1 : 0;
				}
			}
			for (int q = 0; q < queries.length(); q++) {
				gatedQueries += probe.getGateAs().containsKey(queries.getJSONObject(q).getString("attr")) ? 1 : 0; // counted in the report line below
			}
			report.append(String.format("%s: %d queries compared (%d on gated families), %d beyond the cap (more than 2^%d cells), not exported: %d, worst error %.2e; gates as "
					+ "context node %d, as input node %d; ANY features %d%n", world, n, gatedQueries, beyond, MAX_BITS, probe.getNotExported().size(), worst,
					viaContext, viaInput, any));
		}
		System.out.println("ROUNDTRIP>>\n" + report + "<<ROUNDTRIP");
		assertTrue(compared > 150);
		// not a vacuous comparison: the learner's answers differ a lot from one query to another
		assertTrue("spread " + lowest + ".." + highest, highest - lowest > 0.3);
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
			String shots = System.getProperty("mebn.screenshots");
			if (shots != null && world.equals("world-e")) { // painted with printAll, never a screen capture
				java.awt.Component pane = controller.getMebnEditionPane();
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
