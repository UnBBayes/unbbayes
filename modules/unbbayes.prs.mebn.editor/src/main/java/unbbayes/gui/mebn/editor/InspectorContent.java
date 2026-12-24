package unbbayes.gui.mebn.editor;

import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

/** What the inspector shows about the selected element for now: its name. Each kind gets its own panel in a later piece. */
class InspectorContent extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JLabel caption;
	private final JTextArea name;
	private final JTextArea hint;

	/**
	 * @param caption what the text is, such as "Name"; null for none
	 * @param name    the text itself; it wraps, so all of it can be read
	 * @param hint    a line below it
	 */
	InspectorContent(String caption, String name, String hint) {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		this.caption = new JLabel(caption);
		this.caption.setVisible(caption != null);
		this.name = Look.wrapped(name);
		this.name.setName("inspectorName");
		this.hint = Look.wrapped(hint);
		for (JComponent part : new JComponent[] {this.caption, this.name, this.hint}) {
			part.setAlignmentX(LEFT_ALIGNMENT);
		}
		add(this.caption);
		add(Box.createVerticalStrut(UIScale.scale(4)));
		add(this.name);
		add(Box.createVerticalStrut(UIScale.scale(16)));
		add(this.hint);
		applyTheme();
	}

	/** Shows another name, because the element was renamed. */
	void setShownName(String shown) {
		if (!shown.equals(name.getText())) {
			name.setText(shown);
		}
	}

	/** Puts a plug-in's panel in the place of the hint: under the name, above the buttons. */
	void setPanel(JComponent panel) {
		hint.setVisible(false);
		Pause.stays(panel); // it hears of the pause, and knows what it can still show
		panel.setAlignmentX(LEFT_ALIGNMENT);
		add(panel, getComponentZOrder(hint));
	}

	/** Puts a button at the bottom. */
	void addButton(JButton button) {
		button.setAlignmentX(LEFT_ALIGNMENT);
		add(Box.createVerticalStrut(UIScale.scale(16)));
		add(button);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (hint != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		setBorder(BorderFactory.createEmptyBorder());
		Look.theme(caption, Font.PLAIN, -1, true);
		Look.theme(name, Font.PLAIN, 0, false);
		Look.theme(hint, Font.PLAIN, -1, true);
	}
}
