package unbbayes.prs.mebn.kb.extension.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.Collections;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO2RL;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.triplestore.MemoryTriplestore;
import unbbayes.util.Debug;

/**
 * The Triplestore Reasoner answers a query on an individual's short name, as the Query dialog gives it (#606).
 * <p>
 * The Query dialog lists {@code procurement1}, not its IRI. The knowledge base used to put that name in its
 * SPARQL queries as {@code <procurement1>}, which a repository rejects ("Not a valid (absolute) IRI"), so the
 * query found no participants, no findings, and gave an SSBN of one node with P(true) = 0.01 %. It now resolves the
 * name against its type's namespace.
 * <p>
 * The repository is a {@link MemoryTriplestore} loaded with the files of the tutorial, so no server is needed.
 * Opening the example needs a display: the PR-OWL 2 RL reader opens files through Protégé (as
 * {@code Prowl2ProtegePageTest} does, #500), so the tests are skipped when headless. CI runs them under xvfb.
 */
public class TriplestoreShortNamesTest {

	/** The namespace of the example's individuals. */
	static final String NS = "http://www.pr-owl.org/examples/pr-owl2/ProcurementFraud/ProcurementFraud.owl#";

	private static MultiEntityBayesianNetwork mtheory;

	/** Opens the example the plug-in ships, as "UnBBayes File with PR-OWL 2 RL" does. */
	@BeforeClass
	public static void open() throws Exception {
		Assume.assumeFalse("needs a display: the PR-OWL 2 RL reader opens files through Protégé",
				GraphicsEnvironment.isHeadless());
		Debug.setDebug(false);
		mtheory = (MultiEntityBayesianNetwork) UbfIO2RL.getInstance()
				.load(new File("examples/FraudInPublicProcurement.ubf"));
		assertNotNull(mtheory);
	}

	/**
	 * @return a knowledge base for the example, on the tutorial's data in memory
	 * @throws Exception if the files cannot be loaded
	 */
	static TriplestoreKnowledgeBase knowledgeBase() throws Exception {
		TriplestoreKnowledgeBase kb = (TriplestoreKnowledgeBase) TriplestoreKnowledgeBase.getInstance(mtheory);
		kb.getTriplestoreController().setTriplestore(new MemoryTriplestore(new File("pr-owl/pr-owl2rl.owl"),
				new File("examples/FraudInPublicProcurement.owl"), new File("examples/FraudInPublicProcurement-data.ttl")));
		return kb;
	}

	/**
	 * @param argument the procurement, by short name or IRI
	 * @return the SSBN of isSuspiciousProcurement(argument), with every step of Laskey's algorithm on
	 * @throws Exception if the query fails
	 */
	static ProbabilisticNetwork query(String argument) throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		SSBN ssbn = service.executeQuery(mtheory, knowledgeBase(), new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(mtheory, "isSuspiciousProcurement", argument)));
		assertNotNull("SSBN of isSuspiciousProcurement(" + argument + ")", ssbn);
		return ssbn.getProbabilisticNetwork();
	}

	/**
	 * @param network an SSBN
	 * @param node a node name
	 * @return P(node = true)
	 */
	static double probabilityOfTrue(ProbabilisticNetwork network, String node) {
		ProbabilisticNode n = (ProbabilisticNode) network.getNode(node);
		assertNotNull(node + " in the SSBN", n);
		for (int s = 0; s < n.getStatesSize(); s++) {
			if ("true".equals(n.getStateAt(s))) {
				return n.getMarginalAt(s);
			}
		}
		fail(node + " has no state true");
		return Double.NaN;
	}

	/** The short name finds the facts: two participants, the suspended enterprise of person1. */
	@Test
	public void shortNameFindsTheFacts() throws Exception {
		ProbabilisticNetwork ssbn = query("procurement1");
		assertEquals("SSBN nodes", 26, ssbn.getNodeCount());
		assertNotNull("a participant", ssbn.getNode("existsFrontInEnterprise__enterprise1"));
		assertTrue("the finding of the suspended enterprise",
				((ProbabilisticNode) ssbn.getNode("isSuspended__enterprise3")).hasEvidence());
		assertEquals(1.0, probabilityOfTrue(ssbn, "ownsSuspendedEnterprise__person1"), 1e-6);
		assertEquals(0.7012, probabilityOfTrue(ssbn, "isSuspiciousProcurement__procurement1"), 5e-5);
	}

	/** The full IRI, as the plug-in's old tutorial asked users to type, gives the same SSBN. */
	@Test
	public void fullIRIGivesTheSameAnswer() throws Exception {
		ProbabilisticNetwork byName = query("procurement1");
		ProbabilisticNetwork byIRI = query(NS + "procurement1");
		assertEquals(byName.getNodeCount(), byIRI.getNodeCount());
		assertEquals(probabilityOfTrue(byName, "isSuspiciousProcurement__procurement1"),
				probabilityOfTrue(byIRI, "isSuspiciousProcurement__procurement1"), 1e-9);
	}

	/** {@link TriplestoreKnowledgeBase#toIRI(OVInstance)} adds the type's namespace to short names only. */
	@Test
	public void toIRIResolvesShortNamesOnly() throws Exception {
		TriplestoreKnowledgeBase kb = knowledgeBase();
		ResidentNode node = mtheory.getDomainResidentNode("isSuspiciousProcurement");
		OrdinaryVariable procurement = node.getOrdinaryVariableByIndex(0);
		assertEquals(NS + "procurement1", kb.toIRI(OVInstance.getInstance(procurement,
				LiteralEntityInstance.getInstance("procurement1", procurement.getValueType()))));
		assertEquals(NS + "procurement1", kb.toIRI(OVInstance.getInstance(procurement,
				LiteralEntityInstance.getInstance(NS + "procurement1", procurement.getValueType()))));
		assertEquals("urn:x:p", kb.toIRI(OVInstance.getInstance(procurement,
				LiteralEntityInstance.getInstance("urn:x:p", procurement.getValueType()))));
	}

	/**
	 * A name that would close the IRI and add a pattern to the query stays inside the IRI (#342): the
	 * resolved IRI has its {@code >}, spaces and braces percent-encoded.
	 */
	@Test
	public void toIRIEscapesTheName() throws Exception {
		TriplestoreKnowledgeBase kb = knowledgeBase();
		OrdinaryVariable procurement = mtheory.getDomainResidentNode("isSuspiciousProcurement").getOrdinaryVariableByIndex(0);
		assertEquals(NS + "p1%3E%20%7B%20?s%20?p%20?o%20%7D", kb.toIRI(OVInstance.getInstance(procurement,
				LiteralEntityInstance.getInstance("p1> { ?s ?p ?o }", procurement.getValueType()))));
		assertEquals("urn:x:a%3Eb", kb.toIRI(OVInstance.getInstance(procurement,
				LiteralEntityInstance.getInstance("urn:x:a>b", procurement.getValueType()))));
	}
}
