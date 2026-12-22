package unbbayes.prm.view.graphicator.editor;

import java.net.URL;

import javax.swing.ImageIcon;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import unbbayes.gui.SvgIcons;

/**
 * The icons the PRM (RU) editor draws itself, as SVGs that follow the light and dark themes
 * (#1810).
 * <p>
 * Each icon is drawn in {@code currentColor}: the core's {@link SvgIcons} resolves it to the
 * foreground of the component the icon paints on, so it is dark on the light theme and light
 * on the dark theme. Each keeps the size of the bitmap it replaces, and falls back to that
 * bitmap if the SVG can't be found, so a packaging mistake shows the old icon instead of
 * nothing.
 * <p>
 * The calls used here ({@link SvgIcons#fromUrl(URL)}, {@link SvgIcons#lucide(String)}) exist
 * from core 4.38.64, the version {@code plugin.xml} imports.
 */
public final class PrmIcons {

	/** Where the editor's own icons are, in this plug-in's jar. */
	static final String IMAGE_PATH = TableRenderer.IMAGE_PATH;

	private PrmIcons() {
	}

	/**
	 * An attribute with a probability distribution (CPD) defined: a check list, 16 pixels.
	 * Was {@code preferences.gif}.
	 *
	 * @return the icon; never null while the jar has the SVG or the bitmap
	 */
	public static ImageIcon cpdDefined() {
		return own("cpd-defined", 16, "preferences.gif");
	}

	/**
	 * The palette's arrow, a relation from one table to another, 32 pixels. Was
	 * {@code arrow.png}.
	 *
	 * @return the icon
	 */
	public static ImageIcon edgeArrow() {
		return own("edge-arrow", 32, "arrow.png");
	}

	/**
	 * The table title's button that shows the table: the core's Lucide {@code scan-eye},
	 * 16 pixels. Was {@code preview.png}.
	 *
	 * @return the icon
	 */
	public static ImageIcon showTable() {
		return lucide("scan-eye", 16, "preview.png");
	}

	/**
	 * A value the instance table doesn't know yet: the core's Lucide
	 * {@code circle-question-mark}, 16 pixels. Was {@code question.png}.
	 *
	 * @return the icon
	 */
	public static ImageIcon unknownValue() {
		return lucide("circle-question-mark", 16, "question.png");
	}

	/**
	 * One of this plug-in's SVGs, from {@link #IMAGE_PATH}.
	 *
	 * @param name   the file name without {@code .svg}
	 * @param size   the width and height, in pixels
	 * @param bitmap the old bitmap in {@link #IMAGE_PATH}, used if the SVG is missing
	 * @return the SVG, or the bitmap, or null if neither exists
	 */
	static ImageIcon own(String name, int size, String bitmap) {
		URL svg = PrmIcons.class.getResource(IMAGE_PATH + name + ".svg");
		return orBitmap(resize(SvgIcons.fromUrl(svg), size), bitmap);
	}

	/**
	 * One of the core's Lucide icons.
	 *
	 * @param name   the Lucide name, e.g. {@code "scan-eye"}
	 * @param size   the width and height, in pixels
	 * @param bitmap the old bitmap in {@link #IMAGE_PATH}, used if the core has no such icon
	 * @return the SVG, or the bitmap, or null if neither exists
	 */
	static ImageIcon lucide(String name, int size, String bitmap) {
		return orBitmap(resize(SvgIcons.lucide(name), size), bitmap);
	}

	/**
	 * Draws an SVG at another size. {@link SvgIcons} loads them at tool-bar size (16 pixels);
	 * {@link FlatSVGIcon#derive(int, int)} redraws the same file at {@code size}, sharp at
	 * any scale. Bitmaps and null are returned as they are.
	 *
	 * @param icon the icon, may be null
	 * @param size the width and height wanted, in pixels
	 * @return the icon at {@code size}, or {@code icon} itself
	 */
	static ImageIcon resize(ImageIcon icon, int size) {
		if (icon instanceof FlatSVGIcon && icon.getIconWidth() != size) {
			return ((FlatSVGIcon) icon).derive(size, size);
		}
		return icon;
	}

	/**
	 * @param svg    the SVG, may be null
	 * @param bitmap the bitmap's file name in {@link #IMAGE_PATH}
	 * @return {@code svg} if there is one, else the bitmap, or null if that is missing too
	 */
	private static ImageIcon orBitmap(ImageIcon svg, String bitmap) {
		if (svg != null) {
			return svg;
		}
		URL url = PrmIcons.class.getResource(IMAGE_PATH + bitmap);
		return url == null ? null : new ImageIcon(url);
	}
}
