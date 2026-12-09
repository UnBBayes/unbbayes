package unbbayes.io.prm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import unbbayes.prs.prm.IAttributeDescriptor;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;

/**
 * Pins the shipped example {@code examples/BloodType.sql} (issue #533): it must load with the states of
 * Person.BloodType and its dependency on the father's and the mother's blood type.
 * <p>
 * It only loads the file. Compiling George Washington's BloodType from it still fails (the compiler allows only one
 * dependency chain to the same attribute); {@code BloodType_AUX.sql} is the example that compiles.
 */
public class BloodTypeExampleTest {

	/** Loads the example, which sits in the module's folder (the working directory of the tests). */
	@Test
	public void bloodTypeLoadsWithStatesAndDependencies() throws Exception {
		File file = new File("examples/BloodType.sql");
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(file);
		IPRMClass person = prm.findPRMClassByName("Person");
		assertNotNull(person);
		assertNotNull("The column must be called BloodType", person.findAttributeDescriptorByName("BloodType"));
		assertEquals(null, person.findAttributeDescriptorByName("BloodTp"));
		IAttributeDescriptor bloodType = person.findAttributeDescriptorByName("BloodType");
		assertEquals(4, bloodType.getStatesSize());
		assertEquals("A", bloodType.getStateAt(0));
		assertEquals("B", bloodType.getStateAt(1));
		assertEquals("AB", bloodType.getStateAt(2));
		assertEquals("O", bloodType.getStateAt(3));
		assertNotNull(bloodType.getPRMDependency());
		assertEquals("Father and Mother", 2, bloodType.getPRMDependency().getDependencyChains().size());
	}
}
