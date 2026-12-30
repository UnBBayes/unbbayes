package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.event.HierarchyEvent;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;

/** The place of a {@link PanelSection} in a right panel: the heading, with its link, and the plug-in's component. Empty without one. */
class PanelSectionBox extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JLabel heading = new JLabel();
	/** What is wanted here, and what was asked for last: they differ while the panel is out of sight. */
	private transient PanelSection section, askedSection;
	private transient Node node, askedNode;
	private transient Component content;

	PanelSectionBox() {
		super(new BorderLayout(0, UIScale.scale(6)));
		setName("panelSection");
		setOpaque(false);
		setVisible(false);
		applyTheme();
		addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
				ask();
			}
		});
	}

	/**
	 * Shows what the section has for a node. The plug-in is asked only when the section or the node is another one, so that
	 * what a person typed or focused in the component stays while the same node is selected.
	 *
	 * @param now the section; null for none
	 * @param about the selected node; null for the network
	 * @param several true if several nodes are selected: then nothing is shown
	 */
	void show(PanelSection now, Node about, boolean several) {
		section = several ? null : now;
		node = about;
		ask();
	}

	/**
	 * Asks the plug-in, if the section or the node is another one, or if the component isn't here any more: <i>Model</i> and
	 * <i>Beliefs</i> have a box each, a plug-in may return the same component to both, and a component is in one place only.
	 * For the same reason a panel that is out of sight doesn't ask; it does when it is shown.
	 */
	private void ask() {
		Container place = getParent();
		if (section != null && place != null && !place.isShowing()) {
			return;
		}
		if (section == askedSection && node == askedNode && (content == null || content.getParent() == this)) { // by identity
			return;
		}
		askedSection = section;
		askedNode = node;
		removeAll();
		content = section == null ? null : section.getContent(node);
		if (content != null) {
			heading.setText(section.getTitle());
			JPanel line = new JPanel(new BorderLayout());
			line.setOpaque(false);
			line.add(heading, BorderLayout.LINE_START);
			Action action = section.getHeadingAction(node);
			if (action != null) {
				JButton link = NodeValueList.link("");
				link.setName("panelSectionLink");
				link.setAction(action);
				line.add(link, BorderLayout.LINE_END);
			}
			add(line, BorderLayout.NORTH);
			add(content, BorderLayout.CENTER);
			getAccessibleContext().setAccessibleName(section.getTitle());
		}
		setVisible(content != null);
		revalidate();
		repaint();
	}

	/** Forgets what is shown, so that the next {@link #show} asks the plug-in again. */
	void forget() {
		show(null, null, false);
		askedSection = null; // also if nothing was shown
		askedNode = null;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (heading != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		heading.setFont(PartButton.font(Font.BOLD, 13f));
		heading.setForeground(palette.text());
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(18), 0, 0, 0)); // as far as the panel's own sections are apart
	}
}
