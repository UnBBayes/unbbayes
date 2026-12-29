package unbbayes.draw;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;

import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import unbbayes.gui.util.Shortcuts;

/**
 * Mouse and keyboard navigation of a {@link UCanvas} (issue #59):
 * <ul>
 * <li>⌘/Ctrl + mouse wheel (or two-finger scroll on a trackpad) zooms around the pointer;
 * the wheel alone scrolls, Shift + wheel scrolls sideways (the scroll pane does that);</li>
 * <li>dragging with the middle button, or with the left button while Space is held, pans
 * the canvas, also when the drag starts on a node or an arc;</li>
 * <li>a trackpad pinch zooms around the pointer where the platform reports it (macOS, see
 * {@link MacGestures}).</li>
 * </ul>
 * One navigator belongs to each canvas; it listens to the canvas's wheel events, and the
 * canvas and its shapes hand it every mouse event first (see
 * {@link UCanvas#interceptNavigation(Component, MouseEvent)}).
 */
public class CanvasNavigator implements MouseWheelListener, KeyEventDispatcher {

	private final UCanvas canvas;

	/** True while Space is held with the pointer over the canvas. */
	private boolean spaceDown = false;
	/** Whether the canvas was dragged since Space went down. */
	private boolean spacePanned = false;

	/** True between the press and the release of a panning drag. */
	private boolean panning = false;

	/** The button that started the current pan. */
	private int panButton = MouseEvent.NOBUTTON;

	/** Screen position of the pointer when the pan started. */
	private Point panStartScreen;

	/** Viewport view position when the pan started. */
	private Point panStartView;

	/** True right after a pan ended, so the click that follows the release is swallowed. */
	private boolean swallowNextClick = false;

	/** The canvas cursor before Space or a pan changed it (null: inherited from the parent). */
	private Cursor savedCursor;

	/** True while {@link #savedCursor} holds the cursor to restore. */
	private boolean cursorSaved = false;

	/** True while this navigator listens to key events (the canvas is on screen). */
	private boolean keyDispatcherInstalled = false;

	/**
	 * @param canvas the canvas to navigate
	 */
	public CanvasNavigator(UCanvas canvas) {
		this.canvas = canvas;
	}

	/** Starts listening: wheel events of the canvas and, where supported, pinch gestures. */
	void install() {
		canvas.addMouseWheelListener(this);
		MacGestures.installMagnification(canvas, this::pinch);
	}

