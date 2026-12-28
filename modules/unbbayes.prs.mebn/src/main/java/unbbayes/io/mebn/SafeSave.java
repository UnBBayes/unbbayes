package unbbayes.io.mebn;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.io.mebn.resources.IoMebnResources;
import unbbayes.util.ResourceController;

/**
 * Saves a model that is several files (X.ubf, X.owl and X.repository) so that a save that fails leaves every old file as it
 * was (issue #3242). Before, X.ubf was emptied first, and a model that couldn't be written as X.owl took the user's X.ubf
 * with it.
 * <p>
 * The files are written to a new folder beside the target, under their real names, because X.ubf says the name of its X.owl.
 * Only when all of them are complete do they replace the old ones, and the target itself comes last. If one can't be
 * replaced, for example because another program has it open on Windows, those that were are put back, and the message names
 * the file in the way. An old file that can't be put back stays in the new folder, and the message says where. The core's AtomicFileWrite does this for one file, and isn't public.
 */
public final class SafeSave {

	/** Writes the target, and any other file beside it, into the folder of the file it is given. */
	interface Writer {
		void write(File file) throws IOException;
	}

	/** Prints the content of a text file. */
	interface Printer {
		void print(PrintStream out);
	}

	/** Opens a new file. */
	interface Opener {
		OutputStream open(File file) throws IOException;
	}

	/** Moves one file over another, or copies it. */
	interface Mover {
		void move(Path from, Path to) throws IOException;
	}

	/** A file couldn't be written, for example because the disk is full. The message gives the system's reason (#3792). */
	static final class NotWrittenException extends IOException {
		private static final long serialVersionUID = 1L;

		private NotWrittenException(String message, Exception cause) {
			super(message, cause);
		}
	}

	/** Old files couldn't be put back after a failed save. The message says where they are. */
	static final class OldFilesKeptException extends IOException {
		private static final long serialVersionUID = 1L;

		OldFilesKeptException(List<String> names, Path folder, Exception cause) {
			super(text("OldFilesKept", String.join(", ", names), folder), cause);
		}
	}

	/** The message of a {@link FileNotFoundException}: the path, which can be that of a temporary file, and the reason. */
	private static final Pattern PATH_AND_REASON = Pattern.compile("(?s).* \\((.+)\\)");

	private SafeSave() {
	}

	/** @return the error to show when a file can't be written, with the system's reason, which can be deep inside the cause */
	static NotWrittenException notWritten(String name, Exception cause) {
		String reason = reason(cause);
		return new NotWrittenException(text(reason.isEmpty() ? "FileNotWrittenNoReason" : "FileNotWritten", name, reason), cause);
	}

	/** Writes a text file. A PrintStream doesn't throw, for example when the disk is full, so this method asks it. */
	static void print(File file, Printer printer) throws NotWrittenException {
		print(file, printer, FileOutputStream::new);
	}

	/** The same, with another way to open the file, for the tests. */
	static void print(File file, Printer printer, Opener opener) throws NotWrittenException {
		PrintStream out;
		try {
			out = new PrintStream(opener.open(file));
		} catch (IOException e) {
			throw notWritten(file.getName(), e);
		}
		try {
			printer.print(out);
		} finally {
			out.close();
		}
		if (out.checkError()) { // after the close, because a network drive can report a full disk only there
			throw notWritten(file.getName(), new IOException()); // the PrintStream doesn't tell the reason
		}
	}

	/**
	 * Creates or replaces one file. If that fails, the old file is as it was (#3865).
	 *
	 * @param target  the file
	 * @param content all its bytes
	 * @throws IOException if the file can't be written, for example because the disk is full; the message is for the user
	 */
	public static void write(File target, byte[] content) throws IOException {
		write(target, content, FileOutputStream::new);
	}

	/** The same, with another way to open the new file, for the tests. */
	static void write(File target, byte[] content, Opener opener) throws IOException {
		write(target, file -> {
			try (OutputStream out = opener.open(file)) {
				out.write(content);
			} catch (IOException e) {
				throw notWritten(target.getName(), e);
			}
		});
	}

