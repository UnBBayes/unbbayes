package unbbayes.io.mebn.prowl2;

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

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.owlapi.OtherFormatException;

/** The text mode refuses a PR-OWL 2 RL model and names the format that opens it (#3838). */
public class OtherFormatRefusedTextModeTest {

	private static final File RL = new File("../unbbayes.prs.mebn.softprwol/examples/FraudInPublicProcurement.owl");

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
	public void anRlFileIsRefused() throws Exception {
		File rl = copy(RL);
		assertRefused(UbfIO2Simple.getInstance(), rl, rl, rl.getName() + IS_RL);
		Locale.setDefault(new Locale("pt", "BR"));
		assertRefused(UbfIO2Simple.getInstance(), rl, rl, rl.getName() + " não foi aberto. É um modelo PR-OWL 2 RL, não um PR-OWL 2 comum.\n"
			+ "Abra-o de novo e escolha \"UnBBayes File with PR-OWL 2 RL\".\n"
			+ "Se o UnBBayes não oferecer esse formato, instale o plug-in PR-OWL 2 RL.");
	}

	/** A .ubf of this version whose .owl is an RL model: the message is about the .owl, without a second error around it. */
	@Test
	public void aUbfThatNamesAnRlFileIsRefusedToo() throws Exception {
		File rl = copy(RL);
		File ubf = new File(temporary.getRoot(), "Model.ubf");
		Files.write(ubf.toPath(), ("Version=2.0\nPrOwl=\"" + rl.getName() + "\"\n").getBytes(StandardCharsets.ISO_8859_1));
		assertRefused(UbfIO2Simple.getInstance(), ubf, rl, rl.getName() + IS_RL);
	}

	/** Without any MFrag there is nothing to lose, whatever the file imports. */
	@Test
	public void anOntologyWithoutMFragsStillOpens() throws Exception {
		assertNotNull(UbfIO2Simple.getInstance().loadMebn(ontology("Elsewhere.owl", null)));
		assertNotNull(UbfIO2Simple.getInstance().loadMebn(ontology("New.owl", "http://www.pr-owl.org/pr-owl2.owl")));
		OtherFormatException.refuseRl(ontology("NewRl.owl", OtherFormatException.RL));
	}
}
