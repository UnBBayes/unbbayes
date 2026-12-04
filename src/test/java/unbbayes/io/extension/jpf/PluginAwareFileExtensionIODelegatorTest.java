package unbbayes.io.extension.jpf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.gui.GlobalOptionsDialog;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Tests for {@link PluginAwareFileExtensionIODelegator}, particularly the
 * fix of issue #35: creating delegators (one is created by every
 * {@link unbbayes.controller.NetworkController} and by every
 * {@link NetworkWindow#openFile(java.io.File)}) must not keep adding
 * listeners to the singleton {@link UnBBayesPluginContextHolder}.
 */
public class PluginAwareFileExtensionIODelegatorTest {

	/** How many objects each test creates. Large enough to make a per-instance leak obvious. */
	private static final int NUMBER_OF_INSTANCES = 50;

	/**
	 * @return the current number of reload listeners in the singleton plugin holder.
	 */
	private static int countHolderListeners() {
		return UnBBayesPluginContextHolder.newInstance().getOnReloadListeners().size();
	}

	/**
	 * Creating many delegators (as many controllers would do) must not add
	 * strongly referenced listeners to the plugin holder.
	 */
	@Test
	public void testManyInstancesDoNotGrowHolderListeners() {
		int listenersBefore = countHolderListeners();

		List<PluginAwareFileExtensionIODelegator> created = new ArrayList<PluginAwareFileExtensionIODelegator>();
		for (int i = 0; i < NUMBER_OF_INSTANCES; i++) {
			// same call used by NetworkController's constructor and NetworkWindow#openFile
			created.add(PluginAwareFileExtensionIODelegator.newInstance());
		}

		assertEquals("Creating delegators must not add (strong) listeners to the plugin holder",
				listenersBefore, countHolderListeners());
		// all of them are still referenced, so all of them must still be registered (weakly) for reload
		assertTrue(UnBBayesPluginContextHolder.newInstance().getWeakOnReloadListeners().size() >= NUMBER_OF_INSTANCES);
	}

	/**
	 * A plugin reload event must still reach every live delegator (behavior prior to #35).
	 */
	@Test
	public void testReloadStillReachesLiveInstances() {
		final int[] reloadCount = new int[NUMBER_OF_INSTANCES];
		List<PluginAwareFileExtensionIODelegator> created = new ArrayList<PluginAwareFileExtensionIODelegator>();
		for (int i = 0; i < NUMBER_OF_INSTANCES; i++) {
			final int index = i;
			created.add(new PluginAwareFileExtensionIODelegator() {
				public void reloadPlugins() {
					reloadCount[index]++;
				}
			});
		}

		UnBBayesPluginContextHolder.newInstance().notifyReload(this);

		for (int i = 0; i < NUMBER_OF_INSTANCES; i++) {
			assertEquals("Delegator " + i + " was not reloaded exactly once", 1, reloadCount[i]);
		}
	}

	/**
	 * Delegators which are no longer referenced (e.g. their window was closed)
	 * must be garbage collectable, i.e. the plugin holder must not keep them alive.
	 */
	@Test
	public void testUnreferencedInstancesCanBeCollected() throws InterruptedException {
		WeakReference<PluginAwareFileExtensionIODelegator> ref = new WeakReference<PluginAwareFileExtensionIODelegator>(
				PluginAwareFileExtensionIODelegator.newInstance(false));
		assertTrue("Garbage collection did not release an unreferenced delegator", collect(ref));
	}

	/**
	 * Calls the garbage collector a few times, until the reference is cleared.
	 * @return true if the referenced object was collected.
	 */
	private static boolean collect(WeakReference<?> ref) throws InterruptedException {
		// GC is only a hint, so try a few times
		for (int i = 0; i < 100 && ref.get() != null; i++) {
			System.gc();
			Thread.sleep(20);
		}
		return ref.get() == null;
	}

	/**
	 * Opening and closing many network windows (each one creates a
	 * {@link unbbayes.controller.NetworkController}, hence a delegator, and a
	 * toolbar listening to plugin reloads) and their option dialogs must not
	 * grow the plugin holder's listener list. Requires a display (e.g. Xvfb).
	 */
	@Test
	public void testOpeningAndClosingWindowsDoesNotGrowHolderListeners() {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());

		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("a1");
		node.appendState("a2");
		node.initMarginalList();
		net.addNode(node);

		// open/close a window (and its options dialog) once, so that singletons that
		// register listeners lazily (e.g. plugin managers) are already initialized before counting
		NetworkWindow firstWindow = new NetworkWindow(net);
		new GlobalOptionsDialog(firstWindow.getController()).dispose();
		firstWindow.dispose();
		int listenersBefore = countHolderListeners();

		for (int i = 0; i < NUMBER_OF_INSTANCES; i++) {
			NetworkWindow window = new NetworkWindow(net);
			// the "global options" dialog of a window also used to add a listener per instance
			new GlobalOptionsDialog(window.getController()).dispose();
			window.dispose();
		}

		assertEquals("Opening/closing windows must not add (strong) listeners to the plugin holder",
				listenersBefore, countHolderListeners());
		// Note: we do not assert that closed windows are garbage collected, because
		// NetworkWindow instances are currently retained by something outside the
		// plugin holder (not related to issue #35).
	}
}
