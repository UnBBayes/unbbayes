package unbbayes.io;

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
 * Writes a file so that it is either the old one or the complete new one, never half of the
 * new one (issue #1035). The savers of NET, DNE and XMLBIF used to write straight to the target:
 * an error in the middle (a node that fails to print, a full disk, a killed process) left a
 * truncated file where the user's network used to be.
 * <p>
 * The content goes to a temporary file in the same folder (so the last step can be a rename on
 * the same file system), which then replaces the target in one atomic move. If anything fails,
 * the temporary file is deleted and the target is left as it was.
 */
final class AtomicFileWrite {

	/** Writes the content to the file it is given. */
	interface Writer {
		void write(File file) throws IOException;
	}

	private AtomicFileWrite() {
	}

	/**
	 * Runs {@code writer} on a temporary file next to {@code target}, then moves it over
	 * {@code target}. The target is untouched if the writer, or the move, fails.
	 *
	 * @param target the file to create or replace
	 * @param writer writes the new content to the file it is given
	 * @throws FileNotFoundException if the folder of the target does not exist or cannot be written
	 * (what {@code new FileOutputStream(target)} threw before), or the final move fails
	 * @throws IOException whatever the writer throws
	 */
	static void write(File target, Writer writer) throws IOException {
		File absolute = target.getAbsoluteFile();
		File folder = absolute.getParentFile();
		if (folder == null || !folder.isDirectory() || !folder.canWrite()) {
			throw new FileNotFoundException(absolute + " (its folder does not exist or cannot be written)");
		}
		// a name nobody uses; the writer creates the file itself, so it gets the usual permissions (a
		// file made by Files.createTempFile would be readable by its owner only)
		Path temp = new File(folder, "." + absolute.getName() + "." + UUID.randomUUID() + ".tmp").toPath();
		try {
			writer.write(temp.toFile());
			keepPermissions(absolute.toPath(), temp);
			try {
				Files.move(temp, absolute.toPath(), StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				// some file systems cannot rename over a file atomically; replacing is still all-or-nothing enough
				Files.move(temp, absolute.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			// after a successful move the temporary file is gone; after a failure it is removed here
			Files.deleteIfExists(temp);
		}
	}

	/** The replaced file's permissions go to the new one, where the file system has any. */
	private static void keepPermissions(Path old, Path replacement) {
		try {
			if (Files.exists(old)) {
				Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(old);
				Files.setPosixFilePermissions(replacement, permissions);
			}
		} catch (UnsupportedOperationException | IOException e) {
			// not POSIX (Windows) or not allowed: the new file keeps the default permissions
		}
	}

	/**
	 * Like {@link #write}, for savers that can only throw {@link FileNotFoundException}: any other
	 * {@link IOException} (a failed move, a write error found after the stream closed) becomes one,
	 * with the original as its cause.
	 */
	static void writeOrNotFound(File target, Writer writer) throws FileNotFoundException {
		try {
			write(target, writer);
		} catch (FileNotFoundException e) {
			throw e;
		} catch (IOException e) {
			FileNotFoundException wrapped = new FileNotFoundException(target + " could not be saved: " + e.getMessage());
			wrapped.initCause(e);
			throw wrapped;
		}
	}
}
