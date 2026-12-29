package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import com.formdev.flatlaf.util.UIScale;

/**
 * The line above today's view of a compiled network in the window of Core 5.0 (#2989), while an explanation is calculated:
 * 100% then marks states, and the numbers are no probabilities. It wraps and is never cut.
 */
final class ExplanationLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle words;
	private final JTextPane text = new JTextPane();

	ExplanationLine(Icon icon, ResourceBundle words) {
		super(new BorderLayout(UIScale.scale(8), 0));
		this.words = words;
		int side = UIScale.scale(10), above = UIScale.scale(4);
		setBorder(BorderFactory.createEmptyBorder(above, side, above, side));
		text.setName("explanationLine");
		text.setEditable(false);
		text.setFocusable(false);
		text.setOpaque(false);
		text.setBorder(null);
		JLabel mark = new JLabel(icon);
		mark.setVerticalAlignment(JLabel.TOP);
		add(mark, BorderLayout.WEST);
		add(text, BorderLayout.CENTER);
		text.addComponentListener(new ComponentAdapter() {
			private int width;

			@Override
			public void componentResized(ComponentEvent e) {
				if (width != text.getWidth()) { // the height follows from the width
					width = text.getWidth();
					revalidate();
				}
			}
		});
		setVisible(false);
	}

	/** @param least whether it is the least probable explanation that is calculated, and not the most probable */
	void explain(boolean least) {
		String key = least ? "explanationLeast" : "explanationMost";
		SimpleAttributeSet plain = new SimpleAttributeSet(), bold = new SimpleAttributeSet();
		StyleConstants.setBold(bold, true);
		text.setFont(UIManager.getFont("Label.font"));
		text.setForeground(UIManager.getColor("Label.foreground"));
		text.setText("");
		StyledDocument document = text.getStyledDocument();
		try {
			document.insertString(0, words.getString(key + "Name") + " ", bold);
			document.insertString(document.getLength(), words.getString(key + "Text"), plain);
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // the end of a document is always there
		}
	}
}
