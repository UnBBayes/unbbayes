package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** A line of text at the top of an empty tab, such as one that a later piece fills. */
class Later extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JTextArea text;

	Later(String words) {
		super(new BorderLayout());
		text = Look.wrapped(words);
		add(text, BorderLayout.NORTH);
		applyTheme();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (text != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		setBackground(CanvasPalette.current().nodeFill());
		int margin = UIScale.scale(12);
		setBorder(BorderFactory.createEmptyBorder(margin, margin, margin, margin));
		Look.theme(text, Font.PLAIN, 0, true);
	}
}
