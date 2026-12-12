package unbbayes.simulation.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * {@link GibbsSampling} keeps its listeners and notifies them before and after run, reset and
 * propagate (issue #326).
 */
public class GibbsSamplingListenerTest {

	/** Records the events it receives, e.g. "beforeRun". */
	private static class RecordingListener implements IInferenceAlgorithmListener {
		final List<String> events = new ArrayList<String>();
		IInferenceAlgorithm lastAlgorithm;

		private void record(String event, IInferenceAlgorithm algorithm) {
			events.add(event);
			lastAlgorithm = algorithm;
		}

		public void onBeforeRun(IInferenceAlgorithm algorithm) { record("beforeRun", algorithm); }
		public void onAfterRun(IInferenceAlgorithm algorithm) { record("afterRun", algorithm); }
		public void onBeforeReset(IInferenceAlgorithm algorithm) { record("beforeReset", algorithm); }
		public void onAfterReset(IInferenceAlgorithm algorithm) { record("afterReset", algorithm); }
		public void onBeforePropagate(IInferenceAlgorithm algorithm) { record("beforePropagate", algorithm); }
		public void onAfterPropagate(IInferenceAlgorithm algorithm) { record("afterPropagate", algorithm); }
	}

	private GibbsSampling gibbs;
	private RecordingListener listener;

	@Before
	public void setUp() throws Exception {
		File netFile = new File("../../examples/bn/net/ChestClinic.net");
		assertTrue("missing test network " + netFile.getAbsolutePath(), netFile.isFile());
		ProbabilisticNetwork network = (ProbabilisticNetwork) new NetIO().load(netFile);
		gibbs = new GibbsSampling();
		gibbs.setNetwork(network);
		gibbs.setSampleSize(200);
		listener = new RecordingListener();
		gibbs.addInferencceAlgorithmListener(listener);
	}

	@Test
	public void runNotifiesBeforeAndAfter() {
		gibbs.run();
		assertEquals(Arrays.asList("beforeRun", "afterRun"), listener.events);
		assertTrue(listener.lastAlgorithm == gibbs);
	}

	@Test
	public void resetNotifiesBeforeAndAfter() {
		gibbs.reset();
		assertEquals(Arrays.asList("beforeReset", "afterReset"), listener.events);
	}

	@Test
	public void propagateNotifiesBeforeAndAfter() {
		gibbs.propagate();
		assertEquals(Arrays.asList("beforePropagate", "afterPropagate"), listener.events);
	}

	@Test
	public void removedOrDuplicateListenersAreNotNotifiedTwice() {
		gibbs.addInferencceAlgorithmListener(listener);
		gibbs.addInferencceAlgorithmListener(null);
		assertEquals(1, gibbs.getInferenceAlgorithmListeners().size());
		gibbs.run();
		assertEquals(2, listener.events.size());

		gibbs.removeInferencceAlgorithmListener(listener);
		assertTrue(gibbs.getInferenceAlgorithmListeners().isEmpty());
		gibbs.run();
		assertEquals(2, listener.events.size());
	}
}
