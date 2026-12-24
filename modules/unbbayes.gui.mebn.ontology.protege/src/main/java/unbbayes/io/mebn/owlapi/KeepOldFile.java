package unbbayes.io.mebn.owlapi;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.util.ResourceController;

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

	/** Prints the content of a text file. */
	public interface Printer {
		void print(PrintStream out) throws IOException;
	}

	/** Opens the new file. */
	interface Opener {
		OutputStream open(File file) throws IOException;
	}

	/** Any step of a save. */
	public interface Step {
		void run() throws IOException;
	}

	/** Copies one file to another. */
	interface Copier {
		void copy(Path from, Path to) throws IOException;
	}

	/** The message of a {@link FileNotFoundException}: the path, which can be that of a temporary file, and the reason. */
	private static final Pattern PATH_AND_REASON = Pattern.compile("(?s).* \\((.+)\\)");

	private KeepOldFile() {
	}

	/**
	 * @return the error to show when a file can't be written. It gives the system's reason, such as a full disk, which the libraries
	 *         put deep inside their own errors (#3767)
	 */
	public static IOException notWritten(File file, Exception cause) {
		String reason = reason(cause);
		String text = ResourceController.newInstance().getBundle(unbbayes.gui.mebn.ontology.protege.resources.Resources.class.getName(),
				Locale.getDefault(), KeepOldFile.class.getClassLoader()).getString(reason.isEmpty() ? "FileNotWrittenNoReason" : "FileNotWritten");
		return new IOMebnException(MessageFormat.format(text, file.getName(), reason), cause);
	}

	private static Throwable firstCause(Throwable error) {
		Throwable first = error;
		while (first.getCause() != null) {
			first = first.getCause();
		}
		return first;
	}

	/** @return the system's reason without a path and without a period at the end, or an empty text */
	private static String reason(Throwable error) {
		Throwable first = firstCause(error);
		String reason = first instanceof FileSystemException ? ((FileSystemException) first).getReason() : first.getMessage();
		if (reason == null) {
			return "";
		}
		if (first instanceof FileNotFoundException) {
			Matcher matcher = PATH_AND_REASON.matcher(reason);
			reason = matcher.matches() ? matcher.group(1) : "";
		}
		return reason.trim().replaceFirst("\\.$", "");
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
			try {
				writer.write(written.toFile());
			} catch (RuntimeException e) { // OWL API's writer of OWL/XML hides a full disk in one
				if (firstCause(e) instanceof IOException) {
					throw notWritten(target, e);
				}
				throw e;
			}
			if (Files.exists(destination)) {
				keepPermissions(destination, written);
			}
			move(written, destination);
		} finally {
			remove(written);
		}
	}

	/**
	 * Writes a text file as {@link #write(File, Writer)} does. A PrintStream doesn't throw, for example when the disk is full, so this
	 * method asks it.
	 */
	public static void print(File target, Printer printer) throws IOException {
		print(target, printer, FileOutputStream::new);
	}

	/** The same, with another way to open the file, for the tests. */
	static void print(File target, Printer printer, Opener opener) throws IOException {
		write(target, written -> {
			OutputStream file;
			try {
				file = opener.open(written);
			} catch (IOException e) {
				throw notWritten(target, e);
			}
			PrintStream out = new PrintStream(file);
			try {
				printer.print(out);
			} finally {
				out.close();
			}
			if (out.checkError()) { // after the close, because a network drive can report a full disk only there
				throw notWritten(target, new IOException()); // the PrintStream doesn't tell the reason
			}
		});
	}

	/**
	 * Runs a step that writes the file, and more. If the step fails, the old file is put back, or a new one is taken away.
	 *
	 * @throws IOException whatever the step throws, or that the old file can't be copied, for example because the disk is full
	 */
	public static void restoreIfFails(File file, Step step) throws IOException {
		restoreIfFails(file, step, (from, to) -> Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES));
	}

	/** The same, with another way to copy the old file, for the tests. */
	static void restoreIfFails(File file, Step step, Copier copier) throws IOException {
		Path destination = destination(file);
		Path old = Files.exists(destination) ? beside(destination) : null;
		if (old != null) {
			try {
				copier.copy(destination, old);
			} catch (IOException e) {
				remove(old); // it can be a part of the file, which must not replace the whole one
				throw notWritten(file, e);
			}
		}
		boolean done = false;
		try {
			step.run();
			done = true;
		} finally {
			if (old == null) {
				if (!done) {
					remove(destination);
				}
			} else if (done || !Files.exists(old) || sameContent(old, destination)) {
				remove(old);
			} else {
				move(old, destination);
			}
		}
	}

	/** Deletes a file. A really full disk can refuse even that; this must not hide why the save failed, or make a good save fail. */
	private static void remove(Path file) {
		if (!file.toFile().delete() && Files.exists(file)) {
			file.toFile().deleteOnExit();
		}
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
