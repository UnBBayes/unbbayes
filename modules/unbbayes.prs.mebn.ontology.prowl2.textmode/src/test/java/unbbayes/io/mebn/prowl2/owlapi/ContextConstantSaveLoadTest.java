package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/**
 * Generic load/save test of context nodes containing constants.
 * 
 * @author cardialfly
 */
public class ContextConstantSaveLoadTest {

	private static boolean debugMode = false;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	@SuppressWarnings("deprecation")
	@Test
	public void test() throws Exception {

		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);

		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				// delegate to HermiT if pattern is found
				new org.semanticweb.HermiT.ReasonerFactory(),
				// use structural reasoning by default
				new StructuralDecompositionReasonerFactory()));

		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/EntityContextExample.owl").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);


		// prepare the facade to run reasoning
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
		
		// initialize kb
		KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		kb.loadModule(mebnFile, true);

		// run a few queries
		ObjectEntityInstance arg = mebn.getObjectEntityContainer().getEntityInstanceByName("a");
		ProbabilisticNetwork bn = runner.callLaskeyAlgorithm(mebn, kb, "OrdinaryVariableMFrag_Child", arg.getInstanceName());
		assertNotNull(bn);
		// context solved to true -> shall have query node + its parent
		assertEquals(2, bn.getNodeCount());
		
		arg = mebn.getObjectEntityContainer().getEntityInstanceByName("b");
		bn = runner.callLaskeyAlgorithm(mebn, kb, "OrdinaryVariableMFrag_Child", arg.getInstanceName());
		assertNotNull(bn);
		// context solved to false -> shall only have query node
		assertEquals(1, bn.getNodeCount());
		
		arg = mebn.getObjectEntityContainer().getEntityInstanceByName("a");
		bn = runner.callLaskeyAlgorithm(mebn, kb, "CategoricalMFrag_Child", arg.getInstanceName());
		assertNotNull(bn);
		// context solved to true -> shall have query node + its parent
		assertEquals(2, bn.getNodeCount());
		
		arg = mebn.getObjectEntityContainer().getEntityInstanceByName("c");
		bn = runner.callLaskeyAlgorithm(mebn, kb, "CategoricalMFrag_Child", arg.getInstanceName());
		assertNotNull(bn);
		// context solved to false -> shall only have query node
		assertEquals(1, bn.getNodeCount());
		
		arg = mebn.getObjectEntityContainer().getEntityInstanceByName("a");
		bn = runner.callLaskeyAlgorithm(mebn, kb, "EntityInstanceMFrag_Child", arg.getInstanceName());
		assertNotNull(bn);
		// context solved to true -> shall have query node + its parent
		assertEquals(2, bn.getNodeCount());
		
		// don't support tautologies like a = a
//		arg = mebn.getObjectEntityContainer().getEntityInstanceByName("a");
//		bn = runner.callLaskeyAlgorithm(mebn, kb, "ConstantMFrag_Child", arg.getInstanceName());
//		assertNotNull(bn);
//		// context solved to true -> shall have query node + its parent
//		assertEquals(2, bn.getNodeCount());


	}

}
