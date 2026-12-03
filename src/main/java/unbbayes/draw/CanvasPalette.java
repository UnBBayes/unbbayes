package unbbayes.draw;

import java.awt.Color;

import javax.swing.UIManager;

/**
 * The colours of the network canvas, in one place, for light and dark themes.
 * <p>
 * The values follow the UnBBayes brand used on unbbayes.github.io: amarelo for nodes
 * (as in evidence), navy for lines and text, and the azul→verde probability gradient
 * for marginal bars.
 * <p>
 * <b>Legacy colours.</b> UnBBayes and its plug-ins have always drawn with a few fixed
 * AWT colours: blue lines and text, white backgrounds, yellow nodes, green "explanation"
 * nodes and red hover outlines. Rather than changing every shape (13 plug-in classes
 * subclass the canvas shapes), {@link #themed(Color, Role)} maps exactly those legacy
 * constants to this palette when painting. Any other colour, e.g. one a user chose for a
 * node, is drawn unchanged.
 */
public final class CanvasPalette {

	/** The legacy node fill: {@code ProbabilisticNode}'s default description colour. */
	static final Color LEGACY_NODE = Color.yellow;
	/** The legacy explanation-node fill. */
	static final Color LEGACY_EXPLANATION = Color.green;
	/** The legacy line and text colour. */
	static final Color LEGACY_LINE = Color.blue;
	/** The legacy background colour of shapes and the canvas. */
	static final Color LEGACY_BACKGROUND = Color.white;
	/** The legacy hover outline. */
	static final Color LEGACY_HOVER = Color.red;

	/** Light palette: white canvas, pale amarelo nodes, navy lines. */
	public static final CanvasPalette LIGHT = new CanvasPalette(false,
			rgb(0xFFFFFF), // canvas
			rgb(0xFFF1A8), rgb(0xFFFBE6), // node fill bottom, top (gradient)
			rgb(0xD9F2E1), // explanation fill (pale verde)
			rgb(0x1A3670), // node border (navy-700)
			rgb(0x061433), // text (navy-950)
			rgb(0x4A5674), // arcs (text-muted)
			rgb(0x007A2F), // hover / selection (verde-escuro)
			new Color(0x00, 0x7A, 0x2F, 40), // rubber band fill
			rgb(0x1F5FD1), rgb(0x00B847), // probability bar low → high
			rgb(0xE3E7F0), // dividers, bar track
			new Color(0xE5, 0x48, 0x4D, 170), // confidence interval
			rgb(0x1A3670), rgb(0xFFFFFF)); // table header background, text

	/** Dark palette: near-black canvas, amber-on-dark nodes, light text. */
	public static final CanvasPalette DARK = new CanvasPalette(true,
			rgb(0x15181E),
			rgb(0x4A3F0A), rgb(0x2B2610),
			rgb(0x0E3B22),
			rgb(0xFEDF00), // amarelo border
			rgb(0xE8ECF7),
			rgb(0x9AA6C4),
			rgb(0x4ADE80),
			new Color(0x4A, 0xDE, 0x80, 40),
			rgb(0x3B82F6), rgb(0x22C55E),
			rgb(0x2A3142),
			new Color(0xF8, 0x71, 0x71, 170),
			rgb(0x24304A), rgb(0xE8ECF7));

	private final boolean dark;
	private final Color canvas;
	private final Color nodeFill;
	private final Color nodeFillTop;
	private final Color explanationFill;
	private final Color nodeBorder;
	private final Color text;
	private final Color arc;
	private final Color accent;
	private final Color selectionFill;
	private final Color barLow;
	private final Color barHigh;
	private final Color divider;
	private final Color interval;
	private final Color tableHeader;
	private final Color tableHeaderText;

	private CanvasPalette(boolean dark, Color canvas, Color nodeFill, Color nodeFillTop,
			Color explanationFill, Color nodeBorder, Color text, Color arc, Color accent,
			Color selectionFill, Color barLow, Color barHigh, Color divider, Color interval,
			Color tableHeader, Color tableHeaderText) {
		this.dark = dark;
		this.canvas = canvas;
		this.nodeFill = nodeFill;
		this.nodeFillTop = nodeFillTop;
		this.explanationFill = explanationFill;
		this.nodeBorder = nodeBorder;
		this.text = text;
		this.arc = arc;
		this.accent = accent;
		this.selectionFill = selectionFill;
		this.barLow = barLow;
		this.barHigh = barHigh;
		this.divider = divider;
		this.interval = interval;
		this.tableHeader = tableHeader;
		this.tableHeaderText = tableHeaderText;
	}

