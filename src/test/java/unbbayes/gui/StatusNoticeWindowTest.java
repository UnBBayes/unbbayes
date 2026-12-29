package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.controller.resources.ControllerResources;
import unbbayes.util.ResourceController;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.StatusNotice;

/** The status line shows what an algorithm says about its last calculation, until the next one (#4259). */
@RunWith(Parameterized.class)
public class StatusNoticeWindowTest {

	@Parameters(name = "{0}")
	public static Object[] styles() {
		return new Object[] { "classic", "new" };
	}

	@Parameter
	public String style;

	private final String styleBefore = System.getProperty(WindowStyle.PROPERTY);


	private static final StatusNotice FIRST = new StatusNotice("Sampling stopped after 60 seconds", "Less exact.");

	private NetworkWindow window;

	private ProbabilisticNode node;

	private StatusNotice notice;

	private final JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm() {
		@Override
		public StatusNotice getStatusNotice() {
			return notice;
		}
	};

	/** The texts that a window with a line of its own shows, as that of an MTheory does: it only knows {@link NetworkWindow#setStatus(String)}. */
	private final List<String> ownLine = new ArrayList<String>();

	@Before
	public void open() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		System.setProperty(WindowStyle.PROPERTY, style);
		ProbabilisticNetwork network = new ProbabilisticNetwork("one");
		node = new ProbabilisticNode();
		node.setName("Sick");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValues(new float[] { .1f, .9f });
		network.addNode(node);
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(network) {
				@Override
				public void setStatus(String status) {
					super.setStatus(status);
					ownLine.add(status);
				}
			};
			window.getController().getSENController().setInferenceAlgorithm(algorithm);
		});
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
	}

	private String shown() {
		return window.getStatus().getText();
	}

	/** @return the label with this text in the pane that the user sees; not the one that the window keeps the text in */
	private JLabel label(Container pane, String text) {
		for (Component component : pane.getComponents()) {
			JLabel found = component instanceof JLabel && text.equals(((JLabel) component).getText()) ? (JLabel) component
					: component instanceof Container ? label((Container) component, text) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void assertNotice(StatusNotice expected) {
		assertEquals(expected.text(), shown());
		assertEquals(expected.explanation(), window.getStatus().getToolTipText());
		JLabel seen = label(window.getNetWindowCompilation(), expected.text());
		assertNotNull("in the pane", seen);
		seen.setSize(2000, 20); // nothing is cut
		assertEquals(expected.explanation(), seen.getToolTipText(null));
		assertEquals("the line of its own", expected.text(), ownLine.get(ownLine.size() - 1));
	}

	@Test
	public void theNoticeTakesThePlaceOfTheTextUntilTheNextCalculation() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			notice = FIRST;
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			assertNotice(FIRST);

			notice = new StatusNotice("Sampling stopped early", null);
			node.addFinding(0);
			window.getController().propagate();
			assertNotice(notice);

			notice = null;
			window.getController().propagate();
			String time = shown();
			assertTrue("as without a notice: " + time, time.matches(".*\\d.*") && !time.contains("Sampling"));
			assertNull(window.getStatus().getToolTipText());
			assertNotNull("in the pane", label(window.getNetWindowCompilation(), time));
			assertEquals(time, ownLine.get(ownLine.size() - 1));

			notice = FIRST;
			window.getController().initialize();
			assertNotice(FIRST);
			notice = null;
			window.getController().initialize();
			// without a notice, initialize says "ready", also for a junction tree that no option panel made (#54)
			assertEquals(ResourceController.newInstance().getBundle(ControllerResources.class.getName()).getString("statusReady"), shown());
		});
	}

	@Test
	public void theTooltipHasTheExplanationAndWhatWasCut() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			StatusLine line = new StatusLine();
			CutLabel label = (CutLabel) line.getTextLabel();
			line.setText(FIRST.text());
			line.explain(FIRST.explanation());
			label.setSize(1000, 20);
			assertEquals("Less exact.", label.getToolTipText(null));
			label.setSize(10, 20);
			assertEquals("Sampling stopped after 60 seconds. Less exact.", label.getToolTipText(null));
			line.setText("Saved");
			assertEquals("Saved", label.getToolTipText(null));
			label.setSize(1000, 20);
			assertNull(label.getToolTipText(null));
		});
	}
}
