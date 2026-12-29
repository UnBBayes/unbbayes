package unbbayes.gui.option;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.sampling.GibbsSampling;

/** The option panel, which has the window, shows the warning of an unreliable run (#54). Runs without a display. */
public class GibbsWarningTest {

	private final List<String> warnings = new ArrayList<String>();

	private final GibbsSamplingOptionPanel panel = new GibbsSamplingOptionPanel() {
		@Override
		protected void showWarning(String warning) {
			warnings.add(warning);
		}
	};

	/** B copies A, so a chain never leaves the state that it starts in, and the chains disagree. */
	private GibbsSampling run(boolean inAWindow) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("copy");
		ProbabilisticNode a = node(network, "A");
		ProbabilisticNode b = node(network, "B");
		network.addEdge(new Edge(a, b));
		a.getProbabilityFunction().setValues(new float[] { .5f, .5f });
		PotentialTable table = b.getProbabilityFunction();
		table.setValues(new float[] { 1, 0, 0, 1 });
		if (inAWindow) {
			panel.setMediator((INetworkMediator) Proxy.newProxyInstance(getClass().getClassLoader(),
					new Class<?>[] { INetworkMediator.class }, (proxy, method, arguments) -> null));
		}
		GibbsSampling gibbs = panel.getGibbsAlgorithm();
		gibbs.setNetwork(network);
		gibbs.setSampleSize(2000);
		gibbs.setRandom(new java.util.Random(1));
		gibbs.run();
		return gibbs;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork network, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	@Test
	public void anUnreliableRunAndPropagationWarnInTheWindow() throws Exception {
		GibbsSampling gibbs = run(true);
		assertNotNull("the run is unreliable", gibbs.getReliabilityWarning());
		gibbs.setRandom(new java.util.Random(1)); // the same chains again
		gibbs.propagate();
		assertEquals(2, warnings.size());
		gibbs.setWarningShown(false);
		gibbs.run();
		assertEquals("switched off", 2, warnings.size());
	}

	@Test
	public void noWarningWithoutAWindow() throws Exception {
		run(false);
		assertEquals(0, warnings.size());
	}
}
