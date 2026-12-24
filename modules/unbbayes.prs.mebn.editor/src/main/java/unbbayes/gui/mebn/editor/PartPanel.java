package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.PartKeys;
import unbbayes.prs.Node;

/**
 * What the inspector shows about the MFrag or the node that is selected on the canvas (#2878). It stays while the same element is
 * selected, and {@link #refresh} reads the model again, so that what is being typed isn't lost.
 */
abstract class PartPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	final Words words;
	private final transient Object element;

	PartPanel(Object element, Words words) {
		this.element = element;
		this.words = words;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
	}

	/** @return the MFrag or the node */
	Object getElement() {
		return element;
	}

	/** @return the key of the inspector's title */
	String getTitleKey() {
		return Part.of(element).key;
	}

	/** Reads the model again. */
	abstract void refresh();

	/** @return which one it is of the controls here that have its name */
	int placeOf(Component control) {
		return Math.max(0, named(control.getName()).indexOf(control));
	}

	/**
	 * What {@link #focusOn} asked the focus for, until it comes. An edit can bring two refreshes, and the second one makes the control
	 * again before the focus is there. A window without the focus refuses, and then nothing waits.
	 */
	private Component awaited;

	/** @return the control that has the focus or is about to get it; null if that isn't one of this page */
	Component focused() {
		Component focus = awaited != null ? awaited : KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		return focus != null && focus.getName() != null && SwingUtilities.isDescendingFrom(focus, this) ? focus : null;
	}

	private void await(Component control) {
		awaited = control.requestFocusInWindow() ? control : null;
		control.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				control.removeFocusListener(this);
				if (awaited == control) {
					awaited = null;
				}
			}
		});
	}

	/** Gives the focus to a control by its name and place; to the last one with the name if there are fewer, or to the first control. */
	void focusOn(String name, int at) {
		List<Component> found = named(name);
		Component control = found.isEmpty() ? null : found.get(Math.min(Math.max(at, 0), found.size() - 1));
		if (control == null || !control.isEnabled() || !control.isVisible()) {
			control = PartKeys.firstControl(this);
		}
		if (control != null) {
			await(control);
		}
	}

	private List<Component> named(String name) {
		List<Component> found = new ArrayList<Component>();
		addNamed(this, name, found);
		return found;
	}

	private static void addNamed(Container in, String name, List<Component> found) {
		for (Component one : in.getComponents()) {
			if (name.equals(one.getName())) {
				found.add(one);
			}
			if (one instanceof Container) {
				addNamed((Container) one, name, found);
			}
		}
	}

	/** Puts a part below the others. */
	final void add(int above, JComponent part) {
		addTo(this, above, part);
	}

	static void addTo(JPanel column, int above, JComponent part) {
		if (above > 0) {
			column.add(javax.swing.Box.createVerticalStrut(UIScale.scale(above)));
		}
		part.setAlignmentX(LEFT_ALIGNMENT);
		column.add(part);
	}

	static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		return column;
	}

	/** A title in bold, with something at the right edge; null for nothing. */
	static JPanel title(String text, JComponent right) {
		JPanel line = line();
		line.add(new Text(text, Font.BOLD, 0, false), BorderLayout.CENTER);
		if (right != null) {
			line.add(right, BorderLayout.EAST);
		}
		return line;
	}

	/** A row that is as high as what is in it. */
	static JPanel line() {
		JPanel line = new JPanel(new BorderLayout(UIScale.scale(6), 0)) {

			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		line.setOpaque(false);
		return line;
	}

	/** The way back from a page to the node, with the node's name. */
	JButton back(Runnable action) {
		String node = Part.label((Node) element, words);
		JButton back = Look.link("back", "\u2039 " + node);
		back.getAccessibleContext().setAccessibleName(words.get("backTo", node));
		back.addActionListener(e -> action.run());
		return back;
	}

	/** A frame with round corners around a row of a list; the one that is open has the canvas' colour inside. */
	static class Box extends JPanel {

		private static final long serialVersionUID = 1L;

		private final boolean open;

		Box(boolean open) {
			super(new BorderLayout(UIScale.scale(6), UIScale.scale(2)));
			this.open = open;
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), UIScale.scale(9), UIScale.scale(open ? 8 : 3), UIScale.scale(9)));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			CanvasPalette palette = CanvasPalette.current();
			double corner = UIScale.scale(12f);
			RoundRectangle2D frame = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, corner, corner);
			if (open) {
				g.setColor(palette.canvas());
				g.fill(frame);
			}
			g.setColor(palette.divider());
			g.draw(frame);
			g.dispose();
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/** A line of text that wraps, muted, and follows the theme. */
	static JTextArea note(String name, String text) {
		JTextArea note = new JTextArea(text) {

			private static final long serialVersionUID = 1L;

			@Override
			public void updateUI() {
				super.updateUI();
				setBorder(null);
				Look.theme(this, Font.PLAIN, -1, true);
			}
		};
		note.setLineWrap(true);
		note.setWrapStyleWord(true);
		note.setEditable(false);
		note.setFocusable(false);
		note.setOpaque(false);
		note.setName(name);
		return note;
	}

	/** A text on one line that follows the theme. A name in it is text, also when it begins with &lt;html>. */
	static class Text extends JLabel {

		private static final long serialVersionUID = 1L;

		private final int style;
		private final float bigger;
		private final boolean muted;
		private final boolean made;

		Text(String text, int style, float bigger, boolean muted) {
			putClientProperty("html.disable", Boolean.TRUE);
			setText(text);
			this.style = style;
			this.bigger = bigger;
			this.muted = muted;
			made = true;
			updateUI();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (made) { // false while JLabel's constructor calls this
				Look.theme(this, style, bigger, muted);
			}
		}
	}

	/** A list to choose one thing from. It tells only of a choice that the user made, and a long name doesn't make it wider. */
	static class Choice<T> extends JComboBox<T> {

		private static final long serialVersionUID = 1L;

		private boolean quiet;

		/**
		 * @param name   for tests
		 * @param spoken what a screen reader calls it
		 * @param text   says what a line shows; it is given null when nothing is chosen
		 */
		Choice(String name, String spoken, Function<T, String> text) {
			setName(name);
			getAccessibleContext().setAccessibleName(spoken);
			setRenderer(new DefaultListCellRenderer() {

				private static final long serialVersionUID = 1L;

				{
					putClientProperty("html.disable", Boolean.TRUE); // a name is text
				}

				@Override
				@SuppressWarnings("unchecked")
				public Component getListCellRendererComponent(JList<?> of, Object value, int index, boolean selected, boolean focus) {
					String shown = text.apply((T) value);
					return super.getListCellRendererComponent(of, shown.isEmpty() ? " " : shown, index, selected, focus);
				}
			});
		}

		/** @param action is run after the user chose another line */
		Choice<T> onChoice(Runnable action) {
			addActionListener(e -> {
				if (!quiet) {
					action.run();
				}
			});
			return this;
		}

		/** Shows other lines, and one of them, or none for null. */
		void show(List<? extends T> lines, T chosen) {
			quiet = true;
			DefaultComboBoxModel<T> model = new DefaultComboBoxModel<T>();
			lines.forEach(model::addElement);
			setModel(model);
			setSelectedItem(chosen);
			quiet = false;
		}

		/** @return what is chosen, or null */
		@SuppressWarnings("unchecked")
		T getChosen() {
			return (T) getSelectedItem();
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		@Override
		public Dimension getMinimumSize() {
			return new Dimension(UIScale.scale(60), super.getMinimumSize().height);
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			return new Dimension(Math.min(size.width, UIScale.scale(180)), size.height);
		}
	}
}
