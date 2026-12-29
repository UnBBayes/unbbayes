package unbbayes.prs.mebn.prowl2.procurement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Issue #1983: the Procurement red flags MTheory (examples/mebn/ProcurementRedFlags) opens in UnBBayes, and a headless SSBN
 * query on a small scene gives the posteriors that a hand calculation gives.
 *
 * <p>The file is written by {@link ProcurementRedFlagsBuilder}; run this class with
 * {@code -Dprocurement.regenerate=true} to write it again (the test then fails on purpose, so that a rewrite is reviewed).</p>
 */
public class ProcurementRedFlagsTest {

	private static final File EXAMPLE_DIR = new File("../../examples/mebn/ProcurementRedFlags");
	private static final File UBF = new File(EXAMPLE_DIR, "ProcurementRedFlags.ubf");
	/** The scene of {@link ProcurementRedFlagsBuilder#addScene}, as the editor's Load Knowledge Base reads it (#2654). */
	private static final File SCENE = new File(EXAMPLE_DIR, "ProcurementRedFlags-Scene.plm");
	/** The ontology IRI written into the file, in place of the file: address of the machine that built it. */
	private static final String IRI = "http://www.pr-owl.org/ontologies/2026/12/ProcurementRedFlags.owl";

	/** Writes the example: builds the MTheory, saves it, and replaces the machine's file: address by {@link #IRI}. */
	private static void regenerate() throws Exception {
		File tmp = Files.createTempDirectory("procurement").toFile();
		File ubf = new File(tmp, "ProcurementRedFlags.ubf");
		UbfIO2Simple.getInstance().save(ubf, new ProcurementRedFlagsBuilder().build());
		File owl = new File(tmp, "ProcurementRedFlags.owl");
		String text = new String(Files.readAllBytes(owl.toPath()), StandardCharsets.UTF_8);
		String address = owl.getCanonicalFile().toURI().toString().replaceFirst("^file:/(?!/)", "file:/");
		String own = text.substring(text.indexOf("rdf:about=\"file:") + "rdf:about=\"".length());
		own = own.substring(0, own.indexOf('"'));
		text = text.replace(own, IRI);
		EXAMPLE_DIR.mkdirs();
		Files.write(new File(EXAMPLE_DIR, "ProcurementRedFlags.owl").toPath(), text.getBytes(StandardCharsets.UTF_8));
		Files.copy(ubf.toPath(), UBF.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(UBF);
		ProcurementRedFlagsBuilder.addScene(mebn);
		File saved = new File(tmp, SCENE.getName());
		editor(mebn).saveFindings(saved);
		String scene = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8);
		// the number of the knowledge base in this run, and the model's own state names, are not part of the scene
		scene = scene.replaceAll("_MODULE_\\d+", "_MODULE_1").replaceAll("\\(ASSERT \\(THING_LABEL [^)]*\\)\\)\\R", "")
				.replaceFirst("\\R", "\n;;; An invented scene for ProcurementRedFlags.ubf: a market, a buyer, a lot of the third period, its two bidders and a person\n"
						+ ";;; who may control both. Load it with the MEBN editor's Load Knowledge Base, then ask Collusion(L1).\n");
		Files.write(SCENE.toPath(), scene.getBytes(StandardCharsets.UTF_8));
		throw new AssertionError("regenerated " + EXAMPLE_DIR + " (" + address + "); review the diff and run again without -Dprocurement.regenerate");
	}

	private static MultiEntityBayesianNetwork scene() throws Exception {
		Debug.setDebug(false);
		if (Boolean.getBoolean("procurement.regenerate")) {
			regenerate();
		}
		assertTrue(UBF + " exists", UBF.isFile());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(UBF);
		assertNotNull(mebn);
		ProcurementRedFlagsBuilder.addScene(mebn);
		return mebn;
	}

