package unbbayes.gui;

import java.awt.Color;
import java.net.URL;
import java.util.function.Supplier;

import javax.swing.ImageIcon;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * Loads the toolbar's SVG icons (issue #8), and plug-ins' own SVG icons (issue #1804).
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
		// Use this class's loader explicitly: plug-ins run under their own class loaders,
		// but the core's SVGs live in the core jar next to this class.
		return load(resourcePath, size, SvgIcons.class.getClassLoader());
	}

	/**
	 * Loads an SVG through a given class loader, so that a plug-in can draw icons that it
	 * ships in its own jar or resources folder, not in the core (issue #1804).
	 * <p>
	 * The icon behaves like the core's own: drawn in {@code currentColor}, it is dark on
	 * the light theme and light on the dark theme, and FlatLaf scales it for HiDPI screens.
	 * A plug-in usually calls {@link #forPlugin(Class, String)} instead.
	 *
	 * @param resourcePath class-path location without a leading slash,
	 *                     e.g. {@code "icons/svg/oobn-new.svg"}
	 * @param size         logical width and height in pixels
	 * @param loader       the class loader that can see the file, e.g. the plug-in's;
	 *                     if null, the core's loader is used
	 * @return the icon, or {@code null} if {@code loader} cannot find the resource, so that
	 *         callers can fall back to the old bitmap instead of painting nothing
	 */
	public static ImageIcon load(String resourcePath, int size, ClassLoader loader) {
		ClassLoader effective = loader == null ? SvgIcons.class.getClassLoader() : loader;
		// Check first: FlatSVGIcon does not fail on a missing file, it only logs and paints
		// a red placeholder, which would hide a packaging mistake from the caller.
		if (resourceUrl(resourcePath, effective) == null) {
			return null;
		}
		return new FlatSVGIcon(resourcePath, size, size, effective);
	}

	/**
	 * Loads an SVG that a plug-in ships, at toolbar size, through the class loader of one
	 * of the plug-in's classes (issue #1804).
	 * <p>
	 * Under JPF every plug-in has its own class loader, which sees the plug-in's jar and
	 * the resource folders its {@code plugin.xml} declares; the core's loader does not.
	 * Passing a class of the plug-in picks the right loader. A typical use, keeping the old
	 * bitmap as a fallback:
	 *
	 * <pre>{@code
	 * ImageIcon icon = SvgIcons.forPlugin(getClass(), "icons/svg/new-oobn.svg");
	 * if (icon == null) {
	 *     icon = new ImageIcon(getClass().getResource("/icons/new-oobn.png"));
	 * }
	 * }</pre>
	 *
	 * Subclasses of {@code unbbayes.controller.IconController} can write the same thing as
	 * {@code svgOrBitmap(SvgIcons.forPlugin(getClass(), "..."), "/icons/...")}.
	 *
	 * @param owner        a class of the plug-in; its class loader looks the file up
	 * @param resourcePath class-path location without a leading slash
	 * @return the icon, or {@code null} if the plug-in has no such file
	 */
	public static ImageIcon forPlugin(Class<?> owner, String resourcePath) {
		return load(resourcePath, TOOLBAR_SIZE, owner == null ? null : owner.getClassLoader());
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
		return resourceUrl(resourcePath, SvgIcons.class.getClassLoader());
	}

	/**
	 * Returns the URL of a resource as one class loader sees it.
	 *
	 * @param resourcePath class-path location without a leading slash
	 * @param loader       the class loader to ask; may be null
	 * @return the URL, or {@code null} if {@code loader} is null or cannot find it
	 */
	static URL resourceUrl(String resourcePath, ClassLoader loader) {
		return loader == null ? null : loader.getResource(resourcePath);
	}
}
