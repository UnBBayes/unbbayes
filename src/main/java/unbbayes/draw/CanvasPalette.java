package unbbayes.draw;

import java.awt.Color;

import javax.swing.UIManager;

/**
 * The colours of the network canvas, in one place, for light and dark themes.
 * <p>
 * Nodes are drawn as neutral "cards" (a surface colour, a hairline border and a soft
 * shadow) on a slightly tinted canvas, the way current node editors and diagram tools
 * do; colour is kept for meaning: the accent marks hover and selection, a small badge
 * tells the node type (see {@link #badge(NodeStyle.Kind)}), verde marks evidence, and
 * probability bars use the UnBBayes azul→verde ramp. Shapes, metrics and fonts are in
 * {@link NodeStyle}.
 * <p>
 * <b>Legacy colours.</b> UnBBayes and its plug-ins have always drawn with a few fixed
 * AWT colours: blue lines and text, white backgrounds, yellow nodes, green "explanation"
 * nodes, orange decision nodes, cyan utility nodes and red hover outlines. Rather than changing every shape (13 plug-in classes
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
	/** The legacy decision-node fill ({@code DecisionNode}'s default colour). */
	static final Color LEGACY_DECISION = Color.orange;
	/** The legacy utility-node fill ({@code UtilityNode}'s default colour). */
	static final Color LEGACY_UTILITY = Color.cyan;

	/** Light palette: white cards on a cool off-white canvas, near-black text, blue accent. */
	public static final CanvasPalette LIGHT = new Builder(false)
			.canvas(0xF6F7F9).grid(0xD5DAE1)
			.surface(0xFFFFFF).explanationFill(0xE3F5E9)
			.typeFills(0xF3EEFF, 0xFDEEF5)
			.nodeBorder(0xCDD3DC).text(0x111827).mutedText(0x525B6A)
			.arc(0x7D8696)
			.accent(0x2563EB).selectionFill(new Color(0x25, 0x63, 0xEB, 30))
			.shadow(new Color(16, 24, 40, 9))
			.bars(0x1F5FD1, 0x00A03E).divider(0xE6E9EE)
			.interval(new Color(0xE5, 0x48, 0x4D, 170))
			.badges(0xD97706, 0x7C3AED, 0xDB2777).evidence(0x16A34A)
			.tableHeader(0xF3F4F7, 0x111827)
			.warning(0xC2410C, 0xFFF1E6)
			.outline(0x7F8896)
			.resident(0xB45309, 0xFFF6E5).input(0x5B6779, 0xEEF1F5)
			.context(0x15803D, 0xEAF7EE).variable(0x0E7490, 0xE6F5F8)
			.build();

	/**
	 * Dark palette: graphite cards on a near-black canvas (neutral, not navy), light text,
	 * a lighter blue accent. Replaces the earlier amber-on-navy look.
	 */
	public static final CanvasPalette DARK = new Builder(true)
			.canvas(0x121418).grid(0x2A2F38)
			.surface(0x1E2129).explanationFill(0x173323)
			.typeFills(0x272238, 0x321F2A)
			.nodeBorder(0x343A46).text(0xE7E9EE).mutedText(0xA3ABB8)
			.arc(0x7A8495)
			.accent(0x60A5FA).selectionFill(new Color(0x60, 0xA5, 0xFA, 40))
			.shadow(new Color(0, 0, 0, 60))
			.bars(0x3B82F6, 0x22C55E).divider(0x2C313B)
			.interval(new Color(0xF8, 0x71, 0x71, 170))
			.badges(0xFBBF24, 0xA78BFA, 0xF472B6).evidence(0x4ADE80)
			.tableHeader(0x262A33, 0xE7E9EE)
			.warning(0xFB923C, 0x3A2A20)
			.outline(0x6B7686)
			.resident(0xFBBF24, 0x2C2517).input(0x94A3B8, 0x252B35)
			.context(0x4ADE80, 0x18291F).variable(0x67D3E8, 0x15282D)
			.build();

	private final boolean dark;
	private final Color canvas;
	private final Color grid;
	private final Color surface;
	private final Color explanationFill;
	private final Color decisionFill;
	private final Color utilityFill;
	private final Color nodeBorder;
	private final Color text;
	private final Color mutedText;
	private final Color arc;
	private final Color accent;
	private final Color selectionFill;
	private final Color shadow;
	private final Color barLow;
	private final Color barHigh;
	private final Color divider;
	private final Color interval;
	private final Color chanceBadge;
	private final Color decisionBadge;
	private final Color utilityBadge;
	private final Color evidence;
	private final Color tableHeader;
	private final Color tableHeaderText;
	private final Color warning;
	private final Color warningFill;
	private final Color outline;
	private final Color residentLine;
	private final Color residentFill;
	private final Color inputLine;
	private final Color inputFill;
	private final Color contextLine;
	private final Color contextFill;
	private final Color variableLine;
	private final Color variableFill;

	private CanvasPalette(Builder b) {
		this.dark = b.dark;
		this.canvas = b.canvas;
		this.grid = b.grid;
		this.surface = b.surface;
		this.explanationFill = b.explanationFill;
		this.decisionFill = b.decisionFill;
		this.utilityFill = b.utilityFill;
		this.nodeBorder = b.nodeBorder;
		this.text = b.text;
		this.mutedText = b.mutedText;
		this.arc = b.arc;
		this.accent = b.accent;
		this.selectionFill = b.selectionFill;
		this.shadow = b.shadow;
		this.barLow = b.barLow;
		this.barHigh = b.barHigh;
		this.divider = b.divider;
		this.interval = b.interval;
		this.chanceBadge = b.chanceBadge;
		this.decisionBadge = b.decisionBadge;
		this.utilityBadge = b.utilityBadge;
		this.evidence = b.evidence;
		this.tableHeader = b.tableHeader;
		this.tableHeaderText = b.tableHeaderText;
		this.warning = b.warning;
		this.warningFill = b.warningFill;
		this.outline = b.outline;
		this.residentLine = b.residentLine;
		this.residentFill = b.residentFill;
		this.inputLine = b.inputLine;
		this.inputFill = b.inputFill;
		this.contextLine = b.contextLine;
		this.contextFill = b.contextFill;
		this.variableLine = b.variableLine;
		this.variableFill = b.variableFill;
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
	 * The WCAG 2 relative luminance of a colour (0 for black, 1 for white), ignoring alpha.
	 */
	public static double relativeLuminance(Color c) {
		double[] rgb = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
		for (int i = 0; i < 3; i++) {
			rgb[i] = rgb[i] <= 0.03928 ? rgb[i] / 12.92 : Math.pow((rgb[i] + 0.055) / 1.055, 2.4);
		}
		return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2];
	}

	/**
	 * The WCAG 2 contrast ratio between two opaque colours, from 1 (same) to 21
	 * (black on white). 4.5 is the usual minimum for body text, 3 for graphics.
	 */
	public static double contrast(Color a, Color b) {
		double la = relativeLuminance(a), lb = relativeLuminance(b);
		return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
	}

	/**
	 * A readable text colour for labels drawn on {@code fill}: the palette's text colour
	 * when it contrasts enough (4.5:1), otherwise near-black or white, whichever contrasts
	 * more (pure black for mid-tones such as pure red, where near-black falls just short).
	 * This keeps labels readable on node colours chosen by the user.
	 */
	public Color textOn(Color fill) {
		if (fill == null || contrast(text, fill) >= 4.5) {
			return text;
		}
		Color lightText = Color.white;
		if (contrast(lightText, fill) >= contrast(Color.black, fill)) {
			return lightText;
		}
		Color darkText = LIGHT.text;
		return contrast(darkText, fill) >= 4.5 ? darkText : Color.black;
	}

	/**
	 * Maps a legacy AWT colour to this palette (see the class comment); any other colour is
	 * returned unchanged. Null stays null. Red and blue are mapped only for outlines and
	 * labels: a red or blue fill is a colour someone chose, and stays (#1683).
	 *
	 * @param c a colour a shape is about to paint with
	 * @param role what the colour is used for, which decides what white, red and blue mean
	 */
	public Color themed(Color c, Role role) {
		if (c == null) {
			return null;
		}
		if (c.equals(LEGACY_NODE)) {
			return surface;
		}
		if (c.equals(LEGACY_EXPLANATION)) {
			return explanationFill;
		}
		if (c.equals(LEGACY_DECISION)) {
			return decisionFill;
		}
		if (c.equals(LEGACY_UTILITY)) {
			return utilityFill;
		}
		// #1683: red and blue are legacy outline colours, mapped only where an outline or label
		// is drawn. As a fill they are colours someone chose ("colour L red"): mapping a red fill
		// to the accent made a coloured, selected node look like a selection fill.
		if (c.equals(LEGACY_HOVER) && role != Role.FILL) {
			return accent;
		}
		if (c.equals(LEGACY_LINE) && role != Role.FILL) {
			return role == Role.TEXT ? text : nodeBorder;
		}
		if (c.equals(LEGACY_BACKGROUND)) {
			return role == Role.FILL ? surface : canvas;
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

	/** True for {@link #DARK}. */
	public boolean isDarkPalette() { return dark; }
	/** Canvas background. */
	public Color canvas() { return canvas; }
	/** The dots of the canvas grid: a step away from {@link #canvas()}, quiet on purpose. */
	public Color grid() { return grid; }
	/** Default node fill: the card surface. */
	public Color nodeFill() { return surface; }
	/**
	 * The top of the old node gradient. Cards are flat now, so this is the same surface as
	 * {@link #nodeFill()}; kept for plug-ins that still paint gradients.
	 */
	public Color nodeFillTop() { return surface; }
	/** Fill of explanation nodes (a pale verde tint of the surface). */
	public Color explanationFill() { return explanationFill; }

	/**
	 * A colour that the node's panel offers beside the one of the node's kind (#2986): blue, green, red, purple and grey. Pale,
	 * so that text on it stays readable. The same in both themes, since the node keeps the colour in its file.
	 *
	 * @param index 0 to 4
	 * @return the colour as 0xRRGGBB
	 */
	public static int nodeColourChoice(int index) {
		return NODE_COLOUR_CHOICES[index];
	}

	private static final int[] NODE_COLOUR_CHOICES = { 0xdcebff, 0xdff5e6, 0xffe3e4, 0xede5fd, 0xe6e9f0 };
	/** Default fill of decision nodes: the surface tinted towards their violet badge. */
	public Color decisionFill() { return decisionFill; }
	/** Default fill of utility nodes: the surface tinted towards their pink badge. */
	public Color utilityFill() { return utilityFill; }
	/** Node outline: a hairline that separates the card from the canvas. */
	public Color nodeBorder() { return nodeBorder; }
	/** Text on the canvas and on cards. */
	public Color text() { return text; }
	/** Secondary text, e.g. probabilities next to the bars. */
	public Color mutedText() { return mutedText; }
	/** Arcs and arrowheads. */
	public Color arc() { return arc; }
	/** Hover and selection highlight. */
	public Color accent() { return accent; }
	/** Translucent fill of the rubber-band selection. */
	public Color selectionFill() { return selectionFill; }
	/** Translucent colour of one layer of a card's drop shadow (see {@link NodeStyle}). */
	public Color shadow() { return shadow; }
	/** Left (low probability) end of the marginal bar colour ramp. */
	public Color barLow() { return barLow; }
	/** Right (high probability) end of the marginal bar colour ramp. */
	public Color barHigh() { return barHigh; }
	/** Divider lines inside nodes and the empty track of bars. */
	public Color divider() { return divider; }
	/** Confidence-interval band around a marginal. */
	public Color interval() { return interval; }
	/** Colour that marks evidence (a finding) on a compiled node. */
	public Color evidence() { return evidence; }
	/**
	 * Background of the CPT editor's headers: the parent-state rows above the values and
	 * the state-name column on their left. A faint tint of the card surface (legacy: a
	 * solid navy for headers and yellow for state names).
	 */
	public Color tableHeader() { return tableHeader; }
	/** Text of the CPT editor's parent-state labels and state names (legacy: white). */
	public Color tableHeaderText() { return tableHeaderText; }
	/**
	 * Colour that marks a problem the user should fix, e.g. a CPT column that does not
	 * sum to 1: its outline, icon and sum text. Orange, so it is not read as the amber
	 * chance badge or as an error dialog's red.
	 */
	public Color warning() { return warning; }
	/** Background of cells that {@link #warning()} marks: a pale tint of it. */
	public Color warningFill() { return warningFill; }

	/**
	 * The node kinds of an MFrag (MEBN editor 2.0, #2876), for {@link #line(MFragNode)} and
	 * {@link #fill(MFragNode)}. Each kind has a shape of its own too, so nothing is told by colour alone.
	 * <p>
	 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
	 */
	public enum MFragNode {
		/** Resident nodes: amber. */
		RESIDENT,
		/** Input nodes: grey. */
		INPUT,
		/** Context nodes: green. */
		CONTEXT,
		/** Ordinary variables: cyan. */
		VARIABLE,
		/** Decision nodes (MEDG): violet, as in an influence diagram. */
		DECISION,
		/** Utility nodes (MEDG): pink, as in an influence diagram. */
		UTILITY
	}

	/**
	 * The outline of an MFrag's node: at least 3:1 against {@link #canvas()} and against its own
	 * {@link #fill(MFragNode)}. Not yet public API (see {@link MFragNode}).
	 */
	public Color line(MFragNode kind) {
		switch (kind) {
		case RESIDENT:
			return residentLine;
		case INPUT:
			return inputLine;
		case CONTEXT:
			return contextLine;
		case VARIABLE:
			return variableLine;
		case DECISION:
			return decisionBadge;
		case UTILITY:
			return utilityBadge;
		default:
			throw new IllegalArgumentException("No line colour for " + kind);
		}
	}

	/**
	 * The fill of an MFrag's node: a pale tint of its {@link #line(MFragNode)}, on which {@link #text()} and
	 * {@link #mutedText()} are at least 4.5:1. Not yet public API (see {@link MFragNode}).
	 */
	public Color fill(MFragNode kind) {
		switch (kind) {
		case RESIDENT:
			return residentFill;
		case INPUT:
			return inputFill;
		case CONTEXT:
			return contextFill;
		case VARIABLE:
			return variableFill;
		case DECISION:
			return decisionFill;
		case UTILITY:
			return utilityFill;
		default:
			throw new IllegalArgumentException("No fill colour for " + kind);
		}
	}

	/**
	 * The outline of a card that must be seen to be understood (belief cards, Map cards): at least 3:1
	 * against {@link #canvas()} and {@link #nodeFill()}. {@link #nodeBorder()} is fainter, for decoration.
	 * Not yet public API (see {@link MFragNode}).
	 */
	public Color outline() { return outline; }

	// The roles of Core 5.0's windows (#2980). They work whether that window is on or off, because the MEBN
	// editor 2.0 uses them too. They may change until MEBN 2.0 has confirmed that they fit.

	/**
	 * The outline of a control, such as a field or a check box: the same as {@link #outline()}, at least 3:1
	 * against {@link #canvas()} and {@link #nodeFill()}.
	 * <p>
	 * <b>Not yet public API:</b> it may change until the MEBN editor 2.0 has confirmed that it fits.
	 */
	public Color controlOutline() { return outline; }

	/**
	 * Marks what the user observed, and nothing else: its bar, check mark and outline. At least 3:1 on a card
	 * and on the canvas, but not on a selected row, where the mark needs a {@link #nodeFill()} disc behind it.
	 * Not yet public API (see {@link #controlOutline()}).
	 */
	public Color observed() { return evidence; }

	/**
	 * The bar of a node's most likely state. It says nothing about good or bad. Not yet public API (see
	 * {@link #controlOutline()}).
	 */
	public Color mostLikely() { return accent; }

	/**
	 * The bars of the states that are neither observed nor the most likely. Always draw the number beside a
	 * bar: a bar has less than 3:1 against its own track. Not yet public API (see {@link #controlOutline()}).
	 */
	public Color otherStates() { return outline; }

	/** The colour of the small type badge drawn on a node of the given kind. */
	public Color badge(NodeStyle.Kind kind) {
		switch (kind) {
		case DECISION:
			return decisionBadge;
		case UTILITY:
			return utilityBadge;
		default:
			return chanceBadge;
		}
	}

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

	/** Collects the colours of a palette; only used to build {@link #LIGHT} and {@link #DARK}. */
	private static final class Builder {
		private final boolean dark;
		private Color canvas, grid, surface, explanationFill, decisionFill, utilityFill, nodeBorder, text, mutedText, arc,
				accent, selectionFill, shadow, barLow, barHigh, divider, interval, chanceBadge,
				decisionBadge, utilityBadge, evidence, tableHeader, tableHeaderText, warning, warningFill, outline,
				residentLine, residentFill, inputLine, inputFill,
				contextLine, contextFill, variableLine, variableFill;

		Builder(boolean dark) { this.dark = dark; }

		Builder canvas(int rgb) { canvas = new Color(rgb); return this; }
		Builder grid(int rgb) { grid = new Color(rgb); return this; }
		Builder surface(int rgb) { surface = new Color(rgb); return this; }
		Builder explanationFill(int rgb) { explanationFill = new Color(rgb); return this; }
		Builder typeFills(int decision, int utility) {
			decisionFill = new Color(decision);
			utilityFill = new Color(utility);
			return this;
		}
		Builder nodeBorder(int rgb) { nodeBorder = new Color(rgb); return this; }
		Builder text(int rgb) { text = new Color(rgb); return this; }
		Builder mutedText(int rgb) { mutedText = new Color(rgb); return this; }
		Builder arc(int rgb) { arc = new Color(rgb); return this; }
		Builder accent(int rgb) { accent = new Color(rgb); return this; }
		Builder selectionFill(Color c) { selectionFill = c; return this; }
		Builder shadow(Color c) { shadow = c; return this; }
		Builder bars(int low, int high) { barLow = new Color(low); barHigh = new Color(high); return this; }
		Builder divider(int rgb) { divider = new Color(rgb); return this; }
		Builder interval(Color c) { interval = c; return this; }
		Builder badges(int chance, int decision, int utility) {
			chanceBadge = new Color(chance);
			decisionBadge = new Color(decision);
			utilityBadge = new Color(utility);
			return this;
		}
		Builder evidence(int rgb) { evidence = new Color(rgb); return this; }
		Builder tableHeader(int bg, int fg) { tableHeader = new Color(bg); tableHeaderText = new Color(fg); return this; }
		Builder warning(int fg, int fill) { warning = new Color(fg); warningFill = new Color(fill); return this; }

		Builder outline(int rgb) { outline = new Color(rgb); return this; }
		Builder resident(int line, int fill) { residentLine = new Color(line); residentFill = new Color(fill); return this; }
		Builder input(int line, int fill) { inputLine = new Color(line); inputFill = new Color(fill); return this; }
		Builder context(int line, int fill) { contextLine = new Color(line); contextFill = new Color(fill); return this; }
		Builder variable(int line, int fill) { variableLine = new Color(line); variableFill = new Color(fill); return this; }

		CanvasPalette build() { return new CanvasPalette(this); }
	}
}
