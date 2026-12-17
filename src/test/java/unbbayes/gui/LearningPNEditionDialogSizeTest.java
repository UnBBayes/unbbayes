package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.junit.Assume;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import java.awt.Rectangle;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

/**
 * How big the learned-network review dialog opens (#491): the whole drawing when it fits the screen, the old size
 * as a floor, the screen less a margin as a ceiling; and the message that used to be hard-coded English.
 */
public class LearningPNEditionDialogSizeTest {

	private static final Rectangle SCREEN = new Rectangle(0, 25, 1440, 875);
	private static final Dimension CHROME = new Dimension(40, 120);

	@Test
	public void aSmallNetworkKeepsTheOldMinimumSize() {
		assertEquals(new Dimension(550, 470), LearningPNEditionDialog.fittedSize(new Dimension(200, 100), CHROME, SCREEN));
	}

	@Test
	public void aNetworkWiderThanTheOldDialogOpensWholeWhenItFits() {
		// the Chest Clinic of the Learning tutorial: eight nodes 120 pixels apart
		Dimension size = LearningPNEditionDialog.fittedSize(new Dimension(1000, 200), CHROME, SCREEN);
		assertEquals(1040, size.width);
		assertEquals(470, size.height);
	}

	@Test
	public void aHugeNetworkStopsAtTheScreenLessTheMargin() {
		Dimension size = LearningPNEditionDialog.fittedSize(new Dimension(9000, 7000), CHROME, SCREEN);
		assertEquals(1440 - 2 * LearningPNEditionDialog.SCREEN_MARGIN, size.width);
		assertEquals(875 - 2 * LearningPNEditionDialog.SCREEN_MARGIN, size.height);
	}

	@Test
	public void aTinyScreenNeverShrinksTheDialogBelowTheMinimum() {
		assertEquals(new Dimension(550, 470),
				LearningPNEditionDialog.fittedSize(new Dimension(2000, 2000), CHROME, new Rectangle(0, 0, 400, 300)));
	}

	@Test
	public void theArcsMessageIsInBothLanguages() {
		String name = "unbbayes.gui.resources.GuiResources";
		assertEquals("All arcs must be directed.",
				ResourceBundle.getBundle(name, Locale.ENGLISH).getString("learningArcsMustBeDirected"));
		assertEquals("Todos os arcos devem ter direção.",
				ResourceBundle.getBundle(name, new Locale("pt")).getString("learningArcsMustBeDirected"));
	}

	/**
	 * The real dialog, modal, on the eight-node Chest Clinic: a timer reads its size and closes it. It is wider than
	 * the old 550 pixels (eight nodes 120 apart), and no wider than the screen.
	 */
	@Test
	public void theRealDialogOpensWiderThanTheOldFixedSize() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		final Dimension[] seen = new Dimension[1];
		final Timer timer = new Timer(300, new java.awt.event.ActionListener() {
			public void actionPerformed(java.awt.event.ActionEvent e) {
				for (Window w : Window.getWindows()) {
					if (w instanceof LearningPNEditionDialog && w.isShowing()) {
						seen[0] = w.getSize();
						w.dispose();
					}
				}
			}
		});
		timer.setRepeats(true);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				timer.start();
				new LearningPNEditionDialog(net);
			}
		});
		timer.stop();
		org.junit.Assert.assertNotNull("the dialog never showed", seen[0]);
		org.junit.Assert.assertTrue(seen[0].toString(), seen[0].width > 550);
		org.junit.Assert.assertTrue(seen[0].toString(),
				seen[0].width <= GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().width);
	}
}
