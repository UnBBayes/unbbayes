package unbbayes.prs.mebn.compiler.extension.jpf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.lang.ref.WeakReference;

import org.junit.Test;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/** Each table's compiler has a manager of its own, so managers are freed with their compilers (#3282). */
public class UserDefinedFunctionPluginManagerTest {

	/** Counts its reloads instead of reading the plug-ins. */
	private static class CountingManager extends UserDefinedFunctionPluginManager {
		private int reloads;

		@Override
		public void reloadPlugins() {
			reloads++;
		}
	}

	private static void collectGarbage(WeakReference<?> until) throws InterruptedException {
		for (int i = 0; i < 50 && until.get() != null; i++) {
			System.gc();
			Thread.sleep(10);
		}
	}

	@Test
	public void aManagerThatNothingUsesIsFreed() throws Exception {
		WeakReference<Object> manager = new WeakReference<Object>(UserDefinedFunctionPluginManager.getInstance(false));
		collectGarbage(manager);
		assertNull("UnBBayes still holds it", manager.get());
	}

	/** Its listener must last as long as the manager, also after the garbage was collected. */
	@Test
	public void aManagerInUseReloadsWithThePlugins() throws Exception {
		CountingManager manager = new CountingManager();
		WeakReference<Object> unused = new WeakReference<Object>(new Object());
		collectGarbage(unused);
		assertNull("the garbage was collected", unused.get());

		UnBBayesPluginContextHolder.newInstance().notifyReload(this);
		assertEquals(1, manager.reloads);
	}
}
