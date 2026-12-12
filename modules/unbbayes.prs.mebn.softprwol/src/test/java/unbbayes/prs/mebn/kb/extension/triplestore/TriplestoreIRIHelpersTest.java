package unbbayes.prs.mebn.kb.extension.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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
}
