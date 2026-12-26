package unbbayes.io.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;

/** A node that stands for a number, in the .ubf file and its .owl file (#2595). */
public class NumberFileTest {

	private static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private static MultiEntityBayesianNetwork withNumber(NodeNumber number) throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(VEHICLES);
		ResidentNode weather = mebn.getDomainResidentNode("Weather");
		weather.removeAllPossibleValues();
		weather.setNumber(number);
		return mebn;
	}

	private File save(MultiEntityBayesianNetwork mebn, String name) throws Exception {
		File file = new File(folder.getRoot(), name + ".ubf");
		UbfIO.getInstance().save(file, mebn);
		return file;
	}

	private static String text(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
	}

	private static List<String> numberLines(File file) throws IOException {
		return Arrays.stream(text(file).split("\\R")).filter(line -> line.startsWith("Number_")).collect(Collectors.toList());
	}

	private static File owl(File ubf) {
		return new File(ubf.getPath().replace(".ubf", ".owl"));
	}

	@Test
	public void aNumberComesBackUnchanged() throws Exception {
		for (NodeNumber number : Arrays.asList(
				new NodeNumber(NumericType.parse("Real[-50..150]").withUnit("\u00b0C"), 24, Arrays.asList(12.000000000000002, 30.0)),
				new NodeNumber(NumericType.INT), new NodeNumber(NumericType.parse("Int[0..inf]").withUnit("\u20ac \"a\\b\" & c, %=;")),
				new NodeNumber(NumericType.parse("Real[-0.1..1.0E-9]"), 1, Collections.singletonList(1.2345678901234567E-10)))) {
			File file = save(withNumber(number), "number");
			assertEquals(0.05, UbfIO.readDeclaredUbfVersion(file), 0);
			assertTrue("the file can be read in any encoding", StandardCharsets.US_ASCII.newEncoder().canEncode(
					text(file).replaceAll("(?m)^%.*$", "")));
			MultiEntityBayesianNetwork again = UbfIO.getInstance().loadMebn(file);
			assertEquals(number, again.getDomainResidentNode("Weather").getNumber());
			assertTrue(again.getDomainResidentNode("Weather").getPossibleValueLinkList().isEmpty());
			assertTrue(String.valueOf(again.getOpeningNotices()), again.getOpeningNotices().isEmpty());
			assertNull(again.getDomainResidentNode("ObjectType").getNumber());
			assertEquals("saving it again changes no line of the number", numberLines(file), numberLines(save(again, "again")));
		}
	}

	@Test
	public void anotherTypeIsAnUnsavedChange() throws Exception {
		MultiEntityBayesianNetwork mebn = withNumber(new NodeNumber(NumericType.REAL));
		save(mebn, "changed");
		assertFalse(mebn.hasUnsavedChanges());
		mebn.getDomainResidentNode("Weather").setNumber(new NodeNumber(NumericType.REAL.withUnit("m")));
		assertTrue(mebn.hasUnsavedChanges());
	}

	@Test
	public void aModelWithoutANumberHasTheOldVersion() throws Exception {
		File file = save(UbfIO.getInstance().loadMebn(VEHICLES), "old");
		assertEquals(0.04, UbfIO.readDeclaredUbfVersion(file), 0);
		assertFalse(text(file).contains("Number_"));
		assertFalse(text(owl(file)).contains(SaverPrOwlIO.IS_NUMBER));
	}

	@Test
	public void theOwlFileAloneSaysThatTheTypeIsMissing() throws Exception {
		File file = save(withNumber(new NodeNumber(NumericType.REAL)), "alone");
		MultiEntityBayesianNetwork alone = UbfIO.getInstance().loadMebn(owl(file));
		ResidentNode weather = alone.getDomainResidentNode("Weather");
		assertNull(weather.getNumber());
		assertTrue(weather.isNumberWithoutType());
		assertEquals(1, alone.getOpeningNotices().size());
		assertTrue(alone.getOpeningNotices().get(0), alone.getOpeningNotices().get(0).contains("Weather"));

		// saved like that, the file still says that it is a number
		MultiEntityBayesianNetwork again = UbfIO.getInstance().loadMebn(save(alone, "again"));
		assertTrue(again.getDomainResidentNode("Weather").isNumberWithoutType());
		assertEquals(1, again.getOpeningNotices().size());
	}

	@Test
	public void linesThatCantBeReadAreNamed() throws Exception {
		File file = save(withNumber(new NodeNumber(NumericType.parse("Real[0..10]"), 8, Arrays.asList(5.0))), "broken");
		String good = text(file);
		for (String[] change : new String[][] {{"Real[0..10]", "Rael[0..10]"}, {"Number_Type=\"Real[0..10]\"", ""}, {"Edges=\"5\"", "Edges=\"x\""},
				{"Edges=\"5\"", "Edges=\"50\""}, {"Bins=8", "Bins=0"}, {"Bins=8", "Bins=8.5"}, {"Bins=8", "Bins="}, {"Bins=8", "Bins=\"\""}}) {
			assertTrue(change[0], good.contains(change[0]));
			Files.write(file.toPath(), good.replace(change[0], change[1]).getBytes(StandardCharsets.ISO_8859_1));
			MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(file);
			assertNull(change[1], mebn.getDomainResidentNode("Weather").getNumber());
			assertTrue(change[1], mebn.getDomainResidentNode("Weather").isNumberWithoutType());
			assertEquals(change[1], 1, mebn.getOpeningNotices().size());
			assertTrue(mebn.getOpeningNotices().get(0), mebn.getOpeningNotices().get(0).contains("Weather"));
		}
	}

	/** Stands for a PR-OWL 2 plug-in that is older than numbers. */
	public static class OtherFormat extends UbfIO {
		@Override
		public void saveMebn(File file, MultiEntityBayesianNetwork mebn) throws IOException {
			Files.write(file.toPath(), new byte[] {1});
		}
	}

	@Test
	public void aFormatWithoutNumbersRefusesThem() throws Exception {
		File file = folder.newFile("other.ubf");
		byte[] before = Files.readAllBytes(file.toPath());
		try {
			new OtherFormat().save(file, withNumber(new NodeNumber(NumericType.REAL)));
			fail("it was saved");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Weather") && e.getMessage().contains(".ubf"));
		}
		assertArrayEquals("the old file stays", before, Files.readAllBytes(file.toPath()));
		new OtherFormat().save(file, UbfIO.getInstance().loadMebn(VEHICLES));
		assertEquals(1, file.length());
	}
}
