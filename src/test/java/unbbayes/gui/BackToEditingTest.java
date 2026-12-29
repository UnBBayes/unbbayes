package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * The window tells an algorithm that changes the network to put it back (#54): before the editing shows, and before another
 * algorithm takes the network over. It does so once, and not at all without a compile.
 */
public class BackToEditingTest {

	/** What the window did to the algorithms, in order. */
	private final List<String> calls = new ArrayList<String>();

	private NetworkWindow window;

	/** A junction tree that writes down when it is told to put the network back. */
	private class Recording extends JunctionTreeAlgorithm {
		private final String name;

		Recording(String name) {
			this.name = name;
		}

		@Override
		public void returnToEditing() {
			calls.add(name + (window.isCompiled() ? " while compiled" : " in edit mode")
					+ (window.getController().getSENController().getInferenceAlgorithm() == this ? ", in use" : ", not in use"));
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("back");
		ProbabilisticNode a = node(net, "A");
		ProbabilisticNode b = node(net, "B");
		net.addEdge(new Edge(a, b));
		for (ProbabilisticNode each : Arrays.asList(a, b)) {
			for (int i = 0; i < each.getProbabilityFunction().tableSize(); i++) {
				each.getProbabilityFunction().setValue(i, .5f);
			}
		}
		return net;
	}

	private void compile() {
		assertNotNull(window.getController());
		window.getController().compileNetwork();
		window.changeToPNCompilationPane();
	}

	private void withWindow(Runnable test) throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				window = new NetworkWindow(network());
				try {
					test.run();
				} finally {
					window.dispose();
				}
			} catch (Throwable e) {
				failure.set(e);
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
	}

	@Test
	public void toldOnceBeforeTheEditingShows() throws Throwable {
		withWindow(() -> {
			window.getController().setInferenceAlgorithm(new Recording("first"));
			window.changeToPNEditionPane();
			assertEquals("nothing is compiled", Collections.emptyList(), calls);
			compile();
			window.changeToPNEditionPane();
			window.changeToPNEditionPane();
			assertEquals(Collections.singletonList("first while compiled, in use"), calls);
		});
	}

	@Test
	public void theAlgorithmOfBeforeIsToldBeforeTheNextOneIsSet() throws Throwable {
		withWindow(() -> {
			window.getController().setInferenceAlgorithm(new Recording("first"));
			compile();
			window.getController().setInferenceAlgorithm(new Recording("second"));
			assertEquals(Collections.singletonList("first while compiled, in use"), calls);
		});
	}

	/** A first compile that fails has changed the network already, and nothing else tells the algorithm. */
	@Test
	public void theNetworkIsPutBackAfterACompileThatFailsHalfway() throws Throwable {
		withWindow(() -> {
			unbbayes.prs.bn.SingleEntityNetwork net = window.getController().getSingleEntityNetwork();
			TreeVariable a = (TreeVariable) net.getNode("A");
			window.getController().getSENController().setErrorReporter((title, message) -> calls.add("error: " + message));
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm() {
				@Override
				public void run() {
					a.appendState("added");
					throw new IllegalStateException("halfway");
				}

				@Override
				public void returnToEditing() {
					if (a.getStatesSize() == 3) {
						a.removeLastState();
					}
				}
			});
			assertFalse(window.getController().compileNetwork());
			assertEquals(2, a.getStatesSize());
			assertEquals(1, calls.size());
			assertTrue(calls.get(0), calls.get(0).contains("halfway"));
		});
	}

	/** The options change the object in use, and set it again. */
	@Test
	public void toldAlsoWhenTheSameAlgorithmIsSetAgain() throws Throwable {
		withWindow(() -> {
			Recording only = new Recording("only");
			window.getController().setInferenceAlgorithm(only);
			compile();
			window.getController().setInferenceAlgorithm(only);
			assertEquals(Collections.singletonList("only while compiled, in use"), calls);
		});
	}
}
