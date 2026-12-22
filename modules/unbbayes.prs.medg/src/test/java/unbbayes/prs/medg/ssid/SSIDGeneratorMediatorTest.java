package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.controller.INetworkMediator;
import unbbayes.controller.NetworkController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * A MEDG query links the junction tree algorithm to the window's controller through the algorithm's option
 * panel, as the GUI does (#2113, #2278). Calling the algorithm's own setMediator, as MEDG did, throws "Change
 * the mediator from the option panel instead of from algorithm", which every MEDG query logged as a WARN.
 */
public class SSIDGeneratorMediatorTest {

	/** A mediator that answers nothing: the link only has to hold it. */
	private static INetworkMediator mediator() {
		InvocationHandler none = (proxy, method, args) -> {
			if (method.getName().equals("equals")) {
				return proxy == args[0];
			}
			if (method.getName().equals("hashCode")) {
				return System.identityHashCode(proxy);
			}
			return null;
		};
		return (INetworkMediator) Proxy.newProxyInstance(INetworkMediator.class.getClassLoader(),
				new Class<?>[] { INetworkMediator.class }, none);
	}

	/**
	 * The junction tree gets the window's controller through its option panel, without an exception, as in
	 * a MEDG query: the window is built the way {@code SSIDGenerator.postprocess} builds it.
	 */
	@Test
	public void junctionTreeGetsTheMediatorThroughItsOptionPanel() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("ssid");
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		JunctionTreeOptionPanel panel = new JunctionTreeOptionPanel();
		panel.setInferenceAlgorithm(algorithm);
		algorithm.setOptionPanel(panel);

		NetworkController[] controller = new NetworkController[1];
		SwingUtilities.invokeAndWait(() -> {
			controller[0] = new NetworkWindow(net).getController();

			// what MEDG used to do: the core refuses it
			try {
				algorithm.setMediator(controller[0]);
				fail("the core's junction tree takes its mediator from the option panel only");
			} catch (IllegalArgumentException expected) {
				// the exception MEDG logged as a WARN on every query
			}

			new SSIDGenerator().linkMediator(algorithm, controller[0]);
		});
		assertSame(controller[0], algorithm.getMediator());
		assertSame(controller[0], panel.getMediator());
	}

	/** Without an option panel there is nothing to link, and nothing fails. */
	@Test
	public void junctionTreeWithoutOptionPanelRunsWithoutMediator() {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setOptionPanel(null);
		new SSIDGenerator().linkMediator(algorithm, mediator());
		assertNull(algorithm.getMediator());
	}

	/** Another algorithm still gets the mediator directly. */
	@Test
	public void otherAlgorithmGetsTheMediatorDirectly() {
		final INetworkMediator[] received = new INetworkMediator[1];
		IInferenceAlgorithm algorithm = (IInferenceAlgorithm) Proxy.newProxyInstance(
				IInferenceAlgorithm.class.getClassLoader(), new Class<?>[] { IInferenceAlgorithm.class },
				(proxy, method, args) -> {
					if (method.getName().equals("setMediator")) {
						received[0] = (INetworkMediator) args[0];
					}
					return null;
				});
		INetworkMediator mediator = mediator();
		new SSIDGenerator().linkMediator(algorithm, mediator);
		assertSame(mediator, received[0]);
	}
}
