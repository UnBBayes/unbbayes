package unbbayes.io.mebn.protege;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.protege.editor.core.ProtegeManager;

import unbbayes.io.medg.PROWL2DecisionIO;

/**
 * The MEDG path (#2177, #2234) of #2236: every MEDG file opened makes a new {@link PROWL2DecisionIO}, which hands
 * Protégé its PR-OWL 2 and PR-OWL 2 Decision mappers. Registered by what they resolve, they take the place of the
 * earlier ones, so the mappers {@link ProtegeManager} gives new editor kits stay as many as after the first file.
 * (In this package because {@code registerLocalIRIMappers} is package-visible.)
 */
public class DecisionIRIMapperRegistrationTest {

	@Test
	public void manyDecisionReadersRegisterOnce() {
		((Protege41CompatiblePROWL2IO) PROWL2DecisionIO.getInstance()).registerLocalIRIMappers();
		int afterFirst = ProtegeManager.countIRIMappersForNewEditorKits();
		for (int i = 0; i < 5; i++) {
			((Protege41CompatiblePROWL2IO) PROWL2DecisionIO.getInstance()).registerLocalIRIMappers();
		}
		assertEquals(afterFirst, ProtegeManager.countIRIMappersForNewEditorKits());
	}
}
