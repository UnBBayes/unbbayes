package unbbayes.gui;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.event.MouseEvent;

import javax.swing.JLabel;
import javax.swing.JToolTip;

/** A label that gives way to what is on its right, and whose tooltip is its text when that is cut. */
class CutLabel extends JLabel {

	private static final long serialVersionUID = 1L;

	CutLabel() {
		super(" ");
		putClientProperty("html.disable", true);
		setToolTipText(""); // registers it for tooltips; the text is decided when one is asked for
	}

	@Override
	public Dimension getMinimumSize() {
		return new Dimension(0, super.getMinimumSize().height);
	}

	/** A tooltip that shows the text as it is, like the label. */
	@Override
	public JToolTip createToolTip() {
		JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", true);
		return tip;
	}

	@Override
	public String getToolTipText(MouseEvent event) {
		FontMetrics metrics = getFontMetrics(getFont());
		return metrics.stringWidth(getText()) > getWidth() - getInsets().right ? getText() : null;
	}
}
