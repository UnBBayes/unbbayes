package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import unbbayes.draw.CanvasZoom;
import unbbayes.draw.UCanvas;

/**
 * The zoom level of a network canvas, e.g. "100%", shown at the right of the window's
 * status bar (issue #59). Clicking it goes back to 100%.
 */
public class ZoomIndicator extends JButton implements PropertyChangeListener {

	private static final long serialVersionUID = 1L;

	/** Resource key of the tooltip. */
	public static final String TOOLTIP_KEY = "zoomIndicatorToolTip";

	private final UCanvas canvas;

	/**
	 * @param canvas   the canvas whose zoom is shown and reset
	 * @param resource the GUI resources ({@code unbbayes.gui.resources.GuiResources})
	 */
	public ZoomIndicator(UCanvas canvas, ResourceBundle resource) {
		this.canvas = canvas;
		putClientProperty("JButton.buttonType", "toolBarButton"); // FlatLaf: flat, highlighted on hover
		setFocusable(false); // ⌘0 does the same from the keyboard
		setBorder(BorderFactory.createEmptyBorder(1, 8, 1, 8));
		setContentAreaFilled(false);
		setRolloverEnabled(true);
		setHorizontalAlignment(SwingConstants.RIGHT);
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		setToolTipText(resource.getString(TOOLTIP_KEY));
		setFont(getFont().deriveFont(Font.PLAIN));
		addActionListener(e -> canvas.resetZoom());
		canvas.addPropertyChangeListener(UCanvas.ZOOM_PROPERTY, this);
		refresh();
	}

	/** Shows the canvas's current zoom. */
	public void propertyChange(PropertyChangeEvent evt) {
		refresh();
	}

	private void refresh() {
		setText(CanvasZoom.format(canvas.getZoom()));
	}

	/** Wide enough for "400%", so the status bar does not shift while zooming. */
	@Override
	public Dimension getPreferredSize() {
		Dimension size = super.getPreferredSize();
		if (getFont() != null) {
			int widest = getFontMetrics(getFont()).stringWidth(CanvasZoom.format(CanvasZoom.MAX_ZOOM));
			size.width = Math.max(size.width, widest + getInsets().left + getInsets().right);
		}
		return size;
	}

	/**
	 * Lays a window's status bar out with the status text on the left and a zoom
	 * indicator for {@code canvas} on the right.
	 *
	 * @param bottomPanel the status bar panel; its layout is replaced
	 * @param status      the status text
	 * @param canvas      the network canvas of the window
	 * @param resource    the GUI resources
	 * @return the indicator added
	 */
	public static ZoomIndicator addToStatusBar(JPanel bottomPanel, JLabel status, UCanvas canvas,
			ResourceBundle resource) {
		ZoomIndicator indicator = new ZoomIndicator(canvas, resource);
		bottomPanel.setLayout(new BorderLayout());
		bottomPanel.setBorder(BorderFactory.createEmptyBorder(1, 5, 1, 0));
		bottomPanel.add(status, BorderLayout.CENTER);
		bottomPanel.add(indicator, BorderLayout.EAST);
		return indicator;
	}
}
