package unbbayes.gui;

import java.awt.Dimension;
import java.awt.event.MouseEvent;

import javax.swing.JLabel;
import javax.swing.JToolTip;

/** A label that gives way to what is on its right, and whose tooltip is its text when that is cut, or an explanation of it. */
class CutLabel extends JLabel {

	private static final long serialVersionUID = 1L;

	/** What the tooltip says besides the text, or null */
	private String explanation;

	CutLabel() {
		super(" ");
		putClientProperty("html.disable", true);
		setToolTipText(""); // registers it for tooltips; the text is decided when one is asked for
	}

	@Override
	public Dimension getMinimumSize() {
		return new Dimension(0, super.getMinimumSize().height);
	}

	/** @param explanation what the tooltip says about the text; null for nothing */
	void setExplanation(String explanation) {
		this.explanation = explanation;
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
		String whole = getPreferredSize().width > getWidth() ? getText() : null; // counts an icon too
		return whole == null ? explanation : explanation == null ? whole : whole + ". " + explanation;
	}
}
