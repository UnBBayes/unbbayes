package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.model.IRI;

import unbbayes.io.BaseIO;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.Graph;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.util.Debug;
import unbbayes.util.IBridgeImplementor;

/**
 * This is a regression test that will make sure a previous bugfix about
 * desynchronization of the reasoner and ontology when saving multiple
 * ontologies won't reappear again.
 * 
 * @author Shou Matsumoto
 *
 */
public class LoadSaveMultipleOntologyTest {

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * @param mebn : the instance of {@link MultiEntityBayesianNetwork} to extract
	 *             the ontology.
	 * @return the {@link IRI} of the ontology associated with
	 *         {@link MultiEntityBayesianNetwork#getStorageImplementor()}
	 */
	private IRI getOntologyIRI(MultiEntityBayesianNetwork mebn) {
		IBridgeImplementor storageImplementor = mebn.getStorageImplementor();
		if (storageImplementor instanceof IOWLAPIStorageImplementorDecorator) {
			IOWLAPIStorageImplementorDecorator decorator = (IOWLAPIStorageImplementorDecorator) storageImplementor;
			return decorator.getAdaptee().getOntologyID().getOntologyIRI().get();
		}
		return null;
	}

	/**
	 * This is a regression test that will make sure a previous bugfix about
	 * desynchronization of the reasoner and ontology when saving multiple
	 * ontologies won't reappear again. It will attempt to load and save 2
	 * ontologies in a sequence (with the same I/O object) and make sure no
	 * exception will be thrown.
	 */
	@Test
	public final void test() throws Exception {

		// the files to consider in this test...
		File[] filesToUse = { new File(getClass().getResource("/childAndParentExample.ubf").toURI()),
				new File(getClass().getResource("/EmptyArgumentContext.ubf").toURI()),
				new File(getClass().getResource("/EntityContextExample.ubf").toURI()),
				new File(getClass().getResource("/explanationTest.ubf").toURI()),
				new File(getClass().getResource("/simple_polymorphism.owl").toURI()),
				new File(getClass().getResource("/SingleNodeWithFindings.ubf").toURI()),
				new File(getClass().getResource("/rdfType/rdfType.ubf").toURI()),
				new File(getClass().getResource("/VehicleIdentification/VehicleIdentification.ubf").toURI()),
				new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.ubf").toURI()) };

		// the object to test
		BaseIO io = UbfIO2Simple.getInstance();

		// New files will be saved in this temporary directory
		File outputDir = Files.createTempDirectory(getClass().getName()).toFile();
		outputDir.deleteOnExit();

		// recursively visit UBF files in dirToLoad
		Map<File, IRIAwareMultiEntityBayesianNetwork> loadedMTheories = new HashMap<>();
		for (File file : filesToUse) {

			assertTrue(file.exists());
			assertTrue(file.isFile());

			// This is just to make sure we can reuse the same I/O object
			// to load and save different MTheories in a sequence
			// without causing exceptions due to desync of OWL reasoner.

			// Reuse the same I/O instance to load the network from the input directory
			Graph loadedNet = io.load(file);
			assertNotNull(loadedNet);

			// register this network so that we can save a copy later
			assertTrue("Loaded net = " + loadedNet + ", class = " + loadedNet.getClass(),
					loadedNet instanceof IRIAwareMultiEntityBayesianNetwork);
			loadedMTheories.put(file, (IRIAwareMultiEntityBayesianNetwork) loadedNet);

		} // end of iteration on files in current directory

		// make sure we're testing at least 2 files in a sequence
		assertTrue("Loaded files = " + loadedMTheories, loadedMTheories.size() >= 2);

		// Also make sure we're testing at least 2 different ontology IRIs
		Collection<IRI> ontologyIRIs = new HashSet<>();

		// Reuse the same I/O instance to save the networks to temp directory
		for (IRIAwareMultiEntityBayesianNetwork loadedNet : loadedMTheories.values()) {
			File output = Files.createTempFile(outputDir.toPath(), loadedNet.toString(), ".ubf").toFile();
			io.save(output, loadedNet);
			output.deleteOnExit();
			assertTrue(output.exists());

			IRI originalIRI = getOntologyIRI(loadedNet);
			assertNotNull(originalIRI);
			ontologyIRIs.add(originalIRI);

			// load back the saved net
			IRIAwareMultiEntityBayesianNetwork tempNet = (IRIAwareMultiEntityBayesianNetwork) io.load(output);

			// make sure the IRI did not change
			IRI tempIRI = getOntologyIRI(tempNet);
			assertNotNull(tempIRI);
			assertEquals(originalIRI, tempIRI);
		}

		// make sure we tested at least 2 different ontology IRIs
		assertTrue("IRIs = " + ontologyIRIs, ontologyIRIs.stream().distinct().count() > 1);

		// make sure the output directory is cleared at the end.
		// (also to make sure all the resources were released)
		for (File file : outputDir.listFiles()) {
			Files.deleteIfExists(file.toPath());
		}
		Files.deleteIfExists(outputDir.toPath());

	}

}
