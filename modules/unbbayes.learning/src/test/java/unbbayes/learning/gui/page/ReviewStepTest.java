package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import static org.junit.Assert.assertFalse;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.JRadioButton;
import javax.swing.JComponent;
import javax.swing.JButton;
import javax.swing.JTextArea;

import org.junit.Test;

import unbbayes.draw.UShapeLine;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearnedArc;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningRun;

/** The learned arcs are drawn with their shares, and a selected arc says how often it came back (#1096). */
public class ReviewStepTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	private static Component find(Container container, String name) {
		for (Component child : container.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			Component found = child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static void layout(Component component) {
		component.doLayout();
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				layout(child);
			}
		}
	}

	@Test
	public void aSelectedArcSaysHowOftenItCameBack() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data).resamples(20));
		ReviewStep review = new ReviewStep(WORDS, learn);
		review.shown();
		JTextArea said = (JTextArea) find(review.component(), "reviewSaid");
		assertEquals("Nothing has been learned yet. Go back and choose Learn the network.", said.getText());

		learn.mainAction().actionPerformed(null);
		for (int i = 0; i < 600 && learn.result() == null; i++) {
			Thread.sleep(100);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
			});
		}
		assertNotNull(learn.result());
		review.shown();
		assertEquals("Select an arc to see how often it came back.", said.getText());
		assertEquals("2 arcs have a direction the data can't tell.", review.status());

		ReviewPicture picture = (ReviewPicture) find(review.component(), "reviewPicture");
		review.component().setSize(900, 600);
		layout(review.component());
		layout(review.component());
		for (Component each : picture.getComponents()) {
			if (each instanceof UShapeLine) {
				javax.swing.SwingUtilities.invokeAndWait(() -> {
					for (FocusListener listener : each.getFocusListeners()) {
						listener.focusGained(new FocusEvent(each, FocusEvent.FOCUS_GAINED));
					}
				});
				break;
			}
		}
		javax.swing.SwingUtilities.invokeAndWait(() -> {
		});
		assertTrue(said.getText(), said.getText().startsWith("Connected in "));
		paint(review.component(), "review-first");
	}

	/** The chest clinic's two open arcs meet at Fumante, so pointing both at it stops fitting. */
	@Test
	public void aChosenDirectionIsMarkedAndChoicesThatDoNotFitAreSaid() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data).resamples(20));
		ReviewStep review = new ReviewStep(WORDS, learn);
		learn.mainAction().actionPerformed(null);
		for (int i = 0; i < 600 && learn.result() == null; i++) {
			Thread.sleep(100);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
			});
		}
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			review.shown();
			review.component().setSize(1100, 700);
			layout(review.component());
		});
		List<LearnedArc> open = new ArrayList<LearnedArc>();
		for (LearnedArc arc : learn.result().getArcs()) {
			if (arc.isOpen()) {
				open.add(arc);
			}
		}
		assertEquals(2, open.size());
		assertEquals("2 arcs have a direction the data can't tell.", review.status());

		ReviewPicture picture = (ReviewPicture) find(review.component(), "reviewPicture");
		point(review, picture, open.get(0), "Fumante");
		assertEquals("1 other arc had only one direction left.", review.status());
		assertFalse(find(review.component(), "reviewConflict").isVisible());

		point(review, picture, open.get(1), "Fumante");
		assertTrue(find(review.component(), "reviewConflict").isVisible());
		JButton use = (JButton) find(review.component(), "reviewUseFitting");
		assertEquals("Point both away from Fumante", use.getAccessibleContext().getAccessibleName());
		layout(review.component());
		paint(review.component(), "review-conflict");

		javax.swing.SwingUtilities.invokeAndWait(use::doClick);
		assertFalse(find(review.component(), "reviewConflict").isVisible());

		// undone: the choices are back, and so is what is said about them
		javax.swing.SwingUtilities.invokeAndWait(() -> ((JComponent) review.component()).getActionMap()
				.get("reviewUndo").actionPerformed(null));
		assertTrue(find(review.component(), "reviewConflict").isVisible());
		javax.swing.SwingUtilities.invokeAndWait(((JButton) find(review.component(), "reviewKeep"))::doClick);
		assertFalse(find(review.component(), "reviewConflict").isVisible());
	}

	/** Selects the arc and chooses, in the panel, the direction that ends at {@code child}. */
	private static void point(ReviewStep review, ReviewPicture picture, LearnedArc arc, String child) throws Exception {
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			for (Component each : picture.getComponents()) {
				if (each instanceof UShapeLine && joins((UShapeLine) each, arc)) {
					for (FocusListener listener : each.getFocusListeners()) {
						listener.focusGained(new FocusEvent(each, FocusEvent.FOCUS_GAINED));
					}
				}
			}
		});
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			JRadioButton forward = (JRadioButton) find(review.component(), "reviewForward");
			JRadioButton backward = (JRadioButton) find(review.component(), "reviewBackward");
			(forward.getText().endsWith(child) ? forward : backward).doClick();
		});
	}

	private static boolean joins(UShapeLine line, LearnedArc arc) {
		String from = line.getEdge().getOriginNode().getName(), to = line.getEdge().getDestinationNode().getName();
		return from.equals(arc.getFrom()) && to.equals(arc.getTo()) || from.equals(arc.getTo()) && to.equals(arc.getFrom());
	}

	private static void paint(Component component, String name) throws Exception {
		String folder = System.getProperty("learning.pictures");
		if (folder == null) {
			return;
		}
		layout(component);
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", new File(folder, name + ".png"));
	}

	@Test
	public void theLegendSaysHowManyResamplesFailed() {
		assertEquals("Share of resamples: connected in 73% of 200 resamples", ReviewStep.legend(WORDS, 0.73, 200, 0));
		assertEquals("Share of resamples: connected in 73% of 197 resamples; 3 failed",
				ReviewStep.legend(WORDS, 0.73, 197, 3));
	}

	@Test
	public void afterTheVariablesChangeTheOldResultIsGone() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		List<String> variables = new ArrayList<String>(LearningRequest.of(data).build().getVariables());
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data).variables(variables));
		ReviewStep review = new ReviewStep(WORDS, learn);
		learn.choices.checkShares = false;
		learn.mainAction().actionPerformed(null);
		for (int i = 0; i < 600 && learn.result() == null; i++) {
			Thread.sleep(100);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
			});
		}
		review.shown();
		assertNotNull(review.mainAction());
		learn.shown(); // Back from Review
		assertNotNull("going back loses nothing", learn.result());
		variables.remove(0); // left out in step Variables
		review.shown();
		assertNull(review.mainAction());
		assertEquals(0, ((ReviewPicture) find(review.component(), "reviewPicture")).getComponentCount());
		learn.shown(); // and step Learn offers the choices again
		assertEquals("Learn the network", learn.mainAction().getValue(javax.swing.Action.NAME));
	}

	@Test
	public void withoutResamplesThePanelSaysWhy() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data));
		learn.choices.checkShares = false;
		ReviewStep review = new ReviewStep(WORDS, learn);
		learn.mainAction().actionPerformed(null);
		for (int i = 0; i < 600 && learn.result() == null; i++) {
			Thread.sleep(100);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
			});
		}
		review.shown();
		assertEquals("No percentages: Check how often each arc comes back was off.",
				((JTextArea) find(review.component(), "reviewSaid")).getText());
	}

	@Test
	public void theLegendNeverQuotesARequiredArc() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		List<String> names = LearningRequest.of(data).build().getVariables();
		StructureConstraints facts = new StructureConstraints().require(names.get(1), names.get(0));
		List<LearnedArc> arcs = new LearningRun(LearningRequest.of(data).knowledge(facts).resamples(20).build()).learn().getArcs();
		for (int selected = 0; selected < arcs.size(); selected++) {
			LearnedArc quoted = ReviewStep.quoted(arcs, selected);
			assertTrue(quoted != null && !quoted.isRequired());
			if (!arcs.get(selected).isRequired()) {
				assertSame(arcs.get(selected), quoted);
			}
		}
		assertTrue(arcs.stream().anyMatch(LearnedArc::isRequired));
	}

	@Test
	public void aShareIsNeverRoundedToAllOrNothing() {
		assertEquals(">99%", ReviewStep.share(0.996));
		assertEquals("<1%", ReviewStep.share(0.004));
		assertEquals("100%", ReviewStep.share(1));
	}

	@Test
	public void inANarrowWindowThePanelOpensOverTheCanvasForASelectedArc() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data));
		learn.choices.checkShares = false;
		ReviewStep review = new ReviewStep(WORDS, learn);
		learn.mainAction().actionPerformed(null);
		for (int i = 0; i < 600 && learn.result() == null; i++) {
			Thread.sleep(100);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
			});
		}
		review.shown();
		ReviewPicture picture = (ReviewPicture) find(review.component(), "reviewPicture");
		Component panel = find(review.component(), "reviewPanel");
		Component close = find(review.component(), "reviewClose");
		Component scroll = picture.getParent().getParent();

		resize(review, 1200);
		assertTrue(panel.isVisible() && !close.isVisible());
		assertTrue("beside the canvas", panel.getX() >= scroll.getWidth());

		assertEquals("", ((JTextArea) find(review.component(), "reviewLegend")).getText());

		resize(review, 900); // narrowed with nothing selected: the reason moves below
		assertTrue(!panel.isVisible());
		assertEquals("the canvas has the whole width", scroll.getParent().getWidth(), scroll.getWidth());
		assertEquals("No percentages: Check how often each arc comes back was off.",
				((JTextArea) find(review.component(), "reviewLegend")).getText());

		javax.swing.SwingUtilities.invokeAndWait(() -> focus(arc(picture)));
		javax.swing.SwingUtilities.invokeAndWait(() -> layout(review.component()));
		assertTrue(panel.isVisible() && close.isVisible());
		assertTrue("over the canvas", panel.getX() < scroll.getWidth() && panel.getHeight() > 0);
		paint(review.component(), "review-narrow");

		javax.swing.SwingUtilities.invokeAndWait(() -> ((javax.swing.AbstractButton) close).doClick(0));
		javax.swing.SwingUtilities.invokeAndWait(() -> layout(review.component()));
		assertTrue(!panel.isVisible());
		assertEquals(-1, picture.selected);

		javax.swing.SwingUtilities.invokeAndWait(() -> focus(arc(picture))); // the same arc opens it again
		javax.swing.SwingUtilities.invokeAndWait(() -> {
		});
		assertTrue(picture.selected >= 0);

		// an arc that would lie under the panel sends it to the other corner
		UShapeLine under = null;
		for (Component each : picture.getComponents()) {
			if (each instanceof UShapeLine
					&& "Tuberculose".equals(((UShapeLine) each).getEdge().getOriginNode().getName())) {
				under = (UShapeLine) each;
			}
		}
		assertNotNull(under);
		UShapeLine arc = under;
		javax.swing.SwingUtilities.invokeAndWait(() -> focus(arc));
		javax.swing.SwingUtilities.invokeAndWait(() -> resize(review, 900));
		assertTrue("at the upper left", panel.isVisible() && panel.getX() < 100);
		assertTrue(!panel.getBounds().intersects(javax.swing.SwingUtilities.convertRectangle(picture, arc.getBounds(),
				panel.getParent())));

		resize(review, 1200);
		assertTrue("beside the canvas", panel.getX() >= scroll.getWidth());
	}

	private static void resize(ReviewStep review, int width) {
		review.component().setSize(width, 600);
		layout(review.component());
		layout(review.component());
	}

	private static Component arc(ReviewPicture picture) {
		for (Component each : picture.getComponents()) {
			if (each instanceof UShapeLine) {
				return each;
			}
		}
		throw new AssertionError("no arc");
	}

	private static void focus(Component arc) {
		for (FocusListener listener : arc.getFocusListeners()) {
			listener.focusGained(new FocusEvent(arc, FocusEvent.FOCUS_GAINED));
		}
	}
}
