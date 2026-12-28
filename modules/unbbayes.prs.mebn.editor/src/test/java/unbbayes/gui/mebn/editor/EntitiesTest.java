package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** The types and entities of a model, and the commands for them, without a window (#2879). */
public class EntitiesTest {

	private MultiEntityBayesianNetwork model;
	private ModelController commands;
	private Entities entities;

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Before
	public void emptyModel() {
		use(new MultiEntityBayesianNetwork("Shop"));
	}

	private void use(MultiEntityBayesianNetwork used) {
		model = used;
		commands = new ModelController(model);
		entities = new Entities(commands, new Words(Locale.ENGLISH));
	}

	private void useStarTrek() throws Exception {
		use(new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf")));
	}

	private ObjectEntity type(String name, ObjectEntity parent) {
		ObjectEntity type = entities.addType(parent);
		assertNull(entities.rename(type, name));
		return type;
	}

	private void addAll(ObjectEntity type, String... names) {
		for (String name : names) {
			assertNull(name, entities.addEntity(type, name));
		}
	}

	private ObjectEntityInstance entity(String name) {
		return model.getObjectEntityContainer().getEntityInstanceByName(name);
	}

	private static List<String> names(List<? extends Entity> elements) {
		return elements.stream().map(Entity::getName).collect(Collectors.toList());
	}

	@Test
	public void typesAndEntitiesComeByNameWithNumbersInTheirOrder() {
		ObjectEntity ship = type("Starship", null);
		type("Category", null);
		addAll(ship, "ST10", "ST2", "st1", "ST");
		assertEquals(Arrays.asList("Category", "Starship"), names(entities.typesUnder(null)));
		assertEquals(Arrays.asList("ST", "st1", "ST2", "ST10"), names(entities.entitiesOf(ship)));
	}

	@Test
	public void aTypeCanBeAddedUnderAnother() {
		ObjectEntity ship = type("Starship", null);
		ObjectEntity cruiser = type("Cruiser", ship);
		assertEquals(Collections.singletonList(ship), entities.typesUnder(null));
		assertEquals(Collections.singletonList(cruiser), entities.typesUnder(ship));
		assertTrue(entities.typesUnder(cruiser).isEmpty());
	}

	/** The classic command would remove a type that is given the name of another. */
	@Test
	public void aTakenNameIsRefusedAndNothingChanges() {
		ObjectEntity ship = type("Starship", null), zone = type("Zone", null);
		addAll(ship, "ST1");
		assertNotNull(entities.rename(zone, "Starship"));
		assertNotNull(entities.rename(zone, "ST1"));
		assertNotNull(entities.rename(zone, "st1"));
		assertNotNull(entities.addEntity(zone, "ST1"));
		assertNotNull(entities.addEntity(zone, "st1"));
		assertNotNull(entities.addEntity(zone, "Starship"));
		assertNotNull(entities.addEntity(zone, "a b"));
		assertNotNull(entities.addEntity(zone, ""));
		assertEquals(Arrays.asList("Starship", "Zone"), names(entities.typesUnder(null)));
		assertTrue(entities.entitiesOf(zone).isEmpty());
		assertSame("the entity isn't shared with the other type", ship, entity("ST1").getInstanceOf());
	}

	@Test
	public void anEntityCanChangeTheCaseOfItsOwnName() {
		addAll(type("Starship", null), "st1");
		ObjectEntityInstance ship = entity("st1");
		assertNull(entities.rename(ship, "ST1"));
		assertEquals("ST1", ship.getName());
	}

	@Test
	public void aRenamedTypeIsRenamedInItsVariables() throws Exception {
		useStarTrek();
		ObjectEntity ship = model.getObjectEntityContainer().getObjectEntityByName("Starship");
		assertNull(entities.rename(ship, "Vessel"));
		int found = 0;
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (OrdinaryVariable variable : mfrag.getOrdinaryVariableList()) {
				if (variable.getValueType() == ship.getType()) {
					found++;
					assertTrue(variable.getLabel(), variable.getLabel().contains("Vessel"));
				}
			}
		}
		assertTrue(found > 0);
	}

	@Test
	public void entitiesOfAnOrderedTypeKeepTheirOrderAndMove() throws Exception {
		ObjectEntity step = type("TimeStep", null);
		entities.setOrdered(step, true);
		addAll(step, "Late", "Early", "Noon");
		assertEquals("a new one is the last", Arrays.asList("Late", "Early", "Noon"), names(entities.entitiesOf(step)));
		entities.move(entity("Late"), false);
		assertEquals(Arrays.asList("Early", "Late", "Noon"), names(entities.entitiesOf(step)));
		entities.move(entity("Late"), false);
		entities.move(entity("Late"), false);
		assertEquals("at the end it stays", Arrays.asList("Early", "Noon", "Late"), names(entities.entitiesOf(step)));
		entities.move(entity("Noon"), true);
		entities.move(entity("Noon"), true);
		assertEquals(Arrays.asList("Noon", "Early", "Late"), names(entities.entitiesOf(step)));

		File file = folder.newFile("order.ubf");
		commands.insertMFrag();
		new UbfIO().saveMebn(file, model);
		use(new UbfIO().loadMebn(file));
		assertEquals("the file keeps the order", Arrays.asList("Noon", "Early", "Late"),
				names(entities.entitiesOf(model.getObjectEntityContainer().getObjectEntityByName("TimeStep"))));
	}

	@Test
	public void usedByHasTheNodesWithAnArgumentAStateOrAFormulaOfTheType() throws Exception {
		useStarTrek();
		ObjectEntity zone = model.getObjectEntityContainer().getObjectEntityByName("Zone");
		List<Node> users = entities.usersOf(zone, false);
		assertEquals("no node twice", users.size(), users.stream().map(System::identityHashCode).distinct().count());
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				boolean argument = node.getOrdinaryVariableList().stream().anyMatch(one -> one.getValueType() == zone.getType());
				boolean state = node.getPossibleValueLinkList().stream().anyMatch(one -> one.getState() == zone);
				assertEquals(node.getName(), argument || state, users.stream().anyMatch(one -> one == node));
			}
		}
		assertTrue(entities.usersOf(type("Unused", null), true).isEmpty());
	}

	@Test
	public void whatASubtypeIsUsedByCountsForTheTypeAbove() throws Exception {
		ObjectEntity ship = type("Starship", null), cruiser = type("Cruiser", ship);
		commands.insertMFrag();
		OrdinaryVariable variable = commands.insertOrdinaryVariable(0, 0);
		variable.setValueType(cruiser.getType());
		assertTrue(entities.usersOf(ship, false).isEmpty());
		assertEquals(Collections.<Node>singletonList(variable), entities.usersOf(ship, true));
	}

	/** An observation about an entity that is gone couldn't be saved or loaded. */
	@Test
	public void deletingAnEntityDeletesItsObservations() throws Exception {
		ObjectEntity ship = type("Starship", null);
		addAll(ship, "ST1", "ST2");
		commands.insertMFrag();
		ResidentNode node = commands.insertResidentNode(0, 0);
		Entity state = node.getPossibleValueLinkList().get(0).getState();
		commands.addFinding(node, new ObjectEntityInstance[] {entity("ST1")}, state);
		commands.addFinding(node, new ObjectEntityInstance[] {entity("ST2")}, state);
		assertEquals(1, entities.observationsOf(entity("ST1")));
		assertEquals(2, entities.observationsOf(ship));
		entities.delete(entity("ST1"));
		assertEquals(Collections.singletonList("ST2"), names(entities.entitiesOf(ship)));
		assertEquals(1, node.getRandomVariableFindingList().size());
		assertNull("the name is free", entities.addEntity(ship, "ST1"));
	}

	@Test
	public void deletingATypeDeletesItsSubtypesAndEntities() {
		ObjectEntity ship = type("Starship", null), cruiser = type("Cruiser", ship);
		addAll(ship, "ST1");
		addAll(cruiser, "C1", "C2");
		assertEquals(1, entities.countWithin(ship, true));
		assertEquals(3, entities.countWithin(ship, false));
		entities.delete(ship);
		assertTrue(entities.typesUnder(null).isEmpty());
		assertFalse(entities.has(ship));
		assertFalse(entities.has(cruiser));
		for (String gone : new String[] {"ST1", "C1", "C2"}) {
			assertNull(entity(gone));
			assertFalse(model.getNamesUsed().contains(gone));
		}
		addAll(type("Starship", null), "C1");
	}
}
