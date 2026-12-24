package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.ViewSwitch;

/**
 * The editor's top row: which view shows, at the left, and what works on the whole model, at the right. What later pieces
 * of the editor bring is off, and its tooltip says so. In a narrow window <b>List</b> and <b>Details</b> stand around the
 * views and open what no longer fits beside the canvas.
 */
class Header extends JPanel {

	private static final long serialVersionUID = 1L;

	private final Words words;
	/** Opens and closes the side bar; it shows only while the window is too narrow for the side bar. */
	final JToggleButton list;
	final ViewSwitch views;
	/** Opens and closes the inspector; it shows only while the window is too narrow for the inspector. */
	final JToggleButton details;
	private final Component afterList = Box.createHorizontalStrut(UIScale.scale(8));
	private final Component beforeDetails = Box.createHorizontalStrut(UIScale.scale(8));
	final JButton knowledgeBase;
	final JButton more;
	final JButton ask;

	Header(Words words) {
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS)); // it centres them in the row's height
		this.words = words;
		setName("editorHeader");
		views = new ViewSwitch(words.get("view"), words.get("viewModel"), words.get("viewMap"), words.get("viewBeliefs"));
		views.setNameAt(0, "viewModel");
		views.setNameAt(1, "viewMap");
		views.setNameAt(2, "viewBeliefs");
		views.setEnabledAt(2, false, words.get("beliefsLater"));
		knowledgeBase = Look.button("knowledgeBase", words.get("knowledgeBaseEmpty"), words.get("knowledgeBaseLater"));
		knowledgeBase.putClientProperty("html.disable", Boolean.TRUE); // a plug-in may write a file's name in it
		more = Look.button("more", words.get("more"), null);
		more.setToolTipText(words.get("moreHint"));
		Look.opensMenu(more);
		ask = Look.button("ask", words.get("ask"), words.get("askLater"));
		Look.primary(ask);
		list = opens("list");
		details = opens("details");
		add(list);
		add(afterList);
		add(views);
		add(beforeDetails);
		add(details);
		showList(false, false);
		showDetails(false, false);
		add(Box.createHorizontalGlue());
		for (JButton button : new JButton[] {knowledgeBase, more, ask}) {
			add(Box.createHorizontalStrut(UIScale.scale(8)));
			add(button);
		}
		applyTheme();
	}

	private JToggleButton opens(String key) {
		JToggleButton button = new JToggleButton(words.get(key));
		button.setName(key);
		button.setToolTipText(words.get(key + "Hint"));
		return button;
	}

	/** @param shown whether the side bar needs the button; @param open whether the side bar is over the canvas now */
	void showList(boolean shown, boolean open) {
		list.setVisible(shown);
		afterList.setVisible(shown);
		list.setSelected(open);
	}

	/** @param shown whether the inspector needs the button; @param open whether the inspector is over the canvas now */
	void showDetails(boolean shown, boolean open) {
		details.setVisible(shown);
		beforeDetails.setVisible(shown);
		details.setSelected(open);
	}

	/**
	 * Puts a plug-in's words on the <i>Knowledge base</i> button and turns it on. {@link #setObservations} puts the editor's own back.
	 */
	void setKnowledgeBase(String title) {
		knowledgeBase.setText(title);
		knowledgeBase.getAccessibleContext().setAccessibleName(title);
		knowledgeBase.setToolTipText(null);
		Look.opensMenu(knowledgeBase);
		knowledgeBase.setEnabled(true);
	}

	/** Says how many observations the model has. */
	void setObservations(int observations) {
		knowledgeBase.setEnabled(false); // until its menu is there (#2879)
		knowledgeBase.setIcon(null);
		knowledgeBase.setToolTipText(words.get("knowledgeBaseLater"));
		knowledgeBase.setText(observations == 0 ? words.get("knowledgeBaseEmpty")
				: words.count("knowledgeBase", observations));
		knowledgeBase.getAccessibleContext().setAccessibleName(observations == 0 ? words.get("knowledgeBaseLongEmpty")
				: words.count("knowledgeBaseLong", observations));
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (ask != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		// when the row is too short, these words are cut, and not the main button after them
		knowledgeBase.setMinimumSize(new Dimension(UIScale.scale(48), knowledgeBase.getPreferredSize().height));
		setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 0, UIScale.scale(1), 0, palette.divider()),
				BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(12), UIScale.scale(8),
						UIScale.scale(12))));
	}
}
