package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JFrame;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShapeLine;
import unbbayes.gui.util.Shortcuts;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;

/**
 * Step <i>Review</i> in a window that shows: <i>Tab</i>, <i>Shift+Tab</i>, Esc and clicks (#1096). The events go
 * through the program's own queue, so the mouse and keyboard of the computer are left alone. Needs a display and a
 * window that can have the focus.
 */
public class ReviewKeysGuiTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	private JFrame frame;
	private ReviewStep review;
	private ReviewPicture picture;

	@Before
	public void show() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		LearningData data = LearningData.read(new File("examples/Chest_Clinic.txt"));
		LearnStep learn = new LearnStep(WORDS, () -> LearningRequest.of(data));
		learn.choices.checkShares = false;
		review = new ReviewStep(WORDS, learn);
		SwingUtilities.invokeAndWait(() -> learn.mainAction().actionPerformed(null));
		for (int i = 0; i < 600 && on(learn::result) == null; i++) {
			Thread.sleep(100);
		}
		SwingUtilities.invokeAndWait(() -> {
			frame = new JFrame();
			frame.setContentPane(review.component());
			frame.setSize(900, 600); // narrow: the panel opens over the canvas
			frame.setVisible(true);
			review.shown();
			picture = find(review.component());
			picture.requestFocus();
		});
		for (int i = 0; i < 50 && !on(picture::isFocusOwner); i++) {
			Thread.sleep(100);
		}
		if (System.getenv("CI") != null) {
			assertTrue("CI's display gives the focus, so these never skip there", on(picture::isFocusOwner));
		}
		Assume.assumeTrue("The window can't have the focus here", on(picture::isFocusOwner));
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			SwingUtilities.invokeAndWait(frame::dispose);
		}
	}

	@Test
	public void tabAndShiftTabGoFromArcToArcAndEscCloses() throws Exception {
		List<UShapeLine> arcs = on(this::arcs);
		key(KeyEvent.VK_TAB, 0);
		UShapeLine first = focused();
		assertEquals(arcs.indexOf(first), (int) on(() -> picture.selected));
		assertTrue(on(() -> panel().isVisible()));

		key(KeyEvent.VK_TAB, 0);
		UShapeLine second = focused();
		assertTrue(second != first);
		assertEquals(arcs.indexOf(second), (int) on(() -> picture.selected));

		key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK);
		assertTrue(focused() == first);

		key(KeyEvent.VK_ESCAPE, 0);
		assertEquals(-1, (int) on(() -> picture.selected));
		assertTrue(!on(() -> panel().isVisible()));
		assertTrue(on(picture::isFocusOwner));
	}

	@Test
	public void aClickSelectsAnArcAndOneOnTheEmptyCanvasDropsIt() throws Exception {
		UShapeLine arc = on(this::arcs).get(0);
		click(arc, on(() -> middle(arc)));
		assertEquals(0, (int) on(() -> picture.selected));

		click(picture, on(this::emptySpot));
		assertEquals(-1, (int) on(() -> picture.selected));
		assertTrue(!on(() -> panel().isVisible()));

		click(arc, on(() -> middle(arc))); // the same arc opens it again
		assertEquals(0, (int) on(() -> picture.selected));
	}

	@Test
	public void theChosenDirectionKeepsTheFocusAndCtrlZUndoes() throws Exception {
		for (UShapeLine arc : on(this::arcs)) { // up to one whose direction is open
			click(arc, on(() -> middle(arc)));
			if (on(() -> find(review.component(), "reviewForward").isVisible())) {
				break;
			}
		}
		JRadioButton forward = (JRadioButton) on(() -> find(review.component(), "reviewForward"));
		SwingUtilities.invokeAndWait(forward::requestFocusInWindow);
		settle();

		key(KeyEvent.VK_SPACE, 0);
		assertTrue(on(forward::isSelected));
		assertTrue(on(forward::isFocusOwner));

		key(KeyEvent.VK_Z, Shortcuts.menuMask());
		assertTrue(!on(forward::isSelected));
		assertTrue(on(forward::isFocusOwner));
	}

	private List<UShapeLine> arcs() {
		List<UShapeLine> arcs = new ArrayList<UShapeLine>();
		for (Component each : picture.getComponents()) {
			if (each instanceof UShapeLine) {
				arcs.add((UShapeLine) each);
			}
		}
		// in the order of the result, which the selection counts in
		arcs.sort((a, b) -> Integer.compare(picture.edges().indexOf(a.getEdge()), picture.edges().indexOf(b.getEdge())));
		return arcs;
	}

	/** A point on the arc's line, in the arc's own coordinates. */
	private static Point middle(UShapeLine arc) {
		Rectangle bounds = arc.getBounds();
		Point best = null;
		for (int y = 0; y < bounds.height; y++) {
			for (int x = 0; x < bounds.width; x++) {
				if (arc.contains(x, y) && (best == null || distance(bounds, x, y) < distance(bounds, best.x, best.y))) {
					best = new Point(x, y);
				}
			}
		}
		return best;
	}

	private static double distance(Rectangle bounds, int x, int y) {
		return Point.distance(bounds.width / 2.0, bounds.height / 2.0, x, y);
	}

	/** A point of the canvas with nothing on it. */
	private Point emptySpot() {
		Rectangle seen = picture.getVisibleRect();
		for (int y = seen.y + 5; y < seen.y + seen.height; y += 10) {
			for (int x = seen.x + 5; x < seen.x + seen.width; x += 10) {
				if (picture.getComponentAt(x, y) == picture) {
					return new Point(x, y);
				}
			}
		}
		throw new AssertionError("no empty spot");
	}

	private UShapeLine focused() throws Exception {
		Component owner = on(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
		assertTrue(String.valueOf(owner), owner instanceof UShapeLine);
		return (UShapeLine) owner;
	}

	private void key(int code, int modifiers) throws Exception {
		// straight to the component: the focus manager holds keys back while an earlier focus request is still open, which
		// a screen with no window manager can leave so
		SwingUtilities.invokeAndWait(() -> {
			Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			long now = System.currentTimeMillis();
			KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(owner, new KeyEvent(owner, KeyEvent.KEY_PRESSED, now, modifiers, code, KeyEvent.CHAR_UNDEFINED));
			KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(owner, new KeyEvent(owner, KeyEvent.KEY_RELEASED, now, modifiers, code, KeyEvent.CHAR_UNDEFINED));
		});
		settle();
	}

	private void click(Component target, Point at) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			long now = System.currentTimeMillis();
			for (int id : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
				target.dispatchEvent(new MouseEvent(target, id, now,
						id == MouseEvent.MOUSE_PRESSED ? InputEvent.BUTTON1_DOWN_MASK : 0, at.x, at.y, 1, false,
						MouseEvent.BUTTON1));
			}
		});
		settle();
	}

	/** Lets focus and selection arrive, which take a few turns of the event queue. */
	private static void settle() throws Exception {
		Thread.sleep(200);
		for (int i = 0; i < 3; i++) {
			SwingUtilities.invokeAndWait(() -> {
			});
		}
	}

	private Component panel() {
		return find(review.component(), "reviewPanel");
	}

	private static ReviewPicture find(Component root) {
		return (ReviewPicture) find(root, "reviewPicture");
	}

	private static Component find(Component component, String name) {
		if (name.equals(component.getName())) {
			return component;
		}
		if (component instanceof java.awt.Container) {
			for (Component child : ((java.awt.Container) component).getComponents()) {
				Component found = find(child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static <T> T on(Callable<T> read) throws Exception {
		AtomicReference<T> value = new AtomicReference<T>();
		AtomicReference<Exception> failed = new AtomicReference<Exception>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				value.set(read.call());
			} catch (Exception e) {
				failed.set(e);
			}
		});
		if (failed.get() != null) {
			throw failed.get();
		}
		return value.get();
	}
}
