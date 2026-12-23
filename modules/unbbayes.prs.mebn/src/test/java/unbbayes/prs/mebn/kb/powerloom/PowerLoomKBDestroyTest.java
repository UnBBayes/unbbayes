package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;

import org.junit.Test;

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
