package unbbayes.io.medg;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.UbfIO2;

/**
 * With MEDG installed, File &gt; Open of a plain PR-OWL 2 .ubf preselected "PR-OWL Decision", which can't read it (#3117).
 * MEDG's readers now claim only files that may have decision or utility nodes. This module has the four readers on its
 * class path, as the installed plug-ins do.
 */
public class MedgReaderChoiceTest {

	private static final String EXAMPLES = "release-examples/";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final BaseIO decision = new MEDGUBFIO();
	private final BaseIO decision2 = new MEDGUBFIO2();
	private final BaseIO plain = new UbfIO();
	private final BaseIO plain2 = UbfIO2.getInstance();

	private FileExtensionIODelegator open;

	@Before
	public void readers() {
		open = FileExtensionIODelegator.newInstance();
		open.setDelegators(new ArrayList<BaseIO>(Arrays.asList(decision, decision2, plain, plain2)));
	}

	/** Checks the readers found for a file. More than one means that UnBBayes asks which one to use. */
	private void assertReaders(String path, BaseIO... expected) {
		File file = new File(path);
		assertTrue(path, file.isFile());
		assertEquals(path, Arrays.asList(expected), open.getCompatibleIOs(file, true));
	}

	/** Models with no decision or utility node open with no question, MEDG's own plain examples included. */
	@Test
	public void plainModelsHaveOneReader() {
		assertReaders("../unbbayes.gui.mebn.ontology.protege/examples/VehicleIdentification/VehicleIdentification.ubf", plain2);
		assertReaders("../../examples/mebn/ProcurementRedFlags/ProcurementRedFlags.ubf", plain2);
		assertReaders(EXAMPLES + "Process-Ontology/probrcpclassification.ubf", plain2);
		assertReaders("../../examples/mebn/Asia/asia3.ubf", plain);
		assertReaders(EXAMPLES + "fisher/fisherMEBN.ubf", plain);
	}

	/** Decision models still offer the MEDG reader of their version, and never the one of the other version. */
	@Test
	public void decisionModelsKeepTheirReader() {
		assertReaders(EXAMPLES + "fisher/fisher.ubf", decision2, plain2);
		assertReaders(EXAMPLES + "Process-Ontology/automatedsuggestion.ubf", decision2, plain2);
		// its .ubf says nothing about its decision nodes: only the .owl does
		assertReaders(EXAMPLES + "requirements/UnBBayesFeatureRecommendation.ubf", decision2, plain2);
		assertReaders(EXAMPLES + "MSAW/MSAW.ubf", decision, plain);
	}

	/** If the PR-OWL file can't be found, nobody knows whether the model has decisions, so MEDG's reader stays. */
	@Test
	public void withoutThePrOwlFileMedgStillAsks() throws IOException {
		File alone = write("alone.ubf", "Version=2.0\nPrOwl=\"missing.owl\"\n");
		assertTrue(decision2.supports(alone, true));
		assertTrue(decision2.supports(write("unnamed.ubf", "Version=2.0\n"), true));

		write("missing.owl", "<Ontology/>\n");
		assertFalse("now it is there, and has no decision", decision2.supports(alone, true));
	}

	/** Saving asks about a network, not about what an old file has: both formats stay on offer. */
	@Test
	public void stillOffersToSave() {
		File file = new File("../../examples/mebn/Asia/asia3.ubf");
		assertTrue(decision.supports(file, false));
		assertTrue(decision2.supports(file, false));
	}

	private File write(String name, String text) throws IOException {
		File file = new File(folder.getRoot(), name);
		Files.write(file.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
		return file;
	}
}
