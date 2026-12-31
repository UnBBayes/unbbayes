package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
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
