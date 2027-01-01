package unbbayes.gui.mebn.extension.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;

import org.junit.BeforeClass;
import org.junit.Test;
import org.protege.editor.owl.model.inference.NoOpReasoner;
import org.semanticweb.owlapi.model.OWLOntology;

import unbbayes.io.mebn.UbfIO2;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.owlapi.OWLAPIStorageImplementorDecorator;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

public class ProtegeFactsTest {

	/** HermiT throws AssertionErrors under {@code -ea}. */
	@BeforeClass
	public static void disableHermiTAssertions() {
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader().setClassAssertionStatus(
				org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		Debug.setDebug(false);
	}

	private static MultiEntityBayesianNetwork open(String path) throws Exception {
		return (MultiEntityBayesianNetwork) UbfIO2.getInstance()
				.load(new File(ProtegeFactsTest.class.getResource(path).toURI()));
	}

	/** The question of the design's picture 9, with the knowledge base set on opening and with the one chosen in the options. */
	@Test
	public void aModelWithFactsOpensWithTheKnowledgeBaseThatReadsThem() throws Exception {
		MultiEntityBayesianNetwork chosen = open("/VehicleIdentification/VehicleIdentification.ubf");
		String expected = answer(chosen, new PROWL2KnowledgeBaseBuilder().buildKB(chosen, null));

		MultiEntityBayesianNetwork opened = open("/VehicleIdentification/VehicleIdentification.ubf");
		ProtegeFacts facts = new ProtegeFacts();
		KnowledgeBase knowledgeBase = facts.getKnowledgeBaseFor(opened);
		assertNotNull(knowledgeBase);
		assertTrue(facts.isFor(knowledgeBase));
		assertTrue(facts.getSaveQuestion(knowledgeBase).contains("VehicleIdentification.owl"));
		assertEquals(expected, answer(opened, knowledgeBase));
	}

	/** It keeps MEBN's own, so the evidence files beside it can still be loaded. */
	@Test
	public void aModelWithoutFactsKeepsMebnsOwn() throws Exception {
		assertNull(new ProtegeFacts().getKnowledgeBaseFor(open("/EntityContextExample.ubf")));
	}

	/** Protégé is left with a reasoner that does nothing when its own stops while the file opens (#4220). */
	@Test
	public void aModelWhoseReasonerStoppedKeepsMebnsOwn() throws Exception {
		MultiEntityBayesianNetwork model = open("/VehicleIdentification/VehicleIdentification.ubf");
		OWLOntology ontology = ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee();
		// the reader's own storage may hand the reasoner to Protégé, which keeps its choice, so the model gets a plain one
		OWLAPIStorageImplementorDecorator stopped = OWLAPIStorageImplementorDecorator.newInstance(ontology);
		stopped.setOWLReasoner(new NoOpReasoner(ontology));
		model.setStorageImplementor(stopped);
		assertNull(new ProtegeFacts().getKnowledgeBaseFor(model));
	}

	@Test
	public void aModelThatIsInNoOntologyIsNotThisPlugins() throws Exception {
		assertNull(new ProtegeFacts().getKnowledgeBaseFor(new MultiEntityBayesianNetwork("empty")));
	}

	/** The marginal of ObjectType(Obj1), with the nodes it was found with. */
	private static String answer(MultiEntityBayesianNetwork model, KnowledgeBase knowledgeBase) throws Exception {
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		ProbabilisticNetwork net = service.executeQuery(model, knowledgeBase, new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()),
				Collections.singletonList(service.createQuery(model, "ObjectType", "Obj1"))).getProbabilisticNetwork();
		ProbabilisticNode query = (ProbabilisticNode) net.getNode("ObjectType__Obj1");
		StringBuilder line = new StringBuilder(net.getNodes().size() + " nodes:");
		for (int i = 0; i < query.getStatesSize(); i++) {
			line.append(String.format(" %s=%.4f", query.getStateAt(i), query.getMarginalAt(i)));
		}
		return line.toString();
	}
}
