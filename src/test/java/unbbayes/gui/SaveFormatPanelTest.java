package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.ResourceController;

/** The list <i>Format</i> of <i>Save as</i> (#2223). */
public class SaveFormatPanelTest {

	private final ResourceBundle texts = ResourceController.newInstance().getBundle(GuiResources.class.getName());
	private final ProbabilisticNetwork network = new ProbabilisticNetwork("n");

	private final Format one = new Format("aaa", "Keeps all.");
	private final Format other = new Format("bbb", "Loses the links.");
	private final Format silent = new Format("ccc", null);

	@Test
	public void showsOnlyWhereTwoFormatsSayWhatTheyKeep() {
		assertNull(panel(delegator(null, one, silent)));
		assertNull("the one format with a line is the one the model has", panel(delegator(one, one, silent)));
		assertNotNull("the model's format can't be had any more", panel(delegator(silent, one, silent)));
		assertNotNull(panel(delegator(null, one, other)));
	}

	@Test
	public void startsWithTheModelsFormatAndGivesTheNameItsEnding() {
		SaveFormatPanel panel = panel(delegator(other, one, other));
		assertEquals(other, panel.getChosen());
		assertEquals(new File("report.v2.bbb"), panel.fileFor(new File("report.v2")));
		assertEquals(new File("model.bbb"), panel.fileFor(new File("model.aaa")));
		assertEquals(new File("model.BBB"), panel.fileFor(new File("model.BBB")));
		assertEquals("a format that can't save it isn't offered", one, panel(delegator(silent, one, silent)).getChosen());
	}

	private SaveFormatPanel panel(FileExtensionIODelegator io) {
		return SaveFormatPanel.of(io, new File("model"), network, texts);
	}

	private static FileExtensionIODelegator delegator(BaseIO present, BaseIO... formats) {
		List<BaseIO> all = new ArrayList<BaseIO>(Arrays.asList(formats));
		return new FileExtensionIODelegator() {
			{
				setDelegators(all);
			}

			@Override
			public BaseIO getPresentFormat() {
				return present;
			}
		};
	}

	private static class Format extends NetIO {
		private final String ending;
		private final String line;

		Format(String ending, String line) {
			this.ending = ending;
			this.line = line;
		}

		@Override
		public String[] getSupportedFileExtensions(boolean isLoadOnly) {
			return new String[] { ending };
		}

		@Override
		public boolean supports(File file, boolean isLoadOnly) {
			return file.getName().toLowerCase().endsWith("." + ending);
		}

		@Override
		public String getSaveSummary(Graph graph) {
			return line;
		}
	}
}
