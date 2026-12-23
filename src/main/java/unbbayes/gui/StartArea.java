package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import unbbayes.gui.ExampleLibrary.Example;

/**
 * What the main window shows while no network is open (#2905): start a network, open one, or try an example with one click.
 * {@link MDIDesktopPane#setStartArea(JComponent)} keeps it in the middle, behind any window.
 */
class StartArea extends JPanel {

	private static final long serialVersionUID = 1L;

	/** How many examples it offers: the first ones of the app's own list. */
	static final int EXAMPLES = 3;

	private final transient ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	/**
	 * @param examples the app's own examples; without any, only the left half shows
	 * @param newNetwork starts a new Bayesian network
	 * @param open lets the user choose a file
	 * @param openExample opens an example
	 * @param allExamples shows File &gt; Open Example
	 */
	StartArea(List<Example> examples, Runnable newNetwork, Runnable open, Consumer<Example> openExample, Runnable allExamples) {
		super(new BorderLayout());
		JPanel left = column();
		left.add(heading("startHeading"));
		left.add(Box.createVerticalStrut(12));
		JButton create = button(resource.getString("startNewNetwork"), newNetwork);
		// the look of a default button, for the main choice; not made the real one, which would take Enter from every window
		create.putClientProperty("FlatLaf.style", "background:$Button.default.background;"
				+ "foreground:$Button.default.foreground;borderColor:$Button.default.borderColor");
		left.add(create);
		left.add(Box.createVerticalStrut(8));
		left.add(button(resource.getString("openItem"), open));
		add(left, BorderLayout.WEST);
		if (!examples.isEmpty()) {
			JPanel right = column();
			right.add(heading("startTryExample"));
			right.add(Box.createVerticalStrut(8));
			for (Example example : examples.subList(0, Math.min(EXAMPLES, examples.size()))) {
				right.add(link("<html><b>" + escape(example.getName()) + "</b><br>" + escape(example.getDescription()) + "</html>",
						example.getName() + ". " + example.getDescription(), () -> openExample.accept(example)));
			}
			right.add(Box.createVerticalStrut(4));
			String all = resource.getString("startAllExamples");
			JButton allLink = link(all, all, allExamples);
			allLink.putClientProperty("FlatLaf.style", "foreground:$Component.linkColor");
			right.add(allLink);
			add(right, BorderLayout.CENTER);
		}
	}

	/** The border follows the theme, which the user can change while this shows. */
	@Override
	public void updateUI() {
		super.updateUI();
		java.awt.Color line = UIManager.getColor("Component.borderColor");
		setBorder(BorderFactory.createLineBorder(line == null ? java.awt.Color.GRAY : line));
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
		return column;
	}

	private JLabel heading(String key) {
		return OpenExampleDialog.strong(new JLabel(resource.getString(key)));
	}

	private static JButton button(String text, Runnable action) {
		JButton button = new JButton(text);
		button.addActionListener(e -> action.run());
		button.setAlignmentX(Component.LEFT_ALIGNMENT);
		button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height));
		return button;
	}

	/** A button that looks like text until the pointer or the focus is on it. */
	private static JButton link(String text, String accessibleName, Runnable action) {
		JButton link = button(text, action);
		link.putClientProperty("JButton.buttonType", "toolBarButton");
		link.setHorizontalAlignment(SwingConstants.LEFT);
		link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		link.getAccessibleContext().setAccessibleName(accessibleName);
		return link;
	}

	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
