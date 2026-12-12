package unbbayes.io.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InvalidClassException;
import java.io.ObjectOutputStream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.model.umpst.goal.GoalModel;
import unbbayes.model.umpst.project.UMPSTProject;

/**
 * Serialized UMP-ST projects are read with a class allow-list (#369).
 */
public class FileLoadObjectFilterTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void savedProjectStillLoads() throws Exception {
		UMPSTProject project = new UMPSTProject();
		project.setModelName("model");
		project.getMapGoal().put("1", new GoalModel("1", "First goal", "comments", "author", "2026-12-04", null));
		File file = new File(tmp.getRoot(), "project.ump");
		new FileSaveObject().saveUbf(file, project);

		UMPSTProject read = new FileLoadObject().loadUbf(file, null);
		assertEquals("model", read.getModelName());
		assertEquals("First goal", read.getMapGoal().get("1").getName());
	}

	@Test
	public void otherClassesAreRejected() throws Exception {
		File file = tmp.newFile("crafted.ump");
		ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file));
		out.writeObject(new File("not allowed"));
		out.close();
		try {
			new FileLoadObject().loadUbf(file, null);
			fail("read a java.io.File");
		} catch (InvalidClassException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("REJECTED"));
		}
	}
}
