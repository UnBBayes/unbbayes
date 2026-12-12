package unbbayes.learning.incrementalLearning.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.io.FileOutputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Sufficient-statistics files are read with a class allow-list (#369).
 */
public class ILIOSerializationFilterTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void savedStatisticsStillLoad() throws Exception {
		// the shape ILController builds: per node, a list of {name, parents, counts}
		List<Object> ssList = new ArrayList<Object>();
		List<Object[]> frontier = new ArrayList<Object[]>();
		ArrayList<String> parents = new ArrayList<String>();
		parents.add("B");
		frontier.add(new Object[] { "A", parents, new int[][] { { 1, 2 }, { 3, 4 } } });
		frontier.add(new Object[] { "A", new ArrayList<String>(), new double[] { 0.5, 0.5 } });
		ssList.add(frontier);

		File file = tmp.newFile("stats.obj");
		ILIO io = new ILIO();
		io.makeContFile(ssList, file);
		List<?> read = io.getSuficStatistics(file);
		assertNotNull(read);
		assertEquals(1, read.size());
		Object[] first = (Object[]) ((List<?>) read.get(0)).get(0);
		assertEquals("A", first[0]);
		assertEquals(parents, first[1]);
		assertArrayEquals(new int[] { 3, 4 }, ((int[][]) first[2])[1]);
	}

	@Test
	public void otherClassesAreRejected() throws Exception {
		List<Object> ssList = new ArrayList<Object>();
		ssList.add(new File("not allowed"));
		File file = tmp.newFile("crafted.obj");
		ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file));
		out.writeObject(ssList);
		out.close();
		// getSuficStatistics reports read errors by returning null
		assertNull(new ILIO().getSuficStatistics(file));
	}
}
