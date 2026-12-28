package unbbayes.util.extension.install;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Everything that the exchange of plug-ins changes on the disk goes through here, each time as one step that is done or not done, and
 * never half done. Tests stop the program before and after each of these steps.
 * <p>
 * That is for a program that is stopped. If the power fails, what was written is on the disk, but a new name may not be: Java can't force a
 * folder to the disk on every system.
 */
class Disk {

	/** A virus scanner on Windows holds a new file for a moment. */
	private static final int TRIES = 5;
	private static final long PAUSE_MS = 100;

	/**
	 * Moves a file or a whole folder, by giving it another name on the same disk. Windows refuses that while a file in it is open.
	 * @throws IOException if nothing was moved
	 */
	void move(Path from, Path to) throws IOException {
		if (Files.exists(to, LinkOption.NOFOLLOW_LINKS)) { // an empty folder would be replaced on some systems
			throw new FileAlreadyExistsException(to.toString());
		}
		if (!Files.exists(from, LinkOption.NOFOLLOW_LINKS)) {
			throw new FileNotFoundException(from.toString());
		}
		rename(from, to);
	}

	/** Writes a small file. After a stop, the old content is there or the new one. */
	void write(Path file, String text) throws IOException {
		Path part = file.resolveSibling(file.getFileName() + ".part");
		try (FileChannel out = FileChannel.open(part, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
			ByteBuffer bytes = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
			while (bytes.hasRemaining()) {
				out.write(bytes);
			}
			flush(out);
		}
		rename(part, file);
	}

	/** It is on the disk before anything relies on it, also if the power fails. Slow, so tests that write very often leave it out. */
	void flush(FileChannel file) throws IOException {
		file.force(true);
	}

	/** Copies one file to another disk, and it is there when this returns. A link is copied as a link. */
	void copy(Path from, Path to) throws IOException {
		if (Files.isSymbolicLink(from)) {
			Files.createSymbolicLink(to, Files.readSymbolicLink(from));
			return;
		}
		Files.copy(from, to);
		try (FileChannel out = FileChannel.open(to, StandardOpenOption.WRITE)) {
			flush(out);
		}
		Files.setLastModifiedTime(to, Files.getLastModifiedTime(from));
	}

	/** Deletes a file, a link or an empty folder. It is no error if it isn't there. */
	void delete(Path file) throws IOException {
		Files.deleteIfExists(file);
	}

	private static void rename(Path from, Path to) throws IOException {
		for (int i = 1;; i++) {
			try {
				Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
				return;
			} catch (AtomicMoveNotSupportedException e) { // another disk, and that doesn't change
				throw e;
			} catch (IOException e) {
				if (i == TRIES) {
					throw e;
				}
			}
			try {
				Thread.sleep(PAUSE_MS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IOException("interrupted", e);
			}
		}
	}
}