	private static ProbabilisticNetwork query(MultiEntityBayesianNetwork mebn, String node, String... args) throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		SSBN ssbn = service.executeQuery(mebn, PowerLoomKB.getNewInstanceKB(), new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(mebn, node, args)));
		assertNotNull(ssbn);
		return ssbn.getProbabilisticNetwork();
	}

	/** What the MEBN editor loads, saves and queries with, without its window. */
	private static ModelController editor(MultiEntityBayesianNetwork mebn) {
		ModelController controller = new ModelController(mebn);
		controller.setKnowledgeBase(PowerLoomKB.getNewInstanceKB());
		return controller;
	}

	/** P(state true) of the queried node. */
	private static double pTrue(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(name);
		assertNotNull(name + " in " + net.getNodes(), node);
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals("true")) {
				return node.getMarginalAt(i);
			}
		}
		throw new AssertionError(name + " has no state true");
	}

	/** The saved file keeps its size and its description. */
	@Test
	public void theFileOpensAndIsDescribed() throws Exception {
		MultiEntityBayesianNetwork mebn = scene();
		assertEquals(20, mebn.getDomainMFragList().size());
		String description = mebn.getDescription();
		assertNotNull(description);
		for (String word : new String[] { "not a model of any real organisation", "not enforced", "Awarded", "noisy-or", "Illustrative numbers",
				"CartelActive, Steers, Collusion, CoverBid, Related, Controls and SameOrganisation" }) {
			assertTrue("description mentions " + word, description.contains(word) || description.contains(word.replace("not enforced", "NOT enforced")));
		}
	}

	/**
	 * Filtering: the cartel of market M1 in the third period, given nothing observed. Hand calculation: FewSuppliers is shared by
	 * all three periods, so enumerate it. The first period has no earlier one (Previous of Q1 is Q1).
	 */
	@Test
	public void cartelFilteringMatchesTheHandCalculation() throws Exception {
		double expected = 0;
		for (boolean few : new boolean[] { true, false }) {
			double fresh = few ? 0.15 : 0.03;
			double p = fresh; // Q1: no earlier period in the SSBN
			p = p * 0.90 + (1 - p) * fresh; // Q2
			p = p * 0.90 + (1 - p) * fresh; // Q3
			expected += (few ? 0.30 : 0.70) * p;
		}
		assertEquals(expected, pTrue(query(scene(), "CartelActive", "M1", "Q3"), "CartelActive__M1_Q3"), 1e-4);
	}

	/**
	 * Collusion for lot L1 (period Q3, market M1, buyer B1, two firms O1 and O2): a noisy-or of the cartel, the steering buyer and
	 * two related tenderers. The cartel and the buyer are independent of the firms; the two Related nodes (O1,O2) and (O2,O1) read
	 * the same two Controls facts, so they are not independent of each other.
	 */
	@Test
	public void collusionIsTheNoisyOrOfItsThreeCauses() throws Exception {
		double cartel = 0;
		for (boolean few : new boolean[] { true, false }) {
			double fresh = few ? 0.15 : 0.03;
			double p = fresh;
			p = p * 0.90 + (1 - p) * fresh;
			p = p * 0.90 + (1 - p) * fresh;
			cartel += (few ? 0.30 : 0.70) * p;
		}
		double steers = 0.05;
		steers = steers * 0.85 + (1 - steers) * 0.05;
		steers = steers * 0.85 + (1 - steers) * 0.05;
		// one person H1 controls both O1 and O2 with probability 0.1 * 0.1; Related is 0.92 then, else 0.02, per node
		double both = 0.10 * 0.10;
		double anyRelated = both * (1 - 0.08 * 0.08) + (1 - both) * (1 - 0.98 * 0.98);
		double expected = 0;
		for (int c = 0; c < 2; c++) {
			for (int s = 0; s < 2; s++) {
				for (int r = 0; r < 2; r++) {
					double w = (c == 1 ? cartel : 1 - cartel) * (s == 1 ? steers : 1 - steers) * (r == 1 ? anyRelated : 1 - anyRelated);
					expected += w * ProcurementRedFlagsBuilder.noisyOr(c == 1, s == 1, r == 1);
				}
			}
		}
		assertEquals(expected, pTrue(query(scene(), "Collusion", "L1"), "Collusion__L1"), 1e-4);
	}

	/**
	 * The scene file gives the tutorial's answers (docs/tutorials/prowl2.md, #2654): loaded into the MTheory as the editor does,
	 * it holds the same findings as the scene of the tests above.
	 */
	@Test
	public void theSceneFileGivesTheTutorialsAnswers() throws Exception {
		MultiEntityBayesianNetwork fromCode = scene();
		MultiEntityBayesianNetwork fromFile = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(UBF);
		assertTrue("every finding of " + SCENE + " is read", editor(fromFile).loadFindings(SCENE));
		int findings = 0;
		for (ResidentNode node : fromCode.getDomainResidentNodes()) {
			ResidentNode same = fromFile.getDomainResidentNode(node.getName());
			assertEquals("findings of " + node.getName(), node.getRandomVariableFindingList().size(),
					same.getRandomVariableFindingList().size());
			findings += same.getRandomVariableFindingList().size();
		}
		assertEquals(15, findings);
		assertEquals(0.1702, pTrue(query(fromFile, "Collusion", "L1"), "Collusion__L1"), 5e-5);
		assertEquals(0.1592, pTrue(query(fromFile, "CartelActive", "M1", "Q3"), "CartelActive__M1_Q3"), 5e-5);
	}

	/** Every variable can be queried on the scene: nothing in the MTheory fails to build a network. */
	@Test
	public void everyVariableCanBeQueried() throws Exception {
		String[][] queries = { { "CartelActive", "M1", "Q3" }, { "Steers", "B1", "Q3" }, { "Related", "O1", "O2" },
				{ "SharesAddress", "O1", "O2" }, { "RegisterLink", "O1", "O2" }, { "NameMatch", "O1", "O2" },
				{ "RecordedOwner", "H1", "O1" }, { "FewSuppliers", "M1" }, { "ProcedureType", "P1" }, { "TurnDue", "K1" },
				{ "PriceBand", "K1" }, { "CoverBid", "K1" }, { "Awarded", "K1" }, { "ShortTenderPeriod", "P1" },
				{ "SingleBidder", "L1" }, { "Collusion", "L1" }, { "ContractState", "L1", "Q3" } };
		MultiEntityBayesianNetwork mebn = scene();
		for (String[] q : queries) {
			ProbabilisticNetwork net = query(mebn, q[0], java.util.Arrays.copyOfRange(q, 1, q.length));
			assertTrue(q[0] + " gives a network", net.getNodes().size() >= 1);
		}
	}
}
