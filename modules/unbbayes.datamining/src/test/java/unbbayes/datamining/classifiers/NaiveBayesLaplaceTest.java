package unbbayes.datamining.classifiers;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.PotentialTable;

/**
 * The Laplace estimator of the naive Bayes classifier is added once per distribution, so that
 * the probabilities sum to 1 (#516).
 */
public class NaiveBayesLaplaceTest {

	private static InstanceSet weather() throws Exception {
		ArffLoader loader = new ArffLoader(new File("examples/weather.nominal.arff"), -1);
		while (loader.getInstance()) {
			// read all instances
		}
		InstanceSet set = loader.getInstanceSet();
		set.setClassIndex(set.numAttributes() - 1);
		return set;
	}

	@Test
	public void testLaplaceCorrectionOnWeatherData() throws Exception {
		NaiveBayes nb = new NaiveBayes();
		nb.buildClassifier(weather());
		ProbabilisticNetwork net = nb.getProbabilisticNetwork();

		// priors: (9+1)/(14+2) and (5+1)/(14+2)
		PotentialTable play = ((ProbabilisticNode) net.getNode("play")).getProbabilityFunction();
		assertEquals(0.625, play.getValue(0), 1e-6);
		assertEquals(0.375, play.getValue(1), 1e-6);

		// P(outlook | play): each conditional distribution sums to 1 (3 values -> table sums to 2)
		PotentialTable outlook = ((ProbabilisticNode) net.getNode("outlook")).getProbabilityFunction();
		double total = 0;
		for (int i = 0; i < outlook.tableSize(); i++) {
			total += outlook.getValue(i);
		}
		assertEquals(2.0, total, 1e-5);

		// P(outlook | yes) = 3/12, 5/12, 4/12 (sunny, overcast, rainy), in some order
		double[] expected = {3.0 / 12, 5.0 / 12, 4.0 / 12};
		for (double e : expected) {
			boolean found = false;
			for (int i = 0; i < outlook.tableSize(); i++) {
				found |= Math.abs(outlook.getValue(i) - e) < 1e-5;
			}
			assertEquals("P(outlook | yes) = " + e, true, found);
		}
	}
}
