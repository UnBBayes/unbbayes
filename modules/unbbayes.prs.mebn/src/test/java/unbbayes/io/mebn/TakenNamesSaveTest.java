package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * One name for two things, which PR-OWL 2 allows and the file beside a .ubf doesn't: the model is saved and opens with the names
 * it had (#3764).
 */
public class TakenNamesSaveTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Names");

	/** A state with the name of an entity type, an entity with the name of a state and one that is of two types. */
	private MultiEntityBayesianNetwork model() throws Exception {
		ModelController edits = new ModelController(mebn);
		MFrag mFrag = new MFrag("Frag", mebn);
		mebn.addDomainMFrag(mFrag);
		ObjectEntity connection = mebn.getObjectEntityContainer().createObjectEntity("Connection");
		ObjectEntity link = mebn.getObjectEntityContainer().createObjectEntity("Link");
		OrdinaryVariable variable = new OrdinaryVariable("c", connection.getType(), mFrag);
		mFrag.addOrdinaryVariable(variable);
		ResidentNode resident = new ResidentNode("Kind", mFrag);
		mFrag.addResidentNode(resident);
		resident.addArgument(variable, true);
		edits.addPossibleValue(resident, "Connection"); // the name of an entity type
		edits.addPossibleValue(resident, "Rgn1");
		edits.addPossibleValue(resident, "Connection__2"); // the name that the first one would get in the file
		instance(connection, "Rgn1"); // the name of a state
		instance(connection, "both");
		link.addInstance("both"); // as the loader leaves it: in the list of both entities, one of them in the container
		return mebn;
	}

	private void instance(ObjectEntity entity, String name) throws Exception {
		mebn.getObjectEntityContainer().addEntityInstance(entity.addInstance(name));
	}

	private static List<String> content(MultiEntityBayesianNetwork mebn) {
		List<String> lines = new ArrayList<String>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				lines.add("entity " + entity.getName() + " " + instance.getName());
			}
		}
		for (CategoricalStateEntity state : mebn.getCategoricalStatesEntityContainer().getListEntity()) {
			lines.add("state " + state.getName());
		}
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			for (Entity value : resident.getPossibleValueList()) {
				lines.add("value " + resident.getName() + " " + value.getName());
			}
		}
		lines.sort(null);
		return lines;
	}

	private MultiEntityBayesianNetwork saveAndOpen(MultiEntityBayesianNetwork saved, String file) throws Exception {
		File ubf = new File(folder.newFolder(), file);
		UbfIO.getInstance().saveMebn(ubf, saved);
		return UbfIO.getInstance().loadMebn(ubf);
	}

	@Test
	public void theModelIsSavedAndOpensWithTheSameNames() throws Exception {
		List<String> before = content(model());
		assertTrue(before.toString(), before.contains("state Connection") && before.contains("entity Link both"));

		MultiEntityBayesianNetwork opened = saveAndOpen(mebn, "once.ubf");
		assertEquals(before, content(opened));
		assertEquals("and a second time", before, content(saveAndOpen(opened, "twice.ubf")));
	}

	@Test
	public void aVariableOfThingStopsTheSaveWithItsName() throws Exception {
		model();
		MFrag mFrag = mebn.getDomainMFragList().get(0);
		mFrag.addOrdinaryVariable(new OrdinaryVariable("anything",
				mebn.getObjectEntityContainer().getRootObjectEntity().getType(), mFrag));
		File ubf = new File(folder.getRoot(), "thing.ubf");
		try {
			UbfIO.getInstance().saveMebn(ubf, mebn);
			fail("saved");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("anything") && e.getMessage().contains("Frag")
					&& e.getMessage().contains("Thing"));
		}
		assertFalse(ubf.exists());
	}
}
