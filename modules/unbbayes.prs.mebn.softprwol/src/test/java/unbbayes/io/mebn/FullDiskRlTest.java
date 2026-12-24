package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.io.OWLOntologyDocumentTarget;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyFormat;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.OWLOntologyStorageException;
import org.semanticweb.owlapi.model.OWLOntologyStorer;
import org.semanticweb.owlapi.model.OWLRuntimeException;

import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * When the disk is full, a PR-OWL 2 RL save keeps the old files and says why it failed. Before, the message was empty, and the old .owl was lost when
 * only that file was saved (#3767).
 */
public class FullDiskRlTest {

	/** Writes a part of the file and fails, as OWL API does when the disk is full. */
	private static final class FullDisk implements OWLOntologyStorer {
		private boolean unchecked;

		@Override
		public boolean canStoreOntology(OWLOntologyFormat format) {
			return true;
		}

		@Override
		public void storeOntology(OWLOntologyManager manager, OWLOntology ontology, IRI file, OWLOntologyFormat format)
				throws OWLOntologyStorageException, IOException {
			Files.write(new File(file.toURI()).toPath(), new byte[] { 1 });
			IOException full = new IOException("No space left on device");
			if (unchecked) { // OWL API's writer of OWL/XML does this
				throw new OWLRuntimeException(full);
			}
			throw new OWLOntologyStorageException(full);
		}

		@Override
		public void storeOntology(OWLOntologyManager manager, OWLOntology ontology, OWLOntologyDocumentTarget target, OWLOntologyFormat format)
				throws OWLOntologyStorageException, IOException {
			storeOntology(manager, ontology, target.getDocumentIRI(), format);
		}
	}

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

	/** The .owl alone and the .ubf with its .owl. */
	@Test
	public void aFullDiskKeepsTheOldFilesAndIsNamed() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		UbfIO2RL io = UbfIO2RL.getInstance();
		File ubf = new File(temporary.getRoot().getCanonicalFile(), "My.ubf");
		File owl = new File(ubf.getParentFile(), "My.owl");
		io.saveMebn(ubf, model);
		Map<String, String> before = contents();
		assertEquals("[My.owl, My.ubf]", before.keySet().toString());
		FullDisk disk = new FullDisk();
		((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee().getOWLOntologyManager().addOntologyStorer(disk);
		for (File file : new File[] { owl, ubf, owl, ubf }) {
			try {
				if (file == owl) {
					io.getProwlIO().saveMebn(owl, model);
				} else {
					io.saveMebn(ubf, model);
				}
				fail("the disk is full");
			} catch (IOException e) {
				assertTrue(String.valueOf(e.getMessage()), String.valueOf(e.getMessage())
						.contains("My.owl could not be written. The system says: No space left on device."));
			}
			assertEquals(file.getName(), before, contents());
			disk.unchecked |= file == ubf;
		}
	}

	private Map<String, String> contents() throws IOException {
		Map<String, String> contents = new TreeMap<String, String>();
		for (File file : temporary.getRoot().listFiles()) {
			contents.put(file.getName(), new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1));
		}
		return contents;
	}
}
