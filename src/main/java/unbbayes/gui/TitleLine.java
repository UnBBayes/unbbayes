package unbbayes.gui;

import java.awt.Dimension;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * Says what the canvas shows (Core 5.0, #2981): the path to it, its name, and a summary of one line. It has no
 * background of its own, so it can stand on the canvas. A text that doesn't fit is cut, and its tooltip gives it whole.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class TitleLine extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What stands after the path. */
	private static final String STEP = "  \u203a";

	private final JLabel path = new CutLabel();
	private final JLabel name = new CutLabel();
	private final JLabel summary = new CutLabel();

	/** An empty title. */
	public TitleLine() {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		add(path);
		add(name);
		add(summary);
		setTitle(null, null, null);
		applyTheme();
	}

	/**
	 * Changes what it says.
	 *
	 * @param path    where it is, such as the model's name; null for none, which takes its line away
	 * @param name    its name
	 * @param summary what it has, in one line; null for none, which takes its line away
	 */
	public void setTitle(String path, String name, String summary) {
		show(this.path, path, STEP);
		show(this.name, name == null ? "" : name, "");
		show(this.summary, summary, "");
	}

	private static void show(JLabel label, String text, String after) {
		boolean any = text != null && !text.isEmpty();
		label.setText(any ? text + after : " ");
		label.getAccessibleContext().setAccessibleName(any ? text : "");
		label.setVisible(text != null);
	}

	/** @return the name it shows; empty if there is none */
	public String getTitle() {
		return name.getText().trim();
	}

	/** It takes any width it is given, so that a long name is cut and not the window's. */
	@Override
	public Dimension getMinimumSize() {
		return new Dimension(0, super.getMinimumSize().height);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (summary != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		path.setFont(PartButton.font(Font.PLAIN, 12f));
		path.setForeground(palette.mutedText());
		name.setFont(PartButton.font(Font.BOLD, 18f));
		name.setForeground(palette.text());
		summary.setFont(PartButton.font(Font.PLAIN, 12f));
		summary.setForeground(palette.mutedText());
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(14), UIScale.scale(20), UIScale.scale(8),
				UIScale.scale(20)));
	}
}
