package unbbayes.io.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.owlapi.OtherFormatException;
import unbbayes.io.mebn.prowl2rl.OWLAPICompatiblePROWL2RLIO;

/**
 * PR-OWL 2 RL showed an ordinary PR-OWL 2 .owl as an empty model, and a save wrote that over the file; the ordinary reader did the
 * same with an RL file. Now each refuses the other's file and names the format that opens it (#3838).
 */
public class OtherFormatRefusedRlTest {

	private static final File ORDINARY = new File("examples/vehicleIdentification2.owl");
	private static final File RL = new File("examples/FraudInPublicProcurement.owl");

	private static final String IS_ORDINARY = " wasn't opened. It is an ordinary PR-OWL 2 model, not a PR-OWL 2 RL one.\n"
			+ "Open it again and choose \"UnBBayes File with PR-OWL 2.0\".";
	private static final String IS_RL = " wasn't opened. It is a PR-OWL 2 RL model, not an ordinary PR-OWL 2 one.\n"
			+ "Open it again and choose \"UnBBayes File with PR-OWL 2 RL\".\n"
			+ "If UnBBayes doesn't offer that format, install the PR-OWL 2 RL plug-in.";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private final Locale locale = Locale.getDefault();

	@Before
	public void useEnglish() {
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	private File copy(File example) throws IOException {
		File copy = new File(temporary.getRoot(), example.getName());
		Files.copy(example.toPath(), copy.toPath());
		return copy;
	}

	/** Opening gives this message and leaves the file as it was. */
	private static void assertRefused(UbfIO reader, File opened, File owl, String message) throws IOException {
		byte[] before = Files.readAllBytes(owl.toPath());
		try {
			reader.load(opened);
			fail("opened as an empty model: " + opened);
		} catch (OtherFormatException refused) {
			assertEquals(message, refused.getMessage());
		}
		assertArrayEquals(before, Files.readAllBytes(owl.toPath()));
	}

	/** An ontology made elsewhere: one class, and no MFrag. */
	private File ontology(String name, String imported) throws IOException {
		File file = new File(temporary.getRoot(), name);
		Files.write(file.toPath(), ("<?xml version=\"1.0\"?>\n<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\""
				+ " xmlns:owl=\"http://www.w3.org/2002/07/owl#\">\n<owl:Ontology rdf:about=\"http://example.org/" + name + "\">"
				+ (imported == null ? "" : "<owl:imports rdf:resource=\"" + imported + "\"/>")
				+ "</owl:Ontology>\n<owl:Class rdf:about=\"http://example.org/" + name + "#Ship\"/>\n</rdf:RDF>\n")
						.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	@Test
	public void eachReaderRefusesTheOthersFile() throws Exception {
		File ordinary = copy(ORDINARY);
		File rdf = copy(new File("examples/vehicleIdentification2_rdf.owl")); // the same model in another syntax
		File rl = copy(RL);
		assertRefused(UbfIO2RL.getInstance(), ordinary, ordinary, ordinary.getName() + IS_ORDINARY);
		assertRefused(UbfIO2RL.getInstance(), rdf, rdf, rdf.getName() + IS_ORDINARY);
		assertRefused(UbfIO2.getInstance(), rl, rl, rl.getName() + IS_RL);
	}

	@Test
	public void theMessageIsInPortugueseToo() throws Exception {
		Locale.setDefault(new Locale("pt", "BR"));
		File ordinary = copy(ORDINARY);
		File rl = copy(RL);
		assertRefused(UbfIO2RL.getInstance(), ordinary, ordinary, ordinary.getName()
				+ " não foi aberto. É um modelo PR-OWL 2 comum, não PR-OWL 2 RL.\n"
				+ "Abra-o de novo e escolha \"Arquivo UnBBayes com PR-OWL 2.0\".");
		assertRefused(UbfIO2.getInstance(), rl, rl, rl.getName() + " não foi aberto. É um modelo PR-OWL 2 RL, não um PR-OWL 2 comum.\n"
			+ "Abra-o de novo e escolha \"UnBBayes File with PR-OWL 2 RL\".\n"
			+ "Se o UnBBayes não oferecer esse formato, instale o plug-in PR-OWL 2 RL.");
	}

	/** A .ubf of this version whose .owl is of the other kind: the message is about the .owl, without a second error around it. */
	@Test
	public void aUbfThatNamesTheOthersFileIsRefusedToo() throws Exception {
		File ordinary = copy(ORDINARY);
		File ubf = new File(temporary.getRoot(), "Model.ubf");
		Files.write(ubf.toPath(), ("Version=2.5\nPrOwl=\"" + ordinary.getName() + "\"\n").getBytes(StandardCharsets.ISO_8859_1));
		assertRefused(UbfIO2RL.getInstance(), ubf, ordinary, ordinary.getName() + IS_ORDINARY);
	}

	/** Without any MFrag there is nothing to lose, whatever the file imports. */
	@Test
	public void anOntologyWithoutMFragsStillOpens() throws Exception {
		File elsewhere = ontology("Elsewhere.owl", null);
		assertNotNull(OWLAPICompatiblePROWL2IO.newInstance().loadMebn(elsewhere));
		assertNotNull(OWLAPICompatiblePROWL2RLIO.newInstance().loadMebn(elsewhere));
		assertNotNull(OWLAPICompatiblePROWL2IO.newInstance().loadMebn(ontology("NewOrdinary.owl", OtherFormatException.ORDINARY)));
		assertNotNull(OWLAPICompatiblePROWL2RLIO.newInstance().loadMebn(ontology("NewRl.owl", OtherFormatException.RL)));
		OtherFormatException.refuse(ontology("NewOrdinary2.owl", OtherFormatException.ORDINARY), OtherFormatException.RL);
		OtherFormatException.refuse(ontology("NewRl2.owl", OtherFormatException.RL), OtherFormatException.ORDINARY);
	}

	@Test
	public void noReaderRefusesItsOwnFiles() throws Exception {
		OtherFormatException.refuse(RL, OtherFormatException.RL);
		for (File example : new File("examples").listFiles()) {
			if (example.getName().startsWith("vehicle") && example.getName().endsWith(".owl")) {
				OtherFormatException.refuse(example, OtherFormatException.ORDINARY);
			}
		}
	}
}
