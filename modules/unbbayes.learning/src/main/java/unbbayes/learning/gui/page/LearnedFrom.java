package unbbayes.learning.gui.page;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.event.ActionListener;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.text.MessageFormat;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.Action;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.PanelSection;
import unbbayes.learning.api.LearningRequest;
import unbbayes.prs.Node;

/**
 * <i>Learned from</i>, in the right panel of a network that was just learned: the file, the number of rows and the
 * method, with <i>Learn again…</i> (#3137). It is the tab's and isn't saved with the network.
 */
public class LearnedFrom implements PanelSection {

	private final String title;
	private final JPanel content = new JPanel(new GridLayout(0, 1, 0, UIScale.scale(4)));
	private Action again;
	private final JButton save = new JButton();

	/**
	 * @param words      the page's words
	 * @param file       the data file's name
	 * @param request    what was learned from
	 * @param learnAgain goes back to the steps
	 */
	public LearnedFrom(ResourceBundle words, String file, LearningRequest request, Runnable learnAgain) {
		title = words.getString("learnedFrom");
		content.setName("learnedFrom");
		content.setOpaque(false);
		add(file);
		add(new MessageFormat(words.getString("learnedFromRows"), words.getLocale())
				.format(new Object[] { request.getData().getCaseCount() }));
		add(words.getString("method." + request.getMethod().name()));
		again = new AbstractAction(words.getString("learnAgain")) {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				learnAgain.run();
			}
		};
	}

	private void add(String text) {
		JLabel line = new JLabel();
		line.putClientProperty("html.disable", Boolean.TRUE); // a file's name is only text
		line.setText(text);
		line.setToolTipText(text.startsWith("<") ? null : text); // cut where the panel is narrow
		content.add(line);
	}

	/**
	 * Puts <i>Save the settings…</i> under the choices.
	 *
	 * @param label the link's text
	 * @param write asks where, and writes the file
	 */
	public void onSave(String label, Runnable write) {
		save.setName("saveSettings");
		save.setText(label);
		save.putClientProperty("JButton.buttonType", "borderless");
		save.setBorder(BorderFactory.createEmptyBorder());
		save.setContentAreaFilled(false);
		save.setHorizontalAlignment(SwingConstants.LEADING);
		save.setForeground(UIManager.getColor("Component.linkColor"));
		save.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		save.addActionListener(e -> write.run());
		content.add(save);
	}

	/** The tab that knows the choices is closed, so they can't be saved any more. */
	public void settingsGone() {
		for (ActionListener listener : save.getActionListeners()) {
			save.removeActionListener(listener); // it holds the data
		}
		content.remove(save);
		content.revalidate();
		content.repaint();
	}

	/** The choices that led to this network are gone, so there is nothing to go back to. */
	public void linkGone() {
		again = null;
	}

	@Override
	public String getTitle() {
		return title;
	}

	@Override
	public Component getContent(Node node) {
		return content;
	}

	@Override
	public Action getHeadingAction(Node node) {
		return again;
	}
}
