package unbbayes.prs.mebn.ssbn.polymorphism;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Collection;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.ILiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;

/**
 * @author cardialfly
 */
public class AliasNodeBuilderStructureTest {

	/**
	 * Test method for {@link unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure#getLeafEntities(MultiEntityBayesianNetwork, unbbayes.prs.mebn.ssbn.ILiteralEntityInstance)}.
	 */
	@Test
	public void testGetLeafEntities() throws Exception {
		
		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
		assertNotNull(mebn);
		
		// extract some entities
		ObjectEntity myEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity");
		assertNotNull(myEntity);
		ObjectEntity mySubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubEntity");
		assertNotNull(mySubEntity);
		ObjectEntity mySubSubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubSubEntity");
		assertNotNull(mySubSubEntity);
		ObjectEntity anotherEntity = mebn.getObjectEntityContainer().getObjectEntityByName("AnotherEntity");
		assertNotNull(anotherEntity);
		
		// add individuals to entities as if we were loading with a dl reasoner
		ObjectEntityInstance instance = myEntity.addInstance("my1");
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		
		instance = myEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		instance = mySubEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(instance);
		
		instance = myEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		instance = mySubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(instance);
		instance = mySubSubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(instance);
		
		instance = myEntity.addInstance("another1");
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		instance = anotherEntity.addInstance("another1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(instance);
		
		instance = myEntity.addInstance("another2");
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		instance = anotherEntity.addInstance("another2");
		mebn.getObjectEntityContainer().getListEntityInstances().add(instance);
		instance = mySubEntity.addInstance("another2");
		mebn.getObjectEntityContainer().getListEntityInstances().add(instance);
		
		// the object to test
		AliasNodeBuilderStructure builder = (AliasNodeBuilderStructure) AliasNodeBuilderStructure.newInstance();
		
		// run the method to test
		ILiteralEntityInstance literal = LiteralEntityInstance.getInstance("my1", myEntity.getType());
		Collection<ObjectEntity> leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(myEntity));
		
		literal = LiteralEntityInstance.getInstance("sub1", myEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(mySubEntity));
		literal = LiteralEntityInstance.getInstance("sub1", mySubEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(mySubEntity));
		
		literal = LiteralEntityInstance.getInstance("subsub1", myEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(mySubSubEntity));
		literal = LiteralEntityInstance.getInstance("subsub1", mySubEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(mySubSubEntity));
		literal = LiteralEntityInstance.getInstance("subsub1", mySubSubEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(mySubSubEntity));
		
		literal = LiteralEntityInstance.getInstance("another1", myEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(anotherEntity));
		literal = LiteralEntityInstance.getInstance("another1", anotherEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(1, leaves.size());
		assertTrue(leaves.contains(anotherEntity));
		
		literal = LiteralEntityInstance.getInstance("another2", myEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(2, leaves.size());
		assertTrue(leaves.contains(anotherEntity));
		assertTrue(leaves.contains(mySubEntity));
		literal = LiteralEntityInstance.getInstance("another2", anotherEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(2, leaves.size());
		assertTrue(leaves.contains(anotherEntity));
		assertTrue(leaves.contains(mySubEntity));
		literal = LiteralEntityInstance.getInstance("another2", mySubEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(2, leaves.size());
		assertTrue(leaves.contains(anotherEntity));
		assertTrue(leaves.contains(mySubEntity));
		
		literal = LiteralEntityInstance.getInstance("another2", mySubSubEntity.getType());
		try {
			leaves = builder.getLeafEntities(mebn, literal);
			fail("Expected exception to happen");
		} catch (Exception e) {}
		
	}
	/**
	 * Test method for {@link unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure#getAllAliases(unbbayes.prs.mebn.IResidentNode)}.
	 */
	@Test
	public void testGetAllAliases() throws Exception {
		
		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
		assertNotNull(mebn);
		
		// extract some resident nodes
		ResidentNode parent1 = mebn.getDomainResidentNode("Parent1");
		assertNotNull(parent1);
		ResidentNode parent2 = mebn.getDomainResidentNode("Parent2");
		assertNotNull(parent2);
		ResidentNode parent3 = mebn.getDomainResidentNode("Parent3");
		assertNotNull(parent3);
		
		// make sure aliases are clean
		assertTrue(parent1.getAllEquivalentNodes().isEmpty());
		assertTrue(parent2.getAllEquivalentNodes().isEmpty());
		assertTrue(parent3.getAllEquivalentNodes().isEmpty());
		
		// the object to test
		AliasNodeBuilderStructure builder = (AliasNodeBuilderStructure) AliasNodeBuilderStructure.newInstance();
		
		// run the method to test
		Collection<IResidentNode> aliases = builder.getAllAliases(parent1);
		assertNotNull(aliases);
		assertTrue(aliases.isEmpty());
		aliases = builder.getAllAliases(parent2);
		assertNotNull(aliases);
		assertTrue(aliases.isEmpty());
		aliases = builder.getAllAliases(parent3);
		assertNotNull(aliases);
		assertTrue(aliases.isEmpty());
		
		// artificially create transitive alias connections
		parent1.addEquivalentNode(parent2);
		parent2.addEquivalentNode(parent3);
		
		// run the method to test
		aliases = builder.getAllAliases(parent1);
		assertNotNull(aliases);
		assertEquals(2, aliases.size());
		assertTrue(aliases.contains(parent2));
		assertTrue(aliases.contains(parent3));
		
		aliases = builder.getAllAliases(parent2);
		assertNotNull(aliases);
		assertEquals(2, aliases.size());
		assertTrue(aliases.contains(parent1));
		assertTrue(aliases.contains(parent3));
		
		aliases = builder.getAllAliases(parent3);
		assertNotNull(aliases);
		assertEquals(2, aliases.size());
		assertTrue(aliases.contains(parent1));
		assertTrue(aliases.contains(parent2));
		
	}

}