	/** Called when the canvas is added to a window: starts watching the Space key. */
	void attach() {
		if (!keyDispatcherInstalled) {
			KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this);
			keyDispatcherInstalled = true;
		}
	}

	/** Called when the canvas leaves its window: stops watching the Space key. */
	void detach() {
		if (keyDispatcherInstalled) {
			KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this);
			keyDispatcherInstalled = false;
		}
		spaceDown = false;
		panning = false;
	}

	/**
	 * @return true while the canvas is being panned with the mouse
	 */
	public boolean isPanning() {
		return panning;
	}

	/**
	 * @return true while Space is held over the canvas, i.e. a left drag will pan
	 */
	public boolean isSpaceDown() {
		return spaceDown;
	}

	/**
	 * ⌘/Ctrl + wheel zooms around the pointer; any other wheel event is passed on to the
	 * enclosing scroll pane, which scrolls as usual.
	 */
	public void mouseWheelMoved(MouseWheelEvent e) {
		if (isZoomGesture(e)) {
			double rotation = e.getPreciseWheelRotation();
			if (rotation != 0) {
				canvas.setZoom(CanvasZoom.wheelZoom(canvas.getZoom(), rotation), canvas.toViewportPoint(e.getPoint()));
			}
			e.consume();
			return;
		}
		// the canvas listens to the wheel, so Swing no longer hands it to the scroll pane
		JScrollPane scrollPane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, canvas);
		if (scrollPane != null && scrollPane.isWheelScrollingEnabled()) {
			scrollPane.dispatchEvent(SwingUtilities.convertMouseEvent(canvas, e, scrollPane));
			e.consume();
		}
	}

	/**
	 * @param e a wheel event
	 * @return true if it should zoom rather than scroll: the platform menu key (⌘ on macOS)
	 *         or Ctrl is held. Windows precision touchpads report a pinch to applications as
	 *         Ctrl + wheel, so this also covers pinching there.
	 */
	static boolean isZoomGesture(MouseWheelEvent e) {
		return Shortcuts.isMenuShortcutOrCtrlDown(e);
	}

	/**
	 * Zooms by a pinch on a trackpad.
	 *
	 * @param magnification how much the fingers spread (positive) or closed (negative), as
	 *                      a fraction of the current zoom (0.1 = 10% larger)
	 */
	void pinch(double magnification) {
		Point pointer = canvas.getMousePosition(true);
		Point anchor = pointer == null ? null : canvas.toViewportPoint(pointer);
		canvas.setZoom(canvas.getZoom() * (1 + magnification), anchor);
	}

	/**
	 * Handles the mouse events that pan the canvas. The canvas and its shapes call this
	 * before their own handling and drop the event if it returns true.
	 *
	 * @param e a mouse event on the canvas or on one of its shapes (as Swing reports it,
	 *          before any zoom correction)
	 * @return true if the event was used for panning and must not reach the shape or canvas
	 */
	public boolean interceptMouse(MouseEvent e) {
		switch (e.getID()) {
		case MouseEvent.MOUSE_PRESSED:
			if (isPanTrigger(e)) {
				startPan(e);
				return true;
			}
			return panning;
		case MouseEvent.MOUSE_DRAGGED:
			if (panning) {
				dragPan(e);
				return true;
			}
			return false;
		case MouseEvent.MOUSE_RELEASED:
			if (panning) {
				if (e.getButton() == panButton || e.getButton() == MouseEvent.NOBUTTON) {
					endPan();
				}
				return true;
			}
			return SwingUtilities.isMiddleMouseButton(e);
		case MouseEvent.MOUSE_CLICKED:
			if (swallowNextClick || SwingUtilities.isMiddleMouseButton(e)) {
				swallowNextClick = false;
				return true;
			}
			return false;
		default:
			return false;
		}
	}

	/**
	 * @param e a mouse press
	 * @return true if it starts a pan: the middle button, or the left button with Space held
	 */
	boolean isPanTrigger(MouseEvent e) {
		return SwingUtilities.isMiddleMouseButton(e) || (spaceDown && SwingUtilities.isLeftMouseButton(e));
	}

	private void startPan(MouseEvent e) {
		JViewport viewport = canvas.getScrollViewport();
		panning = true;
		spacePanned = true;
		swallowNextClick = false;
		panButton = e.getButton();
		panStartScreen = e.getLocationOnScreen();
		panStartView = viewport == null ? new Point() : viewport.getViewPosition();
		showCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
	}

	private void dragPan(MouseEvent e) {
		JViewport viewport = canvas.getScrollViewport();
		if (viewport == null) {
			return;
		}
		Point now = e.getLocationOnScreen();
		Point wanted = new Point(panStartView.x - (now.x - panStartScreen.x), panStartView.y - (now.y - panStartScreen.y));
		canvas.navigate(() -> viewport.setViewPosition(
				CanvasZoom.clampViewPosition(wanted, viewport.getViewSize(), viewport.getExtentSize())));
	}

	private void endPan() {
		panning = false;
		panButton = MouseEvent.NOBUTTON;
		swallowNextClick = true;
		if (spaceDown) {
			showCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		} else {
			restoreCursor();
		}
	}

	/**
	 * Watches Space: held while the pointer is over the canvas (and no text field has the
	 * focus), it turns left drags into pans. The key is consumed then, so it does not also
	 * press a focused button.
	 */
	public boolean dispatchKeyEvent(KeyEvent e) {
		if (e.getKeyCode() != KeyEvent.VK_SPACE && !(e.getID() == KeyEvent.KEY_TYPED && e.getKeyChar() == ' ')) {
			return false;
		}
		switch (e.getID()) {
		case KeyEvent.KEY_PRESSED:
			if (spaceDown) {
				return true; // auto-repeat
			}
			if (acceptsSpace(e.getComponent())) {
				spaceDown = true;
				spacePanned = panning;
				if (!panning) {
					showCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				}
				return true;
			}
			return false;
		case KeyEvent.KEY_RELEASED:
			if (spaceDown) {
				spaceDown = false;
				if (!panning) {
					restoreCursor();
				}
				if (!spacePanned && canvas.isFocusOwner()) {
					canvas.spaceTapped();
				}
				return true;
			}
			return false;
		case KeyEvent.KEY_TYPED:
			return spaceDown;
		default:
			return false;
		}
	}

	/**
	 * @param focusOwner the component the Space key goes to
	 * @return true if Space should mean "pan" for this canvas: it is showing in the focused
	 *         window, the pointer is over it, and the key is not typing into a text field
	 */
	private boolean acceptsSpace(Component focusOwner) {
		if (!canvas.isShowing() || focusOwner instanceof JTextComponent) {
			return false;
		}
		Window canvasWindow = SwingUtilities.getWindowAncestor(canvas);
		if (focusOwner != null && canvasWindow != null && SwingUtilities.getWindowAncestor(focusOwner) != canvasWindow
				&& focusOwner != canvasWindow) {
			return false;
		}
		try {
			return canvas.getMousePosition(true) != null;
		} catch (java.awt.HeadlessException ex) {
			return false;
		}
	}

	private void showCursor(Cursor cursor) {
		if (!cursorSaved) {
			savedCursor = canvas.isCursorSet() ? canvas.getCursor() : null;
			cursorSaved = true;
		}
		canvas.setCursor(cursor);
	}

	private void restoreCursor() {
		if (cursorSaved) {
			canvas.setCursor(savedCursor);
		}
		savedCursor = null;
		cursorSaved = false;
	}
}
