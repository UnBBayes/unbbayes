package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Graph;

/** The model's own format saves without a question, unless another one is needed (#3183). */
public class ModelFormatsOwnFirstTest {

	private final File file = new File("model.net");
	private final BaseIO own = new NetIO();
	private final BaseIO other = new NetIO();

	@Test
	public void theOwnFormatWinsOnlyWhereItCanSaveAndNoOtherIsNeeded() {
		List<BaseIO> both = Arrays.asList(other, own);
		assertEquals(Arrays.asList(own), ModelFormats.ownFirst(both, own, file, null));
		assertEquals("a window can have the format without it being in the list", Arrays.asList(own),
				ModelFormats.ownFirst(Arrays.asList(other), own, file, null));
		assertEquals(both, ModelFormats.ownFirst(both, null, file, null));
		BaseIO cannot = new NetIO() {
			@Override
			public boolean canSave(File output, Graph graph) {
				return false;
			}
		};
		assertEquals(Arrays.asList(other), ModelFormats.ownFirst(Arrays.asList(other), cannot, file, null));
		BaseIO needed = new NetIO() {
			@Override
			public boolean isNeededToSave(File output, Graph graph) {
				return true;
			}
		};
		assertEquals(Arrays.asList(needed), ModelFormats.ownFirst(Arrays.asList(needed), own, file, null));
	}
}
