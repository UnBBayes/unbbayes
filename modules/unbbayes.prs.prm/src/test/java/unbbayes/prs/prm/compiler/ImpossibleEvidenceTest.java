package unbbayes.prs.prm.compiler;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Collections;

import org.junit.Test;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;

/** Values in the data that the model can't have give a message, not a network of zeros (#535). */
public class ImpossibleEvidenceTest {

	@Test
	public void valuesThatCannotBeAreReported() throws Exception {
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(new File("examples/BloodType_AUX.sql"));
		IPRMClass person = prm.findPRMClassByName("Person");
		// two parents of type O have a child of type O, so George Washington can't be an A
		value(person, "Augustine").setValue("O");
		value(person, "Mary").setValue("O");
		value(person, "George Washington").setValue("A");
		try {
			PRMToBNCompiler.newInstance().compile(null, prm, Collections.singletonList(value(person, "George Washington")));
			fail("the values are impossible");
		} catch (ImpossibleEvidenceException expected) {
			assertNotNull(expected.getMessage());
			assertTrue(expected.getMessage(), expected.getMessage().length() > 0);
		}
	}

	private static IAttributeValue value(IPRMClass person, String id) {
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
