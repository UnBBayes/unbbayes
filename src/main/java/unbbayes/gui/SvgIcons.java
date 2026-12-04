package unbbayes.gui;

import java.awt.Color;
import java.net.URL;
import java.util.function.Supplier;

import javax.swing.ImageIcon;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * Loads the toolbar's SVG icons (issue #8).
 * <p>
 * Icons come from two folders on the class path:
 * <ul>
 * <li>{@value #LUCIDE_DIR}: unmodified icons from the Lucide set (ISC licence, see the
 * {@code LICENSE} file in that folder);</li>
 * <li>{@value #UNBBAYES_DIR}: icons drawn for UnBBayes in Lucide's style (24&times;24 view
 * box, 2&nbsp;px stroke, round caps and joins, no fill) for Bayesian-network actions that
 * Lucide has no good match for.</li>
 * </ul>
 * All of them draw with {@code stroke="currentColor"}. FlatLaf's {@link FlatSVGIcon}
 * resolves {@code currentColor} to the foreground of the component it paints on (or to
 * {@code Label.foreground} when there is none) at paint time, so the same icon object is
 * dark on the light theme, light on the dark theme, follows a live theme switch, and gets
 * FlatLaf's grey disabled variant for free. No {@link FlatSVGIcon.ColorFilter} is needed.
 * <p>
 * The icons are returned as {@link ImageIcon} ({@code FlatSVGIcon} extends it), so
 * {@code unbbayes.controller.IconController} can hand them out from its existing
 * {@code ImageIcon} getters without breaking plug-ins compiled against them.
 */
public final class SvgIcons {

	/** Logical size, in pixels, of toolbar icons. FlatLaf scales it for HiDPI screens. */
	public static final int TOOLBAR_SIZE = 16;

	/** Class-path folder (no leading slash) that holds the Lucide icons. */
	public static final String LUCIDE_DIR = "icons/svg/lucide/";

	/** Class-path folder (no leading slash) that holds the icons drawn for UnBBayes. */
	public static final String UNBBAYES_DIR = "icons/svg/unbbayes/";

	private SvgIcons() {
	}

	/**
	 * Returns a Lucide icon at toolbar size.
	 *
	 * @param name file name without the {@code .svg} extension, e.g. {@code "folder-open"}
	 * @return the icon, or {@code null} if no such file is on the class path
	 */
	public static ImageIcon lucide(String name) {
		return load(LUCIDE_DIR + name + ".svg", TOOLBAR_SIZE);
	}

	/**
	 * Returns an icon drawn for UnBBayes at toolbar size.
	 *
	 * @param name file name without the {@code .svg} extension, e.g. {@code "bn-compile"}
	 * @return the icon, or {@code null} if no such file is on the class path
	 */
	public static ImageIcon unbbayes(String name) {
		return load(UNBBAYES_DIR + name + ".svg", TOOLBAR_SIZE);
	}

	/**
	 * Loads an SVG from the class path as a square icon.
	 *
	 * @param resourcePath class-path location without a leading slash
	 *                     (the form {@link FlatSVGIcon} expects)
	 * @param size         logical width and height in pixels
	 * @return the icon, or {@code null} if the resource does not exist, so that callers
	 *         can fall back to the old bitmap instead of painting nothing
	 */
	public static ImageIcon load(String resourcePath, int size) {
		// Check first: FlatSVGIcon does not fail on a missing file, it only logs and paints
		// a red placeholder, which would hide a packaging mistake from the caller.
		if (resourceUrl(resourcePath) == null) {
			return null;
		}
		// Use this class's loader explicitly: plug-ins run under their own class loaders,
		// but the SVGs live in the core jar next to this class.
		return new FlatSVGIcon(resourcePath, size, size, SvgIcons.class.getClassLoader());
	}

	/**
	 * Loads an SVG from the class path and paints it in one colour, asked for each time the
	 * icon paints, instead of the foreground of the component it is on.
	 * <p>
	 * Used where the colour carries meaning, e.g. the node-type glyphs of the evidence tree
	 * take the canvas badge colours (issue #33). Because {@code color} is called at paint
	 * time, an icon tinted from {@code CanvasPalette.current()} follows a live theme switch.
	 *
	 * @param resourcePath class-path location without a leading slash
	 * @param size         logical width and height in pixels
	 * @param color        the colour to paint every stroke and fill with; if it returns
	 *                     {@code null}, the icon keeps its normal colours
	 * @return the icon, or {@code null} if the resource does not exist
	 */
	public static ImageIcon tinted(String resourcePath, int size, final Supplier<Color> color) {
		ImageIcon icon = load(resourcePath, size);
		if (icon instanceof FlatSVGIcon) {
			// The filter maps every colour the SVG paints with, currentColor included, so
			// the icon is drawn in exactly one colour whatever component it is on.
			((FlatSVGIcon) icon).setColorFilter(new FlatSVGIcon.ColorFilter(c -> {
				Color tint = color.get();
				// keep the source alpha so anti-aliased edges stay smooth
				return tint == null ? c
						: new Color(tint.getRed(), tint.getGreen(), tint.getBlue(),
								c.getAlpha() * tint.getAlpha() / 255);
			}));
		}
		return icon;
	}

	/**
	 * Loads an icon a plug-in names by URL: an {@code .svg} file at toolbar size, drawn in
	 * {@code currentColor} like the toolbar's own icons, or any other file as a bitmap.
	 *
	 * @param url where the icon is, e.g. from a plug-in's class loader; may be null
	 * @return the icon, or {@code null} if {@code url} is null
	 */
	public static ImageIcon fromUrl(URL url) {
		if (url == null) {
			return null;
		}
		if (url.getPath().toLowerCase(java.util.Locale.ROOT).endsWith(".svg")) {
			return new FlatSVGIcon(url).derive(TOOLBAR_SIZE, TOOLBAR_SIZE);
		}
		return new ImageIcon(url);
	}

	/**
	 * Returns the URL of a class-path resource, or {@code null} if it does not exist.
	 *
	 * @param resourcePath class-path location without a leading slash
	 * @return the URL or {@code null}
	 */
	static URL resourceUrl(String resourcePath) {
		ClassLoader loader = SvgIcons.class.getClassLoader();
		return loader == null ? null : loader.getResource(resourcePath);
	}
}
