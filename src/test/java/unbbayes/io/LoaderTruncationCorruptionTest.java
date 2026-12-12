package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.AfterClass;
import org.junit.Test;

/**
 * Truncated and corrupted files must never hang a loader (issue #1034, after #846).
 *
 * <p>For each of the NET, DNE and XMLBIF loaders, a sample file is cut at about 100 points and
 * has random bytes damaged in 60 seeded variants. Every load runs under a time limit and must end
 * in one of two ways: it loads (a cut or damage that leaves a valid file), or it throws an
 * {@link IOException} ({@code LoadException} is one). A hang or an unchecked exception (a
 * {@code NullPointerException} from a null token, say) is a failure, reported with the format,
 * the cut or seed, and the exception.</p>
 */
public class LoaderTruncationCorruptionTest {

	/** Time allowed for one load of a small sample; a hang is far beyond this. */
	private static final long LOAD_LIMIT_SECONDS = 10;

	/** Daemon threads, so a hung loader cannot keep the test JVM alive. */
	private static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
		Thread t = new Thread(r, "loader-sweep");
		t.setDaemon(true);
		return t;
	});

	@AfterClass
	public static void shutDown() {
		POOL.shutdownNow();
	}

	/** Loads the text as a file of the format; throws whatever the loader throws. */
	private static void load(String format, byte[] content) throws Exception {
		File f = File.createTempFile("sweep", "." + format);
		try {
			Files.write(f.toPath(), content);
			switch (format) {
			case "net":
				new NetIO().load(f);
				break;
			case "dne":
				new DneIO().load(f);
				break;
			default:
				new XMLBIFIO().load(f);
			}
		} finally {
			f.delete();
		}
	}

	/**
	 * Runs one load with the time limit.
	 *
	 * @return null if it loaded or threw an IOException; otherwise a one-line description of the problem
	 */
	private static String attempt(String format, String what, byte[] content) {
		Future<?> future = POOL.submit(() -> {
			load(format, content);
			return null;
		});
		try {
			future.get(LOAD_LIMIT_SECONDS, TimeUnit.SECONDS);
			return null;
		} catch (TimeoutException e) {
			future.cancel(true);
			return format + " " + what + ": no result after " + LOAD_LIMIT_SECONDS + " s (hang)";
		} catch (ExecutionException e) {
			Throwable cause = e.getCause();
			return (cause instanceof IOException) ? null : format + " " + what + ": " + cause;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return format + " " + what + ": interrupted";
		}
	}

	private static byte[] sample(String path) throws IOException {
		String base = System.getProperty("basedir", System.getProperty("user.dir"));
		return Files.readAllBytes(new File(base, path).toPath());
	}

	/** Cuts the sample at about 100 evenly spaced points; reports every problem found. */
	private static void sweepTruncation(String format, String path) throws IOException {
		byte[] full = sample(path);
		StringBuilder problems = new StringBuilder();
		int step = Math.max(1, full.length / 100);
		int checked = 0;
		for (int cut = 1; cut < full.length - 1; cut += step) {
			byte[] part = new byte[cut];
			System.arraycopy(full, 0, part, 0, cut);
			String problem = attempt(format, "cut at " + cut + " of " + full.length, part);
			if (problem != null) {
				problems.append("\n  ").append(problem);
			}
			checked++;
		}
		assertTrue("nothing was checked", checked > 0);
		assertEquals("truncated " + format + " files: " + problems, 0, problems.length());
	}

	/** Damages 1 to 8 random bytes of the sample (seeded, so the run is repeatable), 60 times. */
	private static void sweepCorruption(String format, String path) throws IOException {
		byte[] full = sample(path);
		StringBuilder problems = new StringBuilder();
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(1034L * 1000 + seed);
			byte[] damaged = full.clone();
			int hits = 1 + random.nextInt(8);
			for (int i = 0; i < hits; i++) {
				damaged[random.nextInt(damaged.length)] = (byte) random.nextInt(256);
			}
			String problem = attempt(format, "seed " + seed, damaged);
			if (problem != null) {
				problems.append("\n  ").append(problem);
			}
		}
		assertEquals("corrupted " + format + " files: " + problems, 0, problems.length());
	}

	@Test(timeout = 300000)
	public void truncatedNetFilesFailCleanly() throws Exception {
		sweepTruncation("net", "examples/bn/net/Cardio7Final4.net");
	}

	@Test(timeout = 300000)
	public void truncatedDneFilesFailCleanly() throws Exception {
		sweepTruncation("dne", "examples/bn/dne/01 - ChestClinic.dne");
	}

	@Test(timeout = 300000)
	public void truncatedXmlbifFilesFailCleanly() throws Exception {
		sweepTruncation("xmlbif", "examples/bn/xml-bif/AsiaDescricao.xml");
	}

	@Test(timeout = 300000)
	public void corruptedNetFilesFailCleanly() throws Exception {
		sweepCorruption("net", "examples/bn/net/Cardio7Final4.net");
	}

	@Test(timeout = 300000)
	public void corruptedDneFilesFailCleanly() throws Exception {
		sweepCorruption("dne", "examples/bn/dne/01 - ChestClinic.dne");
	}

	@Test(timeout = 300000)
	public void corruptedXmlbifFilesFailCleanly() throws Exception {
		sweepCorruption("xmlbif", "examples/bn/xml-bif/AsiaDescricao.xml");
	}
}
