package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.io.MonteCarloIO;

/**
 * Very basic sanity check of {@link IterativeSecondOrderJunctionTreeSampler}
 * @author Shou Matsumoto
 */
public class IterativeSecondOrderJunctionTreeSamplerTest {

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {}

	/**
	 * Test method for {@link unbbayes.simulation.montecarlo.sampling.IterativeSecondOrderJunctionTreeSampler#start(unbbayes.prs.bn.ProbabilisticNetwork, int, long)}.
	 * @throws IOException 
	 * @throws URISyntaxException 
	 */
	@Test
	public final void testStart() throws IOException, URISyntaxException {
		
		// number of outputs to generate
		int numResults = 10;
		float virtualCountMultiplier = 1f;	// default = 1
		float initialCount = 0.0000000000001f;	// default = 1
		
		// files to read
		URL netURL = getClass().getResource("./Chest_Clinic_Learned_Dirichlet.net");
		assertNotNull(netURL);
		
		
		// load net
		final ProbabilisticNetwork net = (ProbabilisticNetwork) 
				new CountCompatibleNetIO().load(new File(netURL.toURI()));
		assertNotNull(net);
		assertNotNull(net.getNodes());
		assertEquals(8, net.getNodes().size());

		// the sampler to test
		IterativeSecondOrderJunctionTreeSampler sampler = new IterativeSecondOrderJunctionTreeSampler();
		assertNotNull(sampler.getAlgorithm());
		sampler.getAlgorithm().setNet(net);
		sampler.getAlgorithm().setInitialVirtualCounts(initialCount);
		sampler.getAlgorithm().setVirtualCountMultiplier(virtualCountMultiplier);
		
		// under target/, so that a test run leaves the source tree clean (#160)
		File outFile = new File("target", getClass().getName() + ".txt");
		outFile.delete();
		
		
		// sample 1 row with current evidence
		sampler.start(net, numResults, 60000);
		byte[][] samples = sampler.getSampledStatesMatrix();
		
		assertNotNull(samples);
		assertTrue(samples.length > 0);
		assertTrue(samples[0].length > 0);

		// store all generated samples
		MonteCarloIO io = new MonteCarloIO(samples, sampler.getSamplingNodeOrderQueue());
		io.setFile(outFile);
		io.makeFile(net.getNodes());
		assertTrue(outFile.exists());
		
		outFile.deleteOnExit();
		
		
	}

}
