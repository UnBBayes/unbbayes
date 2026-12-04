package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.MissingImportHandlingStrategy;
import org.semanticweb.owlapi.model.OWLImportsDeclaration;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import unbbayes.io.NetIO;
import unbbayes.io.mebn.prowl2.owlapi.mapper.LocalPROWLIRIMapper;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.IPROWL2SSBNIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Saving a BN in PR-OWL2-SSBN format must not download the imported PR-OWL 2 ontologies from www.pr-owl.org
 * (#164). While each test runs, a {@link ProxySelector} records every HTTP/HTTPS/FTP connection that a
 * {@link java.net.URLConnection} opens (which is how the OWL API reads an IRI) and sends it to a closed local
 * port, so it fails as it would without network access.
 */
public class SavePROWL2SSBNOfflineTest {

	/** The IRI the saved files import. */
	private static final IRI SSBN_IRI = IRI.create(IPROWL2SSBNIO.PROWL2_SSBN_NAMESPACEURI);

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ProxySelector previousProxySelector;

	/** URIs that something tried to connect to while a test ran. */
	private final List<URI> connections = new CopyOnWriteArrayList<URI>();

	@Before
	public void setUp() {
		previousProxySelector = ProxySelector.getDefault();
		ProxySelector.setDefault(new ProxySelector() {
			@Override
			public List<Proxy> select(URI uri) {
				connections.add(uri);
				// port 1 on the loopback address: the connection is refused, as if there were no network
				return Collections.singletonList(new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", 1)));
			}

			@Override
			public void connectFailed(URI uri, SocketAddress sa, IOException ioe) {
				// nothing to do: the connection was meant to fail
			}
		});
	}

	@After
	public void tearDown() {
		ProxySelector.setDefault(previousProxySelector);
	}

	/**
	 * @return a BN to save.
	 */
	private ProbabilisticNetwork loadNet() throws Exception {
		File bnFile = new File(getClass().getResource("/ChestClinic3.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(bnFile);
		assertNotNull(net);
		return net;
	}

	/**
	 * @return the IRIs in the owl:imports declarations of the file, read without resolving them.
	 */
	private Set<IRI> declaredImports(File file) throws Exception {
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		manager.setOntologyLoaderConfiguration(manager.getOntologyLoaderConfiguration()
				.setMissingImportHandlingStrategy(MissingImportHandlingStrategy.SILENT));
		// do not resolve the imports: point them all to a file that does not exist, so they are skipped
		IRI missing = IRI.create(new File(folder.getRoot(), "missing.owl"));
		manager.getIRIMappers().clear();
		manager.getIRIMappers().add(iri -> missing);
		OWLOntology ontology = manager.loadOntologyFromOntologyDocument(file);
		return ontology.importsDeclarations().map(OWLImportsDeclaration::getIRI).collect(Collectors.toSet());
	}

	/**
	 * Saves a BN with the default I/O settings, with no network: nothing is downloaded, the save succeeds and
	 * the file imports {@link IPROWL2SSBNIO#PROWL2_SSBN_NAMESPACEURI} as before.
	 */
	@Test
	public void testSaveBNWithoutNetwork() throws Exception {
		ProbabilisticNetwork net = loadNet();
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();

		File output = new File(folder.getRoot(), net.getName() + ".owl");
		io.save(output, net);
		assertTrue(output.toString(), output.isFile());

		assertEquals("No connection may be opened", Collections.emptyList(), connections);

		// the saved file still declares the same import, so it reads the same in other tools
		assertTrue(declaredImports(output).toString(), declaredImports(output).contains(SSBN_IRI));

		// the imported ontologies in memory came from the local copies
		OWLOntology ontology = io.getLastOWLOntology();
		assertNotNull(ontology);
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLOntology ssbnOntology = manager.getImportedOntology(manager.getOWLDataFactory().getOWLImportsDeclaration(SSBN_IRI));
		assertNotNull(manager.ontologies().collect(Collectors.toList()).toString(), ssbnOntology);
		IRI documentIRI = manager.getOntologyDocumentIRI(ssbnOntology);
		assertFalse(documentIRI.toString(), documentIRI.getScheme().startsWith("http"));
		assertEquals("no connection after inspecting the ontology", Collections.emptyList(), connections);
	}

	/**
	 * Loads back a file saved in PR-OWL2-SSBN format, with no network.
	 */
	@Test
	public void testSaveLoadBNWithoutNetwork() throws Exception {
		ProbabilisticNetwork net = loadNet();
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		File output = new File(folder.getRoot(), net.getName() + ".owl");
		io.save(output, net);

		OWLAPICompatiblePROWL2IO loader = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		// a file in PR-OWL2-SSBN format loads as an MTheory with one SSBN
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) loader.load(output);
		assertNotNull(mebn);
		assertEquals(1, mebn.getGeneratedSSBNs().size());
		assertEquals(net.getNodeCount(), mebn.getGeneratedSSBNs().iterator().next().getNetwork().getNodeCount());
		assertEquals("No connection may be opened", Collections.emptyList(), connections);
	}

	/**
	 * Loads an MTheory that imports pr-owl2.owl, with no network: the PR-OWL2 definition is read from the local
	 * file before any attempt to download it.
	 */
	@Test
	public void testLoadMTheoryWithoutNetwork() throws Exception {
		// copy it to a folder with no pr-owl2.owl next to it (the test resources have one)
		File mtheoryFile = new File(folder.getRoot(), "DefaultDistributionTest.owl");
		Files.copy(Paths.get(getClass().getResource("/DefaultDistributionTest.owl").toURI()), mtheoryFile.toPath());
		OWLAPICompatiblePROWL2IO loader = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) loader.load(mtheoryFile);
		assertNotNull(mebn);
		assertFalse(mebn.getMFragList().isEmpty());
		assertEquals("No connection may be opened", Collections.emptyList(), connections);
	}

	/**
	 * Control: without the local mapper, saving reads www.pr-owl.org, and the guard of this test turns that into
	 * a failure. This shows that the other tests would notice a download.
	 */
	@Test
	public void testWithoutLocalMapperTheGuardSeesTheDownload() throws Exception {
		ProbabilisticNetwork net = loadNet();
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		io.setLocalPROWLIRIMapper(null);

		File output = new File(folder.getRoot(), net.getName() + ".owl");
		try {
			io.save(output, net);
			fail("Saving without the local mapper and without network should fail");
		} catch (Exception expected) {
			// the import could not be loaded
		}
		assertFalse("A connection should have been attempted", connections.isEmpty());
		assertTrue(connections.toString(),
				connections.stream().anyMatch(uri -> "www.pr-owl.org".equals(uri.getHost())));
	}

	/**
	 * The mapper resolves the known PR-OWL 2 ontologies to local copies, and leaves other IRIs alone.
	 */
	@Test
	public void testLocalMapper() {
		LocalPROWLIRIMapper mapper = new LocalPROWLIRIMapper();
		for (Map.Entry<IRI, String> entry : LocalPROWLIRIMapper.getLocalFileNames().entrySet()) {
			IRI document = mapper.getDocumentIRI(entry.getKey());
			assertNotNull(entry.toString(), document);
			assertFalse(document.toString(), document.getScheme().startsWith("http"));
			assertTrue(document.toString(), document.toString().endsWith(entry.getValue()));
		}
		assertNull(mapper.getDocumentIRI(IRI.create("http://www.example.org/other.owl")));
		assertEquals(Collections.emptyList(), connections);
	}

}
