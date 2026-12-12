package unbbayes.tools;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * Makes the desktop app's icons from the UnBBayes brand mark (issue #1271).
 * <p>
 * The source of truth is {@code src/main/resources/icons/brand/unbbayes-mark.svg}, a copy of
 * {@code public/favicon.svg} in UnBBayes/unbbayes-site (logo C, the "pie with wings": a circle in
 * Brazil's green and blue, cut by Brasília's Plano Piloto axes, with a yellow node). Every bitmap is
 * rendered from it, never redrawn, so the app, the site and the web editor (#1269) show the same mark.
 * <p>
 * It writes, under {@code src/main/resources}:
 * <ul>
 * <li>{@code icons/brand/unbbayes-<n>.png} for n = 16, 32, 48, 64, 128, 256, 512, 1024: the window
 * and Dock icon sizes ({@code IconController#getUnBBayesIconImages()});</li>
 * <li>the old names, kept so nothing that loads them changes: {@code icons/unbbayes.png} (1024),
 * {@code img/logo.png} (1024), {@code img/logo_512.png} (512, also the MCP extension's icon) and
 * {@code img/logo_small.png} (160, the About dialog);</li>
 * <li>{@code img/logo_windows.ico}: 16 to 256 px, each a PNG entry (Windows Vista and later);</li>
 * <li>{@code target/unbbayes.iconset}: the macOS sizes, which {@code iconutil} turns into
 * {@code img/logo_mac.icns}.</li>
 * </ul>
 * Run from the repository root, after {@code mvn -o -q test-compile}:
 *
 * <pre>
 * java -Djava.awt.headless=true -cp "target/classes:target/test-classes:$(cat target/cp.txt)" unbbayes.tools.BrandIcons
 * iconutil -c icns target/unbbayes.iconset -o src/main/resources/img/logo_mac.icns
 * </pre>
 *
 * ({@code target/cp.txt} from {@code mvn -o -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt}.)
 * {@code BrandIconsTest} checks the committed files: sizes, colours and the ICO and ICNS headers.
 */
public class BrandIcons {

	/** The mark, as a class-path resource. */
	public static final String MARK = "/icons/brand/unbbayes-mark.svg";
	/** The sizes written as {@code icons/brand/unbbayes-<n>.png}. */
	public static final int[] SIZES = { 16, 32, 48, 64, 128, 256, 512, 1024 };
	/** The sizes in {@code logo_windows.ico}; 256 is the largest an ICO entry can say it is. */
	public static final int[] ICO_SIZES = { 16, 32, 48, 64, 128, 256 };

	private BrandIcons() {
	}

	/**
	 * Renders the mark into a square, transparent image.
	 *
	 * @param size the width and height in pixels
	 * @return the mark at that size
	 */
	public static BufferedImage render(int size) {
		URL url = BrandIcons.class.getResource(MARK);
		if (url == null) {
			throw new IllegalStateException(MARK + " is not on the class path");
		}
		FlatSVGIcon icon = new FlatSVGIcon(url).derive(size, size);
		BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			icon.paintIcon(null, g, 0, 0);
		} finally {
			g.dispose();
		}
		return image;
	}

	/**
	 * Writes an ICO file whose entries are PNG images (allowed since Windows Vista; smaller and
	 * sharper than BMP entries).
	 *
	 * @param images the images, each square and at most 256 px
	 * @param out    where to write; not closed
	 * @throws IOException if writing fails
	 */
	public static void writeIco(List<BufferedImage> images, OutputStream out) throws IOException {
		List<byte[]> pngs = new ArrayList<byte[]>();
		for (BufferedImage image : images) {
			if (image.getWidth() > 256 || image.getWidth() != image.getHeight()) {
				throw new IllegalArgumentException("ICO entries are square and at most 256 px");
			}
			ByteArrayOutputStream png = new ByteArrayOutputStream();
			ImageIO.write(image, "png", png);
			pngs.add(png.toByteArray());
		}
		// ICONDIR (6 bytes), then one 16-byte ICONDIRENTRY per image, then the image data
		ByteBuffer head = ByteBuffer.allocate(6 + 16 * images.size()).order(ByteOrder.LITTLE_ENDIAN);
		head.putShort((short) 0).putShort((short) 1).putShort((short) images.size());
		int offset = head.capacity();
		for (int i = 0; i < images.size(); i++) {
			int size = images.get(i).getWidth();
			head.put((byte) (size == 256 ? 0 : size)); // width; 0 means 256
			head.put((byte) (size == 256 ? 0 : size)); // height
			head.put((byte) 0); // no palette
			head.put((byte) 0); // reserved
			head.putShort((short) 1); // colour planes
			head.putShort((short) 32); // bits per pixel
			head.putInt(pngs.get(i).length);
			head.putInt(offset);
			offset += pngs.get(i).length;
		}
		out.write(head.array());
		for (byte[] png : pngs) {
			out.write(png);
		}
	}

	/**
	 * Writes every icon file (see the class comment).
	 *
	 * @param args optional: the repository root (default: the working directory)
	 * @throws IOException if a file cannot be written
	 */
	public static void main(String[] args) throws IOException {
		File root = new File(args.length > 0 ? args[0] : ".");
		File resources = new File(root, "src/main/resources");
		for (int size : SIZES) {
			write(render(size), new File(resources, "icons/brand/unbbayes-" + size + ".png"));
		}
		write(render(1024), new File(resources, "icons/unbbayes.png"));
		write(render(1024), new File(resources, "img/logo.png"));
		write(render(512), new File(resources, "img/logo_512.png"));
		write(render(160), new File(resources, "img/logo_small.png"));

		List<BufferedImage> ico = new ArrayList<BufferedImage>();
		for (int size : ICO_SIZES) {
			ico.add(render(size));
		}
		try (OutputStream out = Files.newOutputStream(new File(resources, "img/logo_windows.ico").toPath())) {
			writeIco(ico, out);
		}

		// the names iconutil expects: icon_<n>x<n>.png and icon_<n>x<n>@2x.png (twice the pixels)
		File iconset = new File(root, "target/unbbayes.iconset");
		iconset.mkdirs();
		for (int size : new int[] { 16, 32, 128, 256, 512 }) {
			write(render(size), new File(iconset, "icon_" + size + "x" + size + ".png"));
			write(render(size * 2), new File(iconset, "icon_" + size + "x" + size + "@2x.png"));
		}
		System.out.println("Wrote the icons; now run: iconutil -c icns " + iconset.getPath()
				+ " -o src/main/resources/img/logo_mac.icns");
	}

	private static void write(BufferedImage image, File file) throws IOException {
		file.getParentFile().mkdirs();
		ImageIO.write(image, "png", file);
	}
}
