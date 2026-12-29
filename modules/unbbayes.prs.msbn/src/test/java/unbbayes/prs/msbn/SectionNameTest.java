package unbbayes.prs.msbn;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Field;

import org.junit.Test;

/**
 * Core offers no other algorithm for a section of an MSBN, because that would calculate the section alone (UnBBayes#2989). It knows a
 * section by the name of its class, so that name has to stay.
 */
public class SectionNameTest {

	/** By reflection, because this module also compiles with the released core, which may not have it. */
	@Test
	public void coreKnowsTheClassOfASection() throws Exception {
		Field name = Class.forName("unbbayes.gui.NetworkOptions").getDeclaredField("SECTION");
		name.setAccessible(true);
		assertEquals(SubNetwork.class.getName(), name.get(null));
	}
}
