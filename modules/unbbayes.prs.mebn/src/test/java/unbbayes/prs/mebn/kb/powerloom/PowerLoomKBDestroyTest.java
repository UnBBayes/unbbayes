package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import edu.isi.powerloom.logic.Logic;
import edu.isi.stella.Module;
import edu.isi.stella.Stella;

/**
 * {@link PowerLoomKB#destroy()} takes a knowledge base's two modules out of the PowerLoom engine (#2617). PowerLoom is one
 * engine per program; a knowledge base per query whose modules stayed made every later query slower (the learning
 * module's tests took 3 to 9 times longer in one JVM than alone).
 */
public class PowerLoomKBDestroyTest {

	/** The number of modules the engine holds now. */
	private static int modules() {
		int n = 0;
		for (edu.isi.stella.Iterator it = Stella.allModules(); it.nextP();) {
			n++;
		}
		return n;
	}

	private static Module module(PowerLoomKB kb, String field) throws Exception {
		Field f = PowerLoomKB.class.getDeclaredField(field);
		f.setAccessible(true);
		return (Module) f.get(kb);
	}

	@Test
	public void destroyRemovesBothModulesAndASecondCallDoesNothing() throws Exception {
		PowerLoomKB first = PowerLoomKB.getNewInstanceKB();  // starts the engine, so the count below has its own modules
		int before = modules();
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		assertEquals("a knowledge base adds its generative and its finding module", before + 2, modules());
		assertNotNull(module(kb, "moduleGenerative"));
		assertNotNull(module(kb, "moduleFinding"));

		kb.destroy();
		assertEquals("both are gone", before, modules());
		kb.destroy();
		assertEquals("a second call changes nothing", before, modules());

		first.destroy();
		assertEquals(before - 2, modules());
	}

	@Test
	public void aHundredKnowledgeBasesLeaveNoModuleBehind() {
		PowerLoomKB.getNewInstanceKB().destroy();  // starts the engine
		int before = modules();
		for (int i = 0; i < 100; i++) {
			PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
			kb.clearKnowledgeBase();
			kb.destroy();
		}
		assertEquals(before, modules());
		// and the engine still works: a new knowledge base can be made and emptied
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		kb.clearKnowledgeBase();
		assertTrue(modules() == before + 2);
		kb.destroy();
	}

	/** How many names (symbols and surrogates) the tables that the whole engine shares have room for. */
	private static int names() {
		return Stella.$SYMBOL_ARRAY$.topSymbolOffset + Stella.$SURROGATE_ARRAY$.topSymbolOffset;
	}

	/** A knowledge base where each of 20 ships is near the one {@code step} further on; the names are the same in every one. */
	private static PowerLoomKB filled(int step) {
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		kb.executeCommand("(defconcept Ship)");
		kb.executeCommand("(defrelation near ((?a Ship) (?b Ship)))");
		for (int i = 0; i < 20; i++) {
			kb.executeCommand("(assert (Ship S" + i + "))");
		}
		for (int i = 0; i < 20; i++) {
			kb.executeCommand("(assert (near S" + i + " S" + (i + step) % 20 + "))");
		}
		return kb;
	}

	private static String near(PowerLoomKB kb, int from, int to) {
		return kb.executeCommand("(ask (near S" + from + " S" + to + "))");
	}

	/** #3627: a removed knowledge base left its names in the engine's tables, and every later removal walked through all of them. */
	@Test
	public void aRemovedKnowledgeBaseLeavesOnlyTheNamesOfItsModules() {
		filled(1).destroy();  // starts the engine, and makes the names that are made once
		int before = names();
		for (int i = 0; i < 20; i++) {
			filled(1).destroy();
		}
		// the names of its two modules stay, as a symbol and as a surrogate each: 4 of more than 40
		assertTrue("20 knowledge bases left " + (names() - before) + " names", names() - before <= 20 * 4);
	}

	/** Knowledge bases use the same names for different things: removing one must not change what another one answers. */
	@Test
	public void removingAKnowledgeBaseLeavesTheAnswersOfTheOthers() {
		PowerLoomKB kept = filled(3);
		String yes = near(kept, 0, 3);
		String no = near(kept, 0, 5);
		assertTrue(yes + " / " + no, !yes.equals(no));
		for (int i = 0; i < 10; i++) {
			PowerLoomKB other = filled(5);
			assertEquals(yes, near(other, 0, 5));
			assertEquals(no, near(other, 0, 3));
			other.destroy();
			assertEquals(yes, near(kept, 0, 3));
			assertEquals(no, near(kept, 0, 5));
		}
		kept.destroy();
	}

