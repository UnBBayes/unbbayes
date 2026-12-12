package unbbayes.io.mebn;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;

import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Regression test for crashes that were happening when the {@link PrOwlIO}
 * loads an RDF or an OWL2 ontology and tries to save it again. This problem
 * happens because most of our code assumes
 * {@link edu.stanford.smi.protegex.owl.model.OWLIndividual}, but Jena may
 * return {@link edu.stanford.smi.protegex.owl.model.RDFIndividual} if we loaded
 * an RDF or OWL2 ontology.
 * 
 * <p>
 * Please, note that {@link PrOwlIO} only supports PR-OWL1, which is build on
 * top of OWL1 (so "pure" RDF and OWL2 are not expected in PR-OWL1).
 * </p>
 */
public class OWL2RDFRegressionTest extends TestCase {

	/**
	 * @param arg0
	 */
	public OWL2RDFRegressionTest(String arg0) {
		super(arg0);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see junit.framework.TestCase#setUp()
	 */
	protected void setUp() throws Exception {
		super.setUp();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see junit.framework.TestCase#tearDown()
	 */
	protected void tearDown() throws Exception {
		super.tearDown();
	}

	/**
	 * Test method for {@link unbbayes.io.mebn.PrOwlIO#load(File)} when the
	 * consistency breaks due to individuals being interpreted by Jena as
	 * RDFIndividual. This can happen if the PR-OWL1 ontology was edited externally
	 * (and saved as RDF/XML or OWL2).
	 */
	public void test() throws IOException {

		PrOwlIO io = new PrOwlIO();

		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io
				.load(new File("src/test/resources/OWL2RDFRegressionTest.owl"));
		assertNotNull(mebn);

		File tempFile = File.createTempFile("RDFRegressionTest", ".out.owl");
		tempFile.delete();
		assertFalse(tempFile.exists());

		try {
			// This will throw a ClassCastException if bug was not fixed
			io.save(tempFile, mebn);
		} catch (ClassCastException e) {
			assertTrue(e.getMessage().contains("OWLIndividual"));
			// print the stack trace to fail message
			ByteArrayOutputStream stream = new ByteArrayOutputStream();
			try (PrintStream printer = new PrintStream(stream)) {
				e.printStackTrace(printer);
			}
			fail(stream.toString());
		}

		assertTrue(tempFile.exists());
		assertTrue(tempFile.length() > 0);

		tempFile.delete();
	}

	/**
	 * Use this for test suite creation
	 */
	public static Test suite() {
		return new TestSuite(OWL2RDFRegressionTest.class);
	}
}
