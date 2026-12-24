package unbbayes.io.mebn.prowl2.owlapi;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.Locale;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.MissingImportHandlingStrategy;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyLoaderConfiguration;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * An .owl file of PR-OWL 2 RL was opened as ordinary PR-OWL 2, or the other way round (#3838). Each kind has definitions of
 * its own, so the reader of the other kind finds no MFrag: it showed an empty model, and a save wrote that over the file.
 */
public class OtherFormatException extends IOMebnException {

	private static final long serialVersionUID = 1L;

	/** The definitions of a PR-OWL 2 RL model. */
	public static final String RL = "http://www.pr-owl.org/pr-owl2rl.owl";

	static final String IS_RL = "PrOwl2RlFile";

	/** No file is here, so an import is left out. */
	private static final IRI NOWHERE = IRI.create("file:/no-imports/needed.owl");

	private OtherFormatException(String message) {
		super(message);
	}

	/** @throws OtherFormatException if the file has MFrags of PR-OWL 2 RL, and none of ordinary PR-OWL 2 */
	public static void refuseRl(File file) throws OtherFormatException {
		String own = IPROWL2ModelUser.PROWL2_NAMESPACEURI;
		String other = RL;
		if (file == null || !mentions(file, other)) {
			return; // so an ordinary file isn't read twice
		}
		OWLOntology ontology;
		try {
			ontology = withoutImports(file);
		} catch (OWLOntologyCreationException | RuntimeException e) {
			Debug.println(OtherFormatException.class, "The reader will say what is wrong with " + file, e);
			return;
		}
		if (hasMFrags(ontology, other) && !hasMFrags(ontology, own)) {
			throw new OtherFormatException(MessageFormat.format(ResourceController.newInstance().getBundle(
					ReadingWarningsResources.class.getName(), Locale.getDefault(), OtherFormatException.class.getClassLoader())
					.getString(IS_RL), file.getName()));
		}
	}

	private static boolean mentions(File file, String definitions) {
		try {
			return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1).contains(definitions);
		} catch (IOException e) {
			return false; // the reader will say it
		}
	}

	/** An import may be missing, or ask the network, and the MFrags are in the file itself. */
	private static OWLOntology withoutImports(File file) throws OWLOntologyCreationException {
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		manager.setOntologyLoaderConfiguration(new OWLOntologyLoaderConfiguration()
				.setMissingImportHandlingStrategy(MissingImportHandlingStrategy.SILENT));
		manager.getIRIMappers().add(imported -> NOWHERE);
		return manager.loadOntologyFromOntologyDocument(file);
	}

	private static boolean hasMFrags(OWLOntology ontology, String definitions) {
		return ontology.classAssertionAxioms(ontology.getOWLOntologyManager().getOWLDataFactory()
				.getOWLClass(IRI.create(definitions + "#" + IPROWL2ModelUser.DOMAINMFRAG))).findAny().isPresent();
	}
}