	/** Several threads make, ask and remove knowledge bases at once: the places that one frees in the tables are taken by another. */
	@Test(timeout = 120000)
	public void severalThreadsMakeAndRemoveKnowledgeBasesAtOnce() throws Exception {
		PowerLoomKB first = filled(1);
		final String yes = near(first, 0, 1);
		final String no = near(first, 0, 2);
		first.destroy();
		final List<Throwable> failures = Collections.synchronizedList(new ArrayList<Throwable>());
		Thread[] threads = new Thread[4];
		for (int t = 0; t < threads.length; t++) {
			final int step = t + 1;
			threads[t] = new Thread(() -> {
				try {
					for (int i = 0; i < 15; i++) {
						PowerLoomKB kb = filled(step);
						for (int to = 1; to <= 4; to++) {
							assertEquals("step " + step + ", ship " + to, to == step ? yes : no, near(kb, 0, to));
						}
						kb.destroy();
					}
				} catch (Throwable e) {
					failures.add(e);
				}
			});
			threads[t].start();
		}
		for (Thread t : threads) {
			t.join();
		}
		assertEquals(String.valueOf(failures), 0, failures.size());
	}

	/**
	 * Making, asking and removing a knowledge base wait for PowerLoom's own lock. When only the removal did, a fact of another
	 * thread's knowledge base was lost about once in 2,000 knowledge bases: too seldom for the test above.
	 */
	@Test(timeout = 60000)
	public void makingAskingAndRemovingWaitForPowerLoomsLock() throws Exception {
		final PowerLoomKB kb = filled(1);
		final PowerLoomKB[] made = new PowerLoomKB[1];
		Runnable[] calls = { () -> made[0] = PowerLoomKB.getNewInstanceKB(), () -> kb.query("any", () -> "asked"), () -> kb.destroy() };
		for (int i = 0; i < calls.length; i++) {
			Thread other = new Thread(calls[i]);
			synchronized (Logic.$POWERLOOM_LOCK$) {
				other.start();
				other.join(200);
				assertTrue("call " + i + " didn't wait", other.isAlive());
			}
			other.join();
		}
		assertTrue(kb.isDestroyed());
		made[0].destroy();
	}

	/** A destroyed knowledge base fails cleanly, saying what to do, instead of asking PowerLoom for a module that is gone. */
	@Test
	public void aDestroyedKnowledgeBaseRefusesToBeUsed() {
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		assertTrue(!kb.isDestroyed());
		kb.destroy();
		assertTrue(kb.isDestroyed());
		try {
			kb.existEntity("anything");
			org.junit.Assert.fail("existEntity must refuse");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("was destroyed") && e.getMessage().contains("getNewInstanceKB"));
		}
		try {
			kb.executeCommand("(retrieve all (?x) (concept ?x))");
			org.junit.Assert.fail("executeCommand must refuse");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("was destroyed"));
		}
		try {
			kb.getEntityByType("Thing");
			org.junit.Assert.fail("getEntityByType must refuse");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("was destroyed"));
		}
		// emptying it again is harmless: callers empty in a finally block
		kb.clearFindings();
		kb.clearKnowledgeBase();
	}

	/** A knowledge base whose removal of a module fails while {@link #failuresLeft} is above zero, counted from {@link #skip} calls in. */
	private static final class Failing extends PowerLoomKB {
		int skip;
		int failuresLeft = 1;

		Failing(int id, int skip) {
			super(id);
			this.skip = skip;
		}

		@Override
		protected void removeModule(Module module) {
			if (skip-- <= 0 && failuresLeft-- > 0) {
				throw new IllegalStateException("PowerLoom could not remove the module (made up by the test)");
			}
			super.removeModule(module);
		}
	}

	/**
	 * #2673: a destroy() that PowerLoom fails must not leave a knowledge base that claims to be destroyed. Its modules are still
	 * in the engine, and a definition left there breaks every later query (#1771); since nothing empties a destroyed knowledge
	 * base, it must stay usable: emptying it works, and so does trying again.
	 */
	@Test
	public void aFailedDestroyLeavesTheKnowledgeBaseUsableAndASecondTryFinishesIt() {
		PowerLoomKB.getNewInstanceKB().destroy();  // starts the engine
		int before = modules();
		// skip 0: the finding module's removal fails, nothing is removed; skip 1: the generative one's fails, the finding one is gone
		for (int skip = 0; skip <= 1; skip++) {
			Failing kb = new Failing(900000 + skip, skip);
			assertEquals(before + 2, modules());
			try {
				kb.destroy();
				org.junit.Assert.fail("the failure must reach the caller");
			} catch (IllegalStateException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("made up by the test"));
			}
			assertTrue("not destroyed: its modules, or one of them, are still in the engine", !kb.isDestroyed());
			assertEquals(before + 2 - skip, modules());
			kb.clearKnowledgeBase();  // still allowed, and must not touch the module that is already gone
			kb.clearFindings();
			kb.destroy();  // the second try finishes the job, without removing the finding module twice
			assertTrue(kb.isDestroyed());
			assertEquals("nothing left behind", before, modules());
		}
	}
}
