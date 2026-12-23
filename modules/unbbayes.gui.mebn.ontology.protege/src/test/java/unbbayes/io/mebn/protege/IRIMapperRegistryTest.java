package unbbayes.io.mebn.protege;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;
import org.protege.editor.core.ProtegeManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.util.SimpleIRIMapper;

import unbbayes.io.mebn.owlapi.IPROWL2ModelUser;

/**
 * The IRI mappers {@link ProtegeManager} gives every new editor kit don't pile up (#2236): each file opened made
 * a new reader, with new mapper objects for the same mapping, and the static list grew by one or two entries per
 * file for the whole session. A mapper registered with its ontology IRIs now takes the place of one of the same
 * class that resolves them to the same documents.
 * <p>
 * The registry is static and other tests of this JVM may have filled it, so each test counts the entries its own
 * registrations add.
 */
public class IRIMapperRegistryTest {

	private static final IRI PROWL2 = IRI.create(IPROWL2ModelUser.PROWL2_NAMESPACEURI);

	private static IRI file(String name) {
		return IRI.create(new File(name).getAbsoluteFile());
	}

	/** New objects with the same mapping, registered with the IRI they resolve, keep one entry. */
	@Test
	public void theSameMappingKeepsOneEntry() {
		IRI document = file("target/iri-registry-same/pr-owl2.owl");
		int before = ProtegeManager.countIRIMappersForNewEditorKits();
		for (int i = 0; i < 5; i++) {
			ProtegeManager.addIRIMapperForNewEditorKits(new SimpleIRIMapper(PROWL2, document), PROWL2);
		}
		assertEquals(before + 1, ProtegeManager.countIRIMappersForNewEditorKits());
	}

	/** Another document, or another ontology IRI, is another mapping: it gets its own entry. */
	@Test
	public void anotherMappingGetsItsOwnEntry() {
		IRI other = IRI.create("http://example.org/iri-registry-other.owl");
		int before = ProtegeManager.countIRIMappersForNewEditorKits();
		ProtegeManager.addIRIMapperForNewEditorKits(new SimpleIRIMapper(PROWL2, file("target/iri-registry-a/pr-owl2.owl")), PROWL2);
		ProtegeManager.addIRIMapperForNewEditorKits(new SimpleIRIMapper(PROWL2, file("target/iri-registry-b/pr-owl2.owl")), PROWL2);
		ProtegeManager.addIRIMapperForNewEditorKits(new SimpleIRIMapper(other, file("target/iri-registry-a/other.owl")), other);
		assertEquals(before + 3, ProtegeManager.countIRIMappersForNewEditorKits());
	}

	/** Without IRIs a mapper is told apart by the object, as before: the same object twice is one entry, two objects two. */
	@Test
	public void withoutIRIsTheObjectIsTheKey() {
		SimpleIRIMapper mapper = new SimpleIRIMapper(PROWL2, file("target/iri-registry-c/pr-owl2.owl"));
		int before = ProtegeManager.countIRIMappersForNewEditorKits();
		ProtegeManager.addIRIMapperForNewEditorKits(mapper);
		ProtegeManager.addIRIMapperForNewEditorKits(mapper);
		assertEquals(before + 1, ProtegeManager.countIRIMappersForNewEditorKits());
		ProtegeManager.addIRIMapperForNewEditorKits(new SimpleIRIMapper(PROWL2, file("target/iri-registry-c/pr-owl2.owl")));
		assertEquals(before + 2, ProtegeManager.countIRIMappersForNewEditorKits());
	}

	/** The PR-OWL 2 path (#2177): opening many files, each with a new reader, keeps the entries of the first. */
	@Test
	public void manyPROWL2ReadersRegisterOnce() {
		((Protege41CompatiblePROWL2IO) Protege41CompatiblePROWL2IO.newInstance()).registerLocalIRIMappers();
		int afterFirst = ProtegeManager.countIRIMappersForNewEditorKits();
		for (int i = 0; i < 5; i++) {
			((Protege41CompatiblePROWL2IO) Protege41CompatiblePROWL2IO.newInstance()).registerLocalIRIMappers();
		}
		assertEquals(afterFirst, ProtegeManager.countIRIMappersForNewEditorKits());
	}
}
