package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Predicate;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JToolTip;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicHTML;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** The status line of the new editors (#2876). Nothing here needs a display. */
public class StatusLineTest {

	private static final String LOADED = "Knowledge base loaded: 16 entities, 36 observations.";
	private static final List<String> WARNINGS = Arrays.asList(
			"HarmPotential(ST1, T0): its table has no row for OperatorSpecies = Absurd, so it uses the default distribution.",
			"DangerToSelf(ST0, T0): a context node could not be evaluated.",
			"SRDistance(ST4_SR, T0): the state Phaser1Range has probability zero.");

	/** Makes FlatLaf paint a component as one that has the keyboard focus. */
	private static final Predicate<JComponent> FOCUSED = component -> true;

	private LookAndFeel before;

	@Before
	public void useTheLightTheme() throws Exception {
		before = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new FlatLightLaf());
	}

	@After
	public void restoreTheTheme() throws Exception {
		UIManager.setLookAndFeel(before);
	}

	private static StatusLine line(Locale locale) {
		return new StatusLine(ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), locale));
	}

	/** Gives a component a size and lays its whole tree out, which Swing does only for one that is shown. */
	private static void layOut(Component component, int width, int height) {
		component.setSize(width, height);
		layOutChildren(component);
	}

	private static void layOutChildren(Component component) {
		component.doLayout();
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				layOutChildren(child);
			}
		}
	}

	@Test
	public void theTextIsOnTheLeftAndTheValueOnTheRight() {
		StatusLine line = line(Locale.ENGLISH);
		line.setText(LOADED);
		line.setValue("100%");
		layOut(line, 900, line.getPreferredSize().height);

		assertEquals(LOADED, line.getText());
		assertEquals("12 px at the side", 12, line.getTextLabel().getX());
		assertEquals("the 1 px line and 5 px above", 6, line.getTextLabel().getY());
		Component value = line.getComponent(line.getComponentCount() - 1);
		assertEquals("100%", ((JLabel) value).getText());
		assertEquals("12 px at the other side", 900 - 12, value.getX() + value.getWidth());
		assertEquals("12 px text", 12, line.getTextLabel().getFont().getSize());
		assertEquals("the 1 px line, 5 px above and 6 below the text",
				line.getTextLabel().getPreferredSize().height + 12, line.getPreferredSize().height);
	}

	@Test
	public void theLineKeepsItsHeightWhateverItSays() {
		StatusLine line = line(Locale.ENGLISH);
		int empty = line.getPreferredSize().height;
		line.setText(LOADED);
		line.setValue("100%");
		assertEquals(empty, line.getPreferredSize().height);
		line.setWarnings(WARNINGS);
		assertEquals(empty, line.getPreferredSize().height);
		line.setText(null);
		assertEquals("", line.getText());
		assertEquals(empty, line.getPreferredSize().height);
	}

	@Test
	public void theWarningCountComesAndGoes() {
		StatusLine line = line(Locale.ENGLISH);
		assertFalse(line.getWarningCount().isVisible());
		line.setWarnings(Collections.singletonList("one"));
		assertTrue(line.getWarningCount().isVisible());
		assertEquals("1 warning", line.getWarningCount().getText());
		assertTrue("it is reached with Tab", line.getWarningCount().isFocusable());
		line.setWarnings(WARNINGS);
		assertEquals("3 warnings", line.getWarningCount().getText());
		line.setWarnings(null);
		assertFalse(line.getWarningCount().isVisible());
		assertTrue(line.getWarnings().isEmpty());

		StatusLine portuguese = line(new Locale("pt", "BR"));
		portuguese.setWarnings(WARNINGS);
		assertEquals("3 avisos", portuguese.getWarningCount().getText());
	}

	@Test
	public void theListHasEveryWarningAndStopsGrowing() {
		StatusLine line = line(Locale.ENGLISH);
		line.setWarnings(WARNINGS);
		JScrollPane list = line.warningList();
		String shown = ((JTextArea) list.getViewport().getView()).getText();
		for (String warning : WARNINGS) {
			assertTrue(shown, shown.contains(warning));
		}
		int three = list.getPreferredSize().height;
		line.setWarnings(Collections.nCopies(200, WARNINGS.get(0)));
		int many = line.warningList().getPreferredSize().height;
		assertTrue(three + " < " + many, three < many);
		assertEquals(240, many);
	}

	@Test
	public void aTextWithoutRoomIsCutAndItsTooltipGivesItWhole() {
		StatusLine line = line(Locale.ENGLISH);
		line.setText(LOADED);
		line.setValue("100%");
		line.setWarnings(WARNINGS);
		MouseEvent over = new MouseEvent(line, MouseEvent.MOUSE_MOVED, 0, 0, 1, 1, 0, false);

		layOut(line, 900, line.getPreferredSize().height);
		assertNull(line.getTextLabel().getToolTipText(over));
		layOut(line, 260, line.getPreferredSize().height);
		assertEquals(LOADED, line.getTextLabel().getToolTipText(over));
		// the count and the value keep their room
		assertEquals(line.getWarningCount().getPreferredSize().width, line.getWarningCount().getWidth());
		Component value = line.getComponent(line.getComponentCount() - 1);
		assertEquals(260 - 12, value.getX() + value.getWidth());
	}

	@Test
	public void screenReadersLearnOfANewText() {
		StatusLine line = line(Locale.ENGLISH);
		assertEquals(AccessibleRole.STATUS_BAR, line.getAccessibleContext().getAccessibleRole());
		List<Object> heard = new ArrayList<Object>();
		line.getTextLabel().getAccessibleContext().addPropertyChangeListener(e -> {
			if (AccessibleContext.ACCESSIBLE_NAME_PROPERTY.equals(e.getPropertyName())) {
				heard.add(e.getNewValue());
			}
		});
		line.setText(LOADED);
		assertEquals(Collections.<Object>singletonList(LOADED), heard);
		assertEquals(LOADED, line.getTextLabel().getAccessibleContext().getAccessibleName());

		heard.clear();
		line.setText(LOADED); // the user did the same thing again
		assertEquals("told again", LOADED, heard.get(heard.size() - 1));
		assertEquals(LOADED, line.getTextLabel().getAccessibleContext().getAccessibleName());
	}

	@Test
	public void aDividerSeparatesTheLineFromWhatIsAbove() throws Exception {
		for (LookAndFeel theme : new LookAndFeel[] { new FlatLightLaf(), new FlatDarkLaf() }) {
			UIManager.setLookAndFeel(theme);
			StatusLine line = line(Locale.ENGLISH);
			layOut(line, 300, line.getPreferredSize().height);
			int[] pixels = pixels(line);
			assertEquals(CanvasPalette.current().divider().getRGB(), pixels[0]);
			assertEquals(CanvasPalette.current().divider().getRGB(), pixels[299]);
			assertEquals("1 px", CanvasPalette.current().nodeFill().getRGB(), pixels[300]);
		}
	}

	/** In a very narrow line the value is left out, and it comes back; it never runs out of the line. */
	@Test
	public void aValueWithoutRoomIsLeftOut() {
		StatusLine line = line(Locale.ENGLISH);
		line.setText(LOADED);
		line.setValue("100%");
		line.setWarnings(WARNINGS);
		int height = line.getPreferredSize().height;
		for (int width = 100; width <= 400; width++) {
			layOut(line, width, height);
			JLabel value = line.getValueLabel();
			assertTrue("at " + width, value.getWidth() == 0 || value.getX() + value.getWidth() <= width - 12);
		}
		layOut(line, 100, height);
		assertEquals(0, line.getValueLabel().getWidth());
		layOut(line, 400, height);
		assertEquals(line.getValueLabel().getPreferredSize().width, line.getValueLabel().getWidth());
	}

	/** The only focus outline is the line's own: FlatLaf's blue one could be mistaken for a selection. */
	@Test
	public void flatLafPaintsNoFocusOutlineOfItsOwn() {
		StatusLine line = line(Locale.ENGLISH);
		line.setWarnings(WARNINGS);
		layOut(line, 300, line.getPreferredSize().height);
		int[] without = pixels(line);
		line.getWarningCount().putClientProperty(FlatClientProperties.COMPONENT_FOCUS_OWNER, FOCUSED);
		assertArrayEquals(without, pixels(line));
	}

	private static int[] pixels(JComponent component) {
		int width = component.getWidth();
		int height = component.getHeight();
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.printAll(g);
		g.dispose();
		return image.getRGB(0, 0, width, height, null, 0, width);
	}

	/** A name from someone else's file isn't read as HTML, which could load an image. */
	@Test
	public void aTextThatLooksLikeHtmlIsShownAsItIs() {
		String html = "<html><b>Bold</b><br>two";
		StatusLine line = line(Locale.ENGLISH);
		int height = line.getPreferredSize().height;
		line.setText(html);
		line.setValue(html);
		assertNull(line.getValueLabel().getClientProperty(BasicHTML.propertyKey));
		assertEquals(height, line.getPreferredSize().height);
		assertNull(line.getTextLabel().getClientProperty(BasicHTML.propertyKey));
		JToolTip tip = line.getTextLabel().createToolTip();
		tip.setTipText(html);
		assertNull(tip.getClientProperty(BasicHTML.propertyKey));
	}

	/** FlatLaf scales the margin of a text component, so the line must not do it too. */
	@Test
	public void theListsMarginIsScaledOnlyOnce() throws Exception {
		String key = "flatlaf.uiScale";
		String old = System.getProperty(key);
		System.setProperty(key, "2");
		try {
			UIManager.setLookAndFeel(new FlatLightLaf());
			Assume.assumeTrue("FlatLaf scales here", UIScale.getUserScaleFactor() == 2f);
			StatusLine line = line(Locale.ENGLISH);
			line.setWarnings(WARNINGS);
			assertEquals(new Insets(16, 24, 16, 24),
					((JTextArea) line.warningList().getViewport().getView()).getInsets());
		} finally {
			if (old == null) {
				System.clearProperty(key);
			} else {
				System.setProperty(key, old);
			}
			UIManager.setLookAndFeel(new FlatLightLaf()); // back to the scale the other tests expect
		}
	}

	@Test
	public void anOpenListClosesWhenTheWarningsChange() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			JFrame window = new JFrame();
			window.setFocusableWindowState(false);
			try {
				StatusLine line = line(Locale.ENGLISH);
				line.setWarnings(WARNINGS);
				window.add(line);
				window.setSize(600, 400);
				window.setVisible(true);
				line.showWarnings();
				JPopupMenu list = line.getOpenList();
				assertTrue(list.isVisible());
				line.setWarnings(WARNINGS.subList(0, 1));
				assertFalse(list.isVisible());
				assertNull(line.getOpenList());
			} finally {
				window.dispose();
			}
		});
	}

	/** A status line that says which component has the focus, because a test's window never takes the real one. */
	private static final class FocusProbe extends StatusLine {
		private static final long serialVersionUID = 1L;
		private Component focused;
		private int givenBack;

		FocusProbe() {
			super(ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), Locale.ENGLISH));
		}

		@Override
		Component focusOwner() {
			return focused;
		}

		@Override
		void focusWarningCount() {
			givenBack++;
		}
	}

	private JFrame window;
	private FocusProbe probe;

	/** Shows a line with warnings, without taking the user's focus. */
	private void showProbe() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			window = new JFrame();
			window.setFocusableWindowState(false);
			probe = new FocusProbe();
			probe.setWarnings(WARNINGS);
			window.add(probe, java.awt.BorderLayout.SOUTH);
			window.setSize(600, 400);
			window.setVisible(true);
		});
		if (System.getProperty("os.name").startsWith("Linux")) {
			// X11 reports the size of a new window once more, a little later. FlatLaf closes an open list when its window is
			// resized, so a click before that report opens a list that closes again by itself (#3219).
			// The report comes at no fixed time, and nothing tells that it was the last: without this wait 12 of 200 runs failed,
			// with it none (#4028).
			Thread.sleep(200);
			EdtTestSupport.settle();
		}
	}

	@After
	public void closeTheWindow() throws Exception {
		if (window != null) {
			SwingUtilities.invokeAndWait(window::dispose);
		}
	}

	/** A click as the mouse makes it: Swing sees the press before the button does, and closes an open list then. */
	private void clickTheCount(long when) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			java.awt.Point at = SwingUtilities.convertPoint(probe.getWarningCount(), 5, 5, window);
			for (int id : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
				java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(window, id, when,
						id == MouseEvent.MOUSE_PRESSED ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, at.x, at.y, 1,
						false, MouseEvent.BUTTON1));
			}
		});
		for (int i = 0; i < 3; i++) { // the posted events, and what they post
			SwingUtilities.invokeAndWait(() -> { });
		}
	}

	private boolean listIsOpen() throws Exception {
		boolean[] open = new boolean[1];
		SwingUtilities.invokeAndWait(() -> open[0] = probe.getOpenList() != null && probe.getOpenList().isVisible());
		return open[0];
	}

	/** Clicks the count, which must open a new list; if none is open, the message says whether the click opened one at all. */
	private void clickOpensTheList(String which, long when) throws Exception {
		JPopupMenu[] list = new JPopupMenu[2];
		SwingUtilities.invokeAndWait(() -> list[0] = probe.getOpenList());
		clickTheCount(when);
		boolean open = listIsOpen();
		SwingUtilities.invokeAndWait(() -> list[1] = probe.getOpenList());
		assertTrue(which + " click opens it, but the list " + (list[1] == list[0] ? "never opened" : "opened and closed again")
				+ "; the count is at " + probe.getWarningCount().getBounds() + " in a line of " + probe.getSize(), open);
	}

	@Test
	public void aSecondClickOnTheCountClosesTheList() throws Exception {
		showProbe();
		clickOpensTheList("the first", 1000);
		clickTheCount(2000);
		assertFalse("the second click closes it, and doesn't open it again", listIsOpen());
		clickOpensTheList("the third", 3000);
	}

	@Test
	public void escClosesTheListAndGivesTheFocusBack() throws Exception {
		showProbe();
		SwingUtilities.invokeAndWait(() -> {
			probe.showWarnings();
			JPopupMenu open = probe.getOpenList();
			JScrollPane list = (JScrollPane) open.getComponent(0);
			probe.focused = list.getViewport().getView();
			Object esc = list.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
					.get(javax.swing.KeyStroke.getKeyStroke("ESCAPE"));
			list.getActionMap().get(esc).actionPerformed(null);
			assertFalse(open.isVisible());
			assertEquals("the count has the focus again", 1, probe.givenBack);

			// the user is somewhere else already: the focus stays there
			probe.showWarnings();
			probe.focused = window.getRootPane();
			probe.getOpenList().setVisible(false);
			assertEquals(1, probe.givenBack);
		});
	}

	/** An internal frame, as the MEBN editor is, and a theme that changes while the line is open. */
	@Test
	public void itFollowsTheThemeInsideAWindowOfItsOwn() throws Exception {
		JInternalFrame window = new JInternalFrame("StarTrek.ubf");
		StatusLine line = line(Locale.ENGLISH);
		window.add(line);
		assertColours(line, CanvasPalette.LIGHT);
		UIManager.setLookAndFeel(new FlatDarkLaf());
		SwingUtilities.updateComponentTreeUI(window);
		assertColours(line, CanvasPalette.DARK);
		assertEquals(12, line.getTextLabel().getFont().getSize());
	}

	private static void assertColours(StatusLine line, CanvasPalette palette) {
		assertEquals(palette.nodeFill(), line.getBackground());
		assertEquals(palette.mutedText(), line.getTextLabel().getForeground());
		assertEquals(palette.warning(), line.getWarningCount().getForeground());
		assertTrue(CanvasPalette.contrast(line.getTextLabel().getForeground(), line.getBackground()) >= 4.5);
		assertTrue(CanvasPalette.contrast(line.getWarningCount().getForeground(), line.getBackground()) >= 4.5);
	}

	/** Paints every state for the pull request, in {@code target/screenshots/}, and checks that text was painted. */
	@Test
	public void everyStatePaintsInBothThemesAndLanguages() throws Exception {
		for (boolean dark : new boolean[] { false, true }) {
			UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
			for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
				boolean english = locale == Locale.ENGLISH;
				String loaded = english ? LOADED : "Base de conhecimento carregada: 16 entidades, 36 observa\u00e7\u00f5es.";
				List<StatusLine> states = new ArrayList<StatusLine>();
				for (int state = 0; state < 7; state++) {
					StatusLine line = line(locale);
					line.setText(loaded);
					line.setValue(state == 0 ? null : "100%");
					line.setWarnings(state < 2 ? null : state == 2 ? WARNINGS.subList(0, 1) : WARNINGS);
					if (state == 4) { // as with Tab: a component that isn't shown can't have the real focus
						line.getWarningCount().putClientProperty(FlatClientProperties.COMPONENT_FOCUS_OWNER, FOCUSED);
						for (FocusListener listener : line.getWarningCount().getFocusListeners()) {
							listener.focusGained(new FocusEvent(line.getWarningCount(), FocusEvent.FOCUS_GAINED));
						}
					}
					if (state >= 5) { // a text with an action, then the same with the focus on it
						line.setText(english ? "Nodes arranged." : "N\u00f3s organizados.", english ? "Undo" : "Desfazer", () -> { });
						line.setWarnings(state == 5 ? null : WARNINGS);
					}
					if (state == 6) {
						line.getAction().putClientProperty(FlatClientProperties.COMPONENT_FOCUS_OWNER, FOCUSED);
						for (FocusListener listener : line.getAction().getFocusListeners()) {
							listener.focusGained(new FocusEvent(line.getAction(), FocusEvent.FOCUS_GAINED));
						}
					}
					states.add(line);
				}
				BufferedImage image = paint(states, states.get(3).warningList());
				Color text = CanvasPalette.current().mutedText();
				int painted = 0;
				for (int y = 0; y < image.getHeight(); y++) {
					for (int x = 0; x < image.getWidth(); x++) {
						painted += image.getRGB(x, y) == text.getRGB() ? 1 : 0;
					}
				}
				assertTrue("text in its colour: " + painted, painted > 100);
				File out = new File("target/screenshots/status-line" + (dark ? "-dark" : "-light") + (english ? "" : "-pt") + ".png");
				out.getParentFile().mkdirs();
				ImageIO.write(image, "png", out);
			}
		}
	}

	/** The lines at 900 px, the last one again at 300 px, and the list, one under the other, at twice their size. */
	private static BufferedImage paint(List<StatusLine> lines, JScrollPane list) {
		int gap = 14;
		int height = lines.get(0).getPreferredSize().height;
		int listHeight = list.getPreferredSize().height;
		BufferedImage image = new BufferedImage(2 * 928, 2 * ((lines.size() + 1) * (height + gap) + listHeight + 2 * gap),
				BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		g.setColor(CanvasPalette.current().canvas());
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		g.translate(gap, gap);
		for (StatusLine line : lines) {
			paint(g, line, 900, height);
			g.translate(0, height + gap);
		}
		paint(g, lines.get(lines.size() - 1), 300, height);
		g.translate(0, height + gap);
		paint(g, list, list.getPreferredSize().width, listHeight);
		g.dispose();
		return image;
	}

	private static void paint(Graphics2D g, JComponent component, int width, int height) {
		JPanel parent = new JPanel(null); // printing needs a parent's font and colours
		parent.add(component);
		layOut(component, width, height);
		component.printAll(g);
	}

	/** A line whose windows don't take the focus: the test says who has it, and hears who gets it back. */
	private static class ActionLine extends StatusLine {
		private static final long serialVersionUID = 1L;
		private Component owner;
		private int givenBack;

		@Override
		Component focusOwner() {
			return owner;
		}

		@Override
		void giveFocusBack(Component before) {
			givenBack++;
		}
	}

	@Test
	public void theActionBesideATextWorksOnceAndGoes() {
		ActionLine line = new ActionLine();
		List<String> done = new ArrayList<>();
		assertFalse(line.getAction().isVisible());
		line.setText("Nodes arranged.", "Undo", () -> {
			done.add("undo");
			line.setText("The nodes are back.");
		});
		assertEquals("Nodes arranged.", line.getText());
		assertTrue(line.getAction().isVisible());
		assertEquals("Undo", line.getAction().getAccessibleContext().getAccessibleName());
		assertEquals("Nodes arranged.", line.getAction().getAccessibleContext().getAccessibleDescription());

		layOut(line, 600, line.getPreferredSize().height);
		Component text = line.getTextLabel();
		assertTrue("right after the text", line.getAction().getX() - text.getX() - text.getWidth() < 20);

		line.getAction().doClick(0);
		assertEquals(Arrays.asList("undo"), done);
		assertEquals("The nodes are back.", line.getText());
		assertFalse(line.getAction().isVisible());
		assertEquals("a click leaves the focus where it was", 0, line.givenBack);
		assertFalse(line.getAction().isRequestFocusEnabled());
	}

	@Test
	public void theNextTextTakesTheActionAwayAndTheFocusGoesBack() {
		ActionLine line = new ActionLine();
		line.setText("Nodes arranged.", "Undo", () -> fail("it is gone"));
		line.owner = line.getAction();
		line.setText("Saved.");
		assertFalse(line.getAction().isVisible());
		assertEquals(1, line.givenBack);
		line.getAction().doClick(0); // it does nothing any more
		line.setText("Saved.");
		assertEquals("only an action that shows had it", 1, line.givenBack);
	}

	@Test
	public void withoutANameOrAnythingToDoThereIsNoAction() {
		StatusLine line = line(Locale.ENGLISH);
		line.setText("Saved.", null, () -> { });
		assertFalse(line.getAction().isVisible());
		line.setText("Saved.", "Undo", null);
		assertFalse(line.getAction().isVisible());
		assertEquals("Saved.", line.getText());
	}

	@Test
	public void theLineIsAsHighWithAnActionAndTheActionStaysWhenTheTextIsCut() {
		StatusLine line = line(Locale.ENGLISH);
		line.setText("Nodes arranged.");
		int height = line.getPreferredSize().height;
		line.setText("Nodes arranged.", "Undo", () -> { });
		assertEquals(height, line.getPreferredSize().height);
		line.setText(LOADED, "Undo", () -> { });
		layOut(line, 200, height);
		assertTrue("the text is cut", line.getTextLabel().getWidth() < line.getTextLabel().getPreferredSize().width);
		assertEquals(line.getAction().getPreferredSize().width, line.getAction().getWidth());
		assertTrue("inside the line", line.getAction().getX() + line.getAction().getWidth() <= 200);
	}
}
