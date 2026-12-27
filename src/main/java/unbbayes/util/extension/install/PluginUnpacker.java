package unbbayes.util.extension.install;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

import unbbayes.util.extension.install.PluginInstallException.Kind;

/**
 * Unpacks the ZIP of a plug-in into a new folder, and only there. <b>It refuses the whole ZIP</b> for one name that points outside or
 * that not every system can have, for a link, and when there is more in it than a plug-in can have. All names are looked at before
 * the first file is written; how large the files are shows only while they are written, because a ZIP can lie about that.
 */
final class PluginUnpacker {

	/** The largest plug-in of 2026 has 120 MB and 710 files. */
	static final long MOST_BYTES = 1024L * 1024 * 1024;
	static final int MOST_ENTRIES = 20000;

	/** What Windows doesn't allow in a name, which includes the backslash and the colon of a drive. */
	private static final Pattern NOT_IN_A_NAME = Pattern.compile("[\\x00-\\x1f\\x7f<>:\"|?*\\\\]");
	private static final Pattern DEVICE = Pattern.compile("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?");

	/** The bits for the kind of a file in Unix, where it is a link, and which of them are ordinary. */
	private static final int TYPE = 0170000;
	private static final int FOLDER = 0040000;
	private static final int FILE = 0100000;

	private static final int END = 0x06054b50;
	private static final int END_LENGTH = 22;
	private static final int ENTRY = 0x02014b50;
	private static final int ENTRY_LENGTH = 46;

	private final long mostBytes;
	private final int mostEntries;

	PluginUnpacker() {
		this(MOST_BYTES, MOST_ENTRIES);
	}

	/** For tests with small limits. */
	PluginUnpacker(long mostBytes, int mostEntries) {
		this.mostBytes = mostBytes;
		this.mostEntries = mostEntries;
	}

	/**
	 * @param into an empty folder. If there is an exception, whoever made it deletes it
	 * @return the SHA-256 of each file, by its name in the ZIP
	 * @throws PluginInstallException {@link Kind#UNSAFE_FILE} or {@link Kind#NOT_SAVED}
	 */
	Map<String, String> unpack(Path zip, Path into) throws PluginInstallException {
		Map<String, String> files = new TreeMap<String, String>();
		try (ZipFile file = new ZipFile(zip.toFile())) {
			if (file.size() > mostEntries) {
				throw unsafe("it has " + file.size() + " files, and the limit is " + mostEntries);
			}
			refuseLinks(zip, file.size());
			checkNames(file);
			long left = mostBytes;
			for (ZipEntry entry : Collections.list(file.entries())) {
				Path target = into.resolve(entry.getName()).normalize();
				if (!target.startsWith(into) || target.equals(into)) { // checkNames has refused it; this is the last door
					throw unsafe("\"" + entry.getName() + "\" points outside");
				}
				if (entry.isDirectory()) {
					Files.createDirectories(target);
					continue;
				}
				Files.createDirectories(target.getParent());
				MessageDigest digest = PluginDownload.sha256();
				left -= write(file, entry, target, left, digest);
				files.put(entry.getName(), PluginDownload.hex(digest));
			}
		} catch (PluginInstallException e) {
			throw e;
		} catch (ZipException | IllegalArgumentException e) { // the second one is for a name in an unknown encoding
			throw new PluginInstallException(Kind.UNSAFE_FILE, "The ZIP can't be read: " + e.getMessage(), e);
		} catch (IOException e) {
			throw new PluginInstallException(Kind.NOT_SAVED, "Not unpacked: " + e, e);
		}
		return files;
	}

	private long write(ZipFile file, ZipEntry entry, Path target, long most, MessageDigest digest) throws IOException {
		long written = 0;
		try (InputStream in = file.getInputStream(entry); OutputStream out = create(target)) {
			byte[] part = new byte[65536];
			for (int read = in.read(part); read >= 0; read = in.read(part)) {
				written += read;
				if (written > most) {
					throw unsafe("unpacked, it has more than " + mostBytes + " bytes");
				}
				digest.update(part, 0, read);
				out.write(part, 0, read);
			}
		}
		return written;
	}

	/** Tests replace it, for a disk that is full. */
	OutputStream create(Path target) throws IOException {
		return Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
	}

