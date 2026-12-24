package unbbayes.io.mebn;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import junit.framework.TestCase;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * One reader opens several different MEBN files, and each model is the one a new reader gives (#2997). Before, the loader kept
 * the nodes of the file before, and the next, different file failed as "invalid pr-owl format".
 */
public class ReaderReuseTest extends TestCase {

	private static final String EXAMPLES = "../../examples/mebn/";
	private static final String VEHICLES = EXAMPLES + "VehicleIdentification/VehicleIdentification";
	private static final String STARTREK = EXAMPLES + "StarTrek/StarTrek";
	private static final String LAHORE = EXAMPLES + "LahoreBombing/LahoreBombing30";

	/** Three different .ubf files, one saved in between, and the first again. */
	public void testOneUbfReaderOpensDifferentFiles() throws Exception {
		File saved = File.createTempFile("reader-reuse", ".ubf", new File("target"));
		File savedOwl = new File(saved.getPath().replaceAll("ubf$", "owl"));
		try {
			UbfIO reader = UbfIO.getInstance();
			check(reader, UbfIO.getInstance(), VEHICLES + ".ubf");
			MultiEntityBayesianNetwork starTrek = check(reader, UbfIO.getInstance(), STARTREK + ".ubf");
			reader.saveMebn(saved, starTrek);
			check(reader, UbfIO.getInstance(), saved.getPath());
			check(reader, UbfIO.getInstance(), LAHORE + ".ubf");
			check(reader, UbfIO.getInstance(), VEHICLES + ".ubf");
		} finally {
			saved.delete();
			savedOwl.delete();
		}
	}

	/** A model given by its file name alone, with no folder, is read from the program's folder (#3055). */
	public void testUbfFileByItsNameAlone() throws Exception {
		File bare = new File("ReaderReuseTest-3055.ubf");
		File bareOwl = new File("ReaderReuseTest-3055.owl");
		assertNull(bare.getParentFile());
		try {
			UbfIO.getInstance().saveMebn(bare, UbfIO.getInstance().loadMebn(new File(STARTREK + ".ubf")));
			assertEquals(describe(UbfIO.getInstance().loadMebn(bare.getAbsoluteFile())), describe(UbfIO.getInstance().loadMebn(bare)));
		} finally {
			bare.delete();
			bareOwl.delete();
			new File("ReaderReuseTest-3055.repository").delete(); // written next to the .owl by the PR-OWL 1 saver
		}
	}

	/** The PR-OWL reader alone, without the .ubf around it. */
	public void testOnePrOwlReaderOpensDifferentFiles() throws Exception {
		PrOwlIO reader = new PrOwlIO();
		check(reader, new PrOwlIO(), STARTREK + ".owl");
		check(reader, new PrOwlIO(), VEHICLES + ".owl");
		check(reader, new PrOwlIO(), LAHORE + ".owl");
	}

	/** A file that fails halfway leaves nothing behind for the next one. */
	public void testReaderWorksAfterAFileThatFails() throws Exception {
		final boolean[] fail = { true };
		PrOwlIO reader = new PrOwlIO();
		reader.setLoader(new LoaderPrOwlIO() {
			protected void setFormulasOfContextNodes() {
				if (fail[0]) {
					throw new IllegalStateException("fails on purpose");
				}
				super.setFormulasOfContextNodes();
			}
		});
		try {
			reader.loadMebn(new File(STARTREK + ".owl"));
			fail("the first load must fail");
		} catch (IllegalStateException expected) {
			fail[0] = false;
		}
		check(reader, new PrOwlIO(), VEHICLES + ".owl");
	}

	/** Loads the file with both readers and compares the models. */
	private static MultiEntityBayesianNetwork check(MebnIO reused, MebnIO fresh, String file) throws Exception {
		MultiEntityBayesianNetwork mebn = reused.loadMebn(new File(file));
		List<String> expected = describe(fresh.loadMebn(new File(file)));
		assertTrue(file + " has nodes", expected.size() > 20);
		assertEquals(file, String.join("\n", expected), String.join("\n", describe(mebn)));
		return mebn;
	}

	/** The model as sorted lines: its MFrags, nodes with their arguments, parents, states, scripts and formulas, and its entities. */
	private static List<String> describe(MultiEntityBayesianNetwork mebn) {
		TreeSet<String> lines = new TreeSet<String>();
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (Node node : mFrag.getNodes()) {
				StringBuilder line = new StringBuilder(mFrag.getName() + " | " + node.getClass().getSimpleName() + " " + node.getName());
				TreeSet<String> parents = new TreeSet<String>();
				for (Node parent : node.getParents()) {
					parents.add(parent.getName());
				}
				line.append(" | parents ").append(parents);
				if (node instanceof MultiEntityNode) {
					TreeSet<String> arguments = new TreeSet<String>();
					for (Argument argument : ((MultiEntityNode) node).getArgumentList()) {
						OrdinaryVariable variable = argument.getOVariable();
						arguments.add(argument.getArgNumber() + ":" + (variable == null ? null : variable.getName() + ":" + variable.getValueType()));
					}
					line.append(" | arguments ").append(arguments);
					TreeSet<String> states = new TreeSet<String>();
					for (Entity state : ((MultiEntityNode) node).getPossibleValueList()) {
						states.add(state.getName());
					}
					line.append(" | states ").append(states);
				}
				if (node instanceof ResidentNode) {
					line.append(" | script ").append(((ResidentNode) node).getTableFunction());
				}
				if (node instanceof ContextNode) {
					line.append(" | formula ").append(((ContextNode) node).getFormula());
				}
				lines.add(line.toString());
			}
		}
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			lines.add("entity " + entity.getName());
		}
		for (ObjectEntityInstance instance : mebn.getObjectEntityContainer().getListEntityInstances()) {
			lines.add("instance " + instance.getName() + ":" + instance.getInstanceOf().getName());
		}
		return new ArrayList<String>(lines);
	}
}
