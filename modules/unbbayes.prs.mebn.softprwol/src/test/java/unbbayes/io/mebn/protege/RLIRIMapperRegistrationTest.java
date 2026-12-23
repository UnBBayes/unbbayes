package unbbayes.io.mebn.protege;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.protege.editor.core.ProtegeManager;

/**
 * The PR-OWL 2 RL path (#601) of #2236: every file opened makes a new reader with a new mapper for the PR-OWL 2
 * RL definitions. Registered by the IRI it resolves, it takes the place of the earlier one, so the mappers
 * {@link ProtegeManager} gives new editor kits stay as many as after the first file.
 */
public class RLIRIMapperRegistrationTest {

	@Test
	public void manyRLReadersRegisterOnce() {
		((Protege41CompatiblePROWL2RLIO) Protege41CompatiblePROWL2RLIO.newInstance()).registerProwl2RLIRIMapper();
		int afterFirst = ProtegeManager.countIRIMappersForNewEditorKits();
		for (int i = 0; i < 5; i++) {
			((Protege41CompatiblePROWL2RLIO) Protege41CompatiblePROWL2RLIO.newInstance()).registerProwl2RLIRIMapper();
		}
		assertEquals(afterFirst, ProtegeManager.countIRIMappersForNewEditorKits());
	}
}
