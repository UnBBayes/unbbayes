package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * Closed {@link NetworkWindow}s, and networks that are no longer used, must be
 * garbage collected (issue #53).
 * <br/><br/>
 * The following references used to keep closed windows (or compiled networks) in memory:
 * <ul>
 * <li>the static singleton list and the static temporary table clones used by
 * {@link unbbayes.prs.bn.JunctionTree#absorb} kept the nodes of the last propagated
 * network (and so the network and its window);</li>
 * <li>a network keeps its {@link HierarchicTree}, and each window added a mouse listener to
 * it and put it in its own viewport, so a network that outlived its window (e.g. shown again
 * in a new window) kept every window that had shown it. Since #66 the network keeps a
 * Swing-free {@link unbbayes.prs.NodeHierarchy} instead, and each window builds its own
 * {@link HierarchicTree} view of it, so this test also checks that the view does not leak.</li>
 * </ul>
 * The desktop scenario uses the application's own {@link MDIDesktopPane}, not a plain
 * {@link JDesktopPane} (issue #387). A plain desktop pane gets its desktop manager from the look
 * and feel, and the default look and feel on macOS (Aqua) installs
 * {@code com.apple.laf.AquaInternalFrameManager}, whose {@code closeFrame} keeps the last
 * selected frame in its {@code fCurrentFrame} field when no other frame can take its place.
 * The last closed window then stays in memory until another window is selected. UnBBayes
 * never shows network windows in such a desktop: {@link MDIDesktopPane} installs its own
 * {@code MDIDesktopManager} (a {@link javax.swing.DefaultDesktopManager}), whatever the look and feel.
 * <br/><br/>
 * The window tests run in a separate JVM: AWT and Swing keep some objects in static caches
 * held by soft references (e.g. painted title bar images, which reference their window), and
 * those are only cleared under memory pressure. The forked JVM is started with
 * {@code -XX:SoftRefLRUPolicyMSPerMB=0}, so that soft references are cleared at every
 * garbage collection and only strong references can keep a window alive.
 */
public class NetworkWindowGarbageCollectionTest {

	/** Number of windows opened and closed in each scenario. */
	private static final int NUMBER_OF_WINDOWS = 5;

	/** Prefix of the line printed by {@link WindowMain} for each scenario. */
	private static final String ALIVE_PREFIX = "ALIVE ";

	/** Line printed by {@link WindowMain} when all scenarios ran. */
	private static final String DONE_MARKER = "WINDOW-GC-DONE";

	/**
	 * @return the asia network used in these tests.
	 */
	private static File getAsiaFile() throws Exception {
		return new File(NetworkWindowGarbageCollectionTest.class.getResource("/testCases/asia.net").toURI());
	}

	/**
	 * Runs the garbage collector until all the given references are cleared, or until
	 * it gives up (after about 5 seconds).
	 * Pending events in the AWT event queue are processed between collections, because
	 * events can reference components.
	 * @return the number of references that were not cleared.
	 */
	static int collect(List<? extends WeakReference<?>> references) throws Exception {
		int alive = references.size();
		for (int i = 0; i < 50 && alive > 0; i++) {
			if (!GraphicsEnvironment.isHeadless()) {
				SwingUtilities.invokeAndWait(new Runnable() { public void run() {} });
			}
			System.gc();
			Thread.sleep(100);
			alive = 0;
			for (WeakReference<?> reference : references) {
				if (reference.get() != null) {
					alive++;
				}
			}
		}
		return alive;
	}

	/**
	 * Opens a window for the given network, compiles and propagates it (switching to the
	 * compilation pane), opens and disposes the global options dialog, then closes the window.
	 * If a desktop is given, the window is added to it as {@link UnBBayesFrame#addWindow} does
	 * (shown and selected), and is closed as the user would close it
	 * ({@link NetworkWindow#doDefaultCloseAction()}).
	 * Must be called in the event dispatch thread.
	 * @return a weak reference to the closed window.
	 */
	static WeakReference<NetworkWindow> openUseAndClose(ProbabilisticNetwork net, MDIDesktopPane desktop) throws Exception {
		NetworkWindow window = new NetworkWindow(net);
		if (desktop != null) {
			desktop.add(window);
			window.setVisible(true);
			window.setSelected(true);
		}
		if (!window.getController().compileNetwork()) {
			throw new IllegalStateException("Could not compile " + net);
		}
		window.changeToPNCompilationPane();
		((TreeVariable) net.getNode("A")).addFinding(0);
		window.getController().propagate();
		new GlobalOptionsDialog(window.getController()).dispose();
		if (desktop != null) {
			window.doDefaultCloseAction();
		} else {
			window.dispose();
		}
		return new WeakReference<NetworkWindow>(window);
	}

	/**
	 * Entry point of the JVM forked by {@link #testClosedWindowsAreGarbageCollected()}.
	 * Prints one line per scenario: "ALIVE &lt;scenario&gt; &lt;windows still in memory&gt;".
	 */
	public static class WindowMain {
		public static void main(String[] args) throws Exception {
			final File asiaFile = new File(args[0]);
			final NetIO io = new NetIO();

			// 1. windows not in a desktop, all showing the same network, which stays in memory
			final ProbabilisticNetwork sharedNet = (ProbabilisticNetwork) io.load(asiaFile);
			final List<WeakReference<NetworkWindow>> sharedNetWindows = new ArrayList<WeakReference<NetworkWindow>>();
			for (int i = 0; i < NUMBER_OF_WINDOWS; i++) {
				SwingUtilities.invokeAndWait(new Runnable() {
					public void run() {
						try {
							sharedNetWindows.add(openUseAndClose(sharedNet, null));
						} catch (Exception e) {
							throw new RuntimeException(e);
						}
					}
				});
			}
			System.out.println(ALIVE_PREFIX + "sharedNetwork " + collect(sharedNetWindows));

			// 2. windows in the application's desktop pane, one network per window (#387: not a
			// plain JDesktopPane, whose Aqua desktop manager keeps the last closed frame)
			final JFrame[] frame = new JFrame[1];
			final MDIDesktopPane desktop = new MDIDesktopPane();
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					frame[0] = new JFrame("NetworkWindowGarbageCollectionTest");
					frame[0].setContentPane(desktop);
					frame[0].setSize(800, 600);
					frame[0].setVisible(true);
				}
			});
			final List<WeakReference<NetworkWindow>> desktopWindows = new ArrayList<WeakReference<NetworkWindow>>();
			for (int i = 0; i < NUMBER_OF_WINDOWS; i++) {
				SwingUtilities.invokeAndWait(new Runnable() {
					public void run() {
						try {
							desktopWindows.add(openUseAndClose((ProbabilisticNetwork) io.load(asiaFile), desktop));
						} catch (Exception e) {
							throw new RuntimeException(e);
						}
					}
				});
			}
			System.out.println(ALIVE_PREFIX + "desktop " + collect(desktopWindows));
			// the shared network must still be usable after its windows were closed
			System.out.println("sharedNetwork nodes=" + sharedNet.getNodeCount());
			System.out.println(DONE_MARKER);
			System.exit(0);
		}
	}

	/**
	 * Opens, uses and closes windows (see {@link #openUseAndClose(ProbabilisticNetwork, MDIDesktopPane)})
	 * in a forked JVM, and checks that none of them stays in memory.
	 * Requires a display (e.g. Xvfb).
	 */
	@Test
	public void testClosedWindowsAreGarbageCollected() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		List<String> command = new ArrayList<String>();
		command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
		// clear soft references (e.g. Swing's painted image caches) at every collection
		command.add("-XX:SoftRefLRUPolicyMSPerMB=0");
		// the leak that it looks for is the classic window's, which a child JVM doesn't open unless told to (#2995)
		command.add("-D" + WindowStyle.PROPERTY + "=classic");
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(WindowMain.class.getName());
		command.add(getAsiaFile().getAbsolutePath());
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.redirectErrorStream(true);
		Process process = builder.start();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		InputStream in = process.getInputStream();
		byte[] buffer = new byte[8192];
		int read;
		while ((read = in.read(buffer)) >= 0) {
			output.write(buffer, 0, read);
		}
		assertTrue("Forked JVM did not finish in time", process.waitFor(180, TimeUnit.SECONDS));
		String out = output.toString("UTF-8");
		assertEquals("Forked JVM failed:\n" + out, 0, process.exitValue());
		assertTrue("Forked JVM did not run all scenarios:\n" + out, out.contains(DONE_MARKER));
		assertTrue("Closed windows of a network still in use were not collected:\n" + out,
				out.contains(ALIVE_PREFIX + "sharedNetwork 0"));
		assertTrue("Closed windows in a desktop pane were not collected:\n" + out,
				out.contains(ALIVE_PREFIX + "desktop 0"));
	}

	/**
	 * After a network is compiled and propagated, the junction tree's static helpers
	 * (temporary lists and table clones used in absorb) must not keep it in memory.
	 * Needs no display.
	 */
	@Test
	public void testPropagatedNetworkIsGarbageCollected() throws Exception {
		List<WeakReference<ProbabilisticNetwork>> references = new ArrayList<WeakReference<ProbabilisticNetwork>>();
		references.add(compileAndPropagate());
		assertEquals("A compiled and propagated network stays in memory", 0, collect(references));
	}

	/**
	 * Compiles asia.net with a {@link JunctionTreeAlgorithm}, adds a finding and propagates.
	 * @return a weak reference to the network, which is not referenced anywhere else.
	 */
	private WeakReference<ProbabilisticNetwork> compileAndPropagate() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(getAsiaFile());
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		return new WeakReference<ProbabilisticNetwork>(net);
	}
}
