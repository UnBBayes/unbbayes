package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.DataTable;
import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;

/** Step Learn after a change of theme looks as if it had been opened in that theme. */
public class LearnThemeTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	private static LearningData data() {
		List<String[]> rows = new ArrayList<String[]>();
		for (int i = 0; i < 20; i++) {
			rows.add(new String[] { i % 2 == 0 ? "x" : "y", i % 3 == 0 ? "x" : "y" });
		}
		return LearningData.of(new DataTable("t", Arrays.asList("a", "b"), rows), false);
	}

	@Test
	public void theColoursFollowTheTheme() throws Exception {
		LookAndFeel before = UIManager.getLookAndFeel();
		try {
			for (boolean toDark : new boolean[] { true, false }) {
				// the choices in view, and the page of the lines in view, each with the other one out of the window
				for (boolean known : new boolean[] { false, true }) {
					UIManager.setLookAndFeel(toDark ? new FlatLightLaf() : new FlatDarkLaf());
					LearnStep step = new LearnStep(WORDS, () -> LearningRequest.of(data()));
					JPanel window = new JPanel(new java.awt.BorderLayout());
					window.add(step.component());
					step.reload();
					((AbstractButton) find(step.component(), "addKnown")).doClick();
					if (!known) {
						step.back();
					}
					LearnStep fresh;
					UIManager.setLookAndFeel(toDark ? new FlatDarkLaf() : new FlatLightLaf());
					SwingUtilities.updateComponentTreeUI(window);
					fresh = new LearnStep(WORDS, () -> LearningRequest.of(data()));
					fresh.component();
					fresh.reload();
					((AbstractButton) find(fresh.component(), "addKnown")).doClick();
					if (!known) {
						fresh.back();
					}
					assertEquals(looks(fresh.component()), looks(step.component()));

					// the other page, which the change didn't reach through the window
					if (known) {
						step.back();
						fresh.back();
					} else {
						((AbstractButton) find(step.component(), "addKnown")).doClick();
						((AbstractButton) find(fresh.component(), "addKnown")).doClick();
					}
					assertEquals(looks(fresh.component()), looks(step.component()));
				}
			}
		} finally {
			UIManager.setLookAndFeel(before);
		}
	}

	@Test
	public void alsoWhileItLearns() throws Exception {
		LookAndFeel before = UIManager.getLookAndFeel();
		try {
			for (boolean toDark : new boolean[] { true, false }) {
				UIManager.setLookAndFeel(toDark ? new FlatLightLaf() : new FlatDarkLaf());
				RunningView running = running();
				UIManager.setLookAndFeel(toDark ? new FlatDarkLaf() : new FlatLightLaf());
				SwingUtilities.updateComponentTreeUI(running);
				assertEquals(looks(running()), looks(running));
			}
		} finally {
			UIManager.setLookAndFeel(before);
		}
	}

	/** A run that is in its first part and stays there. */
	private static RunningView running() {
		RunningView view = new RunningView(WORDS, LearningRequest.of(data()).build(), null, task -> {
		}, Runnable::run, () -> 0L);
		view.start();
		return view;
	}

	/** The colour and the border of each text, once painted. */
	private static String looks(javax.swing.JComponent root) {
		root.setSize(1000, 900);
		for (int pass = 0; pass < 4; pass++) {
			layout(root);
		}
		java.awt.Graphics2D g = new BufferedImage(1000, 900, BufferedImage.TYPE_INT_RGB).createGraphics();
		root.printAll(g);
		g.dispose();
		StringBuilder looks = new StringBuilder();
		describe(root, looks);
		Color text = CanvasPalette.current().text();
		assertEquals("the palette is the one of the theme", true, looks.toString().contains(text.toString()));
		return looks.toString();
	}

	private static void describe(Component component, StringBuilder looks) {
		if (component instanceof JLabel || component instanceof JTextArea || component instanceof JRadioButton) {
			looks.append(component.getClass().getSimpleName()).append(' ').append(component.getForeground())
					.append(' ').append(((javax.swing.JComponent) component).getInsets()).append('\n');
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				describe(child, looks);
			}
		}
	}

	private static void layout(Component component) {
		if (component instanceof Container) {
			component.doLayout();
			for (Component child : ((Container) component).getComponents()) {
				layout(child);
			}
		}
	}

	private static Component find(Container container, String name) {
		for (Component child : container.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			if (child instanceof Container) {
				Component found = find((Container) child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
