package unbbayes.io.mebn.owlapi;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps the user's old file when a save fails (issue #3242). MEBN has a similar class since 1.23.2, but this plug-in also
 * runs with older ones. It also can't work the same way: a new ontology is named after the file it is saved to, so the savers
 * of this plug-in, and those that extend them, must be given the real file and not a temporary one.
 */
public final class KeepOldFile {

	/** Writes the file it is given. */
	public interface Writer {
		void write(File file) throws IOException;
	}

	/** Any step of a save. */
	public interface Step {
		void run() throws IOException;
	}

	private KeepOldFile() {
	}

	/**
	 * Writes a file beside the target, which replaces the target only when it is complete.
	 *
	 * @throws FileNotFoundException if the target or its folder can't be written
	 * @throws IOException whatever the writer throws, or a failed replacement. The old file is as it was
	 */
	public static void write(File target, Writer writer) throws IOException {
		Path destination = destination(target);
		Path written = beside(destination);
		try {
			writer.write(written.toFile());
			if (Files.exists(destination)) {
				keepPermissions(destination, written);
			}
			move(written, destination);
		} finally {
			Files.deleteIfExists(written);
		}
	}

	/**
	 * Runs a step that writes the file, and more. If the step fails, the old file is put back, or a new one is taken away.
	 *
	 * @throws IOException whatever the step throws
	 */
	public static void restoreIfFails(File file, Step step) throws IOException {
		Path destination = destination(file);
		Path old = Files.exists(destination) ? beside(destination) : null;
		boolean done = false;
		try {
			if (old != null) {
				Files.copy(destination, old, StandardCopyOption.COPY_ATTRIBUTES);
			}
			step.run();
			done = true;
		} finally {
			if (old == null) {
				if (!done) {
					Files.deleteIfExists(destination);
				}
			} else if (done || !Files.exists(old)) {
				Files.deleteIfExists(old);
			} else {
				move(old, destination);
			}
		}
	}

	/** @return the file to replace: what a link points to, so that the link stays */
	private static Path destination(File file) throws IOException {
		File absolute = file.getAbsoluteFile();
		File folder = absolute.getParentFile();
		if (folder == null || !folder.isDirectory() || !folder.canWrite()) {
			throw new FileNotFoundException(absolute + " (its folder does not exist or cannot be written)");
		}
		if (!absolute.exists()) {
			return absolute.toPath();
		}
		if (!absolute.isFile() || !absolute.canWrite()) {
			throw new FileNotFoundException(absolute + " (it cannot be written)");
		}
		return absolute.toPath().toRealPath();
	}

	private static Path beside(Path file) {
		return file.resolveSibling(".unbbayes-save-" + UUID.randomUUID());
	}

	private static void move(Path from, Path to) throws IOException {
		try {
			Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** The new file gets the old one's permissions, where the file system has any. */
	private static void keepPermissions(Path old, Path replacement) {
		try {
			Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(old);
			Files.setPosixFilePermissions(replacement, permissions);
		} catch (UnsupportedOperationException | IOException e) {
			// not POSIX (Windows), or not allowed: the new file keeps the usual permissions
		}
	}
}
