package utils;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

/**
 * The copy that {@link SimulatedUserStatisticsCalculator#preprocessInputFile(File, String)} writes is complete on disk when the
 * method returns, with every kept column of every row (#2617). The writer is buffered since #2617 (unbuffered, each cell was
 * one write to the disk, which was 7/8 of the time of {@link JavaSimulatorWrapperTest}); a buffer that is not flushed and closed
 * would lose the end of the file, and this test would catch it.
 */
public class PreprocessInputFileOutputTest extends TestCase {

	/** Enough rows to pass the 8 KiB buffer several times, so a missing flush cannot hide in one buffer. */
	private static final int ROWS = 5000;

	public void testTheCopyIsCompleteAndDropsOnlyTheIgnoredColumn() throws Exception {
		File input = File.createTempFile("PreprocessInputFileOutputTest_", ".csv");
		input.deleteOnExit();
		StringBuilder csv = new StringBuilder("\"keep1\",\"dropMe\",\"keep2\"\n");
		for (int i = 0; i < ROWS; i++) {
			csv.append(i).append(",x").append(i).append(',').append(i * 2).append('\n');
		}
		Files.write(input.toPath(), csv.toString().getBytes(StandardCharsets.UTF_8));

		File dir = new SimulatedUserStatisticsCalculator().preprocessInputFile(input, "dropMe");
		assertNotNull(dir);
		File[] copies = dir.listFiles();
		assertNotNull(copies);
		assertEquals("one copy of the one input file: " + Arrays.toString(copies), 1, copies.length);

		List<String> lines = Files.readAllLines(copies[0].toPath(), StandardCharsets.UTF_8);
		assertEquals("the header and every row", ROWS + 1, lines.size());
		assertEquals("\"keep1\",\"keep2\"", lines.get(0));
		assertEquals("0,0", lines.get(1));
		assertEquals("the last row is whole", (ROWS - 1) + "," + (ROWS - 1) * 2, lines.get(ROWS));

		assertTrue(copies[0].delete());
		assertTrue(dir.delete());
		assertTrue(input.delete());
	}
}
