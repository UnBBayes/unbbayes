package unbbayes.io.mebn.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;

import org.junit.Test;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.util.SimpleIRIMapper;

import unbbayes.io.mebn.owlapi.IPROWL2ModelUser;

/**
 * Opening a PR-OWL 2 file through Protege must not contact www.pr-owl.org (#2177): the mappers that
 * {@link Protege41CompatiblePROWL2IO#startProtegeEditorKit(java.net.URI)} hands to Protege resolve the
 * PR-OWL 2 definitions to the copy the plug-in ships, and a mapper that would still read the web is left out.
 */
public class LocalIRIMappersTest {

	private static final IRI PROWL2 = IRI.create(IPROWL2ModelUser.PROWL2_NAMESPACEURI);

	/** A mapper to a file, or to a jar entry, is a local copy. */
	@Test
	public void fileAndJarDocumentsAreLocal() {
		assertTrue(Protege41CompatiblePROWL2IO.isLocalCopy(
				new SimpleIRIMapper(PROWL2, IRI.create(new File("pr-owl/pr-owl2.owl").getAbsoluteFile())), PROWL2));
		assertTrue(Protege41CompatiblePROWL2IO.isLocalCopy(
				new SimpleIRIMapper(PROWL2, IRI.create("jar:file:/tmp/plugin.jar!/pr-owl/pr-owl2.owl")), PROWL2));
	}

	/**
	 * The fallback mapper, which maps the IRI to itself when no local copy was found, reads the web and
	 * is not a local copy; nor is a mapper to https, a mapper that answers nothing, or no mapper.
	 */
	@Test
	public void webDocumentsAndMissingMappersAreNotLocal() {
		assertFalse(Protege41CompatiblePROWL2IO.isLocalCopy(new SimpleIRIMapper(PROWL2, PROWL2), PROWL2));
		assertFalse(Protege41CompatiblePROWL2IO.isLocalCopy(
				new SimpleIRIMapper(PROWL2, IRI.create("https://www.pr-owl.org/pr-owl2.owl")), PROWL2));
		assertFalse(Protege41CompatiblePROWL2IO.isLocalCopy(
				new SimpleIRIMapper(IRI.create("http://example.org/other.owl"), PROWL2), PROWL2));
		assertFalse(Protege41CompatiblePROWL2IO.isLocalCopy(null, PROWL2));
	}

	/**
	 * With the plug-in's copy present (here, pr-owl/pr-owl2.owl of the module), the reader hands Protege
	 * exactly one mapper, and it resolves the PR-OWL 2 IRI to that copy.
	 */
	@Test
	public void readerHandsProtegeTheLocalPROWL2Copy() {
		Protege41CompatiblePROWL2IO io = (Protege41CompatiblePROWL2IO) Protege41CompatiblePROWL2IO.newInstance();
		List<OWLOntologyIRIMapper> mappers = io.getLocalIRIMappers();
		assertEquals(1, mappers.size());
		IRI document = mappers.get(0).getDocumentIRI(PROWL2);
		assertNotNull(document);
		assertTrue(document.toString(), document.toString().endsWith("pr-owl/pr-owl2.owl"));
		assertTrue(new File(document.toURI()).isFile());
	}
}
