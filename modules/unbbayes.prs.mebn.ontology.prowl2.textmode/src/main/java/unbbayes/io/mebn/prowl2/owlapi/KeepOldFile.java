package unbbayes.io.mebn.prowl2.owlapi;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;

import unbbayes.io.mebn.exceptions.IOMebnException;

/**
 * Keeps the user's old file when a save fails (issue #3256). The PR-OWL 2 plug-in and MEBN have similar classes, but this
 * plug-in runs without the first and with older versions of the second. It can't work as MEBN's does, with a folder for the new
 * files: a new ontology is named after the file it is saved to, so the savers must be given the real file.
 */
public final class KeepOldFile {

	/** The key of the message that a file can't be replaced. */
	static final String NOT_REPLACED = "FileNotReplaced";
	/** The key of the message that says where an old file is that can't be put back. */
	static final String KEPT = "OldFileKept";

	/** Writes the content of a file. */
	public interface Writer {
		void write(OutputStream out) throws IOException;
	}

	/** Any step of a save. */
	public interface Step {
		void run() throws IOException;
	}

	/** Moves one file over another. */
	interface Mover {
		void move(Path from, Path to) throws IOException;
	}

	/**
	 * Remembers a failed write. OWL API and {@link java.io.PrintStream} don't report one, so that a full disk would look like a
	 * complete file.
	 */
	private static final class Remembering extends FilterOutputStream {
		private IOException failure;

		Remembering(OutputStream out) {
			super(out);
		}

		@Override
		public void write(int b) throws IOException {
			write(new byte[] { (byte) b }, 0, 1);
		}

		@Override
		public void write(byte[] bytes, int offset, int length) throws IOException {
			try {
				out.write(bytes, offset, length);
			} catch (IOException e) {
				failure = failure == null ? e : failure;
				throw e;
			}
		}

		@Override
		public void close() throws IOException { // a network drive can report a full disk only here
			try {
				super.close();
			} catch (IOException e) {
				failure = failure == null ? e : failure;
				throw e;
			}
		}
	}

	private KeepOldFile() {
	}

	/**
	 * Writes a file beside the target, which replaces the target only when it is complete.
	 *
	 * @throws FileNotFoundException if the target or its folder can't be written
	 * @throws IOException whatever the writer throws, a write that failed, or a failed replacement. The old file is as it was
	 */
	public static void write(File target, Writer writer) throws IOException {
		write(target, writer, FileOutputStream::new, KeepOldFile::move);
	}

	/** Opens the new file. */
	interface Opener {
		OutputStream open(File file) throws IOException;
	}

	/** The same, with another way to open and to move the files, for the tests. */
	static void write(File target, Writer writer, Opener opener, Mover mover) throws IOException {
		Path destination = destination(target);
		Path written = beside(destination);
		try {
			Remembering out = new Remembering(opener.open(written.toFile()));
			try (Remembering toClose = out) {
				writer.write(toClose);
			}
			if (out.failure != null) {
				throw new IOException(target + " : the file could not be written completely", out.failure);
			}
			boolean hadOld = Files.exists(destination);
			if (hadOld) {
				keepPermissions(destination, written);
			}
			try {
				mover.move(written, destination);
			} catch (IOException e) {
				throw hadOld ? notReplaced(destination, e) : e;
			}
		} finally {
			Files.deleteIfExists(written);
		}
	}

	/**
	 * Runs a step that writes the file, and more. If the step fails, the old file is put back, or a new one is taken away.
	 *
	 * @throws IOException whatever the step throws. If the old file can't be put back, the message says where it is
	 */
	public static void restoreIfFails(File file, Step step) throws IOException {
		restoreIfFails(file, step, KeepOldFile::move);
	}

	/** The same, with another way to move the files, for the tests. */
	static void restoreIfFails(File file, Step step, Mover mover) throws IOException {
		Path destination = destination(file);
		Path old = Files.exists(destination) ? beside(destination) : null;
		if (old != null) {
			try {
				Files.copy(destination, old, StandardCopyOption.COPY_ATTRIBUTES);
			} catch (IOException e) { // on Windows, another program can keep a file from being read, too
				old.toFile().delete();
				throw notReplaced(destination, e);
			}
		}
		try {
			step.run();
		} catch (IOException | RuntimeException | Error e) {
			undo(old, destination, mover, e);
			throw e;
		}
		if (old != null) {
			old.toFile().delete();
		}
	}

	/**
	 * Puts the old file back, or takes a new one away where there was none. An old file that still has its content is left alone:
	 * what kept it from being replaced, such as another program on Windows, would keep it from being put back, too.
	 */
	private static void undo(Path old, Path destination, Mover mover, Throwable cause) throws IOException {
		if (old == null) {
			destination.toFile().delete();
		} else if (sameContent(old, destination)) {
			old.toFile().delete();
		} else {
			try {
				mover.move(old, destination);
			} catch (IOException e) {
				e.addSuppressed(cause);
				throw new IOMebnException(MessageFormat.format(Conditions.word(KEPT), destination.getFileName(), old), e);
			}
		}
	}

	private static IOException notReplaced(Path file, IOException cause) {
		return new IOMebnException(MessageFormat.format(Conditions.word(NOT_REPLACED), file.getFileName()), cause);
	}

	/** @return whether both files can be read and have the same bytes */
	private static boolean sameContent(Path one, Path other) {
		try {
			return Files.size(one) == Files.size(other) && Arrays.equals(Files.readAllBytes(one), Files.readAllBytes(other));
		} catch (IOException e) {
			return false;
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
