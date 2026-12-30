package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UCanvas;

/** When and where the keys show on a canvas (#2994). */
public class KeysLineTest {

	private final ResourceBundle words = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources");
	private Preferences node;

	@Before
	public void ownPreferences() {
		node = Preferences.userRoot().node("unbbayes-test-keys");
		KeysLine.preferences = node;
	}

	@After
	public void away() throws Exception {
		SwingUtilities.invokeAndWait(() -> { }); // a box that is still to be placed reads the preferences
		node.removeNode();
		KeysLine.preferences = null;
	}

	@Test
	public void itShowsWhileTheCanvasHasTheFocusFromTheKeyboard() {
		JPanel canvas = new JPanel();
		KeysLine line = KeysLine.beliefs(canvas, words);
		assertFalse(line.isListing());

		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_GAINED, false, null, FocusEvent.Cause.MOUSE_EVENT));
		assertFalse("the mouse brought the focus", line.isListing());
		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_GAINED, false, null, FocusEvent.Cause.TRAVERSAL_FORWARD));
		assertTrue("F6 or Tab did", line.isListing());
		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_LOST, true));
		assertTrue("a menu has the focus for a while", line.isListing());
		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_LOST, false));
		assertFalse(line.isListing());

		press(canvas, KeyEvent.VK_META);
		assertFalse("a shortcut says nothing", line.isListing());
		press(canvas, KeyEvent.VK_DOWN);
		assertTrue("a key was used on the canvas", line.isListing());
	}

	/** It lies over the canvas, so it takes no room: hidden until there is something to list. */
	@Test
	public void itIsOnlyThereWhileItLists() {
		JPanel canvas = new JPanel();
		KeysLine line = KeysLine.model(canvas, words);
		assertFalse(line.isVisible());
		press(canvas, KeyEvent.VK_ENTER);
		assertTrue(line.isVisible());
		KeysLine.setWanted(false);
		assertFalse(line.isListing());
	}

	@Test
	public void itStandsBesideTheZoomButtonsAndLeavesTheSelectedCardFree() {
		JViewport viewport = new JViewport();
		JPanel view = new JPanel();
		viewport.setView(view);
		ZoomBox zoom = new ZoomBox(new UCanvas());
		CanvasScrollPane pane = new CanvasScrollPane(viewport, zoom);
		Rectangle[] card = {null};
		KeysLine line = KeysLine.model(view, words);
		pane.setKeys(line, () -> card[0]);
		pane.setSize(600, 400);
		press(view, KeyEvent.VK_ENTER);
		pane.doLayout();
		assertTrue(line.isVisible());
		assertTrue(line.getX() + line.getWidth() < zoom.getX());
		assertEquals(zoom.getY() + zoom.getHeight(), line.getY() + line.getHeight());

		card[0] = new Rectangle(20, line.getY(), 80, 40);
		pane.doLayout();
		assertTrue("at the top, off the card", line.getY() < card[0].y - line.getHeight());

		card[0] = new Rectangle(20, 30, 80, pane.getHeight() - 60);
		pane.doLayout();
		assertFalse("the card would be under it at the bottom and at the top", line.isVisible());
		card[0] = null;

		JPanel model = new JPanel();
		model.add(pane);
		line.onlyIn(model);
		pane.doLayout();
		assertTrue(line.isVisible());
		new JPanel().add(pane); // as into the view of a compiled network
		pane.doLayout();
		assertFalse(line.isVisible());
		line.onlyIn(null);

		pane.setSize(200, 100);
		pane.doLayout();
		assertFalse("too little room", line.isVisible());
	}

	/** After an update, or Esc on the table, the focus comes back with no cause. */
	@Test
	public void itListsAgainWhenTheProgramGivesTheFocusBack() {
		JPanel canvas = new JPanel();
		KeysLine line = KeysLine.model(canvas, words);
		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_GAINED, false, null, FocusEvent.Cause.TRAVERSAL_FORWARD));
		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_LOST, false));
		focus(canvas, new FocusEvent(canvas, FocusEvent.FOCUS_GAINED, false, null, FocusEvent.Cause.UNKNOWN));
		assertTrue(line.isListing());
	}

	@Test
	public void viewKeysHidesIt() {
		JPanel canvas = new JPanel();
		KeysLine line = KeysLine.model(canvas, words);
		KeysLine.setWanted(false);
		press(canvas, KeyEvent.VK_ENTER);
		assertFalse(line.isListing());
		assertFalse(KeysLine.isWanted());
	}

	private static void focus(JPanel canvas, FocusEvent e) {
		for (FocusListener listener : canvas.getFocusListeners()) {
			if (e.getID() == FocusEvent.FOCUS_GAINED) {
				listener.focusGained(e);
			} else {
				listener.focusLost(e);
			}
		}
	}

	private static void press(JPanel canvas, int code) {
		for (KeyListener listener : canvas.getKeyListeners()) {
			listener.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, 0, code, KeyEvent.CHAR_UNDEFINED));
		}
	}
}