	static Throwable firstCause(Throwable error) {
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

	private static String text(String key, Object... values) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(IoMebnResources.class.getName()).getString(key), values);
	}

	/**
	 * @param target the file to create or replace; the files that the writer makes beside it go to the same folder
	 * @param writer writes everything to the folder of the file it is given, which has the target's name
	 * @throws FileNotFoundException if the target's folder doesn't exist, or it or an old file can't be written
	 * @throws IOException whatever the writer throws, or a failed replacement. The old files are as they were
	 * @throws OldFilesKeptException if an old file couldn't be put back after a failed replacement
	 */
	static void write(File target, Writer writer) throws IOException {
		write(target, writer, SafeSave::move);
	}

	/** The same, with another way to move the files, for the tests. */
	static void write(File target, Writer writer, Mover mover) throws IOException {
		write(target, writer, mover, (from, to) -> Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES));
	}

	/** The same, with another way to copy the old files, too. */
	static void write(File target, Writer writer, Mover mover, Mover copier) throws IOException {
		File folder = target.getAbsoluteFile().getParentFile();
		if (folder == null || !folder.isDirectory() || !folder.canWrite()) {
			throw new FileNotFoundException(target.getAbsolutePath() + " (its folder does not exist or cannot be written)");
		}
		Path staging = new File(folder, ".unbbayes-save-" + UUID.randomUUID()).toPath();
		Path written = staging.resolve("new");
		Path old = staging.resolve("old");
		boolean keepOld = false;
		try {
			try {
				Files.createDirectory(staging);
				Files.createDirectory(old);
				Files.createDirectory(written);
			} catch (IOException e) {
				throw notWritten(target.getName(), e);
			}
			writer.write(new File(written.toFile(), target.getName()));
			replace(written, old, folder.toPath(), target.getName(), mover, copier);
		} catch (OldFilesKeptException e) {
			keepOld = true; // the only copies of the user's old files
			throw e;
		} finally {
			deleteFolder(keepOld ? written.toFile() : staging.toFile());
		}
	}

	/** Moves the new files over the old ones, the one called {@code last} after all others. Undoes it all if one fails. */
	private static void replace(Path written, Path old, Path folder, String last, Mover mover, Mover copier)
			throws IOException {
		List<String> names = new ArrayList<String>();
		for (File file : filesOf(written.toFile())) {
			if (!file.getName().equals(last)) {
				names.add(file.getName());
			}
		}
		names.add(last);
		// nothing is replaced before every old file has a copy, and all of them may be written
		for (String name : names) {
			Path destination = destination(folder, name);
			if (Files.exists(destination)) {
				if (!Files.isRegularFile(destination) || !Files.isWritable(destination)) {
					throw new FileNotFoundException(destination + " (it cannot be written)");
				}
				try {
					copier.move(destination, old.resolve(name));
				} catch (IOException e) { // on Windows, another program can keep a file from being read, too
					throw canBeRead(destination) ? notWritten(name, e) : new IOException(text("FileNotReplaced", name), e);
				}
				keepPermissions(destination, written.resolve(name));
			}
		}
		List<String> replaced = new ArrayList<String>();
		try {
			for (String name : names) {
				replaced.add(name);
				mover.move(written.resolve(name), destination(folder, name));
			}
		} catch (IOException | RuntimeException e) {
			List<String> kept = new ArrayList<String>();
			for (String name : names) {
				if (!replaced.contains(name)) {
					old.resolve(name).toFile().delete(); // the file itself is still in its place
				} else if (!undo(old.resolve(name), written.resolve(name), folder, name, mover, e)) {
					kept.add(name);
				}
			}
			if (!kept.isEmpty()) {
				throw new OldFilesKeptException(kept, old, e);
			}
			String refused = replaced.get(replaced.size() - 1);
			if (e instanceof IOException && Files.exists(written.resolve(refused))) {
				throw Files.exists(folder.resolve(refused)) ? new IOException(text("FileNotReplaced", refused), e) : notWritten(refused, e);
			}
			throw e;
		}
	}

	/**
	 * Puts one old file back, or takes a new one away where there was none. An old file that never left its place is left
	 * alone: what kept it from being replaced would keep it from being put back, too.
	 * @return false if there is an old file that couldn't be put back
	 */
	private static boolean undo(Path old, Path written, Path folder, String name, Mover mover, Exception cause) {
		boolean hadOld = Files.exists(old);
		try {
			Path destination = destination(folder, name);
			if (hadOld && sameContent(old, destination)) {
				old.toFile().delete();
			} else if (hadOld) {
				mover.move(old, destination);
			} else if (!Files.exists(written)) { // it had been moved
				Files.deleteIfExists(destination);
			}
			return true;
		} catch (IOException | RuntimeException e) {
			cause.addSuppressed(e);
			return !hadOld;
		}
	}

	private static boolean canBeRead(Path file) {
		try (InputStream in = Files.newInputStream(file)) {
			byte[] part = new byte[8192];
			while (in.read(part) >= 0) {
				// only whether it works
			}
			return true;
		} catch (IOException e) {
			return false;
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
	private static Path destination(Path folder, String name) throws IOException {
		Path path = folder.resolve(name);
		return Files.exists(path) ? path.toRealPath() : path;
	}

	private static void move(Path from, Path to) throws IOException {
		try {
			Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			// another disk behind a link, or a file system without it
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

	private static File[] filesOf(File folder) {
		File[] files = folder.listFiles();
		return files == null ? new File[0] : files;
	}

	private static void deleteFolder(File folder) {
		for (File file : filesOf(folder)) {
			if (file.isDirectory()) {
				deleteFolder(file);
			} else {
				file.delete();
			}
		}
		folder.delete();
	}
}
