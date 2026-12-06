package unbbayes.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openrdf.query.BindingSet;
import org.openrdf.query.resultio.sparqlxml.SPARQLResultsXMLParser;
import org.openrdf.query.TupleQueryResultHandlerBase;

import unbbayes.triplestore.exception.TriplestoreException;
import unbbayes.util.Parameters;

/**
 * Issue #343: opening a triplestore connection must not change the JVM-wide XML entity
 * expansion limit, and large query results must still parse with the JDK defaults.
 */
public class TriplestoreControllerTest {

	private static final String[] LIMIT_PROPERTIES = { "entityExpansionLimit", "jdk.xml.entityExpansionLimit" };

	private String[] saved = new String[LIMIT_PROPERTIES.length];

	@Before
	public void clearLimits() {
		for (int i = 0; i < LIMIT_PROPERTIES.length; i++) {
			saved[i] = System.getProperty(LIMIT_PROPERTIES[i]);
			System.clearProperty(LIMIT_PROPERTIES[i]);
		}
	}

	@After
	public void restoreLimits() {
		for (int i = 0; i < LIMIT_PROPERTIES.length; i++) {
			if (saved[i] == null) {
				System.clearProperty(LIMIT_PROPERTIES[i]);
			} else {
				System.setProperty(LIMIT_PROPERTIES[i], saved[i]);
			}
		}
	}

	@Test
	public void startConnectionDoesNotChangeXmlLimits() {
		Parameters params = new Parameters();
		params.setParameterValue(Triplestore.PARAM_URL, "http://127.0.0.1:1/openrdf-sesame");
		// no repository id: the connection is refused before any network access
		try {
			new TriplestoreController().startConnection(params);
			fail("A connection without a repository id should be refused");
		} catch (TriplestoreException expected) {
			// expected
		}
		for (String property : LIMIT_PROPERTIES) {
			assertNull(property + " must not be set by the triplestore plug-in", System.getProperty(property));
		}
	}

	@Test
	public void largeSparqlXmlResultParsesWithDefaultLimits() throws Exception {
		int rows = 100000;
		StringBuilder xml = new StringBuilder();
		xml.append("<?xml version=\"1.0\"?>\n<sparql xmlns=\"http://www.w3.org/2005/sparql-results#\">");
		xml.append("<head><variable name=\"x\"/><variable name=\"label\"/></head><results>");
		for (int i = 0; i < rows; i++) {
			xml.append("<result><binding name=\"x\"><uri>http://example.org/e").append(i)
					.append("</uri></binding><binding name=\"label\"><literal>a &amp; b &lt; c ").append(i)
					.append("</literal></binding></result>");
		}
		xml.append("</results></sparql>");

		final AtomicInteger count = new AtomicInteger();
		SPARQLResultsXMLParser parser = new SPARQLResultsXMLParser();
		parser.setTupleQueryResultHandler(new TupleQueryResultHandlerBase() {
			@Override
			public void handleSolution(BindingSet bindingSet) {
				count.incrementAndGet();
			}
		});
		parser.parse(new ByteArrayInputStream(xml.toString().getBytes(StandardCharsets.UTF_8)));
		assertEquals(rows, count.get());
	}

	/**
	 * #606: a query before Connect said nothing useful ("Cannot invoke ... because this.triplestore is null").
	 * Each query method now refuses with a message that tells the user how to connect.
	 */
	@Test
	public void queriesWithoutAConnectionSayHowToConnect() throws Exception {
		Locale saved = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		try {
			TriplestoreController controller = new TriplestoreController();
			for (int method = 0; method < 3; method++) {
				try {
					if (method == 0) {
						controller.executeSelectQuery("SELECT ?x WHERE { ?x ?p ?o }");
					} else if (method == 1) {
						controller.executeAskQuery("ASK { ?x ?p ?o }");
					} else {
						controller.iterateNamespaces();
					}
					fail("A query without a connection should be refused");
				} catch (IllegalStateException expected) {
					assertTrue(expected.getMessage(), expected.getMessage().startsWith("Connect to a triplestore first"));
					assertTrue(expected.getMessage(), expected.getMessage().contains("Triplestore Reasoner"));
				}
			}
		} finally {
			Locale.setDefault(saved);
		}
	}
}
