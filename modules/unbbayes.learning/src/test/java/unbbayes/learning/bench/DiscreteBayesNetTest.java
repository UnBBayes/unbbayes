package unbbayes.learning.bench;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Tests of {@link DiscreteBayesNet} and {@link Dataset} (issue #828). */
public class DiscreteBayesNetTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The Asia network of the core's examples: nodes X B D A S L T E, not in topological order. */
	static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("src/test/resources/bench/asia.net"));
	}

	@Test
	public void copiesStructureAndTablesOfAnUnBBayesNetwork() throws Exception {
		DiscreteBayesNet net = DiscreteBayesNet.fromNetwork(asia());
		assertEquals("[A->T, B->D, E->D, E->X, L->E, S->B, S->L, T->E]", net.getDag().toString());
		Dag dag = net.getDag();
		int a = dag.indexOf("A"), t = dag.indexOf("T"), e = dag.indexOf("E"), l = dag.indexOf("L");
		int[] row = new int[dag.size()];
		assertArrayEquals(new double[] { 0.01, 0.99 }, net.distribution(a, row), 1e-6);
		row[a] = 0; // visited Asia: P(T = yes) = 0.05
		assertArrayEquals(new double[] { 0.05, 0.95 }, net.distribution(t, row), 1e-6);
		row[t] = 1;
		row[l] = 1; // E is a deterministic "or"
		assertArrayEquals(new double[] { 0, 1 }, net.distribution(e, row), 1e-6);
	}

	@Test
	public void samplingAndFittingRecoverTheTables() throws Exception {
		DiscreteBayesNet truth = DiscreteBayesNet.fromNetwork(asia());
		Dataset data = truth.sample(20000, new Random(7));
		assertEquals(20000, data.size());
		DiscreteBayesNet fitted = DiscreteBayesNet.fit(truth.getDag(), data, 1);
		int s = truth.getDag().indexOf("S");
		int[] row = new int[truth.getDag().size()];
		assertEquals(truth.distribution(s, row)[0], fitted.distribution(s, row)[0], 0.02);
		// the fitted network explains held-out data almost as well as the true one
		Dataset test = truth.sample(5000, new Random(8));
		double trueLl = truth.logLikelihood(test) / test.size();
		double fittedLl = fitted.logLikelihood(test) / test.size();
		assertTrue(fittedLl + " vs " + trueLl, fittedLl > trueLl - 0.01);
		// and better than the graph with no arcs
		double emptyLl = DiscreteBayesNet.fit(new Dag(data.getNames()), data, 1).logLikelihood(test) / test.size();
		assertTrue(fittedLl > emptyLl);
	}

	@Test
	public void samplingIsReproducible() throws Exception {
		DiscreteBayesNet truth = DiscreteBayesNet.fromNetwork(asia());
		assertArrayEquals(truth.sample(50, new Random(3)).getRows(), truth.sample(50, new Random(3)).getRows());
	}

	@Test
	public void bicPenalisesParameters() throws Exception {
		DiscreteBayesNet truth = DiscreteBayesNet.fromNetwork(asia());
		// 8 binary nodes: A, S 1 each; T, L, B, X 2 each; E, D 4 each = 18
		assertEquals(18, truth.parameterCount(), 0);
		Dataset data = truth.sample(5000, new Random(1));
		Dag complete = new Dag(data.getNames());
		int[] order = truth.getDag().topologicalOrder();
		for (int i = 0; i < order.length; i++) {
			for (int j = i + 1; j < order.length; j++) {
				complete.addArc(order[i], order[j]);
			}
		}
		assertTrue(DiscreteBayesNet.bic(truth.getDag(), data) > DiscreteBayesNet.bic(complete, data));
		// with maximum likelihood, the complete graph fits the training data at least as well
		assertTrue(DiscreteBayesNet.fit(complete, data, 0).logLikelihood(data) >= DiscreteBayesNet
				.fit(truth.getDag(), data, 0).logLikelihood(data) - 1e-6);
	}

	@Test
	public void csvRoundTripWithPermutedColumns() throws Exception {
		DiscreteBayesNet truth = DiscreteBayesNet.fromNetwork(asia());
		Dataset data = truth.sample(30, new Random(5));
		File file = folder.newFile("data.csv");
		data.writeCsv(file, new int[] { 7, 6, 5, 4, 3, 2, 1, 0 });
		Dataset back = Dataset.readCsv(file, data);
		assertArrayEquals(data.getRows(), back.getRows());
		assertEquals(10, data.head(10).size());
	}
}
