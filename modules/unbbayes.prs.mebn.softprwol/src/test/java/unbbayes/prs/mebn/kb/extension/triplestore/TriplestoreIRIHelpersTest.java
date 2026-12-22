package unbbayes.prs.mebn.kb.extension.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The helpers {@link TriplestoreKnowledgeBase#toIRI(unbbayes.prs.mebn.ssbn.OVInstance)} uses to turn the short
 * names of the Query dialog into IRIs (#606). {@code TriplestoreShortNamesTest} checks the whole query.
 */
public class TriplestoreIRIHelpersTest {

	/** A name with a scheme is an IRI already; a short name is not. */
	@Test
	public void absoluteIRIs() {
		assertTrue(TriplestoreKnowledgeBase.isAbsoluteIRI("http://a/b#c"));
		assertTrue(TriplestoreKnowledgeBase.isAbsoluteIRI("urn:isbn:1"));
		assertFalse(TriplestoreKnowledgeBase.isAbsoluteIRI("procurement1"));
		assertFalse(TriplestoreKnowledgeBase.isAbsoluteIRI("_x"));
	}

	/** The namespace of an IRI ends at its last {@code #} or {@code /}. */
	@Test
	public void namespaces() {
		assertEquals("http://a/b#", TriplestoreKnowledgeBase.namespaceOf("http://a/b#Procurement"));
		assertEquals("http://a/", TriplestoreKnowledgeBase.namespaceOf("http://a/Procurement"));
		assertNull(TriplestoreKnowledgeBase.namespaceOf("urn:x"));
	}

	/**
	 * A name can't end the IRI it is written in (#342): the characters SPARQL forbids inside {@code <...>} are
	 * percent-encoded, and ontology IRIs come out unchanged.
	 */
	@Test
	public void escapesWhatCouldEndTheIRI() {
		assertEquals("http://a/b#p1%3E%20.%20%7B%20?s%20?p%20?o%20%7D%20%3C",
				TriplestoreKnowledgeBase.escapeIRI("http://a/b#p1> . { ?s ?p ?o } <"));
		assertEquals("a%22b%7Cc%5Ed%60e%5Cf", TriplestoreKnowledgeBase.escapeIRI("a\"b|c^d`e\\f"));
		assertEquals("a%09b%0Ac", TriplestoreKnowledgeBase.escapeIRI("a\tb\nc"));
		String iri = "http://www.pr-owl.org/examples/pr-owl2/ProcurementFraud/ProcurementFraud.owl#procurement1";
		assertSame(iri, TriplestoreKnowledgeBase.escapeIRI(iri));
		assertEquals("urn:x:jos\u00e9", TriplestoreKnowledgeBase.escapeIRI("urn:x:jos\u00e9"));
		assertNull(TriplestoreKnowledgeBase.escapeIRI(null));
	}
}
