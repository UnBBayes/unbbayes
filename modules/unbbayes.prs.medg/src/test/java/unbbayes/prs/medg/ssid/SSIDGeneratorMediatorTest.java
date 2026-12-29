package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.controller.INetworkMediator;
import unbbayes.gui.option.JunctionTreeAlgorithmGUIListener;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * A MEDG query links the junction tree algorithm that compiled the SSID to the window that shows it (#2113, #2278),
 * through the listener that updates that window (#54).
 */
public class SSIDGeneratorMediatorTest {

	/** A mediator that only notes who is asked for the window. */
	private static INetworkMediator mediator(String name, List<String> asked) {
		return (INetworkMediator) Proxy.newProxyInstance(INetworkMediator.class.getClassLoader(),
				new Class<?>[] { INetworkMediator.class }, (proxy, method, args) -> {
					if (method.getName().equals("getScreen")) {
						asked.add(name);
					}
					return null;
				});
	}

	private static void reset(JunctionTreeAlgorithm algorithm) {
		for (IInferenceAlgorithmListener listener : algorithm.getInferenceAlgorithmListeners()) {
			listener.onAfterReset(algorithm);
		}
	}

	@Test
	public void theWindowOfTheSsidIsLinkedToItsJunctionTree() {
		List<String> asked = new ArrayList<String>();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		new SSIDGenerator().linkMediator(algorithm, mediator("ssid", asked));
		reset(algorithm);
		assertEquals(Arrays.asList("ssid"), asked);
	}

	/** Also when the window that the algorithm comes from already listens to it. */
	@Test
	public void theWindowOfTheSsidTakesOverFromAnEarlierOne() {
		List<String> asked = new ArrayList<String>();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		INetworkMediator earlier = mediator("earlier", asked);
		JunctionTreeAlgorithmGUIListener.install(algorithm, () -> earlier);
		new SSIDGenerator().linkMediator(algorithm, mediator("ssid", asked));
		reset(algorithm);
		assertEquals(Arrays.asList("ssid"), asked);
	}

	@Test
	public void anotherAlgorithmNeedsNothing() {
		IInferenceAlgorithm algorithm = (IInferenceAlgorithm) Proxy.newProxyInstance(
				IInferenceAlgorithm.class.getClassLoader(), new Class<?>[] { IInferenceAlgorithm.class },
				(proxy, method, args) -> {
					throw new AssertionError(method.getName());
				});
		new SSIDGenerator().linkMediator(algorithm, mediator("ssid", new ArrayList<String>()));
	}
}
