package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.MebnIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * @author basic tests for explanations (description and alternative label) of
 *         {@link Entity}.
 */
public class SaveLoadEntityExplanationTest {

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	@Test
	public void test() throws Exception {
		// the mebn object to save
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Test");

		// create a categorical entity
		CategoricalStateEntity categorical = mebn.getCategoricalStatesEntityContainer()
				.createCategoricalEntity("categoricalTest");
		assertNotNull(categorical);
		categorical.setLabel("Label " + categorical.getName());
		categorical.setDescription("Description " + categorical.getName());
		mebn.getNamesUsed().add(categorical.getName());
		assertNotNull(mebn.getCategoricalStatesEntityContainer().getCategoricalState(categorical.getName()));

		// create an object entity
		ObjectEntity objectEntity = mebn.getObjectEntityContainer().createObjectEntity("MyObjectEntity",
				mebn.getObjectEntityContainer().getRootObjectEntity());
		assertNotNull(objectEntity);
		objectEntity.setLabel("Label " + objectEntity.getName());
		objectEntity.setDescription("Description " + objectEntity.getName());
		mebn.getNamesUsed().add(objectEntity.getName());
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName(objectEntity.getName()));

		// create entity instance
		ObjectEntityInstance instance = objectEntity.addInstance("instance1");
		assertNotNull(instance);
		instance.setLabel("Label " + instance.getName());
		instance.setDescription("Description " + instance.getName());
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName(instance.getName()));
		assertNotNull(objectEntity.getInstanceByName(instance.getName()));

		// save the MEBN
		File file = File.createTempFile(getClass().getName(), ".ubf");
		file.deleteOnExit();
		MebnIO io = UbfIO2Simple.getInstance();
		io.save(file, mebn);
		assertTrue(file.exists());

		// load the model we just saved
		MultiEntityBayesianNetwork loadedMEBN = (MultiEntityBayesianNetwork) io.load(file);
		assertNotNull(loadedMEBN);

		// make sure file lock is released
		file.delete();
		assertFalse(file.exists());

		// compare the labels/descriptions

		// categorical
		CategoricalStateEntity loadedCategorical = loadedMEBN.getCategoricalStatesEntityContainer()
				.getCategoricalState(categorical.getName());
		assertNotNull(loadedCategorical);
		assertEquals(categorical.getName(), loadedCategorical.getName());
		assertEquals(categorical.getDescription().trim(), loadedCategorical.getDescription().trim());
		assertEquals(categorical.getLabel().trim(), loadedCategorical.getLabel().trim());

		// object entity
		ObjectEntity loadedObjectEntity = loadedMEBN.getObjectEntityContainer()
				.getObjectEntityByName(objectEntity.getName());
		assertNotNull(loadedObjectEntity);
		assertEquals(loadedObjectEntity.getName(), objectEntity.getName());
		assertEquals(loadedObjectEntity.getDescription().trim(), objectEntity.getDescription().trim());
		assertEquals(loadedObjectEntity.getLabel().trim(), objectEntity.getLabel().trim());

		// instance
		ObjectEntityInstance loadedInstance = loadedMEBN.getObjectEntityContainer()
				.getEntityInstanceByName(instance.getName());
		assertNotNull(loadedInstance);
		assertEquals(loadedInstance.getName(), instance.getName());
		assertEquals(loadedInstance.getDescription().trim(), instance.getDescription().trim());
		assertEquals(loadedInstance.getLabel().trim(), instance.getLabel().trim());
		assertNotNull(loadedObjectEntity.getInstanceByName(loadedInstance.getName()));
		assertEquals(loadedInstance.getName(),
				loadedObjectEntity.getInstanceByName(loadedInstance.getName()).getName());

	}

}
