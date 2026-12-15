package unbbayes.gui.mebn.extension;

import java.net.URL;

import javax.swing.ImageIcon;

import unbbayes.gui.SvgIcons;

/**
 * The PR-OWL 2 editor's own icons: SVGs that follow the light and dark themes (#1805),
 * with the old bitmaps as a fallback.
 * <p>
 * The SVGs are in this plug-in's jar under {@value #SVG_DIR}. They are loaded with
 * {@link SvgIcons#fromUrl(URL)}, which every core from 4.48.85 has, so the plug-in does not
 * need a newer core. The property icons keep Protege's colours (orange annotation, green
 * data, blue object properties) as fills, with the outline in {@code currentColor}, so they
 * mean the same thing on both themes.
 */
public final class Prowl2Icons {

	/** Class-path folder (no leading slash) of this plug-in's SVG icons. */
	public static final String SVG_DIR = "icons/svg/";

	private Prowl2Icons() {
	}

	/**
	 * Loads one of this plug-in's icons.
	 *
	 * @param svgName    file name in {@value #SVG_DIR}, without {@code .svg}
	 * @param bitmapPath class-path location of the old bitmap, used when the SVG is missing,
	 *                   e.g. {@code "/object_properties.png"}
	 * @return the SVG icon, else the bitmap, else {@code null} if neither file exists
	 */
	public static ImageIcon icon(String svgName, String bitmapPath) {
		ImageIcon svg = SvgIcons.fromUrl(resource(SVG_DIR + svgName + ".svg"));
		if (svg != null) {
			return svg;
		}
		URL bitmap = Prowl2Icons.class.getResource(bitmapPath);
		return bitmap == null ? null : new ImageIcon(bitmap);
	}

	/** @return the icon for object properties (blue) */
	public static ImageIcon objectProperty() {
		return icon("object-properties", "/object_properties.png");
	}

	/** @return the icon for data properties (green) */
	public static ImageIcon dataProperty() {
		return icon("data-properties", "/data_properties.png");
	}

	/** @return the icon for annotation properties (orange) */
	public static ImageIcon annotationProperty() {
		return icon("annotation-properties", "/annotation_properties.png");
	}

	/** @return the icon for turning OWL properties into resident nodes */
	public static ImageIcon propertiesToNode() {
		return icon("properties2node", "/properties2node.png");
	}

	/**
	 * Looks a resource up with this class's loader, which under JPF is the plug-in's.
	 *
	 * @param path class-path location without a leading slash
	 * @return its URL, or {@code null}
	 */
	static URL resource(String path) {
		ClassLoader loader = Prowl2Icons.class.getClassLoader();
		return loader == null ? null : loader.getResource(path);
	}
}
