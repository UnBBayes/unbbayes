package unbbayes.util.extension.install;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.NoRouteToHostException;
import java.net.URI;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

import unbbayes.util.extension.install.PluginInstallException.Kind;

/**
 * Asks the internet for the list of plug-ins and for their files.
 * <p>
 * <b>The addresses are fixed,</b> and no setting changes them: the list is at {@value #LIST}, and a file comes only from the releases at
 * {@value #RELEASES}. A screenshot is at {@value #PICTURES}, under its SHA-256. The list can't change that either: another address in it is refused before anything is asked for there. GitHub
 * sends a download on to a server of its own. That is followed, as long as it stays encrypted, and the SHA-256 is still compared.
 * <p>
 * Nothing about the user or the installed plug-ins is sent.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginDownload {

	static final String LIST = "https://unbbayes.org/unbbayes/plugins.json";
	static final String RELEASES = "https://github.com/UnBBayes/unbbayes/releases/download/";
	static final String PICTURES = "https://unbbayes.org/unbbayes/plugin-pages/";

	/** The tag of the release, which can have a slash, and the name of the ZIP. No part begins with a dot, and nothing is encoded. */
	private static final Pattern FILE = Pattern.compile("([A-Za-z0-9][A-Za-z0-9._+-]*/)+[A-Za-z0-9][A-Za-z0-9._+-]*\\.zip");

	private static final int TIMEOUT_MILLIS = 30000;
	private static final int MOST_REDIRECTS = 5;
	private static final int LARGEST_LIST = 20 * 1024 * 1024;

	private final String list;
	private final String releases;
	private final String pictures;

	public PluginDownload() {
		this(LIST, RELEASES, PICTURES);
	}

	/** For tests with a server on this computer. It isn't public, so nothing else can choose another address. */
	PluginDownload(String list, String releases) {
		this(list, releases, releases + "pictures/");
	}

	private PluginDownload(String list, String releases, String pictures) {
		this.list = list;
		this.releases = releases;
		this.pictures = pictures;
	}

	/** Hears how far a download is, and can stop it. */
	public interface Progress {
		/**
		 * @param done bytes so far
		 * @param total bytes of the whole file
		 * @return false to cancel
		 */
		boolean update(long done, long total);
	}

	/**
	 * @return the list, whole. It is never empty: see {@link PluginList}
	 * @throws PluginInstallException {@link Kind#OFFLINE}, {@link Kind#LIST_UNREADABLE}, also if there is nothing at the address, or
	 *             {@link Kind#LIST_TOO_NEW}
	 */
	public PluginList readList() throws PluginInstallException {
		HttpURLConnection connection = open(list, Kind.LIST_UNREADABLE);
		try (InputStream in = connection.getInputStream()) {
			ByteArrayOutputStream all = new ByteArrayOutputStream();
			byte[] part = new byte[8192];
			for (int read = in.read(part); read >= 0; read = in.read(part)) {
				all.write(part, 0, read);
				if (all.size() > LARGEST_LIST) {
					throw new PluginInstallException(Kind.LIST_UNREADABLE, "The list of plug-ins has more than " + LARGEST_LIST + " bytes");
				}
			}
			return PluginList.read(new String(all.toByteArray(), StandardCharsets.UTF_8));
		} catch (PluginInstallException e) {
			throw e;
		} catch (IOException e) {
			throw new PluginInstallException(Kind.LIST_UNREADABLE, "The list of plug-ins stopped: " + e, e);
		} finally {
			connection.disconnect();
		}
	}

	/** Refuses an address that isn't in UnBBayes's releases, whatever its SHA-256 is. */
	void check(PluginRelease release) throws PluginInstallException {
		String file = release.getFile();
		if (!file.startsWith(releases) || !FILE.matcher(file.substring(releases.length())).matches()) {
			throw new PluginInstallException(Kind.ADDRESS_REFUSED, release + ": only files from " + releases + " are used, not " + file);
		}
	}

	/**
	 * Downloads a ZIP and compares it with the list.
	 * @param to gets the bytes. If there is an exception, whoever made it deletes what is there
	 * @param progress null if nobody wants to know
	 * @throws PluginInstallException {@link Kind#ADDRESS_REFUSED}, {@link Kind#OFFLINE}, {@link Kind#DOWNLOAD_STOPPED},
	 *             {@link Kind#CANCELED}, {@link Kind#WRONG_FILE} or, if <code>to</code> can't be written, {@link Kind#NOT_SAVED}
	 */
	void download(PluginRelease release, OutputStream to, Progress progress) throws PluginInstallException {
		check(release);
		MessageDigest digest = sha256();
		long done = 0;
		tell(release, progress, 0);
		HttpURLConnection connection = open(release.getFile(), Kind.DOWNLOAD_STOPPED);
		try (InputStream in = connection.getInputStream()) {
			byte[] part = new byte[65536];
			for (int read = in.read(part); read >= 0; read = in.read(part)) {
				done += read;
				if (done > release.getSize()) {
					throw new PluginInstallException(Kind.WRONG_FILE, release + ": the file is longer than the published one, which has "
							+ release.getSize() + " bytes");
				}
				digest.update(part, 0, read);
				try {
					to.write(part, 0, read);
				} catch (IOException e) {
					throw new PluginInstallException(Kind.NOT_SAVED, release + ": " + e.getMessage(), e);
				}
				tell(release, progress, done);
			}
		} catch (PluginInstallException e) {
			throw e;
		} catch (IOException e) {
			throw new PluginInstallException(Kind.DOWNLOAD_STOPPED, release + " stopped after " + done + " bytes: " + e, e);
		} finally {
			connection.disconnect();
		}
		if (done < release.getSize() && connection.getContentLengthLong() != done) {
			throw new PluginInstallException(Kind.DOWNLOAD_STOPPED, release + " stopped after " + done + " of " + release.getSize() + " bytes");
		}
		String found = hex(digest);
		if (!found.equals(release.getSha256())) {
			throw new PluginInstallException(Kind.WRONG_FILE, release + ": the SHA-256 is " + found + ", and the published one is "
					+ release.getSha256());
		}
	}

	/** @return the page of the release that has this file, for the browser; null if the file isn't in our releases */
	URI getPage(PluginRelease release) {
		String file = release.getFile();
		int end = file.lastIndexOf('/');
		if (!file.startsWith(releases) || end <= releases.length()) {
			return null;
		}
		return URI.create(RELEASES.replace("/download/", "/tag/") + file.substring(releases.length(), end));
	}

	/**
	 * @return the file at its address, not yet compared with the list
	 * @throws PluginInstallException {@link Kind#OFFLINE}, {@link Kind#DOWNLOAD_STOPPED}, or {@link Kind#WRONG_FILE} as soon as it is longer
	 *             than the list says
	 */
	byte[] getPicture(PluginScreenshot wanted) throws PluginInstallException {
		HttpURLConnection connection = open(pictures + wanted.getSha256() + ".png", Kind.DOWNLOAD_STOPPED);
		try (InputStream in = connection.getInputStream()) {
			byte[] all = in.readNBytes(wanted.getSize() + 1);
			if (all.length > wanted.getSize()) {
				throw new PluginInstallException(Kind.WRONG_FILE, wanted + " has more than " + wanted.getSize() + " bytes");
			}
			return all;
		} catch (PluginInstallException e) {
			throw e;
		} catch (IOException e) {
			throw new PluginInstallException(Kind.DOWNLOAD_STOPPED, wanted + " stopped: " + e, e);
		} finally {
			connection.disconnect();
		}
	}

	private static void tell(PluginRelease release, Progress progress, long done) throws PluginInstallException {
		if (progress != null && !progress.update(done, release.getSize())) {
			throw new PluginInstallException(Kind.CANCELED, release + ": canceled after " + done + " bytes");
		}
	}

	/**
	 * @param otherwise what it is called when it isn't the internet as a whole that is missing
	 * @return an answer with the status 200. Redirects are followed here, because Java doesn't say where one leads before it goes there
	 */
	private static HttpURLConnection open(String address, Kind otherwise) throws PluginInstallException {
		try {
			URL url = new URL(address);
			String protocol = url.getProtocol();
			for (int i = 0; i <= MOST_REDIRECTS; i++) {
				HttpURLConnection connection = (HttpURLConnection) url.openConnection();
				connection.setInstanceFollowRedirects(false);
				connection.setUseCaches(false);
				connection.setConnectTimeout(TIMEOUT_MILLIS);
				connection.setReadTimeout(TIMEOUT_MILLIS);
				int status = connection.getResponseCode();
				if (status == HttpURLConnection.HTTP_OK) {
					return connection;
				}
				String next = connection.getHeaderField("Location");
				connection.disconnect();
				if (status / 100 != 3 || next == null) {
					throw new PluginInstallException(otherwise, address + " answered with the status " + status);
				}
				url = new URL(url, next);
				if (!url.getProtocol().equals(protocol)) {
					throw new PluginInstallException(otherwise, address + " leads to " + url.getProtocol() + ", which isn't followed");
				}
			}
			throw new PluginInstallException(otherwise, address + " leads from one address to the next without an end");
		} catch (PluginInstallException e) {
			throw e;
		} catch (IOException e) {
			throw new PluginInstallException(isOffline(e) ? Kind.OFFLINE : otherwise, address + ": " + e, e);
		} catch (RuntimeException e) { // Java's answer to an address with an impossible port, for example
			throw new PluginInstallException(otherwise, address + ": " + e, e);
		}
	}

	private static boolean isOffline(IOException e) {
		return e instanceof UnknownHostException || e instanceof NoRouteToHostException
				|| e.getMessage() != null && e.getMessage().startsWith("Network is ");
	}

	static MessageDigest sha256() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e); // every Java has it
		}
	}

	static String hex(MessageDigest digest) {
		StringBuilder text = new StringBuilder();
		for (byte each : digest.digest()) {
			text.append(String.format("%02x", each));
		}
		return text.toString();
	}
}
