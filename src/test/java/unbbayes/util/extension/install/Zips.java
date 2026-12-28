package unbbayes.util.extension.install;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Makes the ZIPs, and the list that names them, for the tests of this package. */
final class Zips {

	private Zips() {
	}

	/**
	 * @param namesAndTexts a name, then what is in the file; a folder ends with a slash and has any text
	 * @return the same bytes each time
	 */
	static byte[] zip(String... namesAndTexts) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			for (int i = 0; i < namesAndTexts.length; i += 2) {
				ZipEntry entry = new ZipEntry(namesAndTexts[i]);
				entry.setTime(1000000000000L); // always the same bytes, and so the same SHA-256, also when a second passes between two calls
				zip.putNextEntry(entry);
				if (!namesAndTexts[i].endsWith("/")) {
					zip.write(namesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
				}
				zip.closeEntry();
			}
		}
		return bytes.toByteArray();
	}

	/** Says in the ZIP's directory what kind of file the last entry is, as Unix writes it. Java can't do that. */
	static byte[] withModeOfLast(byte[] zip, int mode) {
		ByteBuffer buffer = ByteBuffer.wrap(zip.clone()).order(ByteOrder.LITTLE_ENDIAN);
		int at = zip.length - 4;
		while (buffer.getInt(at) != 0x02014b50) {
			at--;
		}
		buffer.putInt(at + 38, mode << 16);
		return buffer.array();
	}

	static String sha256(byte[] bytes) {
		MessageDigest digest = PluginDownload.sha256();
		digest.update(bytes);
		return PluginDownload.hex(digest);
	}

	/** One version for the list, without a file that could be downloaded. */
	static String version(String version, String unbbayes, String contains, String needs) {
		return version(version, unbbayes, contains, needs, "https://example.org/x.zip", new byte[1]);
	}

	static String version(String version, String unbbayes, String contains, String needs, String file, byte[] zip) {
		return "{'version': '" + version + "', 'unbbayes': " + from(unbbayes) + ", 'contains': {" + contains + "}, 'needs': {" + needs
				+ "}, 'file': '" + file + "', 'size': " + zip.length + ", 'sha256': '" + sha256(zip) + "'}";
	}

	static String from(String version) {
		return "{'from': '" + version + "', 'sameMajor': true}";
	}

	static String list(String plugins) {
		return ("{'format': 1, 'plugins': {" + plugins + "}}").replace('\'', '"');
	}
}