	private static Color rgb(int value) {
		return new Color(value);
	}

	/**
	 * The palette for the current look and feel: dark if the panel background is dark.
	 * Works with any look and feel, not only FlatLaf.
	 */
	public static CanvasPalette current() {
		return forBackground(UIManager.getColor("Panel.background"));
	}

	/** The palette that suits a window background colour; {@link #LIGHT} if unknown. */
	static CanvasPalette forBackground(Color background) {
		return background != null && isDark(background) ? DARK : LIGHT;
	}

	/** True if a colour is dark (relative luminance below one half). */
	static boolean isDark(Color c) {
		double luminance = (0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue()) / 255.0;
		return luminance < 0.5;
	}

	/**
	 * Maps a legacy AWT colour to this palette (see the class comment); any other colour is
	 * returned unchanged. Null stays null.
	 *
	 * @param c a colour a shape is about to paint with
	 * @param role what the colour is used for, which decides what white and blue mean
	 */
	public Color themed(Color c, Role role) {
		if (c == null) {
			return null;
		}
		if (c.equals(LEGACY_NODE)) {
			return nodeFill;
		}
		if (c.equals(LEGACY_EXPLANATION)) {
			return explanationFill;
		}
		if (c.equals(LEGACY_HOVER)) {
			return accent;
		}
		if (c.equals(LEGACY_LINE)) {
			return role == Role.TEXT ? text : nodeBorder;
		}
		if (c.equals(LEGACY_BACKGROUND)) {
			return role == Role.FILL ? nodeFillTop : canvas;
		}
		return c;
	}

	/** What a colour is used for, see {@link #themed(Color, Role)}. */
	public enum Role {
		/** Outlines and arcs. */
		LINE,
		/** Labels. */
		TEXT,
		/** Shape fills, including the light end of node gradients. */
		FILL,
		/** Backgrounds behind shapes. */
		BACKGROUND
	}

	public boolean isDarkPalette() { return dark; }
	/** Canvas background. */
	public Color canvas() { return canvas; }
	/** Default node fill (the bottom of the node gradient). */
	public Color nodeFill() { return nodeFill; }
	/** The top of the node gradient. */
	public Color nodeFillTop() { return nodeFillTop; }
	/** Fill of explanation nodes. */
	public Color explanationFill() { return explanationFill; }
	/** Node outline. */
	public Color nodeBorder() { return nodeBorder; }
	/** Text on the canvas. */
	public Color text() { return text; }
	/** Arcs and arrowheads. */
	public Color arc() { return arc; }
	/** Hover and selection highlight. */
	public Color accent() { return accent; }
	/** Translucent fill of the rubber-band selection. */
	public Color selectionFill() { return selectionFill; }
	/** Left (low probability) end of the marginal bar gradient. */
	public Color barLow() { return barLow; }
	/** Right (high probability) end of the marginal bar gradient. */
	public Color barHigh() { return barHigh; }
	/** Divider lines inside nodes and the empty part of bars. */
	public Color divider() { return divider; }
	/** Confidence-interval band around a marginal. */
	public Color interval() { return interval; }
	/** Background of CPT parent-state header rows (legacy: blue). */
	public Color tableHeader() { return tableHeader; }
	/** Text of CPT header rows (legacy: white). */
	public Color tableHeaderText() { return tableHeaderText; }

	/**
	 * The colour of a bar for probability {@code p}, interpolated between
	 * {@link #barLow()} and {@link #barHigh()}.
	 */
	public Color barColor(double p) {
		double t = Math.max(0, Math.min(1, p));
		return new Color(
				(int) Math.round(barLow.getRed() + t * (barHigh.getRed() - barLow.getRed())),
				(int) Math.round(barLow.getGreen() + t * (barHigh.getGreen() - barLow.getGreen())),
				(int) Math.round(barLow.getBlue() + t * (barHigh.getBlue() - barLow.getBlue())));
	}
}
