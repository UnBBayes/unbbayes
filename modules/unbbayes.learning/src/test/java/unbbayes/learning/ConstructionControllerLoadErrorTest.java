package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.prs.exception.InvalidParentException;

/**
 * Data-loading errors in the learning GUI flow are reported (#365) and stop the flow: the ordering
 * window and the algorithm are not started. Before #365 the error was swallowed, a fixed message was
 * shown and the flow went on to the (modal) ordering window with no variables, so these tests would
 * block there (or fail headless) and hit their timeout.
 */
public class ConstructionControllerLoadErrorTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Records the reported errors instead of showing a dialog. */
	private static final List<Exception> reported = new ArrayList<Exception>();

	private static class RecordingController extends ConstructionController {
		RecordingController(File file, MainController controller) {
			super(file, controller);
		}
		RecordingController(File file, MainController controller, int classIndex) throws InvalidParentException {
			super(file, controller, classIndex);
		}
		RecordingController(File file) {
			super(file);
		}
		@Override
		protected void reportLoadError(File file, Exception e) {
			reported.add(e);
		}
	}

	@Test(timeout = 20000)
	public void missingFileIsReportedAndTheFlowStops() {
		reported.clear();
		File missing = new File(tmp.getRoot(), "does-not-exist.txt");
		RecordingController cc = new RecordingController(missing, (MainController) null);
		assertFalse(cc.isLoaded());
		assertEquals(1, reported.size());
		assertTrue(reported.get(0) instanceof IOException);
	}

	@Test(timeout = 20000)
	public void emptyFileIsReportedAndTheTanFlowStops() throws Exception {
		reported.clear();
		File empty = tmp.newFile("empty.txt");
		// before #365 an empty file also made the header loop run forever (EOF was never checked)
		RecordingController cc = new RecordingController(empty, null, 0);
		assertFalse(cc.isLoaded());
		assertEquals(1, reported.size());
		ConstructionController plain = new RecordingController(tmp.newFile("x.txt"));
		String message = plain.getLoadErrorMessage(empty, reported.get(0));
		assertTrue(message, message.contains("empty.txt"));
		assertTrue(message, message.contains(reported.get(0).getMessage()));
	}

	@Test(timeout = 20000)
	public void wellFormedFileStillLoads() throws Exception {
		reported.clear();
		File data = tmp.newFile("data.txt");
		Files.write(data.toPath(), "A B\na1 b1\na2 b2\na1 b2\n".getBytes(StandardCharsets.UTF_8));
		RecordingController cc = new RecordingController(data);
		assertTrue("errors: " + reported, reported.isEmpty());
		assertTrue(cc.isLoaded());
		assertEquals(2, cc.getVariables().size());
		assertEquals(2, cc.getVariables().get(0).getStatesSize());
		assertEquals(2, cc.getVariables().get(1).getStatesSize());
	}

	@Test
	public void messageNamesTheFileAndTheCause() {
		ConstructionController cc = new RecordingController(new File(tmp.getRoot(), "none.txt"));
		String message = cc.getLoadErrorMessage(new File("bad.txt"), new IOException("Line 3: boom"));
		assertTrue(message, message.contains("bad.txt"));
		assertTrue(message, message.contains("Line 3: boom"));
	}
}
