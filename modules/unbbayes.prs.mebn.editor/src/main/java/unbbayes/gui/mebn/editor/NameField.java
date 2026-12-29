package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.util.function.Function;

import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * A field for a name in the inspector: Enter uses what was typed, and Esc puts the name back. When the name can't be used, the
 * field has a red outline and the reason is below it.
 */
class NameField extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JTextField field = new JTextField();
	private final JTextArea problem = Look.wrapped("");
	private final transient Function<String, String> use;
	private String shown = "";

	/**
	 * @param name           the field's name for tests
	 * @param accessibleName what a screen reader calls it
	 * @param use            uses a name, and answers null; or why it can't be used, in words
	 */
	NameField(String name, String accessibleName, Function<String, String> use) {
		super(new BorderLayout(0, UIScale.scale(4)));
		this.use = use;
		setOpaque(false);
		field.setName(name);
		field.getAccessibleContext().setAccessibleName(accessibleName);
		problem.setName(name + "Problem");
		problem.setVisible(false);
		add(field, BorderLayout.NORTH);
		add(problem, BorderLayout.CENTER);
		field.addActionListener(e -> commit());
		field.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "putBack");
		field.getActionMap().put("putBack", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			/** With nothing to put back, Esc is for the panel. */
			@Override
			public boolean isEnabled() {
				return isChanged();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				setShown(shown);
			}
		});
		applyTheme();
	}

	/** Also uses what was typed when the user goes elsewhere, as in a row of the tree. */
	NameField commitWhenLeft() {
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) {
					commit();
				}
			}
		});
		return this;
	}

	private boolean isChanged() {
		return !field.getText().equals(shown) || problem.isVisible();
	}

	/** Uses what was typed, if it is another name. */
	void commit() {
		String typed = field.getText().trim();
		say(typed.equals(shown) ? null : use.apply(typed));
	}

	/** Shows a name, in the place of what was typed. */
	final void setShown(String name) {
		shown = name;
		field.setText(name);
		say(null);
	}

	/** Shows the element's name again after the model was read, but keeps what is being typed. */
	void refresh(String name) {
		if (!name.equals(shown)) {
			setShown(name);
		}
	}

	private void say(String reason) {
		problem.setText(reason);
		problem.setVisible(reason != null);
		Color warning = CanvasPalette.current().warning();
		field.putClientProperty("JComponent.outline", reason == null ? null : new Color[] {warning, warning});
		field.getAccessibleContext().setAccessibleDescription(reason);
		revalidate();
		repaint();
	}

	JTextField getField() {
		return field;
	}

	@Override
	public Dimension getMaximumSize() {
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (problem != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		Look.theme(problem, Font.PLAIN, -1, false);
		problem.setForeground(CanvasPalette.current().warning());
	}
}
