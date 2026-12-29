package unbbayes.io.medg;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.io.mebn.UbfIO2ForPROWLInOWL2;
import unbbayes.io.mebn.UbfIO2Simple;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.medg.ssid.DelegationSSIDGenerator;
import unbbayes.prs.medg.ssid.SSIDGenerator;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.NumberNotAnsweredException;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.Query;

/** A model with a node that stands for a number, in the file formats and network builders of MEDG and PR-OWL 2 (#2595). */
public class NumbersInOtherFormatsTest {

	private static final NodeNumber NUMBER = new NodeNumber(NumericType.parse("Real[0..100]").withUnit("\u00b0C"), 10, Arrays.asList(30.5));

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork mebn;
	private File file;

	@Before
	public void save() throws Exception {
		mebn = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf"));
		mebn.getDomainResidentNode("Weather").removeAllPossibleValues();
		mebn.getDomainResidentNode("Weather").setNumber(NUMBER);
		file = new File(folder.getRoot(), "number.ubf");
		UbfIO.getInstance().save(file, mebn);
	}

	/** Each of them hands a .ubf file of the older format to the reader of MEBN. */
	@Test
	public void everyReaderKeepsTheNumber() throws Exception {
		for (UbfIO reader : new UbfIO[] {MEDGUBFIO.getInstance(), new MEDGUBFIO2(), UbfIO2.getInstance(), UbfIO2ForPROWLInOWL2.getInstance(),
				UbfIO2Simple.getInstance()}) {
			String name = reader.getClass().getName();
			ResidentNode weather = ((MultiEntityBayesianNetwork) reader.load(file)).getDomainResidentNode("Weather");
			assertEquals(name, NUMBER, weather.getNumber());
			assertTrue(name, weather.getPossibleValueLinkList().isEmpty());
		}
	}

	@Test
	public void theDecisionFormatThatIsMebnsOwnSavesIt() throws Exception {
		File saved = new File(folder.getRoot(), "decision.ubf");
		MEDGUBFIO.getInstance().save(saved, mebn);
		assertEquals(NUMBER, UbfIO.getInstance().loadMebn(saved).getDomainResidentNode("Weather").getNumber());
		ResidentNode alone = MEDGUBFIO.getInstance().loadMebn(new File(folder.getRoot(), "decision.owl")).getDomainResidentNode("Weather");
		assertTrue("the .owl file alone says that it is a number", alone.isNumberWithoutType());
	}

	@Test
	public void thePrOwl2FormatsRefuseIt() throws Exception {
		for (UbfIO format : new UbfIO[] {new MEDGUBFIO2(), UbfIO2.getInstance(), UbfIO2Simple.getInstance()}) {
			File saved = new File(folder.getRoot(), format.getClass().getSimpleName() + ".ubf");
			try {
				format.saveMebn(saved, mebn);
				fail(format.getClass() + " saved it");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("Weather"));
			}
			assertTrue("nothing is written", !saved.exists());
			try {
				format.getProwlIO().saveMebn(new File(folder.getRoot(), "direct.owl"), mebn);
				fail(format.getProwlIO().getClass() + " saved it");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("Weather"));
			}
		}
	}

	@Test
	public void theBuildersOfDecisionGraphsRefuseIt() throws Exception {
		for (ISSBNGenerator generator : new ISSBNGenerator[] {SSIDGenerator.getInstance(), DelegationSSIDGenerator.getInstance()}) {
			try {
				generator.generateSSBN(Collections.singletonList(new Query(mebn.getDomainResidentNode("Weather"), new ArrayList<OVInstance>())), null);
				fail(generator.getClass() + " answers");
			} catch (NumberNotAnsweredException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("Weather"));
			}
		}
	}
}
