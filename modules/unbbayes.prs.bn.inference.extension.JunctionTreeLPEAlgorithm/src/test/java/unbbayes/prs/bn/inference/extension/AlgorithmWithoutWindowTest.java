package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNetworkFilter;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm;

/** What this plug-in's algorithms do without using the window (#54). No display needed. */
public class AlgorithmWithoutWindowTest {

	private ProbabilisticNetwork load() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
	}

	/** The option panel writes these texts to the window's status line. */
	@Test
	public void propagationGivesTheStatusText() throws Exception {
		for (JunctionTreeMAPAlgorithm algorithm : new JunctionTreeMAPAlgorithm[] { new JunctionTreeMAPAlgorithm(),
				new JunctionTreeLPEAlgorithm() }) {
			ProbabilisticNetwork net = load();
			algorithm.setNetwork(net);
			algorithm.run();
			List<String> texts = new ArrayList<String>();
			algorithm.setStatusLine(texts::add);
			algorithm.setToCalculateProbOfNonMPE(false); // the explanation itself is written, not the relative numbers
			((TreeVariable) net.getNodes().get(0)).addFinding(0);
			algorithm.propagate();
			assertEquals(algorithm.getName(), 1, texts.size());
			assertTrue(texts.get(0), texts.get(0).length() > 0);
		}
	}

	@Test
	public void wrappersPassOnReturnToEditing() {
		final int[] calls = { 0 };
		class Changes extends CPTMutualInformationAlgorithm {
			@Override
			public void returnToEditing() {
				calls[0]++;
			}
		}
		new MutualInfoEdgeStrengthAlgorithm(new Changes()).returnToEditing();
		new BayesFactorEdgeStrengthAlgorithm(new Changes()).returnToEditing();
		AssetAwareInferenceAlgorithm.getInstance(new IncrementalJunctionTreeAlgorithm(new ProbabilisticNetwork("n")) {
			@Override
			public void returnToEditing() {
				calls[0]++;
			}
		}).returnToEditing();
		assertEquals(3, calls[0]);
	}

	/** The filtered view shows the folders of the network; making it does not empty them, as it did. */
	@Test
	public void theFilteredNetworkKeepsTheFolders() throws Exception {
		ProbabilisticNetwork net = load();
		net.getNodeHierarchy().getRoot().add("folder");
		ProbabilisticNetworkFilter filter = new ProbabilisticNetworkFilter(net, new ArrayList<INode>());
		assertNotNull(filter.getNodeHierarchy().find("folder"));
		assertNotNull(net.getNodeHierarchy().find("folder"));
	}
}
