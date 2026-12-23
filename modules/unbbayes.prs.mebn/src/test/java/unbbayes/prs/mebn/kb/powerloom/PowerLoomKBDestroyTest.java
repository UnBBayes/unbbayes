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
}
