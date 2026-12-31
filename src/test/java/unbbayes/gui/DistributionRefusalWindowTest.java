package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JRadioButton;
import javax.swing.Timer;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.controller.CompilationThread;
import unbbayes.controller.SENController;
import unbbayes.gui.assistant.EditorWorkspace;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.DistributionRefusedTest;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/** The window refuses a network with a distribution for any algorithm but the junction tree, and changes nothing (#3847). */
public class DistributionRefusalWindowTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private static final String FIRST = "\"Plug-in's own\" can't calculate this network, because the table of";

	private Locale before;
	private NetworkWindow window;
	private SENController sen;
	private ProbabilisticNode alarm;
	private final List<String> messages = Collections.synchronizedList(new ArrayList<String>());
	private final CountingPlugIn plugIn = new CountingPlugIn();

	/** Notes whether it was asked to do anything. */
	private static class CountingPlugIn extends DistributionRefusedTest.PlugIn {
		private volatile int calls;

		@Override
		public void run() {
			calls++;
			super.run();
		}

		@Override
		public void propagate() {
			calls++;
			super.propagate();
		}

		@Override
		public void reset() {
			calls++;
			super.reset();
		}
	}

	@Before
	public void openOven() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		open(DistributionRefusedTest.oven());
		alarm = (ProbabilisticNode) window.getSingleEntityNetwork().getNode("Alarm");
	}

	private void open(ProbabilisticNetwork net) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(net);
			sen = window.getController().getSENController();
			sen.setErrorReporter((title, message) -> messages.add(message));
		});
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
		if (before != null) {
			Locale.setDefault(before);
		}
	}

	private void compileWithTheJunctionTree() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
	}

	private float[] shown() {
		return new float[] { alarm.getMarginalAt(0), alarm.getMarginalAt(1) };
	}

	/** One message, which starts as it should and has no line of more than 80 characters. */
	private void assertMessage(String end) {
		assertEquals(messages.toString(), 1, messages.size());
		String message = messages.remove(0);
		for (String line : message.split("\n")) {
			assertTrue(line, line.length() <= 80);
		}
		String flat = message.replace("\n\n", " | ").replace('\n', ' ');
		assertEquals(FIRST + " Temperature comes from a distribution. Only \"Junction tree\" can do that. | " + end, flat);
	}

	@Test
	public void compile() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			alarm.addFinding(0);
			sen.setInferenceAlgorithm(plugIn);
			Object tree = window.getEvidenceTree().getModel().getRoot();
			assertFalse(window.getController().compileNetwork());
			assertEquals("the finding stays", 0, alarm.getEvidence());
			assertSame("the tree stays", tree, window.getEvidenceTree().getModel().getRoot());
		});
		assertEquals(0, plugIn.calls);
		assertMessage("Open Global Option (the gear in the toolbar), choose \"Junction tree\" under Inference Algorithm and press"
				+ " Confirm. Then compile the network again.");
	}

	/** The button's way, on a thread of its own. */
	@Test
	public void compileInTheBackground() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			sen.setInferenceAlgorithm(plugIn);
			new CompilationThread(window.getController(), window);
		});
		CompilationThread.t.join(60000);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("it can be edited again", window.isCompiling());
			assertFalse(window.isCompiled());
		});
		assertEquals(0, plugIn.calls);
		assertMessage("Open Global Option (the gear in the toolbar), choose \"Junction tree\" under Inference Algorithm and press"
				+ " Confirm. Then compile the network again.");
	}

	@Test
	public void newEvidenceInACompiledNetwork() throws Throwable {
		EdtTestSupport.runOnEdt(() -> { // a program can show such a network with an algorithm that can't calculate it
			new JunctionTreeAlgorithm((ProbabilisticNetwork) window.getSingleEntityNetwork()).run();
			sen.setInferenceAlgorithm(plugIn);
			window.changeToPNCompilationPane();
		});
		float[] beliefs = shown();
		String returnFirst = "Return to edit mode and open Global Option (the gear in the toolbar). Choose \"Junction tree\" under"
				+ " Inference Algorithm and press Confirm. Then compile the network again.";
		EdtTestSupport.runOnEdt(() -> window.getController().propagate());
		assertMessage(returnFirst);
		EdtTestSupport.runOnEdt(() -> window.getController().initialize());
		assertMessage(returnFirst);
		EdtTestSupport.runOnEdt(() -> {
			assertArrayEquals(beliefs, shown(), 0);
			alarm.addFinding(1); // this changes what the node shows, before it is propagated
			window.getController().removeEvidence(alarm);
			assertEquals("the finding stays", 1, alarm.getEvidence());
		});
		assertMessage(returnFirst);
		assertEquals(0, plugIn.calls);
	}

	/** The options refuse it before: see the next test. */
	@Test
	public void setByAProgramInACompiledNetwork() throws Throwable {
		compileWithTheJunctionTree();
		EdtTestSupport.runOnEdt(() -> {
			sen.setInferenceAlgorithm(plugIn);
			assertFalse("the numbers of the junction tree don't stay (#4295)", window.isCompiled());
		});
		assertEquals(0, plugIn.calls);
		assertMessage("Open Global Option (the gear in the toolbar), choose \"Junction tree\" under Inference Algorithm and press"
				+ " Confirm. Then compile the network again.");
	}

	@Test
	public void choosingInTheOptions() throws Throwable {
		compileWithTheJunctionTree();
		Object chosen = sen.getInferenceAlgorithm();
		assertSame(JunctionTreeAlgorithm.class, chosen.getClass());
		confirmOptionsWithThePlugIn();
		assertSame(chosen, sen.getInferenceAlgorithm());
		assertMessage("\"Junction tree\" stays chosen.");

		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		confirmOptionsWithThePlugIn();
		assertSame("in edit mode it can be chosen, and Compile refuses", plugIn, sen.getInferenceAlgorithm());
		assertEquals(Collections.emptyList(), messages);
	}

	private void confirmOptionsWithThePlugIn() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			GlobalOptionsDialog options = new GlobalOptionsDialog(window.getController());
			Map<JRadioButton, InferenceAlgorithmOptionPanel> all = options.getAlgorithmToOptionMap();
			for (JRadioButton other : all.keySet()) {
				other.setSelected(false);
			}
			JunctionTreeOptionPanel panel = new JunctionTreeOptionPanel();
			panel.setInferenceAlgorithm(plugIn);
			all.clear();
			all.put(new JRadioButton("plug-in", true), panel);
			button(options.getContentPane(), "Confirm").doClick();
		});
	}

	private static JButton button(Container in, String text) {
		for (Component each : in.getComponents()) {
			JButton found = each instanceof JButton && text.equals(((JButton) each).getText()) ? (JButton) each
					: each instanceof Container ? button((Container) each, text) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void theAssistant() throws Throwable {
		EdtTestSupport.runOnEdt(() -> sen.setInferenceAlgorithm(plugIn));
		EditorWorkspace workspace = new EditorWorkspace(window, ActionRegistry.standard());
		ActionResult refused = workspace.show(new JSONObject("{'evidence': {'Alarm': 'true'}}"));
		assertFalse(refused.isOk());
		assertTrue(refused.toString(), refused.toString().contains("can't calculate this network"));
		assertFalse("no toolbar there", refused.toString().contains("Global Option"));
		assertFalse(window.isCompiling());
		assertFalse(window.isCompiled());
		assertEquals(0, plugIn.calls);
	}

	/** The button Evaluate says which node is a number, and the panel to evaluate doesn't open (#4031). */
	@Test
	public void evaluate() throws Throwable {
		StringBuilder said = new StringBuilder();
		EdtTestSupport.runOnEdt(() -> {
			// the message is modal: this looks at it and closes it from inside
			Timer look = new Timer(50, null);
			look.addActionListener(e -> {
				for (Window each : Window.getWindows()) {
					JOptionPane pane = each instanceof JDialog && each.isShowing() ? option((JDialog) each) : null;
					if (pane != null) {
						said.append(pane.getMessage());
						look.stop();
						each.dispose();
					}
				}
			});
			look.start();
			window.getController().evaluateNetwork();
			look.stop();
			assertTrue("still the network", window.getNetWindowEdition().isVisible());
		});
		assertEquals("This network can't be evaluated, because Temperature is a number.\n"
				+ "Evaluate works only when every node has states.", said.toString());
	}

	private static JOptionPane option(JDialog dialog) {
		for (Component each : dialog.getContentPane().getComponents()) {
			if (each instanceof JOptionPane) {
				return (JOptionPane) each;
			}
		}
		return null;
	}

	/** Without a distribution, all of it works as before. */
	@Test
	public void asiaIsCalculated() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
		open((ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net")));
		EdtTestSupport.runOnEdt(() -> {
			sen.setInferenceAlgorithm(plugIn);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			ProbabilisticNode node = (ProbabilisticNode) window.getSingleEntityNetwork().getNode("S");
			assertNotNull(node);
			node.addFinding(0);
			window.getController().propagate();
			assertEquals(1, node.getMarginalAt(0), 1e-6);
		});
		confirmOptionsWithThePlugIn();
		assertEquals(Collections.emptyList(), messages);
	}
}
