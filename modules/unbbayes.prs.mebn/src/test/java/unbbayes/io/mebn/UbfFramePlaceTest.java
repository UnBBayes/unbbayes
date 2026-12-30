package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** Where the frames of the full MTheory are is in the .ubf file, once somebody placed them (#4745). */
public class UbfFramePlaceTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private String saved(MultiEntityBayesianNetwork model, File file) throws Exception {
		UbfIO.getInstance().saveMebn(file, model);
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
	}

	@Test
	public void aPlaceIsSavedAndOpenedAgain() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		File file = new File(folder.getRoot(), "Placed.ubf");
		assertFalse("a model that nobody placed has no line", saved(model, file).contains("MapPosition"));

		MFrag first = model.getDomainMFragList().get(0);
		first.setMapPosition(new Point2D.Double(120, 40));
		assertTrue(saved(model, file).contains("MapPosition=120.0,40.0"));

		MultiEntityBayesianNetwork again = UbfIO.getInstance().loadMebn(file);
		for (MFrag mfrag : again.getDomainMFragList()) {
			if (mfrag.getName().equals(first.getName())) {
				assertEquals(new Point2D.Double(120, 40), mfrag.getMapPosition());
				assertFalse("the nodes are still where they were", mfrag.getNodes().isEmpty());
			} else {
				assertNull(mfrag.getName(), mfrag.getMapPosition());
			}
		}
	}
}
