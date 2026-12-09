package unbbayes.prs.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * The GUI and the text mode give the same answer for the same PR-OWL 2 file (issue #586).
 * <p>
 * The GUI path is the one of the PR-OWL 2 tutorial: File &gt; Open with "UnBBayes File with PR-OWL 2
 * and structural reasoner" ({@link UbfIO2Simple}), MEBN Options &gt; Knowledge Base "PR-OWL 2 adaptive
 * reasoner" ({@link PROWL2KnowledgeBaseBuilder}), polymorphism on, then Execute Query, which
 * {@code MEBNController.executeQuery} runs through {@link MEBNQueryService}; a second query must give the
 * same answer, and a finding the user deletes between queries must stay deleted. Before the fix it dropped the
 * findings stored in the ontology: 2 nodes and P(Tracked) = 80 % against 7 nodes and 96.84 %.
 */
public class GuiQueryPathTest {

	private static File resource(String name) throws Exception {
		return new File(GuiQueryPathTest.class.getResource("/VehicleIdentification/" + name).toURI());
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

	@Test
	public void guiQueryUsesTheOntologysFindingsLikeTextMode() throws Exception {
		Debug.setDebug(false);

		// text mode, as PROWL2TextModeRunner.main runs it
		File owl = resource("VehicleIdentification.owl");
		MultiEntityBayesianNetwork textMTheory = OWLAPICompatiblePROWL2IO.newInstance().loadMebn(owl);
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
		KnowledgeBase textKB = new PROWL2KnowledgeBaseBuilder().buildKB(textMTheory, null);
		textKB = runner.createKnowledgeBase(textKB, textMTheory);
		textKB.loadModule(owl, true);
		textKB = runner.fillFindings(textMTheory, textKB);
		String expected = describe(runner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(runner.buildQuery(textMTheory, "ObjectType", "Obj1")), textKB, textMTheory));

		// the GUI
		MultiEntityBayesianNetwork guiMTheory = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance()
				.load(resource("VehicleIdentification.ubf"));
		KnowledgeBase guiKB = new PROWL2KnowledgeBaseBuilder().buildKB(guiMTheory, null);
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		SSBN ssbn = service.executeQuery(guiMTheory, guiKB, new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(guiMTheory, "ObjectType", "Obj1")));
		assertNotNull("SSBN of ObjectType(Obj1)", ssbn);

		assertEquals(expected, describe(ssbn.getProbabilisticNetwork()));

		// again: the findings are copied from the ontology once, not once per query
		ssbn = service.executeQuery(guiMTheory, guiKB, new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(guiMTheory, "ObjectType", "Obj1")));
		assertEquals("second query", expected, describe(ssbn.getProbabilisticNetwork()));

		// a finding deleted in the GUI stays deleted at the next query
		ResidentNode mti = guiMTheory.getDomainResidentNode("MTI");
		assertTrue("MTI has findings from the ontology", mti.getRandomVariableFindingList().size() > 0);
		mti.cleanRandomVariableFindingList();
		ssbn = service.executeQuery(guiMTheory, guiKB, new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(guiMTheory, "ObjectType", "Obj1")));
		assertEquals("MTI findings after deleting it", 0, mti.getRandomVariableFindingList().size());
	}

	/** Building the knowledge base, as the Options dialog does to list it, leaves the MTheory unchanged. */
	@Test
	public void buildingTheKnowledgeBaseAddsNoFindings() throws Exception {
		Debug.setDebug(false);
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance()
				.load(resource("VehicleIdentification.ubf"));
		new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
		for (ResidentNode resident : mtheory.getDomainResidentNodes()) {
			assertEquals(resident.getName(), 0, resident.getRandomVariableFindingList().size());
		}
	}
}
