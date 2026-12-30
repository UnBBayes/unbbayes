package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;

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
	private transient PanelSection section;
	private transient Node node;

	PanelSectionBox() {
		super(new BorderLayout(0, UIScale.scale(6)));
		setName("panelSection");
		setOpaque(false);
		setVisible(false);
		applyTheme();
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
		PanelSection wanted = several ? null : now;
		if (wanted == section && about == node) { // by identity: two nodes with the same name are equal
			return;
		}
		section = wanted;
		node = about;
		removeAll();
		Component content = wanted == null ? null : wanted.getContent(about);
		if (content != null) {
			heading.setText(wanted.getTitle());
			JPanel line = new JPanel(new BorderLayout());
			line.setOpaque(false);
			line.add(heading, BorderLayout.LINE_START);
			Action action = wanted.getHeadingAction(about);
			if (action != null) {
				JButton link = NodeValueList.link("");
				link.setName("panelSectionLink");
				link.setAction(action);
				line.add(link, BorderLayout.LINE_END);
			}
			add(line, BorderLayout.NORTH);
			add(content, BorderLayout.CENTER);
			getAccessibleContext().setAccessibleName(wanted.getTitle());
		}
		setVisible(content != null);
		revalidate();
		repaint();
	}

	/** Forgets what is shown, so that the next {@link #show} asks the plug-in again. */
	void forget() {
		show(null, null, false);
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
