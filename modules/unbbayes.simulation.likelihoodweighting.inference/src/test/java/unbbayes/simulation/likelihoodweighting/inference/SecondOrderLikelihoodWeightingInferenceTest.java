package unbbayes.simulation.likelihoodweighting.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.SecondOrderLikelihoodWeighting;
import unbbayes.util.Debug;

/**
 * Basic tests of {@link SecondOrderLikelihoodWeighting}
 * @author Shou Matsumoto
 */
public class SecondOrderLikelihoodWeightingInferenceTest {

	/**
	 * Test method for {@link unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference#run()}.
	 * @throws IOException 
	 * @throws LoadException 
	 */
	@SuppressWarnings("unchecked")
	@Test
	public final void testRun() throws LoadException, IOException {
//		Debug.setDebug(true);	// force debug trace
		
		// precision is 25% (error margin is half of precision)
//		float errorMargin = .25f / 2f;
		float errorMargin = .5f;
		
		// load net
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(new File("src/test/resources/asia.net"));
		

		SecondOrderLikelihoodWeighting lw = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting.getInstance();
		lw.setNetwork(net);
		lw.setNTrials(12000);
		lw.setNumTrialsHyperParam(100);
		lw.setTimeMillis(120000);	// timeout
		
		long timeBefore = System.currentTimeMillis();
		lw.run();
		System.out.println("lw.run(), ellapsed time millis: " + (System.currentTimeMillis() - timeBefore));
		
		Map<ProbabilisticNode, List<StatisticalSummary>> statMapBeforeEvidence = (Map<ProbabilisticNode, List<StatisticalSummary>>) net.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
		assertNotNull(statMapBeforeEvidence);
		// make sure we have another instance, so that changes in this map won't affect future calls
		statMapBeforeEvidence = new HashMap<ProbabilisticNode, List<StatisticalSummary>>(statMapBeforeEvidence);
		assertEquals(net.getNodeCount(), statMapBeforeEvidence.size());
		
		Map<String, List<Float>> marginalBeforeEvidence = new HashMap<String, List<Float>>();
		for (Node node : net.getNodes()) {
			String name = node.getName();
			List<Float> marginals = new ArrayList<Float>(node.getStatesSize());
			for (int i = 0; i < node.getStatesSize(); i++) {
				marginals.add(((TreeVariable)node).getMarginalAt(i));
			}
			marginalBeforeEvidence.put(name, marginals);
		}
		
		// add and propagate evidence
		((TreeVariable)net.getNode("X")).addFinding(0);
		
		timeBefore = System.currentTimeMillis();
		lw.propagate();
		System.out.println("lw.propagate(), ellapsed time millis: " + (System.currentTimeMillis() - timeBefore));
		
		// make sure findings are there
		assertEquals(1f, ((TreeVariable)net.getNode("X")).getMarginalAt(0), 0.00005);
		assertEquals(0f, ((TreeVariable)net.getNode("X")).getMarginalAt(1), 0.00005);
		
		Map<ProbabilisticNode, List<StatisticalSummary>> statMapAfterEvidence = (Map<ProbabilisticNode, List<StatisticalSummary>>) net.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
		assertNotNull(statMapAfterEvidence);
		// make sure we have another instance, so that changes in this map won't affect future calls
		statMapAfterEvidence = new HashMap<ProbabilisticNode, List<StatisticalSummary>>(statMapAfterEvidence);
		assertEquals(net.getNodeCount(), statMapAfterEvidence.size());
		
		// make sure findings are there
		assertEquals(1f, statMapAfterEvidence.get(net.getNode("X")).get(0).getMean(), 0.00005);
		assertEquals(0f, statMapAfterEvidence.get(net.getNode("X")).get(1).getMean(), 0.00005);
		assertEquals(0f, statMapAfterEvidence.get(net.getNode("X")).get(0).getStandardDeviation(), 0.00005);
		assertEquals(0f, statMapAfterEvidence.get(net.getNode("X")).get(1).getStandardDeviation(), 0.00005);
		
		Map<String, List<Float>> marginalAfterEvidence = new HashMap<String, List<Float>>();
		for (Node node : net.getNodes()) {
			String name = node.getName();
			List<Float> marginals = new ArrayList<Float>(node.getStatesSize());
			for (int i = 0; i < node.getStatesSize(); i++) {
				marginals.add(((TreeVariable)node).getMarginalAt(i));
			}
			marginalAfterEvidence.put(name, marginals);
		}
		
		assertEquals(8, marginalBeforeEvidence.size());
		assertEquals(8, marginalAfterEvidence.size());
		
		// reset evidence and marginals
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				ProbabilisticNode pnode = (ProbabilisticNode) node;
				pnode.resetEvidence();
				pnode.initMarginalList();
			}
		}
		
		// compare with exact reasoning
		IterativeSecondOrderJunctionTreeAlgorithm toCompare = new IterativeSecondOrderJunctionTreeAlgorithm(net, lw.getNumTrialsHyperParam(), lw.getTimeMillis());
		toCompare.setToPropagateOnFirstRun(true);
		

		timeBefore = System.currentTimeMillis();
		toCompare.run();
		System.out.println("toCompare.run(), ellapsed time millis: " + (System.currentTimeMillis() - timeBefore));
		// Only the first run needs it. If left on, propagate() with evidence re-enters itself through reset(),
		// the nested call backs up a sampled CPT as the "original" one, and the net keeps random CPTs (#168).
		toCompare.setToPropagateOnFirstRun(false);
		
		// compare marginals, with error margin.
		// The marginals of LW are the means over the sampled CPTs (second order), so compare them with the means of
		// toCompare (Node#getMean()), not with its marginals, which are those of the original CPTs (first order):
		// e.g. E is 0.065 with the original CPTs but about 0.5 on average over the sampled ones (#168).
		for (Node node : net.getNodes()) {
			String name = node.getName();
			Debug.println("Node: " + name);
			List<Float> marginals = marginalBeforeEvidence.get(name);
			assertNotNull(name, marginals);
			for (int i = 0; i < node.getStatesSize(); i++) {
				Debug.println("State = " + node.getStateAt(i) + ", LW = " + marginals.get(i) + ", Comparison = " + node.getMean()[i]);
				assertEquals(name + ", " + node.getStateAt(i), node.getMean()[i], marginals.get(i), errorMargin);
			}
			Debug.println("\n");
		}
		
		// compare statistics. 
		Map<ProbabilisticNode, List<StatisticalSummary>> currentStatMap = (Map<ProbabilisticNode, List<StatisticalSummary>>) net.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
		assertNotNull(currentStatMap);
		assertEquals(net.getNodeCount(), currentStatMap.size());
		Map<ProbabilisticNode, List<StatisticalSummary>> previousStatMap = statMapBeforeEvidence;
		for (Entry<ProbabilisticNode, List<StatisticalSummary>> entry : currentStatMap.entrySet()) {
			
			List<StatisticalSummary> previousStat = previousStatMap.get(entry.getKey());
			assertNotNull(entry.toString(), previousStat);
			assertEquals(entry.toString(), previousStat.size(), entry.getValue().size());
			
			for (int i = 0; i < previousStat.size(); i++) {
				assertTrue(entry.toString(), entry.getValue().get(i).getMax() <= 1d);
				assertTrue(entry.toString(), previousStat.get(i).getMax() <= 1d);
				assertTrue(entry.toString(), entry.getValue().get(i).getMax() >= 0d);
				assertTrue(entry.toString(), previousStat.get(i).getMax() >= 0d);
				
				assertTrue(entry.toString(), entry.getValue().get(i).getMin() <= 1d);
				assertTrue(entry.toString(), previousStat.get(i).getMin() <= 1d);
				assertTrue(entry.toString(), entry.getValue().get(i).getMin() >= 0d);
				assertTrue(entry.toString(), previousStat.get(i).getMin() >= 0d);
				
				assertEquals(entry.toString(), entry.getValue().get(i).getMean(), previousStat.get(i).getMean(), errorMargin);
				
				assertTrue(entry.toString(), entry.getValue().get(i).getN() > 0);
				assertEquals(entry.toString(), entry.getValue().get(i).getN(), previousStat.get(i).getN());
				
				assertEquals(entry.toString(), entry.getValue().get(i).getStandardDeviation(), previousStat.get(i).getStandardDeviation(), errorMargin);
				
				assertEquals(entry.toString(), previousStat.get(i).getStandardDeviation(), Math.sqrt(entry.getValue().get(i).getVariance()), errorMargin);
				assertEquals(entry.toString(), entry.getValue().get(i).getStandardDeviation(), Math.sqrt(entry.getValue().get(i).getVariance()), errorMargin);
				
				// adapt error margin proportional to how many factors are supposedly added in the sum
				assertEquals(entry.toString(), entry.getValue().get(i).getSum(), previousStat.get(i).getSum(), errorMargin * entry.getValue().get(i).getN());
			}
		}
		
		// add evidence
		((TreeVariable)net.getNode("X")).addFinding(0);
		

		timeBefore = System.currentTimeMillis();
		toCompare.propagate();
		System.out.println("toCompare.propagate(), ellapsed time millis: " + (System.currentTimeMillis() - timeBefore));
		

		// compare marginals after evidence, with error margin
		for (Node node : net.getNodes()) {
			String name = node.getName();
			Debug.println("Node after evidence: " + name);
			List<Float> marginals = marginalAfterEvidence.get(name);
			assertNotNull(name, marginals);
			for (int i = 0; i < node.getStatesSize(); i++) {
				Debug.println("State = " + node.getStateAt(i) + ", LW = " + marginals.get(i) + ", Comparison = " + node.getMean()[i]);
				assertEquals(name + ", " + node.getStateAt(i), node.getMean()[i], marginals.get(i), errorMargin);
			}
			Debug.println("\n");
		}
		

		// compare statistics. 
		currentStatMap = (Map<ProbabilisticNode, List<StatisticalSummary>>) net.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
		assertNotNull(currentStatMap);
		assertEquals(net.getNodeCount(), currentStatMap.size());
		// compare with the statistics of LW after the evidence (#168)
		previousStatMap = statMapAfterEvidence;
		for (Entry<ProbabilisticNode, List<StatisticalSummary>> entry : currentStatMap.entrySet()) {
			
			List<StatisticalSummary> previousStat = previousStatMap.get(entry.getKey());
			assertNotNull(entry.toString(), previousStat);
			assertEquals(entry.toString(), previousStat.size(), entry.getValue().size());
			
			for (int i = 0; i < previousStat.size(); i++) {
				assertTrue(entry.toString(), entry.getValue().get(i).getMax() <= 1d + errorMargin);
				assertTrue(entry.toString(), previousStat.get(i).getMax() <= 1d + errorMargin);
				assertTrue(entry.toString(), entry.getValue().get(i).getMax() >= 0d - errorMargin);
				assertTrue(entry.toString(), previousStat.get(i).getMax() >= 0d - errorMargin);
				
				assertTrue(entry.toString(), entry.getValue().get(i).getMin() <= 1d + errorMargin);
				assertTrue(entry.toString(), previousStat.get(i).getMin() <= 1d + errorMargin);
				assertTrue(entry.toString(), entry.getValue().get(i).getMin() + errorMargin >= 0d);
				assertTrue(entry.toString(), previousStat.get(i).getMin() + errorMargin >= 0d);
				
				assertEquals(entry.toString(), entry.getValue().get(i).getMean(), previousStat.get(i).getMean(), errorMargin);
				
				assertTrue(entry.toString(), entry.getValue().get(i).getN() > 0);
				assertEquals(entry.toString(), entry.getValue().get(i).getN(), previousStat.get(i).getN());
				
				assertEquals(entry.toString(), entry.getValue().get(i).getStandardDeviation(), previousStat.get(i).getStandardDeviation(), errorMargin);
				
				assertEquals(entry.toString(), previousStat.get(i).getStandardDeviation(), Math.sqrt(entry.getValue().get(i).getVariance()), errorMargin);
				assertEquals(entry.toString(), entry.getValue().get(i).getStandardDeviation(), Math.sqrt(entry.getValue().get(i).getVariance()), errorMargin);
				
				// adapt error margin proportional to how many factors are supposedly added in the sum
				assertEquals(entry.toString(), entry.getValue().get(i).getSum(), previousStat.get(i).getSum(),  errorMargin * entry.getValue().get(i).getN());
			}
		}
	
	}

}
