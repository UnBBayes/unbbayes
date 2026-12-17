package unbbayes.gui.umpst;

import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

import org.junit.Test;

/**
 * The fields of the UMP-ST edition forms stay readable when the form is narrower than their preferred width
 * (#524): they used to collapse to their minimum size, a few pixels.
 */
public class MainPropertiesEditionPaneTest {

	/** The width of the form's pane in the goal editor at the tutorial's window size (#506). */
	private static final int NARROW = 350;

	/** Every field (the description and comments boxes, author and date) is at least 150 pixels wide. */
	@Test
	public void fieldsKeepAUsableWidthInANarrowForm() {
		JPanel panel = new MainPropertiesEditionPane(new JButton("Return"), new JButton("Save"), "Goal",
				"Goals Details", null, null, false).getForm(); // the form inside the titled wrapper (#2364)
		panel.setSize(NARROW, 400);
		panel.doLayout();
		List<Component> fields = new ArrayList<Component>();
		for (Component c : panel.getComponents()) {
			if (c instanceof JScrollPane || c instanceof JTextField) {
				fields.add(c);
			}
		}
		assertTrue("four fields, found " + fields.size(), fields.size() == 4);
		for (Component field : fields) {
			assertTrue(name(field) + " is " + field.getWidth() + " pixels wide in a " + NARROW + "-pixel form",
					field.getWidth() >= 150);
		}
	}

	/** A short name for assertion messages. */
	private static String name(Component c) {
		Component inner = c instanceof JScrollPane ? ((JScrollPane) c).getViewport().getView() : c;
		return inner.getClass().getSimpleName();
	}
}
