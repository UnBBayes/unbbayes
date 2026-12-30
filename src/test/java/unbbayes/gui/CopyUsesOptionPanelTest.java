package unbbayes.gui;

import static org.junit.Assert.assertSame;

import java.awt.GraphicsEnvironment;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * A duplicated window takes an algorithm from its own options, so that the panel listens to it and can show its warnings (#54).
 */
public class CopyUsesOptionPanelTest {

	/** An algorithm that isn't a junction tree; all of them are of the same class, as those of one plug-in are. */
	private static IInferenceAlgorithm stub() {
		return (IInferenceAlgorithm) Proxy.newProxyInstance(CopyUsesOptionPanelTest.class.getClassLoader(),
				new Class<?>[] { IInferenceAlgorithm.class }, (proxy, method, arguments) -> {
					if (method.getReturnType() == boolean.class) {
						return arguments != null && proxy == arguments[0]; // equals
					}
					if (method.getReturnType() == int.class) {
						return System.identityHashCode(proxy);
					}
					return method.getReturnType() == String.class ? "stub" : null;
				});
	}

	/** The settings of an algorithm of a plug-in. */
	public static class StubPanel extends InferenceAlgorithmOptionPanel {
		private final IInferenceAlgorithm algorithm = stub();

		@Override
		public IInferenceAlgorithm getInferenceAlgorithm() {
			return algorithm;
		}

		@Override
		public void commitChanges() {
		}

		@Override
		public void revertChanges() {
		}
	}

	/** One built on the junction tree, which only its panel sets up, as the absorption of a plug-in. */
	public static class SetUpAlgorithm extends JunctionTreeAlgorithm {
	}

	public static class SetUpPanel extends InferenceAlgorithmOptionPanel {
		private final IInferenceAlgorithm algorithm = new SetUpAlgorithm();

		@Override
		public IInferenceAlgorithm getInferenceAlgorithm() {
			return algorithm;
		}

		@Override
		public void commitChanges() {
		}

		@Override
		public void revertChanges() {
		}
	}

	@Test
	public void theCopyGetsTheAlgorithmOfItsPanel() throws Throwable {
		assertCopyTakesFromPanel(stub(), StubPanel.class);
	}

	@Test
	public void alsoOneBuiltOnTheJunctionTree() throws Throwable {
		assertCopyTakesFromPanel(new SetUpAlgorithm(), SetUpPanel.class);
	}

	private void assertCopyTakesFromPanel(IInferenceAlgorithm used, Class<? extends InferenceAlgorithmOptionPanel> panel) throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(() -> {
			NetworkWindow original = new NetworkWindow(new ProbabilisticNetwork("original"));
			NetworkWindow copy = new NetworkWindow(new ProbabilisticNetwork("copy"));
			try {
				original.getController().setInferenceAlgorithm(used);
				copy.getOptions().add(panel, true);
				original.getController().getSENController().copyEvidenceTo(copy.getController().getSENController());
				assertSame(copy.getOfferedAlgorithm(used.getClass()),
						copy.getController().getSENController().getInferenceAlgorithm());
			} catch (Throwable e) {
				failure.set(e);
			} finally {
				original.dispose();
				copy.dispose();
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
	}
}
