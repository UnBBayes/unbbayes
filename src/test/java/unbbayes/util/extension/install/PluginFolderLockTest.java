package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Two UnBBayes with the same folder for plug-ins (#4067). The other one is a program of its own, because locks are between programs. */
public class PluginFolderLockTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;
	private final List<Process> others = new ArrayList<Process>();
	private final List<PluginFolderLock> locks = new ArrayList<PluginFolderLock>();

	@Before
	public void setUp() {
		folder = new Folder(root.getRoot());
	}

	@After
	public void tearDown() throws Exception {
		for (Process each : others) {
			each.destroyForcibly().waitFor();
		}
		for (PluginFolderLock each : locks) { // before the folder is deleted, for Windows
			each.close();
		}
	}

	/** The other UnBBayes. It opens the lock and says what it got; then it answers each line that it reads. */
	public static final class Other {

		public static void main(String[] arguments) throws IOException {
			PluginFolderLock lock = PluginFolderLock.open(new File(arguments[0]), 0);
			System.out.println("> " + lock.isAlone());
			BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				if (line.equals("started")) {
					lock.started();
					System.out.println("> started");
				} else if (line.equals("another")) {
					System.out.println("> " + lock.isAnotherOpen());
				} else if (line.equals("change")) {
					System.out.println("> " + lock.mayChange());
				}
			}
		}
	}

	private Process other(String expected) throws IOException {
		Process process = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Djava.awt.headless=true", "-cp",
				System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")), Other.class.getName(), folder.plugins.getPath())
						.redirectError(ProcessBuilder.Redirect.INHERIT).start();
		others.add(process);
		assertEquals(expected, answer(process));
		return process;
	}

	private static String answer(Process process) throws IOException {
		StringBuilder line = new StringBuilder(); // no reader that would keep more than this line
		for (int c = process.getInputStream().read(); c >= 0 && c != '\n'; c = process.getInputStream().read()) {
			line.append((char) c);
		}
		return line.toString().trim().replace("> ", "");
	}

	private static String ask(Process process, String question) throws IOException {
		process.getOutputStream().write((question + "\n").getBytes());
		process.getOutputStream().flush();
		return answer(process);
	}

	private PluginFolderLock open(long patience) throws IOException {
		PluginFolderLock lock = PluginFolderLock.open(folder.plugins, patience);
		locks.add(lock);
		return lock;
	}

	@Test(timeout = 60000)
	public void alone() throws Exception {
		PluginFolderLock lock = open(0);
		assertTrue(lock.isAlone());
		assertFalse(lock.isAnotherOpen());
		lock.started();
		assertFalse("no exchange any more", lock.isAlone());
		assertFalse(lock.isAnotherOpen());
		assertTrue(lock.mayChange());
		assertTrue("again", lock.mayChange());
	}

	@Test(timeout = 60000)
	public void nothingIsExchangedWhileAnotherOneIsOpen() throws Exception {
		PluginList list = Folder.list("alone, 1.0.0", "alone, 2.0.0");
		folder.install(list, "alone 1.0.0");
		folder.add(list, "alone 2.0.0");
		Process other = other("true");
		ask(other, "started");

		PluginFolderLock lock = open(0);
		assertFalse(lock.isAlone());
		PluginExchange.Result result = PluginExchange.run(folder.plugins, folder.others(), Folder.CORE, lock);
		assertEquals("", Folder.names(result.getDone()));
		assertEquals("alone 1.0.0 -> 2.0.0", Folder.names(result.getNotDone()));
		assertEquals("alone 1.0.0", folder.installed());
		lock.started();
		assertTrue("Close the other UnBBayes first", lock.isAnotherOpen());
		assertEquals("the other one knows it too", "true", ask(other, "another"));

		other.destroyForcibly().waitFor(); // it crashes, and nothing blocks the next start
		assertFalse(lock.isAnotherOpen());
		lock.close();
		lock = open(0);
		assertEquals("alone 1.0.0 -> 2.0.0", Folder.names(PluginExchange.run(folder.plugins, folder.others(), Folder.CORE, lock).getDone()));
		assertEquals("alone 2.0.0", folder.installed());
	}

	/** While one is starting, it may be exchanging files. The next one waits before it loads anything. */
	@Test(timeout = 60000)
	public void theNextStartWaits() throws Exception {
		Process other = other("true");
		PluginFolderLock lock = open(0);
		assertFalse(lock.isAlone());
		Thread starts = new Thread(() -> {
			try {
				lock.started();
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		});
		starts.start();
		starts.join(500);
		assertTrue("it waits", starts.isAlive());
		ask(other, "started");
		starts.join();
		assertTrue(lock.isAnotherOpen());
	}

	/** After <i>Restart UnBBayes,</i> the old program needs a moment to end. */
	@Test(timeout = 60000)
	public void theOldProgramIsStillEnding() throws Exception {
		Process other = other("true");
		ask(other, "started");
		Thread ends = new Thread(() -> {
			try {
				Thread.sleep(500);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			other.destroyForcibly();
		});
		ends.start();
		assertTrue(open(30000).isAlone());
	}

	@Test(timeout = 60000)
	public void onlyOneMayChange() throws Exception {
		Process other = other("true");
		ask(other, "started");
		assertEquals("true", ask(other, "change"));
		PluginFolderLock lock = open(0);
		lock.started();
		assertFalse(lock.mayChange());
		other.destroyForcibly().waitFor();
		assertTrue("the first one is closed", lock.mayChange());
	}

	/** The window says something else then than for a folder that can't be written. */
	@Test
	public void theDiskKnowsNoLocks() throws Exception {
		try (PluginFolderLock lock = new PluginFolderLock(new NoLocks())) {
			lock.mayChange();
			fail("nobody can tell whether another one is open");
		} catch (PluginFolderLock.NoLocksException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("not supported"));
		}
	}

	@Test
	public void aClosedLockSaysNothingAboutTheDisk() throws Exception {
		PluginFolderLock lock = open(0);
		lock.close();
		try {
			lock.mayChange();
			fail("closed");
		} catch (ClosedChannelException e) {
			// not a NoLocksException
		}
	}

	/** A file on a network folder without locks. Nothing else of it is used. */
	private static final class NoLocks extends FileChannel {

		@Override
		public FileLock tryLock(long position, long size, boolean shared) throws IOException {
			throw new IOException("Operation not supported");
		}

		@Override
		public FileLock lock(long position, long size, boolean shared) throws IOException {
			throw new IOException("Operation not supported");
		}

		@Override
		public int read(ByteBuffer to) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long read(ByteBuffer[] to, int offset, int length) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int write(ByteBuffer from) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long write(ByteBuffer[] from, int offset, int length) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long position() {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileChannel position(long position) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long size() {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileChannel truncate(long size) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void force(boolean metaData) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long transferTo(long position, long count, WritableByteChannel target) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long transferFrom(ReadableByteChannel source, long position, long count) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int read(ByteBuffer to, long position) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int write(ByteBuffer from, long position) {
			throw new UnsupportedOperationException();
		}

		@Override
		public MappedByteBuffer map(MapMode mode, long position, long size) {
			throw new UnsupportedOperationException();
		}

		@Override
		protected void implCloseChannel() {
			// nothing is open
		}
	}
}
