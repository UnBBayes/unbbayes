package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

import com.formdev.flatlaf.ui.FlatLineBorder;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.SvgIcons;

/** What a plug-in says above the canvas (#2217): the first sentence in bold, the rest after it, and <i>Dismiss</i>. */
class Note extends JPanel {

	private static final long serialVersionUID = 1L;

	final JTextPane text = new JTextPane();
	final JButton dismiss;

	/** @param gone takes the note out of the editor */
	Note(Words words, String lead, String more, Runnable gone) {
		super(new BorderLayout(UIScale.scale(8), 0));
		setName("note");
		setOpaque(false);
		text.setName("noteText");
		text.setText(more == null || more.isEmpty() ? lead : lead + " " + more);
		SimpleAttributeSet bold = new SimpleAttributeSet();
		StyleConstants.setBold(bold, true);
		text.getStyledDocument().setCharacterAttributes(0, lead.length(), bold, false);
		text.setEditable(false);
		text.setFocusable(false);
		text.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE); // the theme's font and colour
		JLabel icon = new JLabel(SvgIcons.tinted(SvgIcons.LUCIDE_DIR + "triangle-alert.svg", 16, () -> CanvasPalette.current().warning()));
		icon.setVerticalAlignment(SwingConstants.TOP);
		icon.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(7), 0, 0, 0)); // beside the text's first line
		add(icon, BorderLayout.WEST);
		add(text, BorderLayout.CENTER);
		// how high the text is depends on its width, which is only known after the first layout
		text.addComponentListener(new ComponentAdapter() {
			private int width = -1;

			@Override
			public void componentResized(ComponentEvent e) {
				if (width != text.getWidth()) {
					width = text.getWidth();
					text.revalidate();
				}
			}
		});
		dismiss = Pause.stays(Look.button("dismissNote", words.get("dismiss"), null));
		dismiss.getAccessibleContext().setAccessibleDescription(text.getText());
		dismiss.addActionListener(e -> gone.run());
		JPanel right = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
		right.setOpaque(false);
		right.add(dismiss);
		add(right, BorderLayout.EAST);
		applyTheme();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (dismiss != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		int side = UIScale.scale(12);
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), side, UIScale.scale(4), side));
		text.setBackground(palette.warningFill());
		text.setBorder(new FlatLineBorder(new Insets(6, 10, 6, 10), palette.warning(), 1, 8));
		text.setFont(UIManager.getFont("Label.font"));
		text.setForeground(palette.text());
	}
}
