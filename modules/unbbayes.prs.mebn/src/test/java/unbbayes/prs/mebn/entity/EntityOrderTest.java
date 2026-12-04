package unbbayes.prs.mebn.entity;

import java.util.Random;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import junit.framework.TestCase;
import unbbayes.prs.mebn.entity.exception.ObjectEntityHasInstancesException;
import unbbayes.prs.mebn.entity.exception.TypeException;

/**
 * Very simple test method to check ordering of entities.
 * @author cardialfly
 * @see Entity#compareTo(Entity)
 */
public class EntityOrderTest extends TestCase {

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

	/**
	 * Test method for {@link unbbayes.prs.mebn.entity.Entity#compareTo(unbbayes.prs.mebn.entity.Entity)}.
	 * @throws TypeException 
	 * @throws ObjectEntityHasInstancesException 
	 */
	@Test
	public void testCompareTo() throws TypeException, ObjectEntityHasInstancesException {
		long seed = System.currentTimeMillis();
//		long seed = 1568403971970L;
		
		System.out.println("Seed = " + seed);
		
		// compare booleans
		BooleanStatesEntityContainer booleanContainer = new BooleanStatesEntityContainer();
		
		assertTrue(booleanContainer.getFalseStateEntity().compareTo(booleanContainer.getTrueStateEntity()) < 0);
		assertTrue(booleanContainer.getFalseStateEntity().compareTo(booleanContainer.getAbsurdStateEntity()) < 0);
		assertTrue(booleanContainer.getTrueStateEntity().compareTo(booleanContainer.getAbsurdStateEntity()) < 0);
		
		assertEquals(0, booleanContainer.getFalseStateEntity().compareTo(booleanContainer.getFalseStateEntity()));
		assertEquals(0, booleanContainer.getTrueStateEntity().compareTo(booleanContainer.getTrueStateEntity()));
		assertEquals(0, booleanContainer.getAbsurdStateEntity().compareTo(booleanContainer.getAbsurdStateEntity()));
		
		assertTrue(booleanContainer.getTrueStateEntity().compareTo(booleanContainer.getFalseStateEntity()) > 0);
		assertTrue(booleanContainer.getAbsurdStateEntity().compareTo(booleanContainer.getFalseStateEntity()) > 0);
		assertTrue(booleanContainer.getAbsurdStateEntity().compareTo(booleanContainer.getTrueStateEntity()) > 0);
		
		
		// generate 2 random numbers to compare numerics
		Random rand = new Random(seed);
		float num1 = rand.nextFloat();
		float num2 = rand.nextFloat();
		
		
		// compare numerics of categorical entities

		CategoricalStatesEntityContainer categoricalContainer = new CategoricalStatesEntityContainer();
		Entity entity1 = categoricalContainer.createCategoricalEntity(Float.toString(num1));
		Entity entity2 = categoricalContainer.createCategoricalEntity(Float.toString(num2));
		
		assertEquals("Seed = " + seed, 0, entity1.compareTo(entity1));
		assertEquals("Seed = " + seed, 0, entity2.compareTo(entity2));
		
		assertEquals("Seed = " + seed, num1 < num2, entity1.compareTo(entity2) < 0);
		assertEquals("Seed = " + seed, num1 == num2, entity1.compareTo(entity2) == 0);
		assertEquals("Seed = " + seed, num1 > num2, entity1.compareTo(entity2) > 0);
		assertEquals("Seed = " + seed, num2 < num1, entity2.compareTo(entity1) < 0);
		assertEquals("Seed = " + seed, num2 == num1, entity2.compareTo(entity1) == 0);
		assertEquals("Seed = " + seed, num2 > num1, entity2.compareTo(entity1) > 0);
		
		// compare names of categorical entities
		entity1 = categoricalContainer.createCategoricalEntity("ABCDE");
		entity2 = categoricalContainer.createCategoricalEntity("ABCDF");
		assertEquals("Seed = " + seed, 0, entity1.compareTo(entity1));
		assertEquals("Seed = " + seed, 0, entity2.compareTo(entity2));
		assertTrue("Seed = " + seed, entity1.compareTo(entity2) < 0);
		assertTrue("Seed = " + seed, entity2.compareTo(entity1) > 0);
		
		
		// compare numerics of object entities
		ObjectEntityContainer entityContainer = new ObjectEntityContainer(new TypeContainer());
		entity1 = entityContainer.createObjectEntity(Float.toString(num1));
		entity2 = entityContainer.createObjectEntity(Float.toString(num2));
		
		assertEquals(0, entity1.compareTo(entity1));
		assertEquals(0, entity2.compareTo(entity2));
		
		assertEquals("Seed = " + seed, num1 < num2, entity1.compareTo(entity2) < 0);
		assertEquals("Seed = " + seed, num1 == num2, entity1.compareTo(entity2) == 0);
		assertEquals("Seed = " + seed, num1 > num2, entity1.compareTo(entity2) > 0);
		assertEquals("Seed = " + seed, num2 < num1, entity2.compareTo(entity1) < 0);
		assertEquals("Seed = " + seed, num2 == num1, entity2.compareTo(entity1) == 0);
		assertEquals("Seed = " + seed, num2 > num1, entity2.compareTo(entity1) > 0);
		
		// compare numerics of object entity individual
		ObjectEntityInstance inst_1_1 = ((ObjectEntity)entity1).addInstance(Float.toString(num1));
		assertEquals(0, inst_1_1.compareTo(inst_1_1));
		ObjectEntityInstance inst_1_2 = ((ObjectEntity)entity1).addInstance(Float.toString(num2));
		assertEquals(0, inst_1_2.compareTo(inst_1_2));
		ObjectEntityInstance inst_2_1 = ((ObjectEntity)entity2).addInstance(Float.toString(num1));
		assertEquals(0, inst_2_1.compareTo(inst_2_1));
		ObjectEntityInstance inst_2_2 = ((ObjectEntity)entity2).addInstance(Float.toString(num2));
		assertEquals(0, inst_2_2.compareTo(inst_2_2));
		
		// it's ordered by name
		assertEquals("Seed = " + seed, num1 < num2, inst_1_1.compareTo(inst_1_2) < 0);
		assertEquals("Seed = " + seed, num1 == num2, inst_1_1.compareTo(inst_1_2) == 0);
		assertEquals("Seed = " + seed, num1 > num2, inst_1_1.compareTo(inst_1_2) > 0);
		assertEquals("Seed = " + seed, num2 < num1, inst_1_2.compareTo(inst_1_1) < 0);
		assertEquals("Seed = " + seed, num2 == num1, inst_1_2.compareTo(inst_1_1) == 0);
		assertEquals("Seed = " + seed, num2 > num1, inst_1_2.compareTo(inst_1_1) > 0);
		
		assertEquals("Seed = " + seed, num1 < num2, inst_2_1.compareTo(inst_2_2) < 0);
		assertEquals("Seed = " + seed, num1 == num2, inst_2_1.compareTo(inst_2_2) == 0);
		assertEquals("Seed = " + seed, num1 > num2, inst_2_1.compareTo(inst_2_2) > 0);
		assertEquals("Seed = " + seed, num2 < num1, inst_2_2.compareTo(inst_2_1) < 0);
		assertEquals("Seed = " + seed, num2 == num1, inst_2_2.compareTo(inst_2_1) == 0);
		assertEquals("Seed = " + seed, num2 > num1, inst_2_2.compareTo(inst_2_1) > 0);
		
//		// if different entity, it's ordered by entity's name
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_1.compareTo(inst_2_1) < 0);
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_2.compareTo(inst_2_1) < 0);
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_1.compareTo(inst_2_2) < 0);
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_2.compareTo(inst_2_2) < 0);
//		
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_1.compareTo(inst_1_1) < 0);
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_2.compareTo(inst_1_1) < 0);
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_1.compareTo(inst_1_2) < 0);
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_2.compareTo(inst_1_2) < 0);
//		
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_1.compareTo(inst_2_1) == 0);
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_2.compareTo(inst_2_1) == 0);
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_1.compareTo(inst_2_2) == 0);
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_2.compareTo(inst_2_2) == 0);
//		
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_1.compareTo(inst_1_1) == 0);
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_2.compareTo(inst_1_1) == 0);
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_1.compareTo(inst_1_2) == 0);
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_2.compareTo(inst_1_2) == 0);
//		
//
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_1.compareTo(inst_2_1) > 0);
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_2.compareTo(inst_2_1) > 0);
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_1.compareTo(inst_2_2) > 0);
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_2.compareTo(inst_2_2) > 0);
//		
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_1.compareTo(inst_1_1) > 0);
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_2.compareTo(inst_1_1) > 0);
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_1.compareTo(inst_1_2) > 0);
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_2.compareTo(inst_1_2) > 0);
		
		
		
		// compare names (alphabetic order) of object entities
		entity1 = entityContainer.createObjectEntity("asdf");
		entity2 = entityContainer.createObjectEntity("asdfa");
		
		assertEquals(0, entity1.compareTo(entity1));
		assertEquals(0, entity2.compareTo(entity2));
		
		// adjust num so that num1 > num2 if entity1.getName() > entity2.getName()
		num1 = entity1.getName().compareTo(entity2.getName());
		num2 = entity2.getName().compareTo(entity1.getName());
		
		assertEquals("Seed = " + seed, num1 < num2, entity1.compareTo(entity2) < 0);
		assertEquals("Seed = " + seed, num1 == num2, entity1.compareTo(entity2) == 0);
		assertEquals("Seed = " + seed, num1 > num2, entity1.compareTo(entity2) > 0);
		assertEquals("Seed = " + seed, num2 < num1, entity2.compareTo(entity1) < 0);
		assertEquals("Seed = " + seed, num2 == num1, entity2.compareTo(entity1) == 0);
		assertEquals("Seed = " + seed, num2 > num1, entity2.compareTo(entity1) > 0);
		
		// compare names (alphabetic order) of object entity individual
		inst_1_1 = ((ObjectEntity)entity1).addInstance("qwerty");
		assertEquals(0, inst_1_1.compareTo(inst_1_1));
		inst_1_2 = ((ObjectEntity)entity1).addInstance("qwertyu");
		assertEquals(0, inst_1_2.compareTo(inst_1_2));
		inst_2_1 = ((ObjectEntity)entity2).addInstance("qawsedrftgyhujikolp");
		assertEquals(0, inst_2_1.compareTo(inst_2_1));
		inst_2_2 = ((ObjectEntity)entity2).addInstance("qawsedrftgyhujikolpa");
		assertEquals(0, inst_2_2.compareTo(inst_2_2));
		
		
		// it's ordered by name
		assertEquals("Seed = " + seed, inst_1_1.getName().compareTo(inst_1_2.getName()) < 0, inst_1_1.compareTo(inst_1_2) < 0);
		assertEquals("Seed = " + seed, inst_1_1.getName().compareTo(inst_1_2.getName()) == 0, inst_1_1.compareTo(inst_1_2) == 0);
		assertEquals("Seed = " + seed, inst_1_1.getName().compareTo(inst_1_2.getName()) > 0, inst_1_1.compareTo(inst_1_2) > 0);
		assertEquals("Seed = " + seed, inst_1_2.getName().compareTo(inst_1_1.getName()) < 0, inst_1_2.compareTo(inst_1_1) < 0);
		assertEquals("Seed = " + seed, inst_1_2.getName().compareTo(inst_1_1.getName()) == 0, inst_1_2.compareTo(inst_1_1) == 0);
		assertEquals("Seed = " + seed, inst_1_2.getName().compareTo(inst_1_1.getName()) > 0, inst_1_2.compareTo(inst_1_1) > 0);
		
		// if different entity, it's ordered by entity's name
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_1.compareTo(inst_2_1) < 0);
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_2.compareTo(inst_2_1) < 0);
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_1.compareTo(inst_2_2) < 0);
//		assertEquals(entity1.compareTo(entity2) < 0, inst_1_2.compareTo(inst_2_2) < 0);
//		
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_1.compareTo(inst_1_1) < 0);
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_2.compareTo(inst_1_1) < 0);
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_1.compareTo(inst_1_2) < 0);
//		assertEquals(entity2.compareTo(entity1) < 0, inst_2_2.compareTo(inst_1_2) < 0);
//		
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_1.compareTo(inst_2_1) == 0);
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_2.compareTo(inst_2_1) == 0);
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_1.compareTo(inst_2_2) == 0);
//		assertEquals(entity1.compareTo(entity2) == 0, inst_1_2.compareTo(inst_2_2) == 0);
//		
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_1.compareTo(inst_1_1) == 0);
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_2.compareTo(inst_1_1) == 0);
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_1.compareTo(inst_1_2) == 0);
//		assertEquals(entity2.compareTo(entity1) == 0, inst_2_2.compareTo(inst_1_2) == 0);
//		
//		
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_1.compareTo(inst_2_1) > 0);
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_2.compareTo(inst_2_1) > 0);
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_1.compareTo(inst_2_2) > 0);
//		assertEquals(entity1.compareTo(entity2) > 0, inst_1_2.compareTo(inst_2_2) > 0);
//		
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_1.compareTo(inst_1_1) > 0);
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_2.compareTo(inst_1_1) > 0);
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_1.compareTo(inst_1_2) > 0);
//		assertEquals(entity2.compareTo(entity1) > 0, inst_2_2.compareTo(inst_1_2) > 0);
		
		

		// test entities with explicit order
		entity1 = entityContainer.createObjectEntity("orderedEntity");
		((ObjectEntity)entity1).setOrdereable(true);
		assertEquals(0, entity1.compareTo(entity1));
		
		// compare order of object entity individual
		inst_1_1 = ((ObjectEntity)entity1).addInstance("qwerty");
		assertEquals(0, inst_1_1.compareTo(inst_1_1));
		
		inst_1_2 = ((ObjectEntity)entity1).addInstance("qwertyu");
		((ObjectEntityInstanceOrdereable)inst_1_2).setPrev((ObjectEntityInstanceOrdereable) inst_1_1);
		assertEquals(0, inst_1_2.compareTo(inst_1_2));
		
		inst_2_1 = ((ObjectEntity)entity1).addInstance("asdf");
		((ObjectEntityInstanceOrdereable)inst_2_1).setPrev((ObjectEntityInstanceOrdereable) inst_1_2);
		assertEquals(0, inst_2_1.compareTo(inst_2_1));
		
		inst_2_2 = ((ObjectEntity)entity1).addInstance("asdfg");
		((ObjectEntityInstanceOrdereable)inst_2_2).setPrev((ObjectEntityInstanceOrdereable) inst_2_1);
		assertEquals(0, inst_2_2.compareTo(inst_2_2));
		
		assertTrue(inst_1_1.compareTo(inst_1_2) < 0);
		assertTrue(inst_1_1.compareTo(inst_2_1) < 0);
		assertTrue(inst_1_1.compareTo(inst_2_2) < 0);
		assertTrue(inst_1_2.compareTo(inst_1_1) > 0);
		assertTrue(inst_2_1.compareTo(inst_1_1) > 0);
		assertTrue(inst_2_2.compareTo(inst_1_1) > 0);
		
		assertTrue(inst_1_2.compareTo(inst_2_1) < 0);
		assertTrue(inst_1_2.compareTo(inst_2_2) < 0);
		assertTrue(inst_2_1.compareTo(inst_1_2) > 0);
		assertTrue(inst_2_2.compareTo(inst_1_2) > 0);
		
		assertTrue(inst_2_1.compareTo(inst_2_2) < 0);
		assertTrue(inst_2_2.compareTo(inst_2_1) > 0);
		
	}

}
