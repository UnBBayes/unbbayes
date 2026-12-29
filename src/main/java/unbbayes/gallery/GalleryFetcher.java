package unbbayes.gallery;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownHostException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.GZIPInputStream;

import unbbayes.gallery.GalleryException.Kind;

/**
 * Downloads a gallery model from its source on the user's own machine, checks it against the catalogue's pinned
 * SHA-256, unpacks it and writes the network file (issue #1801). Nothing is opened, and no file is written, unless the
 * pin matches: a mismatch means the source changed the file, and the catalogue has to be re-checked first.
 *
 * <p>Limits: https only, 4 MB downloaded, 64 MB unpacked (the same as the importer in {@code tools/gallery}). A free URL
 * (an entry without a pin) is fetched the same way but not checked; the caller warns the user.</p>
 */
public class GalleryFetcher {

	/** Largest download, in bytes. */
	public static final long MAX_DOWNLOAD = 4L * 1024 * 1024;
	/** Largest unpacked file, in bytes. */
	public static final long MAX_UNPACKED = 64L * 1024 * 1024;

	private final boolean allowPlainHttp;
	private final int timeoutMillis;

	/** A fetcher that accepts https addresses only. */
	public GalleryFetcher() {
		this(false, 20000);
	}

	/**
	 * @param allowPlainHttp true only in tests, which serve files from a local HTTP server
	 * @param timeoutMillis connect and read timeout
	 */
	public GalleryFetcher(boolean allowPlainHttp, int timeoutMillis) {
		this.allowPlainHttp = allowPlainHttp;
		this.timeoutMillis = timeoutMillis;
	}

	/** Progress of a download. */
	public interface Progress {
		/** @param read bytes read so far; @param total bytes expected, or -1 when the source did not say. @return false to cancel. */
		boolean update(long read, long total);
	}

	/**
	 * Downloads, checks and unpacks an entry's file into {@code target}.
	 *
	 * @param entry the model, with its address and pin (a null pin skips the check)
	 * @param target the file to write; written atomically only when every check has passed
	 * @param progress may be null
	 * @return {@code target}
	 */
	public File fetch(GalleryEntry entry, File target, Progress progress) throws IOException {
		// one of our own copies that is no longer there was taken out; at another source the page may only be broken
		byte[] downloaded = download(entry.getUrl(), progress, entry.getChanges() == null ? Kind.SOURCE_DOWN : Kind.GONE);
		if (entry.getSha256() != null) {
			String actual = sha256(downloaded);
			if (!actual.equals(entry.getSha256())) {
				throw new GalleryException(Kind.CHECKSUM_MISMATCH, entry.getTitle() + ": the file at the source is not the one the "
						+ "gallery expects (expected SHA-256 " + entry.getSha256() + ", got " + actual + "). Nothing was opened.");
			}
		}
		byte[] network = unpack(downloaded, entry.getUrl());
		File tmp = new File(target.getParentFile(), target.getName() + ".part");
		try {
			try (OutputStream out = new FileOutputStream(tmp)) {
				out.write(network);
			}
			java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} finally {
			tmp.delete(); // nothing is left behind when the write or the move failed (after a move it is already gone)
		}
		return target;
	}

	/** Fetches the bytes of an address, with the limits above. */
	byte[] download(String address, Progress progress) throws IOException {
		return download(address, progress, Kind.SOURCE_DOWN);
	}

	private byte[] download(String address, Progress progress, Kind notThere) throws IOException {
		URL url = new URL(address);
		boolean https = "https".equalsIgnoreCase(url.getProtocol());
		if (!https && !(allowPlainHttp && "http".equalsIgnoreCase(url.getProtocol()))) {
			throw new GalleryException(Kind.BAD_ADDRESS, "Only https addresses are allowed: " + address);
		}
		HttpURLConnection c;
		try {
			c = (HttpURLConnection) url.openConnection();
			c.setConnectTimeout(timeoutMillis);
			c.setReadTimeout(timeoutMillis);
			c.setInstanceFollowRedirects(true);
			int status = c.getResponseCode();
			if (status != 200) {
				throw new GalleryException(status == 404 || status == 410 ? notThere : Kind.SOURCE_DOWN, "The source answered " + status + ": " + address);
			}
		} catch (UnknownHostException e) {
			throw new GalleryException(Kind.OFFLINE, "No network connection (" + e.getMessage() + ")", e);
		} catch (GalleryException e) {
			throw e;
		} catch (javax.net.ssl.SSLException e) {
			throw new GalleryException(Kind.SOURCE_DOWN, "The secure connection to the source failed (" + e.getMessage() + "): " + address, e);
		} catch (IOException e) {
			// timeouts, refused connections, a connection closed before the headers, and anything else the JDK reports
			throw new GalleryException(Kind.SOURCE_DOWN, "The source did not answer: " + address + " (" + e + ")", e);
		}
		if (!https && !allowPlainHttp || (https && !"https".equalsIgnoreCase(c.getURL().getProtocol()))) {
			throw new GalleryException(Kind.BAD_ADDRESS, "The source redirected to a non-https address: " + c.getURL());
		}
		long total = c.getContentLengthLong();
		if (total > MAX_DOWNLOAD) {
			throw new GalleryException(Kind.TOO_LARGE, "The file is " + total + " bytes; the limit is " + MAX_DOWNLOAD);
		}
		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		try (InputStream in = c.getInputStream()) {
			byte[] chunk = new byte[8192];
			int n;
			long read = 0;
			while ((n = in.read(chunk)) > 0) {
				read += n;
				if (read > MAX_DOWNLOAD) {
					throw new GalleryException(Kind.TOO_LARGE, "The download is over the limit of " + MAX_DOWNLOAD + " bytes");
				}
				buffer.write(chunk, 0, n);
				if (progress != null && !progress.update(read, total)) {
					throw new GalleryException(Kind.CANCELLED, "Cancelled");
				}
			}
		} catch (GalleryException e) {
			throw e;
		} catch (IOException e) {
			throw new GalleryException(Kind.SOURCE_DOWN, "The download broke off: " + e.getMessage(), e);
		}
		return buffer.toByteArray();
	}

	/** Unpacks gzip bytes (an address ending in .gz); other bytes are returned as they are. */
	static byte[] unpack(byte[] bytes, String address) throws IOException {
		if (!address.endsWith(".gz")) {
			return bytes;
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
			byte[] chunk = new byte[8192];
			int n;
			long total = 0;
			while ((n = in.read(chunk)) > 0) {
				total += n;
				if (total > MAX_UNPACKED) {
					throw new GalleryException(Kind.TOO_LARGE, "The file unpacks to more than " + MAX_UNPACKED + " bytes");
				}
				out.write(chunk, 0, n);
			}
		} catch (java.util.zip.ZipException e) {
			throw new GalleryException(Kind.UNREADABLE, "The file is not a valid gzip file", e);
		}
		return out.toByteArray();
	}

	/** @return the lower-case hex SHA-256 of the bytes. */
	public static String sha256(byte[] bytes) {
		try {
			byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
			StringBuilder sb = new StringBuilder();
			for (byte b : d) {
				sb.append(String.format("%02x", b));
			}
			return sb.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
