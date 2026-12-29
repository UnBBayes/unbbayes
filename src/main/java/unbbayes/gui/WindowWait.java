package unbbayes.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.BeliefUpdates.Wait;
import unbbayes.draw.CanvasPalette;

/**
 * What a network window of Core 5.0 shows while it compiles, or updates the beliefs (#2989): after 0.2 seconds <i>Compiling&hellip;</i>
 * in the status line, with a bar, and what is on the canvas is faded; after 1 second also a box in the middle of the canvas that counts
 * the seconds. How long it will take isn't known, so the bars never show a share.
 * <p>
 * It is drawn on the layer that keeps the mouse and the keyboard away meanwhile. Use it on the interface thread.
 */
final class WindowWait {

	/** How much of the canvas' colour lies over what is faded, of 255. */
	private static final int VEIL = 140;
	/** The width of the box's bar and the room around it, in pixels at 100%. */
	private static final int BAR_WIDTH = 250, INSIDE = 21;

	private final NetworkWindow window;
	private final ResourceBundle words;
	/** Tells {@link #show(Wait)} when a compilation has taken 0.2 seconds and then 1 second. {@link BeliefUpdates} does it for an update. */
	private final Timer compiling = new Timer(BeliefUpdates.STATUS_LINE_AFTER, e -> compilesFor());
	private final Timer seconds = new Timer(200, e -> count());
	private Wait shown = Wait.NONE;
	private boolean updating;
	/** When it began, as {@link System#nanoTime()}. */
	private long start;
	private JComponent layer;
	private WaitBox box;

	WindowWait(NetworkWindow window, ResourceBundle words) {
		this.window = window;
		this.words = words;
		compiling.setRepeats(false);
	}

	/** The window is closed to input now. @param layer lies over the whole window meanwhile */
	void begin(JComponent layer, boolean updating) {
		this.layer = layer;
		this.updating = updating;
		start = System.nanoTime();
		layer.getAccessibleContext().setAccessibleName(getText()); // it has the keyboard
		if (updating) {
			start -= BeliefUpdates.STATUS_LINE_AFTER * 1_000_000L; // the window stays open to input that long
		} else {
			compiling.setInitialDelay(BeliefUpdates.STATUS_LINE_AFTER);
			compiling.restart();
		}
	}

	/** The window is open to input again. */
	void end() {
		compiling.stop();
		show(Wait.NONE);
		layer = null;
	}

	private void compilesFor() {
		boolean first = shown == Wait.NONE;
		show(first ? Wait.STATUS_LINE : Wait.CANVAS);
		if (first) {
			compiling.setInitialDelay(BeliefUpdates.CANVAS_AFTER - BeliefUpdates.STATUS_LINE_AFTER);
			compiling.restart();
		}
	}

	/** @return <i>Compiling&hellip;</i> or <i>Updating&hellip;</i> */
	private String getText() {
		return words.getString(updating ? "waitUpdating" : "waitCompiling");
	}

	/** @param wait what to show now; nothing changes once the window is open to input again */
	void show(Wait wait) {
		if (layer == null || wait == shown) {
			return;
		}
		shown = wait;
		window.setStatusWait(wait == Wait.NONE ? null : getText());
		if (box != null) {
			layer.remove(box);
			box = null;
			seconds.stop();
		}
		if (wait == Wait.CANVAS) {
			box = new WaitBox(getText());
			count();
			layer.add(box);
			layOut();
			seconds.start();
		}
		layer.repaint();
	}

	private void count() {
		if (box != null) {
			box.setTime(getTimeText(Math.max(1, (System.nanoTime() - start) / 1_000_000_000L)));
			layOut();
		}
	}

	/** @return <i>8 seconds so far. Beliefs opens when it's done.</i> An update is in <i>Beliefs</i> already */
	String getTimeText(long passed) {
		String time = MessageFormat.format(words.getString("waitSeconds"), passed);
		return updating || isBeliefs() ? time : time + " " + words.getString("waitThenBeliefs");
	}

	private boolean isBeliefs() {
		return window.getBeliefs() != null && window.getBeliefs().isShowing();
	}

