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

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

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

	/** Where the real-dialog tests write their {@code printAll} pictures, if this system property names a folder. */
	private static final String CAPTURE_DIR = "unbbayes.test.captureDir";

	/**
	 * Opens the real dialog (modal, so a timer reads it) on {@code net}: returns its size, and paints it with
	 * {@code printAll}, never a screen capture, into {@code capture/<name>.png} when {@value #CAPTURE_DIR} is set.
	 */
	private Dimension openAndMeasure(final ProbabilisticNetwork net, final String name) throws Exception {
		final Dimension[] seen = new Dimension[1];
		final Timer timer = new Timer(500, new java.awt.event.ActionListener() {
			public void actionPerformed(java.awt.event.ActionEvent e) {
				for (Window w : Window.getWindows()) {
					if (w instanceof LearningPNEditionDialog && w.isShowing()) {
						seen[0] = w.getSize();
						String dir = System.getProperty(CAPTURE_DIR);
						if (dir != null) {
							java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(w.getWidth(),
									w.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
							java.awt.Graphics2D g = image.createGraphics();
							w.printAll(g);
							g.dispose();
							try {
								new File(dir).mkdirs();
								javax.imageio.ImageIO.write(image, "png", new File(dir, name + ".png"));
							} catch (java.io.IOException ex) {
								throw new RuntimeException(ex);
							}
						}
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
		return seen[0];
	}

	/**
	 * The real dialog on the eight-node Chest Clinic: wider than the old 550 pixels (eight nodes 120 apart), and no
	 * wider than the screen.
	 */
	@Test
	public void theRealDialogOpensWiderThanTheOldFixedSize() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		Dimension size = openAndMeasure(net, "chest-clinic");
		org.junit.Assert.assertTrue(size.toString(), size.width > 550);
		org.junit.Assert.assertTrue(size.toString(),
				size.width <= GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().width);
	}

	/** A two-node network keeps the size the dialog always had. */
	@Test
	public void theRealDialogKeepsTheOldSizeForASmallNetwork() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		ProbabilisticNetwork net = new ProbabilisticNetwork("small");
		unbbayes.prs.bn.ProbabilisticNode a = new unbbayes.prs.bn.ProbabilisticNode();
		a.setName("A");
		a.appendState("yes");
		a.appendState("no");
		unbbayes.prs.bn.ProbabilisticNode b = new unbbayes.prs.bn.ProbabilisticNode();
		b.setName("B");
		b.appendState("yes");
		b.appendState("no");
		net.addNode(a);
		net.addNode(b);
		net.addEdge(new unbbayes.prs.Edge(a, b));
		org.junit.Assert.assertEquals(new Dimension(550, 470), openAndMeasure(net, "small-network"));
	}
}
