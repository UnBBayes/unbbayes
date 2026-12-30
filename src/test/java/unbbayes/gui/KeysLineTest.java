package unbbayes.gui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

import javax.swing.JPanel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** When the line of keys under a canvas shows (#2994). */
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

	/** The canvas keeps its height, so the room is there also while nothing is listed. */
	@Test
	public void itsRoomStaysWhileNothingIsListed() {
		KeysLine line = KeysLine.model(new JPanel(), words);
		assertTrue(line.isVisible());
		assertFalse(line.isListing());
		KeysLine.setWanted(false);
		assertFalse(KeysLine.model(new JPanel(), words).isVisible());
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