	/** Puts the box in the middle of the canvas. A canvas that is too small for it has the status line only. */
	void layOut() {
		if (box != null) {
			Rectangle canvas = boundsOf(getCanvas());
			Dimension size = box.getPreferredSize();
			box.setBounds(canvas.x + (canvas.width - size.width) / 2, canvas.y + (canvas.height - size.height) / 2, size.width, size.height);
			box.setVisible(canvas.width >= size.width && canvas.height >= size.height);
			box.validate();
		}
	}

	private JComponent getCanvas() {
		JComponent canvas = isBeliefs() ? window.getBeliefs().getCanvas() : window.getGraphPane();
		Component pane = SwingUtilities.getAncestorOfClass(JScrollPane.class, canvas);
		return pane == null ? canvas : (JComponent) pane;
	}

	/** @return where a part of the window is on the layer; empty if it isn't on screen */
	private Rectangle boundsOf(JComponent part) {
		return part.isShowing() ? SwingUtilities.convertRectangle(part, new Rectangle(part.getSize()), layer) : new Rectangle();
	}

	/** Fades what the user can't trust now: the network, and in <i>Beliefs</i> also the numbers beside it. */
	void paintVeil(Graphics g) {
		if (shown == Wait.NONE || layer == null) {
			return;
		}
		CanvasPalette palette = CanvasPalette.current();
		Map<JComponent, Color> faded = new LinkedHashMap<JComponent, Color>();
		faded.put(getCanvas(), palette.canvas());
		if (isBeliefs()) {
			faded.put(window.getBeliefs().getList(), palette.nodeFill());
			faded.put(window.getBeliefs().getPanel(), palette.nodeFill());
		}
		faded.forEach((part, colour) -> {
			Rectangle bounds = boundsOf(part);
			g.setColor(new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), VEIL));
			g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
		});
	}

	/** @return a bar that moves without showing a share, in the colours of the canvas. @param width and height in pixels at 100% */
	static JProgressBar bar(int width, int height) {
		JProgressBar bar = new JProgressBar();
		bar.setIndeterminate(true);
		bar.setBorderPainted(false);
		bar.setForeground(CanvasPalette.current().accent());
		bar.setBackground(CanvasPalette.current().divider());
		Dimension size = new Dimension(UIScale.scale(width), UIScale.scale(height));
		bar.setPreferredSize(size);
		bar.setMinimumSize(size);
		bar.setMaximumSize(size);
		return bar;
	}

	/** <i>Compiling&hellip;</i>, a bar, and the seconds. */
	private static final class WaitBox extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JLabel time = new JLabel();

		private WaitBox(String text) {
			setName("waitBox");
			setOpaque(false);
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			int inside = UIScale.scale(INSIDE);
			setBorder(BorderFactory.createEmptyBorder(inside, inside, inside, inside));
			CanvasPalette palette = CanvasPalette.current();
			JLabel heading = OpenExampleDialog.strong(new JLabel(text));
			heading.setFont(heading.getFont().deriveFont(heading.getFont().getSize2D() * 1.2f));
			heading.setForeground(palette.text());
			time.setName("waitTime");
			time.setForeground(palette.mutedText());
			JProgressBar bar = bar(BAR_WIDTH, 6);
			bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, bar.getPreferredSize().height)); // as wide as the sentence
			for (JComponent part : new JComponent[] { heading, bar, time }) {
				part.setAlignmentX(LEFT_ALIGNMENT);
				if (part != bar) { // at some scales a text gets a little wider than Swing measures, and would lose its last dot
					part.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(8)));
				}
				if (part != heading) {
					add(Box.createVerticalStrut(UIScale.scale(12)));
				}
				add(part);
			}
		}

		private void setTime(String text) {
			if (!text.equals(time.getText())) {
				time.setText(text);
			}
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			float arc = UIScale.scale(20f);
			RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
			g.setColor(CanvasPalette.current().nodeFill());
			g.fill(shape);
			g.setColor(CanvasPalette.current().outline());
			g.draw(shape);
			g.dispose();
		}
	}
}
