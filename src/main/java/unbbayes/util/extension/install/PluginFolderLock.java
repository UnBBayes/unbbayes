package unbbayes.util.extension.install;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Tells whether another UnBBayes with the same folder for plug-ins is open. Files are only exchanged when there is none, because it would
 * be using them.
 * <p>
 * Each UnBBayes opens this once at its start, before it loads plug-ins, and keeps it until it ends. The system lets go of it even when the
 * program crashes, so there is no file that stays behind and blocks the next start. Three bytes of the file <code>lock</code> are used:
 * <ol>
 * <li><i>starting:</i> held while a program starts and may exchange files, so that two starts come one after the other;</li>
 * <li><i>open:</i> shared by all that are open. Who can have it alone is alone;</li>
 * <li><i>changing:</i> held by the one whose window may change plug-ins.</li>
 * </ol>
 * <b>Not yet public API.</b>
 */
public final class PluginFolderLock implements Closeable {

	/** The name of the file whose locks tell who is open. */
	static final String FILE = "lock";
	private static final long STARTING = 0;
	private static final long OPEN = 1;
	private static final long CHANGING = 2;
	private static final long PAUSE_MS = 50;

	private final FileChannel channel;
	private FileLock starting;
	private FileLock open;
	private FileLock changing;
	private boolean alone;

	/** For tests: a channel of a disk that knows no locks. */
	PluginFolderLock(FileChannel channel) {
		this.channel = channel;
	}

	/**
	 * Call {@link #started()} when the files are exchanged.
	 * @param plugins the folder for the user's plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @param patienceMs how long to wait until others are closed or have started. After <i>Restart UnBBayes</i>, the old program may need a
	 *            moment to end
	 * @throws NoLocksException if the disk of the folder knows no locks. Then nothing may be changed
	 * @throws IOException if the folder can't be written. Then nothing may be changed either
	 */
	public static PluginFolderLock open(File plugins, long patienceMs) throws IOException {
		Path arriving = Files.createDirectories(plugins.toPath().toAbsolutePath().normalize().resolve(PluginInstaller.ARRIVING));
		PluginFolderLock lock = new PluginFolderLock(
				FileChannel.open(arriving.resolve(FILE), StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE));
		try {
			long end = System.nanoTime() + patienceMs * 1000000;
			do {
				lock.starting = lock.starting == null ? lock.tryLock(STARTING, false) : lock.starting;
				lock.open = lock.starting == null ? null : lock.tryLock(OPEN, false);
			} while (lock.open == null && end - System.nanoTime() > 0 && pause());
			lock.alone = lock.open != null;
			return lock;
		} catch (IOException | RuntimeException e) {
			lock.close();
			throw e;
		}
	}

	/** The disk of the folder knows no locks, such as some network folders. So nobody can tell whether another UnBBayes uses it. */
	public static final class NoLocksException extends IOException {

		private static final long serialVersionUID = 1L;

		NoLocksException(IOException cause) {
			super("no locks: " + cause.getMessage(), cause);
		}
	}

	private static boolean pause() throws IOException {
		try {
			Thread.sleep(PAUSE_MS);
			return true;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("interrupted", e);
		}
	}

	/** @return null if another one holds it */
	private FileLock tryLock(long position, boolean shared) throws IOException {
		try {
			return channel.tryLock(position, 1, shared);
		} catch (OverlappingFileLockException e) { // it is held in this same program
			return null;
		} catch (ClosedChannelException e) { // this program closed it, and that says nothing about the disk
			throw e;
		} catch (IOException e) {
			throw new NoLocksException(e);
		}
	}

	/** @return whether this was the only UnBBayes when it started, so that files may be exchanged now. False after {@link #started()} */
	public synchronized boolean isAlone() {
		return alone;
	}

	/** Lets others start. From now on, no files may be exchanged. */
	public synchronized void started() throws IOException {
		alone = false;
		share();
		if (starting != null) {
			starting.release();
			starting = null;
		}
	}

	private void share() throws IOException {
		if (open != null) {
			if (open.isShared()) {
				return;
			}
			open.release();
		}
		open = channel.lock(OPEN, 1, true); // waits only while another one exchanges files, and before they are all in place none may be loaded
	}

	/** @return whether another UnBBayes is open now, or is just starting. <i>Close the other UnBBayes first.</i> */
	public synchronized boolean isAnotherOpen() throws IOException {
		boolean held = starting != null;
		FileLock gate = held ? starting : tryLock(STARTING, false);
		if (gate == null) {
			return true;
		}
		try { // while the gate is held, nobody else can start and see that this program isn't there for a moment
			if (alone) {
				return false;
			}
			if (open != null) {
				open.release();
				open = null;
			}
			FileLock all = tryLock(OPEN, false);
			if (all != null) {
				all.release();
			}
			return all == null;
		} finally {
			if (!alone) {
				share();
			}
			if (!held) {
				gate.release();
			}
		}
	}

	/**
	 * @return whether this UnBBayes may change what waits for the restart. Only one may at a time, the first that asks. When that one is
	 *         closed, the next one that asks may
	 */
	public synchronized boolean mayChange() throws IOException {
		if (changing == null) {
			changing = tryLock(CHANGING, false);
		}
		return changing != null;
	}

	/** Lets go of everything. The end of the program does the same. */
	@Override
	public synchronized void close() throws IOException {
		alone = false;
		channel.close();
	}
}
