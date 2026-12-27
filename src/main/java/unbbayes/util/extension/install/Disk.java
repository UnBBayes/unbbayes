package unbbayes.util.extension.install;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Moves files and folders, each time as one step that is done or not done, and never half done. Tests put another one in its place, in
 * which a step fails.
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

	private static void rename(Path from, Path to) throws IOException {
		for (int i = 1;; i++) {
			try {
				Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
				return;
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
