package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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
	public void showsWhereAFormatSaysWhatItKeepsAndThereIsAChoice() {
		assertNull("no format has a line", panel(delegator(null, silent, new Format("ddd", null))));
		assertNull("only the model's own format", panel(delegator(one, one)));
		assertNotNull("a format without a line is in the list too", panel(delegator(silent, one, silent)));
		assertEquals(silent, panel(delegator(silent, one, silent)).getChosen());
		assertNotNull("the model's format can't be had any more", panel(delegator(silent, one)));
		assertNotNull(panel(delegator(null, one, other)));
	}

	@Test
	public void comesUpWithoutLinesToOfferTheFormatThatKeeps() {
		Format keeping = new Format("eee", null) { };
		FileExtensionIODelegator io = delegator(null, silent, keeping);
		assertNull(panel(io));
		SaveFormatPanel offered = SaveFormatPanel.of(io, new File("model"), network, texts, keeping.getClass());
		offered.choose(keeping.getClass());
		assertEquals(keeping, offered.getChosen());
		assertEquals("model.eee", offered.renamed("model.ccc"));
	}

	@Test
	public void startsWithTheModelsFormatAndGivesTheNameItsEnding() {
		SaveFormatPanel panel = panel(delegator(other, one, other));
		assertEquals(other, panel.getChosen());
		assertEquals(new File("report.v2.bbb"), panel.fileFor(new File("report.v2")));
		assertEquals(new File("model.bbb"), panel.fileFor(new File("model.aaa")));
		assertEquals(new File("model.BBB"), panel.fileFor(new File("model.BBB")));
		assertEquals("a format that can't save it isn't offered", one, panel(delegator(silent, one, other)).getChosen());
	}

	@Test
	public void theNameInTheBoxFollowsTheFormat() throws Exception {
		javax.swing.LookAndFeel before = javax.swing.UIManager.getLookAndFeel();
		// the program's look: the Mac's own doesn't say what is typed (#5119, SaveFileChooserLookTest)
		com.formdev.flatlaf.FlatLightLaf.setup();
		try {
			theNameFollows();
		} finally {
			javax.swing.UIManager.setLookAndFeel(before);
		}
	}

	private void theNameFollows() {
		for (boolean suggested : new boolean[] { true, false }) {
			SaveFileChooser chooser = new SaveFileChooser(new File("."), texts, f -> new ArrayList<File>());
			chooser.setDialogType(javax.swing.JFileChooser.SAVE_DIALOG);
			SaveFormatPanel panel = panel(delegator(one, one, other));
			chooser.setFormats(panel);
			if (suggested) {
				chooser.setSelectedFile(new File("Old.aaa").getAbsoluteFile());
			} else {
				chooser.setTypedName("Old.aaa");
			}
			choose(panel, "bbb");
			assertEquals("Old.bbb", new File(chooser.getTypedName()).getName());
			chooser.setTypedName("report.v2");
			choose(panel, "aaa");
			assertEquals("report.v2", chooser.getTypedName());
			chooser.setTypedName("");
			choose(panel, "bbb");
			assertEquals("", chooser.getTypedName());
		}
	}

	@Test
	public void namesTheFilesWhenThereIsMoreThanOne() {
		Format three = new Format("ccc", "keeps it") {
			@Override
			public List<File> getFilesWritten(File file, Graph graph) {
				return Arrays.asList(new File("m.ubf"), new File("m.owl"), new File("m.repository"));
			}
		};
		String text = panel(delegator(three, three, other)).filesText();
		assertTrue(text, text.contains(".ubf, .owl") && text.contains(".repository"));
		assertTrue("no markup is read out", !panel(delegator(three, three, other)).filesSaid().contains("<"));
		assertEquals("one file says nothing", " ", panel(delegator(one, one, other)).filesText());
	}

	private static void choose(java.awt.Container where, String format) {
		for (java.awt.Component part : where.getComponents()) {
			if (part instanceof javax.swing.JRadioButton && format.equals(((javax.swing.JRadioButton) part).getText())) {
				((javax.swing.JRadioButton) part).doClick(0);
			} else if (part instanceof java.awt.Container) {
				choose((java.awt.Container) part, format);
			}
		}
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
			public BaseIO getPresentFormat(File file) {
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
		public String getName() {
			return ending;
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
