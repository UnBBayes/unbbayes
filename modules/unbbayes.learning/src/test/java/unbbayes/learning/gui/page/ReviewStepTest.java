package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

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
		assertEquals(learn.result().getArcs().size() + " arcs learned.", review.status());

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
		paint(review.component());
	}

	private static void paint(Component component) throws Exception {
		String folder = System.getProperty("learning.pictures");
		if (folder == null) {
			return;
		}
		layout(component);
		BufferedImage image = new BufferedImage(900, 600, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", new File(folder, "review-first.png"));
	}

	@Test
	public void theLegendSaysHowManyResamplesFailed() {
		assertEquals("Share of resamples: connected in 73% of 200 resamples", ReviewStep.legend(WORDS, 0.73, 200, 0));
		assertEquals("Share of resamples: connected in 73% of 197 resamples; 3 failed",
				ReviewStep.legend(WORDS, 0.73, 197, 3));
	}

	@Test
	public void backInLearnTheOldArcsDontStay() throws Exception {
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data));
		ReviewStep review = new ReviewStep(WORDS, learn);
		learn.choices.checkShares = false;
		learn.mainAction().actionPerformed(null);
		for (int i = 0; i < 600 && learn.result() == null; i++) {
			Thread.sleep(100);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
			});
		}
		review.shown();
		ReviewPicture picture = (ReviewPicture) find(review.component(), "reviewPicture");
		assertTrue(picture.getComponentCount() > 0);
		learn.shown(); // back in step Learn, the choices come again
		review.shown();
		assertEquals(0, picture.getComponentCount());
		assertEquals("Nothing has been learned yet. Go back and choose Learn the network.",
				((JTextArea) find(review.component(), "reviewSaid")).getText());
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
		variables.remove(0); // left out in step Variables
		review.shown();
		assertNull(review.mainAction());
		assertEquals(0, ((ReviewPicture) find(review.component(), "reviewPicture")).getComponentCount());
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
}
