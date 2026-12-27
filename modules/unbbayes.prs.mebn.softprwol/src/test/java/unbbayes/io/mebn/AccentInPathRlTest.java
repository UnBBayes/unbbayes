package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.LoadWarning;
import unbbayes.io.mebn.owlapi.ReadingWarnings;
import unbbayes.io.mebn.protege.ProtegeStorageImplementorDecorator;
import unbbayes.prs.INode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;

/**
 * A PR-OWL 2 RL file whose folder and name have accents opens as the same model as one without them (#4220). Before, the reasoner,
 * HermiT, refused the file, and with a display the reader waited for it for up to 40 minutes. Without a display Prot&eacute;g&eacute;
 * and its reasoner aren't used, so the tests check less there.
 */
public class AccentInPathRlTest {

	private static final long TWO_MINUTES = 120000;

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private final Locale before = Locale.getDefault();
	private File plain;
	private File accents;

	@Before
	public void saveTheFiles() throws Exception {
		Locale.setDefault(Locale.ENGLISH);
		plain = new File(temporary.newFolder("Plain"), "Model 1.ubf");
		accents = new File(temporary.newFolder("S\u00e3o Paulo"), "Modelo \u00e7 1.ubf");
		UbfIO2RL.getInstance().saveMebn(plain, model());
		UbfIO2RL.getInstance().saveMebn(accents, model());
	}

	/** A new one for each file: a model that was saved before keeps the names of its first path. */
	private static MultiEntityBayesianNetwork model() throws Exception {
		return UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
	}

	@After
	public void restoreTheLanguage() {
		Locale.setDefault(before);
	}

	/** The MFrags with all their nodes, tables and conditions, and the types, one line each. */
	private static String text(MultiEntityBayesianNetwork model) {
		TreeSet<String> lines = new TreeSet<String>();
		for (MFrag mFrag : model.getMFragList()) {
			for (OrdinaryVariable variable : mFrag.getOrdinaryVariableList()) {
				lines.add(mFrag.getName() + " variable " + variable.getName() + ": " + variable.getValueType());
			}
			for (ContextNode context : mFrag.getContextNodeList()) {
				lines.add(mFrag.getName() + " context " + context.getName() + ": " + context.getFormula());
			}
			for (InputNode input : mFrag.getInputNodeList()) {
				lines.add(mFrag.getName() + " input " + input.getName() + " of " + input.getInputInstanceOf()
						+ input.getOrdinaryVariableList() + " to " + names(input.getResidentNodeChildList()));
			}
			for (ResidentNode resident : mFrag.getResidentNodeList()) {
				lines.add(mFrag.getName() + " resident " + resident.getName() + resident.getOrdinaryVariableList() + " states "
						+ resident.getPossibleValueList() + " parents " + names(resident.getResidentNodeFatherList())
						+ " table " + resident.getTableFunction());
			}
		}
		for (ObjectEntity entity : model.getObjectEntityContainer().getListEntity()) {
			lines.add("type " + entity.getName() + " below "
					+ new TreeSet<String>(entityNames(model.getObjectEntityContainer().getParentsOfObjectEntity(entity))));
		}
		return String.join("\n", lines);
	}

	private static TreeSet<String> names(List<? extends INode> nodes) {
		TreeSet<String> names = new TreeSet<String>();
		for (INode node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	private static List<String> entityNames(List<ObjectEntity> entities) {
		List<String> names = new ArrayList<String>();
		for (ObjectEntity entity : entities) {
			names.add(entity.getName());
		}
		return names;
	}

	private static int withoutReasoner(UbfIO io) {
		int count = 0;
		for (LoadWarning warning : io.getLoadWarnings()) {
			count += ReadingWarnings.NO_REASONER.equals(warning.getCode()) ? 1 : 0;
		}
		return count;
	}

	private static MultiEntityBayesianNetwork open(UbfIO io, File file) throws Exception {
		MultiEntityBayesianNetwork opened = io.loadMebn(file);
		if (!GraphicsEnvironment.isHeadless()) {
			assertTrue("read without Protege", opened.getStorageImplementor() instanceof ProtegeStorageImplementorDecorator);
		}
		return opened;
	}

	@Test(timeout = TWO_MINUTES)
	public void opensAsTheSameModelWithTheReasoner() throws Exception {
		UbfIO io = UbfIO2RL.getInstance();
		String expected = text(open(io, plain));
		assertTrue(expected, expected.contains("Starship_MFrag resident "));
		assertEquals(expected, text(open(io, accents)));
		assertEquals("read without the reasoner", 0, withoutReasoner(io));
	}

	/** The reasoner gets the escaped form of the address, S%C3%A3o. It must not reach the names in the file. */
	@Test(timeout = TWO_MINUTES)
	public void savedAgainTheNamesAreTheSame() throws Exception {
		UbfIO io = UbfIO2RL.getInstance();
		MultiEntityBayesianNetwork opened = open(io, accents);
		File copy = new File(temporary.newFolder("Copy"), "Copy.ubf");
		io.saveMebn(copy, opened);
		String saved = owl(copy);
		assertTrue(saved.contains("S\u00e3o%20Paulo/Modelo%20\u00e7%201.owl#Starship<"));
		assertFalse(saved.contains("%C3%"));
		assertEquals(text(opened), text(open(io, copy)));
		assertEquals("read without the reasoner", 0, withoutReasoner(io));
	}

	/** Whatever stops the reasoner, the file opens without it and the user is told, instead of a wait that seems endless. */
	@Test(timeout = TWO_MINUTES)
	public void aFileThatTheReasonerRefusesOpensWithoutIt() throws Exception {
		UbfIO io = UbfIO2RL.getInstance();
		String expected = text(open(io, plain));
		File refused = new File(temporary.newFolder("Refused"), "Refused.ubf");
		UbfIO2RL.getInstance().saveMebn(refused, model());
		String owl = owl(refused);
		String noNumber = "<rdf:Description rdf:about=\"#Someone\"><size xmlns=\"http://example.org/#\" "
				+ "rdf:datatype=\"http://www.w3.org/2001/XMLSchema#integer\">many</size></rdf:Description>"
				+ "<rdf:Description rdf:about=\"http://example.org/#size\"><rdf:type "
				+ "rdf:resource=\"http://www.w3.org/2002/07/owl#DatatypeProperty\"/></rdf:Description>";
		Files.write(owlOf(refused).toPath(), owl.replace("</rdf:RDF>", noNumber + "</rdf:RDF>").getBytes(StandardCharsets.UTF_8));
		assertTrue("the test's own change", owl(refused).contains(noNumber));

		assertEquals(expected, text(open(io, refused)));
		if (!GraphicsEnvironment.isHeadless()) {
			assertEquals("the user is told", 1, withoutReasoner(io));
		}
		// the next file has its own reasoner again, and no message of the one before
		assertEquals(expected, text(open(io, plain)));
		assertEquals(0, withoutReasoner(io));
	}

	private static File owlOf(File ubf) {
		return new File(ubf.getParentFile(), ubf.getName().replace(".ubf", ".owl"));
	}

	private static String owl(File ubf) throws Exception {
		return new String(Files.readAllBytes(owlOf(ubf).toPath()), StandardCharsets.UTF_8);
	}
}
