package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.*;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.Graph;
import unbbayes.util.Debug;

/**
 * Verify that we can load PR-OWL Decision ontologies without catastrophic
 * errors.
 * 
 * @author Shou Matsumoto
 *
 */
public class ForwardCompatibilityTest {

	private static boolean backup;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		backup = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(backup);
	}

	/**
	 * Loads an ontology which imports http://www.pr-owl.org/pr-owl-decision.owl
	 */
	@Test
	public final void test() throws Exception {
		UbfIO io = UbfIO2Simple.getInstance();

		Graph graph = io.load(new File(getClass().getResource("/forward_comp/test.ubf").toURI()));
		assertNotNull(graph);
		
	}

}
