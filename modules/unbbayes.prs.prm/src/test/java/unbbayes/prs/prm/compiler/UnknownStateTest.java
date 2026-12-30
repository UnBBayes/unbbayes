package unbbayes.prs.prm.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Collections;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;

/** An observed value that is not a state gives a message instead of being left out (#4667). */
public class UnknownStateTest {

	private static final File EXAMPLE = new File("examples/BloodType_AUX.sql");

	private Locale saved;

	@Before
	public void english() {
		saved = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restore() {
		Locale.setDefault(saved);
	}

	@Test
	public void differentCapitalsAreReportedWithTheStateProbablyMeant() throws Exception {
		String message = messageFor("o");
		assertTrue(message, message.startsWith("Person_Augustine, BloodType: the value \"o\" is not one of the states"
				+ " (\"A\", \"B\", \"AB\", \"O\")."));
		assertTrue(message, message.endsWith("Did you mean \"O\"?"));
	}

	@Test
	public void aSpaceAtTheEndIsReportedWithTheStateProbablyMeant() throws Exception {
		String message = messageFor("AB ");
		assertTrue(message, message.contains("\"AB \""));
		assertTrue(message, message.endsWith("Did you mean \"AB\"?"));
	}

	@Test
	public void anotherWordIsReported() throws Exception {
		String message = messageFor("maybe");
		assertTrue(message, message.contains("\"maybe\""));
		assertTrue(message, !message.contains("Did you mean"));
	}

	@Test
	public void everyWrongValueIsNamed() throws Exception {
		IPRM prm = load(EXAMPLE);
		value(prm, "Augustine").setValue("x");
		value(prm, "Mary").setValue("y");
		String[] lines = messageFrom(prm).split("\n");
		assertEquals(2, lines.length);
		assertTrue(lines[0], lines[0].startsWith("Person_Augustine,"));
		assertTrue(lines[1], lines[1].startsWith("Person_Mary,"));
	}

	@Test
	public void anEmptiedCellIsNotKnown() throws Exception {
		IPRM prm = load(EXAMPLE);
		value(prm, "Augustine").setValue("");
		assertSameAsUnchanged(prm);
		value(prm, "Augustine").setValue(null); // what the window stores for an emptied cell
		assertSameAsUnchanged(prm);
	}

	@Test
	public void aNullInAFileIsNotKnown() throws Exception {
		// the example's row is (NULL, 'Augustine', NULL, NULL)
		IPRM prm = load(EXAMPLE);
		assertEquals(null, value(prm, "Augustine").getValue());
		assertEquals(4, marginals(prm).length); // compiles, with no message
	}

	private void assertSameAsUnchanged(IPRM prm) throws Exception {
		double[] expected = marginals(load(EXAMPLE));
		double[] found = marginals(prm);
		for (int i = 0; i < expected.length; i++) {
			assertEquals(expected[i], found[i], 1e-6);
		}
	}

	private static double[] marginals(IPRM prm) {
		TreeVariable node = (TreeVariable) ((unbbayes.prs.Network) compile(prm))
				.getNode("Person_George Washington_BloodType");
		double[] ret = new double[node.getStatesSize()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = node.getMarginalAt(i);
		}
		return ret;
	}

	private String messageFor(String augustine) throws Exception {
		IPRM prm = load(EXAMPLE);
		value(prm, "Augustine").setValue(augustine);
		return messageFrom(prm);
	}

	private static String messageFrom(IPRM prm) {
		try {
			compile(prm);
		} catch (UnknownStateException expected) {
			return expected.getMessage();
		}
		fail("the value is not a state");
		return null;
	}

	private static unbbayes.prs.Graph compile(IPRM prm) {
		return PRMToBNCompiler.newInstance().compile(null, prm,
				Collections.singletonList(value(prm, "George Washington")));
	}

	private static IPRM load(File file) throws Exception {
		return (IPRM) new DefaultSQLPRMIO().load(file);
	}

	private static IAttributeValue value(IPRM prm, String id) {
		IPRMClass person = prm.findPRMClassByName("Person");
		for (IPRMObject object : person.getPRMObjects()) {
			IAttributeValue name = object.getAttributeValueMap().get(person.findAttributeDescriptorByName("id"));
			if (name != null && id.equals(name.getValue())) {
				IAttributeValue found = object.getAttributeValueMap().get(person.findAttributeDescriptorByName("BloodType"));
				assertNotNull(found);
				return found;
			}
		}
		throw new AssertionError(id);
	}
}
