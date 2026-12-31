package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

/** The panel on the right shows the control that the keyboard is on (#4968). */
public class SidePanelFocusTest {

	private final JButton[] buttons = new JButton[30];
	private JScrollPane tall;
	private JTextArea text;
	private JList<String> list;
	private JFrame frame;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			JPanel content = new JPanel();
			content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
			for (int i = 0; i < buttons.length; i++) {
				buttons[i] = new JButton("Button " + i);
				content.add(buttons[i]);
			}
			text = new JTextArea(5, 10);
			tall = new JScrollPane(text);
			tall.setPreferredSize(new Dimension(150, 600));
			content.add(tall);
			list = new JList<>(new String[] {"a", "b", "c", "d", "e", "f", "g", "h", "i", "j"});
			content.add(list);
			SidePanel panel = new SidePanel();
			panel.setContent(content);
			frame = new JFrame();
			frame.add(panel);
			frame.setSize(250, 300);
			frame.setVisible(true);
		});
		settle();
	}

	@After
	public void tearDown() throws Exception {
		if (frame != null) {
			SwingUtilities.invokeAndWait(frame::dispose);
		}
	}

	@Test
	public void aFocusedControlIsScrolledIntoViewAndOneInViewStaysStill() throws Exception {
		focus(buttons[25], FocusEvent.Cause.TRAVERSAL_FORWARD);
		int at = position();
		assertTrue("all of it is seen: " + seen(buttons[25]), seen(buttons[25]).height == buttons[25].getHeight());
		focus(buttons[24], FocusEvent.Cause.TRAVERSAL_BACKWARD);
		assertEquals("in view already", at, position());
		focus(buttons[0], FocusEvent.Cause.UNKNOWN);
		assertEquals(buttons[0].getHeight(), seen(buttons[0]).height);
	}

	@Test
	public void theMouseDoesNotMoveWhatItPresses() throws Exception {
		focus(buttons[25], FocusEvent.Cause.MOUSE_EVENT);
		assertEquals(0, position());
	}

	/** A list asks for the focus on the press, without saying that the mouse did: a move then would change what is clicked. */
	@Test
	public void aClickOnARowOfAPartlyHiddenListClicksThatRow() throws Exception {
		List<Integer> clicked = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				clicked.add(list.locationToIndex(e.getPoint()));
			}
		}));
		// only the first rows of the list are seen
		SwingUtilities.invokeAndWait(() -> list.scrollRectToVisible(list.getCellBounds(0, 1)));
		settle();
		int at = position();
		Rectangle row = list.getCellBounds(1, 1);
		for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
			SwingUtilities.invokeAndWait(() -> list.dispatchEvent(new MouseEvent(list, id, System.currentTimeMillis(),
					0, row.x + 5, row.y + row.height / 2, 1, false, MouseEvent.BUTTON1)));
			settle();
		}
		assertEquals("the press gave it the focus", list, owner());
		assertEquals(at, position());
		assertEquals(Collections.singletonList(1), clicked);
	}

	@Test
	public void aBoxTallerThanThePanelShowsItsTop() throws Exception {
		focus(text, FocusEvent.Cause.TRAVERSAL_FORWARD);
		assertEquals(position(), SwingUtilities.convertPoint(tall.getParent(), tall.getLocation(), view().getView()).y);
	}

	private void focus(JComponent component, FocusEvent.Cause cause) throws Exception {
		SwingUtilities.invokeAndWait(() -> component.requestFocusInWindow(cause));
		settle();
		SwingUtilities.invokeAndWait(() -> assertEquals(component,
				KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()));
	}

	private Object owner() {
		return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
	}

	private JViewport view() {
		return (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, buttons[0]);
	}

	private int position() {
		return view().getViewPosition().y;
	}

	private Rectangle seen(JComponent component) {
		return component.getVisibleRect();
	}

	private static void settle() throws Exception {
		for (int i = 0; i < 5; i++) {
			Thread.sleep(40);
			SwingUtilities.invokeAndWait(() -> { });
		}
	}
}
