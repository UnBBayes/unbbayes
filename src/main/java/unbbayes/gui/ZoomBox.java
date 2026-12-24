package unbbayes.gui;

import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UCanvas;

/**
 * <b>−</b>, <b>+</b> and <b>Fit</b> in a small box that stands on a canvas (MEBN editor 2.0, #2881; Core 5.0, #2989).
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class ZoomBox extends JPanel {

	private static final long serialVersionUID = 1L;

	/** @param canvas what it zooms */
	public ZoomBox(UCanvas canvas) {
		this(canvas, unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	public ZoomBox(UCanvas canvas, ResourceBundle resource) {
		super(new FlowLayout(FlowLayout.CENTER, 0, 0));
		setName("zoomBox");
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), UIScale.scale(4), UIScale.scale(3), UIScale.scale(4)));
		button("zoomOut", "\u2212", resource.getString("zoomBoxOut"), canvas::zoomOut);
		button("zoomIn", "+", resource.getString("zoomBoxIn"), canvas::zoomIn);
		button("zoomFit", resource.getString("zoomBoxFit"), resource.getString("zoomBoxFitHint"), canvas::zoomToFit);
	}

	private void button(String name, String word, String hint, Runnable action) {
		JButton button = new JButton(word);
		button.setName(name);
		button.setToolTipText(hint);
		button.getAccessibleContext().setAccessibleName(hint);
		button.putClientProperty("JButton.buttonType", "toolBarButton");
		button.setRequestFocusEnabled(false); // with the mouse, the focus stays on the canvas; Tab still gets here
		button.addActionListener(e -> action.run());
		add(button);
	}

	@Override
	protected void paintComponent(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		float arc = UIScale.scale(16f);
		RoundRectangle2D box = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
		g.setColor(CanvasPalette.current().nodeFill());
		g.fill(box);
		g.setColor(CanvasPalette.current().outline());
		g.draw(box);
		g.dispose();
	}
}
