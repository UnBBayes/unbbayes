package unbbayes;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

import unbbayes.testutil.RestoreGlobalState;
import unbbayes.util.Debug;

/**
 * Test unit of {@link Main}
 * 
 * @author cardialfly
 *
 */
public class MainTest {

	/** {@link Main} names a configuration factory for Log4j in a system property; other tests start without it. */
	@ClassRule
	public static final RestoreGlobalState GLOBAL_STATE = new RestoreGlobalState();

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for {@link unbbayes.Main#main(java.lang.String[])}.
	 */
	@Test
	public final void testMain() throws Exception {
		
		File net = new File(getClass().getResource("/DEF_unnormal.net").toURI());
		assertTrue(net.exists());
		
		File evidence = new File(getClass().getResource("/DEF_unnormal.in").toURI());
		assertTrue(evidence.exists());
		
		File output = File.createTempFile(getClass().getName(), ".out.txt");
		output.deleteOnExit();
		
		String[] args = {
				"-n",
				net.getAbsolutePath(),
				"-i",
				evidence.getAbsolutePath(),
				"-o",
				output.getAbsolutePath()
		};
		
		Main.main(args);
		
//		String outputString = Files.readString(output.toPath());
		String outputString = new String(Files.readAllBytes(output.toPath()));
		
		// Expected:
		// D=0.6666667,0.33333334
		// E=1.0,0.0
		// F=0.0,1.0
		assertTrue(outputString.contains("D="));
		assertTrue(outputString.contains("E=1.0,0.0"));
		assertTrue(outputString.contains("F=0.0,1.0"));
		
		Files.delete(output.toPath());
		
	}
	
	/**
	 * Test method for {@link unbbayes.Main#main(java.lang.String[])}.
	 */
	@Test
	public final void testMainQuery() throws Exception {
		
		File net = new File(getClass().getResource("/DEF_unnormal.net").toURI());
		assertTrue(net.exists());
		
		File evidence = new File(getClass().getResource("/DEF_unnormal.in").toURI());
		assertTrue(evidence.exists());
		
		File output = File.createTempFile(getClass().getName(), ".out.txt");
		output.deleteOnExit();
		
		String[] args = {
				"-n",
				net.getAbsolutePath(),
				"-i",
				evidence.getAbsolutePath(),
				"-o",
				output.getAbsolutePath(),
				"-q",
				"D",
				"-s",
				"2"
		};
		
		Main.main(args);
		
//		String outputString = Files.readString(output.toPath());
		String outputString = new String(Files.readAllBytes(output.toPath()));
		
		// Expected:
		// Prob=0.33333334
		assertTrue(outputString.contains("Prob="));
		assertFalse(outputString.contains("D="));
		assertFalse(outputString.contains("E="));
		assertFalse(outputString.contains("F="));
		assertEquals(1f/3f, Float.parseFloat(outputString.split("=")[1]), 0.005f);
		
		Files.delete(output.toPath());
		
	}

	/**
	 * Test method for {@link unbbayes.Main#startGraphicalMode(String[], unbbayes.Main.GuiStarter)}:
	 * the GUI start-up routine must run on the Swing event dispatch thread
	 * and receive the command line arguments (issue #36).
	 */
	@Test
	public final void testStartGraphicalModeRunsOnEventDispatchThread() throws Exception {
		// this test runs on the JUnit thread, not on the EDT
		assertFalse(SwingUtilities.isEventDispatchThread());
		
		final CountDownLatch started = new CountDownLatch(1);
		final AtomicBoolean ranOnEdt = new AtomicBoolean(false);
		final AtomicReference<String[]> receivedArgs = new AtomicReference<String[]>();
		String[] args = {"-gui", "-n", "some.net"};
		
		Main.startGraphicalMode(args, new Main.GuiStarter() {
			public void start(String[] arguments) {
				ranOnEdt.set(SwingUtilities.isEventDispatchThread());
				receivedArgs.set(arguments);
				started.countDown();
			}
		});
		
		assertTrue("GUI starter was not called", started.await(10, TimeUnit.SECONDS));
		assertTrue("GUI must be started on the event dispatch thread", ranOnEdt.get());
		assertArrayEquals(args, receivedArgs.get());
	}

}