	private static PluginInstallException unsafe(String why) {
		return new PluginInstallException(Kind.UNSAFE_FILE, "The ZIP isn't unpacked: " + why);
	}

	/** Each file is in the folder of a plug-in, and no two names are the same file on a disk that ignores capitals. */
	private static void checkNames(ZipFile zip) throws PluginInstallException {
		Set<String> files = new HashSet<String>();
		Set<String> folders = new HashSet<String>();
		boolean isPlugin = false;
		for (ZipEntry entry : Collections.list(zip.entries())) {
			String name = entry.getName();
			String path = entry.isDirectory() ? name.substring(0, name.length() - 1) : name;
			String[] parts = path.split("/", -1);
			for (String part : parts) {
				if (part.isEmpty() || part.endsWith(".") || part.endsWith(" ") || NOT_IN_A_NAME.matcher(part).find()
						|| DEVICE.matcher(part).matches()) { // "." and ".." end with a dot; an address that begins with / has an empty part
					throw unsafe("the name \"" + name + "\" isn't allowed");
				}
			}
			if (parts.length == 1 && !entry.isDirectory()) {
				throw unsafe("\"" + name + "\" isn't in the folder of a plug-in");
			}
			isPlugin |= parts.length == 2 && parts[1].equals("plugin.xml") && !entry.isDirectory();
			String same = path.toLowerCase(Locale.ROOT);
			if (!entry.isDirectory() && !files.add(same)) {
				throw unsafe("\"" + name + "\" is in it twice");
			}
			for (int end = entry.isDirectory() ? same.length() : same.lastIndexOf('/'); end > 0; end = same.lastIndexOf('/', end - 1)) {
				folders.add(same.substring(0, end));
			}
		}
		folders.retainAll(files);
		if (!folders.isEmpty()) {
			throw unsafe("\"" + folders.iterator().next() + "\" is a file and a folder");
		}
		if (!isPlugin) {
			throw unsafe("there is no plug-in in it");
		}
	}

	/**
	 * Java's own reader doesn't say which entries are links, and would write them as files. So this reads the kind of each entry from the
	 * directory at the end of the ZIP, and refuses everything but files and folders.
	 * @param entries how many Java found: both have to see the same ZIP
	 */
	private static void refuseLinks(Path zip, int entries) throws IOException {
		try (RandomAccessFile file = new RandomAccessFile(zip.toFile(), "r")) {
			long length = file.length();
			byte[] last = new byte[(int) Math.min(length, END_LENGTH + 0xffff)]; // a comment can stand after it
			file.seek(length - last.length);
			file.readFully(last);
			ByteBuffer end = ByteBuffer.wrap(last).order(ByteOrder.LITTLE_ENDIAN);
			int at = last.length - END_LENGTH;
			while (at >= 0 && !(end.getInt(at) == END && at + END_LENGTH + (end.getShort(at + 20) & 0xffff) == last.length)) {
				at--;
			}
			if (at < 0) {
				throw unsafe("it has no end");
			}
			long size = end.getInt(at + 12) & 0xffffffffL;
			long start = length - last.length + at - size;
			if ((end.getShort(at + 10) & 0xffff) != entries || start != (end.getInt(at + 16) & 0xffffffffL) || size > Integer.MAX_VALUE / 2) {
				throw unsafe("its directory isn't as it should be");
			}
			byte[] all = new byte[(int) size];
			file.seek(start);
			file.readFully(all);
			ByteBuffer directory = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
			int found = 0;
			for (int entry = 0; entry < all.length; found++) {
				if (entry + ENTRY_LENGTH > all.length || directory.getInt(entry) != ENTRY) {
					throw unsafe("its directory isn't as it should be");
				}
				int type = directory.getInt(entry + 38) >>> 16 & TYPE;
				if (type != 0 && type != FILE && type != FOLDER) { // 0 is from a system without these bits
					throw unsafe("there is a link in it, or something else that isn't a file or a folder");
				}
				entry += ENTRY_LENGTH + (directory.getShort(entry + 28) & 0xffff) + (directory.getShort(entry + 30) & 0xffff)
						+ (directory.getShort(entry + 32) & 0xffff);
			}
			if (found != entries) {
				throw unsafe("its directory isn't as it should be");
			}
		}
	}
}
