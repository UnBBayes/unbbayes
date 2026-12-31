package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static unbbayes.gui.EdtTestSupport.runOnEdt;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;

/** The steps at the left of a page (#3133): which can be opened, how, and what they say. */
public class StepRailTest {

	private final Locale before = Locale.getDefault();
	private final List<Integer> opened = new ArrayList<Integer>();

	@Before
	public void english() {
		Locale.setDefault(Locale.US);
	}

	@After
	public void restore() {
		Locale.setDefault(before);
	}

	private StepRail rail() {
		StepRail rail = new StepRail(Arrays.asList("Data", "Variables", "Learn", "Review"), opened::add);
		rail.setDone(0, true);
		rail.setCurrent(1);
		return rail;
	}

	private static JButton step(StepRail rail, int i) {
		return (JButton) rail.getComponent(i);
	}

	private static void press(JButton button, int key) {
		Object name = button.getInputMap().get(KeyStroke.getKeyStroke(key, 0));
		button.getActionMap().get(name).actionPerformed(new ActionEvent(button, ActionEvent.ACTION_PERFORMED, "key"));
	}

	@Test
	public void theOneLineTakesTheFocusOfAStep() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		final StepRail[] rail = new StepRail[1];
		final JFrame[] window = new JFrame[1];
		runOnEdt(() -> {
			rail[0] = rail();
			window[0] = new JFrame();
			window[0].add(rail[0]);
			window[0].pack();
			window[0].setVisible(true);
		});
		try {
			runOnEdt(() -> step(rail[0], 0).requestFocus());
			Assume.assumeTrue("The window can't take the focus here", focusOn(step(rail[0], 0)));
			runOnEdt(() -> rail[0].setCompact(true));
			assertTrue(focusOn((JButton) rail[0].getComponent(4)));
			runOnEdt(() -> rail[0].setCompact(false));
			assertTrue(focusOn(step(rail[0], 1)));
			// asking the list for the focus gives it to the current step
			runOnEdt(() -> step(rail[0], 0).requestFocus());
			assertTrue(focusOn(step(rail[0], 0)));
			runOnEdt(() -> rail[0].requestFocusInWindow());
			assertTrue(focusOn(step(rail[0], 1)));
		} finally {
			runOnEdt(window[0]::dispose);
		}
	}

	private static boolean focusOn(JButton button) throws InterruptedException {
		for (int i = 0; i < 100 && !button.isFocusOwner(); i++) {
			Thread.sleep(20);
		}
		return button.isFocusOwner();
	}

	@Test
	public void onlyDoneAndCurrentStepsOpen() throws Throwable {
		runOnEdt(() -> {
			StepRail rail = rail();
			assertEquals(StepRail.State.DONE, rail.getState(0));
			assertEquals(StepRail.State.CURRENT, rail.getState(1));
			assertEquals(StepRail.State.NOT_YET, rail.getState(2));
			for (int i = 0; i < 4; i++) {
				step(rail, i).doClick(0);
			}
			assertEquals(Arrays.asList(0, 1), opened);
		});
	}

	@Test
	public void enterOpensADoneStep() throws Throwable {
		runOnEdt(() -> {
			StepRail rail = rail();
			press(step(rail, 0), KeyEvent.VK_ENTER);
			press(step(rail, 3), KeyEvent.VK_ENTER);
			assertEquals(Arrays.asList(0), opened);
		});
	}

	@Test
	public void aDoneStepStaysOpenableAfterGoingBack() throws Throwable {
		runOnEdt(() -> {
			StepRail rail = rail();
			rail.setDone(1, true);
			rail.setDone(2, true);
			rail.setCurrent(0);
			assertEquals(StepRail.State.DONE, rail.getState(2));
			assertTrue(step(rail, 2).isEnabled());
			assertFalse(step(rail, 3).isEnabled());
		});
	}

	@Test
	public void screenReadersHearNumberNameStateAndLine() throws Throwable {
		runOnEdt(() -> {
			StepRail rail = rail();
			rail.setLine(0, "clinic.csv");
			assertEquals("Step 1 of 4: Data, done", step(rail, 0).getAccessibleContext().getAccessibleName());
			assertEquals("clinic.csv", step(rail, 0).getAccessibleContext().getAccessibleDescription());
			assertEquals("Step 3 of 4: Learn, not yet", step(rail, 2).getAccessibleContext().getAccessibleName());
		});
	}

	@Test
	public void theWordsFollowTheLanguage() throws Throwable {
		runOnEdt(() -> {
			Locale.setDefault(new Locale("pt", "BR"));
			StepRail rail = rail();
			rail.setCompact(true);
			assertEquals("Passo 1 de 4: Data, concluído", step(rail, 0).getAccessibleContext().getAccessibleName());
			assertEquals("Passo 2 de 4: Variables \u25be", step(rail, 4).getText());
		});
	}

	@Test
	public void oneLineThatOpensTheListInANarrowWindow() throws Throwable {
		runOnEdt(() -> {
			StepRail rail = rail();
			rail.setCompact(true);
			for (int i = 0; i < 4; i++) {
				assertFalse(step(rail, i).isVisible());
			}
			assertEquals("Step 2 of 4: Variables \u25be", step(rail, 4).getText());
			assertTrue(rail.getPreferredSize().height < 60);
			JPopupMenu menu = rail.menu();
			assertEquals(4, menu.getComponentCount());
			for (Component item : menu.getComponents()) {
				((JMenuItem) item).doClick(0);
			}
			assertEquals(Arrays.asList(0, 1), opened);
		});
	}

	@Test
	public void longLinesEndInAnEllipsisAndTheListKeepsItsWidth() throws Throwable {
		runOnEdt(() -> {
			StepRail rail = rail();
			rail.setLine(0, "a very long line about what was chosen in this step of the task");
			int width = step(rail, 0).getPreferredSize().width;
			rail.setLine(0, null);
			assertEquals(width, step(rail, 0).getPreferredSize().width);
			BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
			java.awt.FontMetrics metrics = image.createGraphics().getFontMetrics();
			String fitted = StepRail.fitted("a very long line about what was chosen", metrics, 80);
			assertTrue(fitted.endsWith("\u2026"));
			assertTrue(metrics.stringWidth(fitted) <= 80);
			List<String> lines = StepRail.wrapped("Find the arcs from the data", metrics, 100);
			assertEquals(2, lines.size());
			assertTrue("broken between words", "Find the arcs from the data".startsWith(lines.get(0) + " "));
			assertEquals(Arrays.asList("8 of 9"), StepRail.wrapped("8 of 9", metrics, 100));
		});
	}

	@Test
	public void theListGrowsWithTheUsersScale() throws Throwable {
		runOnEdt(() -> {
			String key = "flatlaf.uiScale";
			String old = System.getProperty(key);
			LookAndFeel look = UIManager.getLookAndFeel();
			try {
				System.setProperty(key, "1");
				UIManager.setLookAndFeel(new FlatLightLaf());
				int usual = rail().getPreferredSize().width;
				System.setProperty(key, "2");
				UIManager.setLookAndFeel(new FlatLightLaf());
				Assume.assumeTrue("FlatLaf scales here", UIScale.getUserScaleFactor() == 2f);
				assertTrue(rail().getPreferredSize().width > usual * 3 / 2);
			} finally {
				if (old == null) {
					System.clearProperty(key);
				} else {
					System.setProperty(key, old);
				}
				UIManager.setLookAndFeel(look);
			}
		});
	}

	@Test(expected = IndexOutOfBoundsException.class)
	public void aStepThatDoesNotExistIsRefused() {
		rail().setCurrent(4);
	}
}
