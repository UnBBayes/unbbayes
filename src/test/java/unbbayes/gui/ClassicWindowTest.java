package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The classic window, which now opens only when asked for (#2995), from end to end: open a network, compile it, change a table,
 * compile again, save it in both formats and read it back.
 */
public class ClassicWindowTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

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

	/** @return A causes B: P(A=yes) = 0.5, P(B=yes | A=yes) = 0.9, P(B=yes | A=no) = 0.1 */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("classic");
		ProbabilisticNode a = node(net, "A");
		ProbabilisticNode b = node(net, "B");
		net.addEdge(new Edge(a, b));
		float[] ofA = { .5f, .5f };
		float[] ofB = { .9f, .1f, .1f, .9f };
		for (int i = 0; i < ofA.length; i++) {
			a.getProbabilityFunction().setValue(i, ofA[i]);
		}
		for (int i = 0; i < ofB.length; i++) {
			b.getProbabilityFunction().setValue(i, ofB[i]);
		}
		return net;
	}

	private static ProbabilisticNode find(ProbabilisticNetwork net, String name) {
		return (ProbabilisticNode) net.getNode(name);
	}

	private static float compiledB(NetworkWindow window, ProbabilisticNetwork net) {
		window.getController().compileNetwork();
		window.changeToPNCompilationPane();
		float yes = find(net, "B").getMarginalAt(0);
		window.changeToPNEditionPane();
		return yes;
	}

	@Test
	public void openCompileChangeSaveAndReadBack() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		File first = folder.newFile("first.net");
		new NetIO().save(first, network());

		String before = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "classic");
		AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(first);
					NetworkWindow window = new NetworkWindow(net);
					try {
						assertEquals(.5f, compiledB(window, net), 1e-4f);
						find(net, "A").getProbabilityFunction().setValue(0, .8f);
						find(net, "A").getProbabilityFunction().setValue(1, .2f);
						assertEquals(.74f, compiledB(window, net), 1e-4f);
						for (BaseIO format : new BaseIO[] { new NetIO(), new XMLBIFIO() }) {
							File saved = new File(folder.getRoot(), format instanceof NetIO ? "saved.net" : "saved.xml");
							format.save(saved, net);
							ProbabilisticNetwork read = (ProbabilisticNetwork) format.load(saved);
							NetworkWindow again = new NetworkWindow(read);
							try {
								assertEquals(saved.getName(), .74f, compiledB(again, read), 1e-4f);
							} finally {
								again.dispose();
							}
						}
					} finally {
						window.dispose();
					}
				} catch (Throwable e) {
					failure.set(e);
				}
			});
		} finally {
			if (before == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, before);
			}
		}
		if (failure.get() != null) {
			throw failure.get();
		}
	}
}
