package unbbayes.ci.coverage;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Reads the class names from JaCoCo's execution data, the format JaCoCo's {@code ExecutionDataWriter} writes (format version 0x1007).
 * <p>
 * JaCoCo writes a class only when at least one of its probes was hit, so every name in the data is a class whose code
 * ran. The probes themselves (which lines) are skipped: the map works per class.
 */
final class ExecutedClasses {

	private static final int BLOCK_HEADER = 0x01;
	private static final int BLOCK_SESSION = 0x10;
	private static final int BLOCK_CLASS = 0x11;
	private static final char MAGIC = 0xC0C0;
	private static final char VERSION = 0x1007;

	private ExecutedClasses() {
	}

	/**
	 * @param in JaCoCo execution data
	 * @return the classes that ran, as in Java source with {@code $} for nested classes ({@code a.b.C$D})
	 * @throws IOException when the data is not in the expected format
	 */
	static SortedSet<String> read(InputStream in) throws IOException {
		DataInputStream d = new DataInputStream(in);
		SortedSet<String> names = new TreeSet<String>();
		for (int block = d.read(); block != -1; block = d.read()) {
			if (block == BLOCK_HEADER) {
				char magic = d.readChar();
				char version = d.readChar();
				if (magic != MAGIC || version != VERSION) {
					throw new IOException("not JaCoCo execution data of version 0x" + Integer.toHexString(VERSION));
				}
			} else if (block == BLOCK_SESSION) {
				d.readUTF(); // session id
				d.readLong(); // start
				d.readLong(); // dump
			} else if (block == BLOCK_CLASS) {
				d.readLong(); // class id
				names.add(d.readUTF().replace('/', '.'));
				int probes = varInt(d);
				for (int i = 0; i < probes; i += 8) {
					d.readByte();
				}
			} else {
				throw new IOException("unknown block 0x" + Integer.toHexString(block) + " in JaCoCo's execution data");
			}
		}
		return names;
	}

	/** Reads an integer stored seven bits at a time, lowest first. */
	private static int varInt(DataInputStream d) throws IOException {
		int value = 0;
		for (int shift = 0;; shift += 7) {
			int b = d.readUnsignedByte();
			value |= (b & 0x7F) << shift;
			if ((b & 0x80) == 0) {
				return value;
			}
		}
	}
}
