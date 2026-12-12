package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.*;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.NetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.SecondOrderLikelihoodWeighting;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.util.Debug;

/**
 * Basic sanity check of {@link ChainOfResponsibilityInferenceDelegator}
 * including {@link LikelihoodWeightingInference}
 * and {@link SecondOrderLikelihoodWeighting}
 * @author Shou Matsumoto
 */
public class ChainOfResponsibilityInferenceDelegatorTest {


	/**
	 * Test method for {@link unbbayes.util.extension.bn.inference.ChainOfResponsibilityInferenceDelegator#propagate()}.
	 * @throws URISyntaxException 
	 * @throws IOException 
	 * @throws LoadException 
	 */
	@Test
	public final void testMain() throws LoadException, IOException, URISyntaxException {
		Debug.setDebug(true);
		
		// create a chain that will use iterative if there is count table, and default JT otherwise
		List<IAlgorithmChainEntry> chain = new ArrayList<IAlgorithmChainEntry>();
		IAlgorithmChainEntry countAlgorithm = new IAlgorithmChainEntry() {
			private SecondOrderLikelihoodWeighting alg = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting.getAlgorithmInstance();
			public boolean supports(Graph g) {
				// of course IterativeSecondOrderJunctionTreeAlgorithm shoud support it
				if (!alg.supports(g)) {
					return false;
				}
				// check if there is count table
				if (!(g instanceof Network)) {
					return false;
				}
				for (Node node : g.getNodes()) {
					Object val = g.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName());
					if (val == null) {
						return false;
					} else if (!(val instanceof IProbabilityFunction)) {
						return false;
					}
				}
				return true;
			}
			public IInferenceAlgorithm getInferenceAlgorithm() {
				return alg;
			}
		};
		chain.add(countAlgorithm);
		
		// add likelihood weighting as default algorithm for Bayes net
		LikelihoodWeightingInference lw = new LikelihoodWeightingInference();
		chain.add(lw);
		
		// add junction tree to support ID
		JunctionTreeAlgorithm junctionTreeAlgorithm = new JunctionTreeAlgorithm();
		chain.add(junctionTreeAlgorithm);
		ChainOfResponsibilityInferenceDelegator delegator = (ChainOfResponsibilityInferenceDelegator) ChainOfResponsibilityInferenceDelegator.getInstance(chain);
		
		assertNotNull(delegator);
		assertNotNull(delegator.getChainOfResponsibility());
		assertEquals(chain.size(), delegator.getChainOfResponsibility().size());
		
		assertNull(delegator.getCompatibleAlgorithm());
		
		try {
			delegator.run();
			fail("Should throw UnsupportedOperationException");
		} catch (UnsupportedOperationException e) {}
		try {
			delegator.propagate();
			fail("Should throw UnsupportedOperationException");
		} catch (UnsupportedOperationException e) {}
		try {
			delegator.reset();
			fail("Should throw UnsupportedOperationException");
		} catch (UnsupportedOperationException e) {}
		
		// check net without counts
		Graph g = new NetIO().load(new File(getClass().getResource("/asia.net").toURI()));
		assertNotNull(g);
		assertTrue(g.getNodeCount() > 0);
		assertTrue(g instanceof ProbabilisticNetwork);
		
		// setting network should work fine
		delegator.setNetwork(g);
		assertEquals(g, delegator.getNetwork());
		for (IAlgorithmChainEntry entry : chain) {
			assertEquals(g, entry.getInferenceAlgorithm().getNetwork());
		}
		
		// should delegate to LW if there is no count
		assertEquals(lw, delegator.getCompatibleAlgorithm());
		
		// should run with no problem
		delegator.run();
		delegator.propagate();
		delegator.reset();
		
		// check marginals
		for (Node node : g.getNodes()) {
			assertTrue(node.getName(), node instanceof TreeVariable);
			TreeVariable tv = (TreeVariable) node;
			for (int state = 0; state < tv.getStatesSize(); state++) {
				assertTrue(tv.getName() + ", state " + state, tv.getMarginalAt(state) >= -0.00005);
				assertTrue(tv.getName() + ", state " + state, tv.getMarginalAt(state) <= 1.00005);
			}
		}
		
		// check net with counts
		g = new CountCompatibleNetIO().load(new File(getClass().getResource("/asia.net").toURI()));
		assertNotNull(g);
		assertTrue(g.getNodeCount() > 0);
		assertTrue(g instanceof ProbabilisticNetwork);
		
		// setting network should work fine
		delegator.setNetwork(g);
		assertEquals(g, delegator.getNetwork());
		for (IAlgorithmChainEntry entry : chain) {
			assertEquals(g, entry.getInferenceAlgorithm().getNetwork());
		}
		
		// should delegate to count algorithm if there are counts
		assertEquals(countAlgorithm.getInferenceAlgorithm(), delegator.getCompatibleAlgorithm());
		
		// should run with no problem
		delegator.run();
		delegator.propagate();
		delegator.reset();
		
		// check marginals
		for (Node node : g.getNodes()) {
			assertTrue(node.getName(), node instanceof TreeVariable);
			TreeVariable tv = (TreeVariable) node;
			for (int state = 0; state < tv.getStatesSize(); state++) {
				assertTrue(tv.getName() + ", state " + state, tv.getMarginalAt(state) >= -0.00005);
				assertTrue(tv.getName() + ", state " + state, tv.getMarginalAt(state) <= 1.00005);
			}
		}
		

		// check ID
		g = new NetIO().load(new File(getClass().getResource("/car_buyer.net").toURI()));
		assertNotNull(g);
		assertTrue(g.getNodeCount() > 0);
		assertTrue(g instanceof ProbabilisticNetwork);
		
		// setting network should work fine
		delegator.setNetwork(g);
		assertEquals(g, delegator.getNetwork());
		for (IAlgorithmChainEntry entry : chain) {
			assertEquals(g, entry.getInferenceAlgorithm().getNetwork());
		}
		
		// should delegate to JT if this is an influence diagram
		assertEquals(junctionTreeAlgorithm, delegator.getCompatibleAlgorithm());
		
		// should run with no problem
		delegator.run();
		delegator.propagate();
		delegator.reset();
		
		// check marginals
		for (Node node : g.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				for (int state = 0; state < node.getStatesSize(); state++) {
					assertTrue(node.getName() + ", state " + state, ((ProbabilisticNode)node).getMarginalAt(state) >= -0.00005);
					assertTrue(node.getName() + ", state " + state, ((ProbabilisticNode)node).getMarginalAt(state) <= 1.00005);
				}
			}
		}
		
	}

}
