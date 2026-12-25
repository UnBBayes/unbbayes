package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.PROWL2TextModeRunner;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * The MEBN window and the text mode give the same answer with the Protégé knowledge base (issue #600).
 * <p>
 * The GUI path is the one of the PR-OWL 2 tutorial's Protégé section: File &gt; Open with "UnBBayes File
 * with PR-OWL 2.0" ({@link UbfIO2}), MEBN Options &gt; Knowledge Base "Protégé reasoners (for PR-OWL 2)"
 * ({@link PROWL2KnowledgeBaseBuilder}), then Execute Query, which {@code MEBNController.executeQuery} runs
 * through {@link MEBNQueryService}. Before the fix the query ignored the findings stored in the ontology and
 * gave 2 nodes and P(Tracked) = 80 %, against 7 nodes and 96.84 % in text mode. A second query must give the
 * same answer, and findings the user deletes between queries must stay deleted.
 */
public class ProtegeGuiQueryPathTest {

	/** HermiT throws AssertionErrors under {@code -ea}; the existing runner test turns them off the same way. */
	@BeforeClass
	public static void disableHermiTAssertions() {
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader().setClassAssertionStatus(
				org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		Debug.setDebug(false);
	}

	private static File resource(String name) throws Exception {
		return new File(ProtegeGuiQueryPathTest.class.getResource("/VehicleIdentification/" + name).toURI());
	}

	/** The SSBN's node names and the marginal of ObjectType__Obj1, as one comparable line. */
	private static String describe(ProbabilisticNetwork net) {
		Set<String> names = new TreeSet<String>();
		for (Node node : net.getNodes()) {
			names.add(node.getName());
		}
		ProbabilisticNode query = (ProbabilisticNode) net.getNode("ObjectType__Obj1");
		assertNotNull("ObjectType__Obj1 in the SSBN " + names, query);
		StringBuilder line = new StringBuilder(names.size() + " nodes " + names + "; ObjectType__Obj1:");
		for (int i = 0; i < query.getStatesSize(); i++) {
			line.append(String.format(" %s=%.4f", query.getStateAt(i), query.getMarginalAt(i)));
		}
		return line.toString();
	}

	/** The Laskey parameters MEBNController uses by default: every step on. */
	private static LaskeyAlgorithmParameters allSteps() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		return parameters;
	}

	@Test
	public void guiQueryUsesTheOntologysFindingsLikeTextMode() throws Exception {
		// text mode, as PROWL2TextModeRunner.main and PROWL2TextModeRunnerTest run it
		File owl = resource("VehicleIdentification.owl");
		MultiEntityBayesianNetwork textMTheory = Protege41CompatiblePROWL2IO.newInstance().loadMebn(owl);
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
		KnowledgeBase textKB = new PROWL2KnowledgeBaseBuilder().buildKB(textMTheory, null);
		textKB = runner.createKnowledgeBase(textKB, textMTheory);
		textKB.loadModule(owl, true);
		textKB = runner.fillFindings(textMTheory, textKB);
		String expected = describe(runner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(runner.buildQuery(textMTheory, "ObjectType", "Obj1")), textKB, textMTheory));
		assertTrue("text mode gives Tracked = 96.84 %: " + expected, expected.contains("Tracked=0.9684"));

		// the MEBN window
		MultiEntityBayesianNetwork guiMTheory = (MultiEntityBayesianNetwork) UbfIO2.getInstance()
				.load(resource("VehicleIdentification.ubf"));
		guiMTheory.startTrackingChanges(); // as the window does when it opens a model
		KnowledgeBase guiKB = new PROWL2KnowledgeBaseBuilder().buildKB(guiMTheory, null);
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		SSBN ssbn = service.executeQuery(guiMTheory, guiKB, new LaskeySSBNGenerator(allSteps()),
				Collections.singletonList(service.createQuery(guiMTheory, "ObjectType", "Obj1")));
		assertNotNull("SSBN of ObjectType(Obj1)", ssbn);
		assertEquals(expected, describe(ssbn.getProbabilisticNetwork()));

		// again: the findings are copied from the ontology once, not once per query
		ssbn = service.executeQuery(guiMTheory, guiKB, new LaskeySSBNGenerator(allSteps()),
				Collections.singletonList(service.createQuery(guiMTheory, "ObjectType", "Obj1")));
		assertEquals("second query", expected, describe(ssbn.getProbabilisticNetwork()));
		assertFalse("queries change nothing that a save would keep (#3842)", guiMTheory.hasUnsavedChanges());

		// findings deleted in the GUI stay deleted at the next query
		ResidentNode mti = guiMTheory.getDomainResidentNode("MTI");
		assertTrue("MTI has findings from the ontology", mti.getRandomVariableFindingList().size() > 0);
		mti.cleanRandomVariableFindingList();
		service.executeQuery(guiMTheory, guiKB, new LaskeySSBNGenerator(allSteps()),
				Collections.singletonList(service.createQuery(guiMTheory, "ObjectType", "Obj1")));
		assertEquals("MTI findings after deleting them", 0, mti.getRandomVariableFindingList().size());
	}

	/** Building the knowledge base, as the Options dialog does to list it, leaves the MTheory unchanged. */
	@Test
	public void buildingTheKnowledgeBaseAddsNoFindings() throws Exception {
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2.getInstance()
				.load(resource("VehicleIdentification.ubf"));
		new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
		for (ResidentNode resident : mtheory.getDomainResidentNodes()) {
			assertEquals(resident.getName(), 0, resident.getRandomVariableFindingList().size());
		}
	}
}
