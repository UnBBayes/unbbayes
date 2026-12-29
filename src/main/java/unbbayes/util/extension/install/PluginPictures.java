package unbbayes.util.extension.install;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import unbbayes.util.Debug;
import unbbayes.util.extension.install.PluginInstallException.Kind;

/**
 * Gets the screenshots of the plug-ins' pages (#4071): from inside UnBBayes, from those that were kept, or else from the internet. Nothing
 * is asked for before somebody opens a page.
 * <p>
 * <b>A picture is only shown, and only if it is what the list says:</b> its bytes, SHA-256, width and height. They are compared before it is
 * decoded, and only as a PNG. A kept one is compared again, because anybody can change a file in the home folder.
 * <p>
 * Every method can take long, so don't call it on the interface thread. <b>Not yet public API.</b>
 */
public final class PluginPictures {

	private static final long PNG = 0x89504E470D0A1A0AL;
	private static final long HEAD = 0x0000000D49484452L; // 13 bytes, IHDR

	private final PluginDownload download;
	private final Path kept;
	private final Collection<PluginPage> inside;
	/** the pictures inside UnBBayes, by SHA-256; null until somebody asks */
	private Map<String, String> paths;

	/**
	 * @param kept the folder for pictures that were loaded; null to keep none
	 * @param inside the texts that UnBBayes came with
	 */
	PluginPictures(PluginDownload download, File kept, Collection<PluginPage> inside) {
		this.download = download;
		this.kept = kept == null ? null : kept.toPath();
		this.inside = inside;
	}

	/** @return <code>~/.unbbayes/plugin-pictures</code>; null if the home folder is unknown */
	static File getFolder() {
		String home = System.getProperty("user.home");
		return home == null ? null : new File(new File(home, ".unbbayes"), "plugin-pictures");
	}

	/** @return the picture, if it is on this computer; null if the internet is needed */
	public BufferedImage find(PluginScreenshot wanted) {
		if (wanted.getPath() != null) {
			byte[] found = readInside(wanted.getPath());
			return found == null ? null : decode(found);
		}
		String path = getPaths().get(wanted.getSha256());
		byte[] found = path == null ? readKept(wanted) : readInside(path);
		return found == null || !fits(found, wanted) ? null : decode(found);
	}

	/**
	 * @return the picture, from this computer or from the internet
	 * @throws PluginInstallException {@link Kind#OFFLINE} or {@link Kind#DOWNLOAD_STOPPED}, and then it can work later; {@link Kind#WRONG_FILE}
	 *             if it isn't what the list says, and then the page is shown without it
	 */
	public BufferedImage get(PluginScreenshot wanted) throws PluginInstallException {
		BufferedImage found = find(wanted);
		if (found != null) {
			return found;
		}
		if (wanted.getPath() != null) { // only the list knows its address
			throw new PluginInstallException(Kind.OFFLINE, wanted + " isn't inside UnBBayes");
		}
		byte[] bytes = download.getPicture(wanted);
		BufferedImage picture = fits(bytes, wanted) ? decode(bytes) : null;
		if (picture == null) {
			throw new PluginInstallException(Kind.WRONG_FILE, wanted + " isn't the picture that the list says");
		}
		keep(bytes, wanted);
		return picture;
	}

	private synchronized Map<String, String> getPaths() {
		if (paths == null) {
			paths = new HashMap<String, String>();
			for (PluginPage page : inside) {
				for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
					for (PluginScreenshot each : page.getScreenshots(language)) {
						byte[] bytes = each.getPath() == null ? null : readInside(each.getPath());
						if (bytes != null) {
							paths.put(getSha256(bytes), each.getPath());
						}
					}
				}
			}
		}
		return paths;
	}

	private static String getSha256(byte[] bytes) {
		MessageDigest digest = PluginDownload.sha256();
		digest.update(bytes);
		return PluginDownload.hex(digest);
	}

	private static byte[] readInside(String path) {
		try (InputStream in = PluginPictures.class.getClassLoader().getResourceAsStream(path)) {
			return in == null ? null : in.readAllBytes();
		} catch (IOException e) {
			Debug.println(PluginPictures.class, "Can't read " + path, e);
			return null;
		}
	}

	private byte[] readKept(PluginScreenshot wanted) {
		Path file = getFile(wanted);
		try {
			return file == null || !Files.isRegularFile(file) || Files.size(file) != wanted.getSize() ? null : Files.readAllBytes(file);
		} catch (IOException e) {
			Debug.println(PluginPictures.class, "Can't read " + file, e);
			return null;
		}
	}

	private Path getFile(PluginScreenshot wanted) {
		return kept == null ? null : kept.resolve(wanted.getSha256() + ".png");
	}

	/** If that fails, the picture is loaded again the next time. */
	private void keep(byte[] bytes, PluginScreenshot wanted) {
		if (kept == null) {
			return;
		}
		Path part = null;
		try {
			Files.createDirectories(kept);
			part = Files.createTempFile(kept, "picture", ".part"); // another UnBBayes can load the same one
			Files.write(part, bytes);
			Files.move(part, getFile(wanted), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Debug.println(PluginPictures.class, "Can't keep " + wanted, e);
			try {
				if (part != null) {
					Files.deleteIfExists(part);
				}
			} catch (IOException again) {
				Debug.println(PluginPictures.class, "Can't delete " + part, again);
			}
		}
	}

	/** Compares everything that the list says, without decoding the picture. */
	private static boolean fits(byte[] bytes, PluginScreenshot wanted) {
		return bytes.length == wanted.getSize() && isPng(bytes) && number(bytes, 16) == wanted.getWidth() && number(bytes, 20) == wanted.getHeight()
				&& getSha256(bytes).equals(wanted.getSha256());
	}

	/** @return whether it begins as a PNG, with a width and a height that UnBBayes shows */
	private static boolean isPng(byte[] bytes) {
		return bytes.length > 24 && bytes.length <= PluginScreenshot.LARGEST && ByteBuffer.wrap(bytes).getLong() == PNG && ByteBuffer.wrap(bytes).getLong(8) == HEAD
				&& isShown(number(bytes, 16)) && isShown(number(bytes, 20));
	}

	private static boolean isShown(int length) {
		return length >= 1 && length <= PluginScreenshot.WIDEST;
	}

	private static int number(byte[] bytes, int at) {
		return ByteBuffer.wrap(bytes).getInt(at);
	}

	/** @return null if it can't be shown */
	private static BufferedImage decode(byte[] bytes) {
		if (!isPng(bytes)) {
			return null;
		}
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
		if (!readers.hasNext()) {
			return null;
		}
		ImageReader reader = readers.next();
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			reader.setInput(in, true, true);
			return reader.read(0);
		} catch (IOException | RuntimeException e) { // Java's reader answers some damaged files with others than IOException
			Debug.println(PluginPictures.class, "Can't show a picture", e);
			return null;
		} finally {
			reader.dispose();
		}
	}
}
