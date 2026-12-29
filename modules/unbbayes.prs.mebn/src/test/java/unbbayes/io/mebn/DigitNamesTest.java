package unbbayes.io.mebn;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Models that an older editor saved with a name that starts with a digit open again, with that name (#3246). The editor
 * doesn't take such names any more (#3243), but the saver still writes them as it did, so each test makes its own old file.
 */
public class DigitNamesTest {

	private static final String STARTREK = "../../examples/mebn/StarTrek/StarTrek.ubf";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;

	private MultiEntityBayesianNetwork starTrek() throws Exception {
		return UbfIO.getInstance().loadMebn(new File(STARTREK));
	}

	private File save(MultiEntityBayesianNetwork mebn) throws Exception {
		File file = new File(folder.getRoot(), "My.ubf");
		UbfIO.getInstance().saveMebn(file, mebn);
		return file;
	}

	/** Gives a resident node a name, and saves and opens the model. The formulas of this model still show the old name. */
	private MultiEntityBayesianNetwork saveAndOpenWithNode(String oldName, String newName) throws Exception {
		model.getDomainResidentNode(oldName).setName(newName);
		updateLabels();
		MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(save(model));
		assertEquals(describe(model).replace(" " + oldName + "(", " " + newName + "("), describe(opened));
		return opened;
	}

	/** Saves the model and opens it: everything is as it was. */
	private MultiEntityBayesianNetwork saveAndOpen() throws Exception {
		updateLabels();
		MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(save(model));
		assertEquals(describe(model), describe(opened));
		return opened;
	}

	private void updateLabels() {
		for (MFrag mfrag : model.getMFragList()) { // setName leaves the labels as they were
			mfrag.getOrdinaryVariableList().forEach(OrdinaryVariable::updateLabel);
			mfrag.getResidentNodeList().forEach(ResidentNode::updateLabel);
			mfrag.getInputNodeList().forEach(InputNode::updateLabel);
			mfrag.getContextNodeList().forEach(ContextNode::updateLabel);
		}
	}

	@Test
	public void aNodeOpens() throws Exception {
		model = starTrek();
		assertNotNull(saveAndOpenWithNode("StarshipZone", "1abc").getDomainResidentNode("1abc"));
	}

	@Test
	public void anMFragOpens() throws Exception {
		model = starTrek();
		model.getMFragByName("Zone_MFrag").setName("1abc");
		assertNotNull(saveAndOpen().getMFragByName("1abc"));
	}

	/** Read as a number and a word, 1Zone_MFrag was taken for Zone_MFrag, and 1StarshipZone for StarshipZone. */
	@Test
	public void namesThatDifferOnlyInTheDigitStayApart() throws Exception {
		model = starTrek();
		model.getMFragByName("Starship_MFrag").setName("1Zone_MFrag");
		saveAndOpenWithNode("IsOwnStarship", "1StarshipZone");
	}

	@Test
	public void aVariableOpens() throws Exception {
		model = starTrek();
		model.getDomainResidentNode("StarshipZone").getOrdinaryVariableList().get(0).setName("1abc");
		saveAndOpen();
	}

	@Test
	public void anEntityKeepsItsNameAndTheOrderOfItsInstances() throws Exception {
		model = starTrek();
		model.getObjectEntityContainer().renameEntity(model.getObjectEntityContainer().getObjectEntityByName("TimeStep"), "1abc");
		MultiEntityBayesianNetwork opened = saveAndOpen();
		assertNull(opened.getObjectEntityContainer().getObjectEntityByName("_1abc"));
		assertEquals("1abc_label", opened.getObjectEntityContainer().getObjectEntityByName("1abc").getType().getName());
		assertTrue(describe(opened), describe(opened).contains("1abc T0<null T1<T0 T2<T1 T3<T2"));
		assertTrue(describe(opened), describe(opened).contains("isA(t,1abc)"));
	}

	@Test
	public void aModelKeepsItsName() throws Exception {
		model = starTrek();
		model.setName("1Voyager");
		assertEquals("1Voyager", saveAndOpen().getName());
		assertEquals("1Voyager", new PrOwlIO().loadMebn(new File(folder.getRoot(), "My.owl")).getName());
	}

	/** A name that the user gave with a _ isn't changed. */
	@Test
	public void aNameWithItsOwnUnderscoreStays() throws Exception {
		model = starTrek();
		model.setName("_1Voyager");
		model.getObjectEntityContainer().renameEntity(model.getObjectEntityContainer().getObjectEntityByName("TimeStep"), "_1abc");
		MultiEntityBayesianNetwork opened = saveAndOpen();
		assertEquals("_1Voyager", opened.getName());
		assertNotNull(opened.getObjectEntityContainer().getObjectEntityByName("_1abc"));
	}

	/** The .ubf places a node and an MFrag that the .owl doesn't have: the rest of the model has its places. */
	@Test
	public void whatTheOwlDoesNotHaveIsSkipped() throws Exception {
		model = starTrek();
		Path ubf = save(model).toPath();
		String text = new String(Files.readAllBytes(ubf), StandardCharsets.UTF_8);
		String lines = "\nNode=Gone\nType=DomainResidentNode\nPosition=1.0,2.0\nSize=300,400\nColor=-1\nPossibleValuesOrder=a,b\n";
		int firstNode = text.indexOf("Node=");
		text = text.substring(0, firstNode) + lines.substring(1) + "\n" + text.substring(firstNode);
		int secondMFrag = text.indexOf("\nMFrag=", text.indexOf("\nMFrag=") + 1);
		text = text.substring(0, secondMFrag) + "\nMFrag=GoneToo\nNextOrdinaryVar=9\n" + lines + text.substring(secondMFrag);
		Files.write(ubf, text.getBytes(StandardCharsets.UTF_8));
		assertEquals(describe(model), describe(UbfIO.getInstance().loadMebn(ubf.toFile())));
	}

	/** A model that was saved through a linked folder names its .owl with the full path (#3244). */
	@Test
	public void aFullPathToTheOwlOpens() throws Exception {
		model = starTrek();
		Path ubf = save(model).toPath();
		Path owl = ubf.resolveSibling("My.owl");
		String text = new String(Files.readAllBytes(ubf), StandardCharsets.UTF_8);
		assertTrue(text.contains("PrOwl=\"My.owl\""));

		// the older versions wrote the path of a URI, with / on Windows too
		Files.write(ubf, text.replace("\"My.owl\"", "\"" + owl.toUri().getPath() + "\"").getBytes(StandardCharsets.UTF_8));
		assertEquals(describe(model), describe(UbfIO.getInstance().loadMebn(ubf.toFile())));

		// the two files were copied to another computer, where that path doesn't exist
		Files.write(ubf, text.replace("\"My.owl\"", "\"" + owl.resolveSibling("gone").toUri().getPath() + "/My.owl\"").getBytes(StandardCharsets.UTF_8));
		assertEquals(describe(model), describe(UbfIO.getInstance().loadMebn(ubf.toFile())));

		// only the .ubf was moved
		Path moved = folder.newFolder("other").toPath().resolve("My.ubf");
		Files.write(moved, text.replace("\"My.owl\"", "\"" + owl.toUri().getPath() + "\"").getBytes(StandardCharsets.UTF_8));
		assertEquals(describe(model), describe(UbfIO.getInstance().loadMebn(moved.toFile())));
	}

	/** The names, places, states and arguments of a model, and the order of its entities' instances. */
	private static String describe(MultiEntityBayesianNetwork mebn) {
		StringBuilder text = new StringBuilder(mebn.getName());
		for (MFrag mfrag : mebn.getMFragList()) {
			text.append("\nMFrag ").append(mfrag.getName()).append(' ').append(mfrag.getOrdinaryVariableNum());
			TreeSet<String> nodes = new TreeSet<>();
			for (Node node : mfrag.getNodes()) {
				nodes.add(node.getName() + " " + node.getLabel() + " " + node.getPosition() + " " + node.getColor()
						+ (node instanceof ResidentNode ? ((ResidentNode) node).getPossibleValueLinkList() : ""));
			}
			text.append(nodes);
		}
		TreeSet<String> entities = new TreeSet<>();
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			TreeSet<String> instances = new TreeSet<>();
			for (ObjectEntityInstance instance : (Iterable<ObjectEntityInstance>) entity.getInstanceList()) {
				ObjectEntityInstance before = instance instanceof ObjectEntityInstanceOrdereable
						? ((ObjectEntityInstanceOrdereable) instance).getPrev() : null;
				instances.add(instance.getName() + "<" + (before == null ? null : before.getName()));
			}
			entities.add("\n" + entity.getName() + " " + String.join(" ", instances));
		}
		return text.append(entities).toString();
	}
}
