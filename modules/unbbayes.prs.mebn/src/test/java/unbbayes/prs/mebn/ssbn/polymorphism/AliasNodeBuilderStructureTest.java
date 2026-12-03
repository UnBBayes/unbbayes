package unbbayes.prs.mebn.ssbn.polymorphism;

import java.io.File;
import java.util.Collection;
import java.util.Collections;

import org.junit.Test;

import junit.framework.TestCase;
import unbbayes.TextModeRunner;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.ILiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * @author cardialfly
 * 
 * TODO save/load, 
 */
public class AliasNodeBuilderStructureTest extends TestCase {

	/**
	 * Test method for
	 * {@link unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure#getAncestorObjectEntityDistrance(MultiEntityBayesianNetwork, ObjectEntity, ObjectEntity)}.
	 */
	@Test
	public final void testGetAncestorObjectEntityDistrance() throws Exception {

		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance()
				.loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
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

		// run cases when distance is 0
		assertEquals(0, builder.getAncestorObjectEntityDistrance(mebn, myEntity, myEntity));
		assertEquals(0, builder.getAncestorObjectEntityDistrance(mebn, mySubEntity, mySubEntity));
		assertEquals(0, builder.getAncestorObjectEntityDistrance(mebn, mySubSubEntity, mySubSubEntity));
		assertEquals(0, builder.getAncestorObjectEntityDistrance(mebn, anotherEntity, anotherEntity));

		// run combinations of entities
		ObjectEntity ancestor = myEntity;
		ObjectEntity descendant = mySubSubEntity;
		int distance = builder.getAncestorObjectEntityDistrance(mebn, ancestor, descendant);
		assertTrue(distance < 0);
		distance = builder.getAncestorObjectEntityDistrance(mebn, descendant, ancestor);
		assertEquals(2, distance);

		ancestor = myEntity;
		descendant = anotherEntity;
		distance = builder.getAncestorObjectEntityDistrance(mebn, ancestor, descendant);
		assertTrue(distance < 0);
		distance = builder.getAncestorObjectEntityDistrance(mebn, descendant, ancestor);
		assertEquals(1, distance);

		ancestor = mySubEntity;
		descendant = mySubSubEntity;
		distance = builder.getAncestorObjectEntityDistrance(mebn, ancestor, descendant);
		assertTrue(distance < 0);
		distance = builder.getAncestorObjectEntityDistrance(mebn, descendant, ancestor);
		assertEquals(1, distance);

		ancestor = mySubEntity;
		descendant = anotherEntity;
		distance = builder.getAncestorObjectEntityDistrance(mebn, ancestor, descendant);
		assertTrue(distance < 0);
		distance = builder.getAncestorObjectEntityDistrance(mebn, descendant, ancestor);
		assertTrue(distance < 0);

		ancestor = mySubSubEntity;
		descendant = anotherEntity;
		distance = builder.getAncestorObjectEntityDistrance(mebn, ancestor, descendant);
		assertTrue(distance < 0);
		distance = builder.getAncestorObjectEntityDistrance(mebn, descendant, ancestor);
		assertTrue(distance < 0);

	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure#getLeafEntities(MultiEntityBayesianNetwork, unbbayes.prs.mebn.ssbn.ILiteralEntityInstance)}.
	 */
	@Test
	public final void testGetLeafEntities() throws Exception {

		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance()
				.loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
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
		// should be robust to work with incompatible type as well
		literal = LiteralEntityInstance.getInstance("another2", mySubSubEntity.getType());
		leaves = builder.getLeafEntities(mebn, literal);
		assertNotNull(leaves);
		assertEquals(2, leaves.size());
		assertTrue(leaves.contains(anotherEntity));
		assertTrue(leaves.contains(mySubEntity));

	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure#getAllAliases(unbbayes.prs.mebn.IResidentNode)}.
	 */
	@Test
	public final void testGetAllAliases() throws Exception {

		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance()
				.loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
		assertNotNull(mebn);

		// extract some resident nodes
		ResidentNode parent1 = mebn.getDomainResidentNode("Parent");
		assertNotNull(parent1);
		ResidentNode parent2 = mebn.getDomainResidentNode("SubSubEntityFrag.Parent");
		assertNotNull(parent2);
		ResidentNode parent3 = mebn.getDomainResidentNode("AnotherEntityMFrag.Parent");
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

	/**
	 * Test method for
	 * {@link unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure#buildStructure(unbbayes.prs.mebn.ssbn.SSBN)}.
	 */
	@SuppressWarnings("deprecation")
	@Test
	public final void testBuildStructure() throws Exception {
		Debug.setDebug(true);

		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance()
				.loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
		assertNotNull(mebn);

		// extract some resident nodes
		ResidentNode parent1 = mebn.getDomainResidentNode("Parent");
		assertNotNull(parent1);
		ResidentNode parent2 = mebn.getDomainResidentNode("SubSubEntityFrag.Parent");
		assertNotNull(parent2);
		ResidentNode parent3 = mebn.getDomainResidentNode("AnotherEntityMFrag.Parent");
		assertNotNull(parent3);

		// make sure aliases are clean
		assertTrue(parent1.getAllEquivalentNodes().isEmpty());
		assertTrue(parent2.getAllEquivalentNodes().isEmpty());
		assertTrue(parent3.getAllEquivalentNodes().isEmpty());

		// artificially create transitive alias connections
		parent1.addEquivalentNode(parent2);
		parent2.addEquivalentNode(parent3);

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
		ObjectEntityInstance my1 = myEntity.addInstance("my1");
		mebn.getObjectEntityContainer().addEntityInstance(my1);

		ObjectEntityInstance sub1 = myEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().addEntityInstance(sub1);
		sub1 = mySubEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(sub1);

		ObjectEntityInstance subsub1 = myEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().addEntityInstance(subsub1);
		subsub1 = mySubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(subsub1);
		subsub1 = mySubSubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(subsub1);

		ObjectEntityInstance another1 = myEntity.addInstance("another1");
		mebn.getObjectEntityContainer().addEntityInstance(another1);
		another1 = anotherEntity.addInstance("another1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(another1);

		
		// add some findings by default:
		// isMySubEntityOK(sub1) = true
		ResidentNode resident = mebn.getDomainResidentNode("isMySubEntityOK");
		ObjectEntityInstance[] arguments = {sub1};
		Entity state = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state , mebn));
		// isMySubSubEntityOK(subsub1) = true
		resident = mebn.getDomainResidentNode("isMySubSubEntityOK");
		arguments[0] = subsub1;
		state = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state , mebn));
		// isAnotherEntityOK(another1) = false
		resident = mebn.getDomainResidentNode("isAnotherEntityOK");
		arguments[0] = another1;
		state = mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state , mebn));
		
		// use an ssbn algorithm which uses the AliasNodeBuilderStructure
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters(); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true"); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true"); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true"); 
		LaskeySSBNGenerator ssbngenerator = new LaskeySSBNGenerator(parameters);
		ssbngenerator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());
		
		// prepare the facade to run reasoning
		TextModeRunner runner = new TextModeRunner();
		runner.setSSBNgenerator(ssbngenerator);
		
		// initialize kb
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		kb = runner.createKnowledgeBase(kb, mebn);
		
		// run a few queries with polymorphism
		ObjectEntityInstance arg = my1;
		ProbabilisticNetwork bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));
		
		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));
		
		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
		
		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));
		
		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));
		
		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "AnotherEntityMFrag.Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(1, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
	}

	/**
	 * This is the same of {@link #testBuildStructure()}, but with simple context
	 * node uncertainty (uncertainty of context nodes containing only 1 boolean
	 * resident node) is enabled.
	 * 
	 * @see LaskeyAlgorithmParameters#ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY
	 */
	@Test
	public final void testBuildStructureSimpleContextUncertainty() throws Exception {
		Debug.setDebug(true);
		
		// load base model
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance()
				.loadMebn(new File(getClass().getResource("/ChildParentExample.ubf").toURI()));
		
		// extract some resident nodes
		ResidentNode parent1 = mebn.getDomainResidentNode("Parent");
		ResidentNode parent2 = mebn.getDomainResidentNode("SubSubEntityFrag.Parent");
		ResidentNode parent3 = mebn.getDomainResidentNode("AnotherEntityMFrag.Parent");
		
		// artificially create transitive alias connections
		parent1.addEquivalentNode(parent2);
		parent2.addEquivalentNode(parent3);
		assertNotNull(parent3);
		
		// extract some entities
		ObjectEntity myEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity");
		ObjectEntity mySubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubEntity");
		ObjectEntity mySubSubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubSubEntity");
		ObjectEntity anotherEntity = mebn.getObjectEntityContainer().getObjectEntityByName("AnotherEntity");
		
		// add individuals to entities as if we were loading with a dl reasoner
		ObjectEntityInstance my1 = myEntity.addInstance("my1");
		mebn.getObjectEntityContainer().addEntityInstance(my1);
		
		ObjectEntityInstance sub1 = myEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().addEntityInstance(sub1);
		sub1 = mySubEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(sub1);
		
		ObjectEntityInstance subsub1 = myEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().addEntityInstance(subsub1);
		subsub1 = mySubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(subsub1);
		subsub1 = mySubSubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(subsub1);
		
		ObjectEntityInstance another1 = myEntity.addInstance("another1");
		mebn.getObjectEntityContainer().addEntityInstance(another1);
		another1 = anotherEntity.addInstance("another1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(another1);
		
		
		// add some findings by default:
		// isMySubEntityOK(sub1) = true
		ResidentNode resident = mebn.getDomainResidentNode("isMySubEntityOK");
		ObjectEntityInstance[] arguments = {sub1};
		Entity state = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state , mebn));
		// isMySubSubEntityOK(subsub1) = true
		resident = mebn.getDomainResidentNode("isMySubSubEntityOK");
		arguments[0] = subsub1;
		state = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state , mebn));
		// isAnotherEntityOK(another1) = false
		resident = mebn.getDomainResidentNode("isAnotherEntityOK");
		arguments[0] = another1;
		state = mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state , mebn));
		
		// use an ssbn algorithm which uses the AliasNodeBuilderStructure
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters(); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true"); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true"); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true"); 
		// enable simple context uncertainty
		parameters.setParameterValue(LaskeyAlgorithmParameters.ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY, "true"); 
		LaskeySSBNGenerator ssbngenerator = new LaskeySSBNGenerator(parameters);
		ssbngenerator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());
		
		// prepare the facade to run reasoning
		TextModeRunner runner = new TextModeRunner();
		// enable simple context uncertainty
		runner.enableSimpleContextNodeUncertainty(true);
		runner.setSSBNgenerator(ssbngenerator);
		
		// initialize kb
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		kb = runner.createKnowledgeBase(kb, mebn);
		
		// run a few queries with polymorphism & simple context uncertainty
		ObjectEntityInstance arg = my1;
		ProbabilisticNetwork bn = runner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(runner.new QueryNodeNameAndArguments("Child", arg.getInstanceName())));
		assertEquals(4, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("isMySubEntityOK__" + arg.getInstanceName()));
		
		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, Collections.singletonList(runner.new QueryNodeNameAndArguments("Child", arg.getInstanceName())));
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));
		
		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(runner.new QueryNodeNameAndArguments("Child", arg.getInstanceName())));
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));
		
		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(runner.new QueryNodeNameAndArguments("Child", arg.getInstanceName())));
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
		
		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(runner.new QueryNodeNameAndArguments("Parent", arg.getInstanceName())));
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));
		
		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(runner.new QueryNodeNameAndArguments("Parent", arg.getInstanceName())));
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));
		
		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, Collections.singletonList(
				runner.new QueryNodeNameAndArguments("AnotherEntityMFrag.Parent", arg.getInstanceName())));
		assertEquals(1, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
	}

}
