package unbbayes.prs.mebn.ssbn.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * #2778: a query no longer saves its SSBN as an XMLBIF file (and its log) under examples/MEBN/SSBN of the working folder
 * unless asked, while the SSBN log keeps its text.
 *
 * <p>The query is Main(E1) of {@code duplicateMultiplexor2.ubf}, with Laskey's algorithm as MEBN Options' "Default
 * Algorithm" sets it up: its log is on, as in the GUI, which is the path that saved the file.</p>
 */
public class SSBNDebugSaveTest {

	/** The SSBN's name, as SSBNDebugInformationUtil names it: the query's resident node, then each argument. */
	private static final String NET = "Main(z)_E1";

	@BeforeClass
	public static void quiet() {
		Debug.setDebug(false);
	}

	@After
	public void restoreDefault() {
		SSBNDebugInformationUtil.setSaveToDisk(false);
		SSBNDebugInformationUtil.setToAssertPath(false);
	}

	/** With the defaults, the query writes no file, and its log still names the network. */
	@Test
	public void aQueryWithDefaultsWritesNoFile() throws Exception {
		assertFalse("the save is off unless asked", SSBNDebugInformationUtil.isSaveToDisk());
		File folder = folderOf(NET);
		deleteTree(folder);

		SSBN ssbn = queryMain();

		assertEquals(NET, ssbn.getProbabilisticNetwork().getName());
		assertFalse("no file under " + folder, folder.exists());
		assertNotNull(ssbn.getLogManager());
		String log = ssbn.getLogManager().getLog();
		assertTrue("the log keeps the network's section: " + log, log.contains("|Network: ") && log.contains("|" + NET));
		assertFalse("the log names no saved file", log.contains(folder.getPath()));
	}

	/** Asked through setSaveToDisk (or the property {@link SSBNDebugInformationUtil#SAVE_PROPERTY}), the file is saved as before. */
	@Test
	public void theSaveCanBeTurnedBackOn() throws Exception {
		File folder = folderOf(NET);
		deleteTree(folder);
		SSBNDebugInformationUtil.setSaveToDisk(true);
		// the module has examples/mebn, not examples/MEBN: on a case-sensitive file system (Linux CI) the util must create the path
		SSBNDebugInformationUtil.setToAssertPath(true);
		try {
			SSBN ssbn = queryMain();
			File xml = new File(folder, NET + ".xml");
			assertTrue(xml + " is saved", xml.isFile());
			assertTrue("the log names the saved file", ssbn.getLogManager().getLog().contains(xml.getAbsolutePath()));
		} finally {
			deleteTree(folder);
		}
	}

	private static File folderOf(String netName) {
		return new File("examples" + File.separator + "MEBN" + File.separator + "SSBN" + File.separator + netName);
	}

	private static void deleteTree(File file) {
		File[] children = file.listFiles();
		if (children != null) {
			for (File child : children) {
				deleteTree(child);
			}
		}
		file.delete();
	}

	/** Queries Main(E1) in duplicateMultiplexor2.ubf, keeping the engine's trace off the build log. */
	private static SSBN queryMain() throws Exception {
		MultiEntityBayesianNetwork mtheory = UbfIO.getInstance().loadMebn(new File("src/test/resources/duplicateMultiplexor2.ubf"));
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		assertTrue("the generator's log is on, as in the GUI", generator.isLogEnabled());
		MEBNQueryService service = new MEBNQueryService();
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		try {
			return service.executeQuery(mtheory, PowerLoomKB.getNewInstanceKB(), generator,
					Collections.singletonList(service.createQuery(mtheory, "Main", "E1")));
		} finally {
			System.setOut(out);
		}
	}
}
