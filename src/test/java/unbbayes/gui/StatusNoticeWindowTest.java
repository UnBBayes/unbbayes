package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.StatusNotice;

/** The status line shows what an algorithm says about its last calculation, until the next one (#4259). */
public class StatusNoticeWindowTest {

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

	@Before
	public void open() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		ProbabilisticNetwork network = new ProbabilisticNetwork("one");
		node = new ProbabilisticNode();
		node.setName("Sick");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValues(new float[] { .1f, .9f });
		network.addNode(node);
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(network);
			window.getController().getSENController().setInferenceAlgorithm(algorithm);
		});
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
	}

	private String shown() {
		return window.getStatus().getText();
	}

	private void assertNotice(StatusNotice expected) {
		assertEquals(expected.text(), shown());
		assertEquals(expected.explanation(), window.getStatus().getToolTipText());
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

			notice = FIRST;
			window.getController().initialize();
			assertNotice(FIRST);
			notice = null;
			window.getController().initialize();
			assertEquals(time, shown());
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
