package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileView;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.FileChooserUI;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The list <i>Format</i> under a look whose file window is no {@link javax.swing.plaf.basic.BasicFileChooserUI}, as the
 * Mac's own, which a plug-in may switch to: choosing a format used to fail there (#5119).
 */
public class SaveFileChooserLookTest {

	/** A file window that, like the Mac's own, doesn't say what is typed. */
	public static final class OtherLook extends FileChooserUI {
		public static ComponentUI createUI(JComponent c) {
			return new OtherLook();
		}

		@Override
		public FileFilter getAcceptAllFileFilter(javax.swing.JFileChooser chooser) {
			return null;
		}

		@Override
		public FileView getFileView(javax.swing.JFileChooser chooser) {
			return null;
		}

		@Override
		public String getApproveButtonText(javax.swing.JFileChooser chooser) {
			return "Save";
		}

		@Override
		public String getDialogTitle(javax.swing.JFileChooser chooser) {
			return "Save";
		}

		@Override
		public void rescanCurrentDirectory(javax.swing.JFileChooser chooser) {
		}

		@Override
		public void ensureFileIsVisible(javax.swing.JFileChooser chooser, File file) {
		}
	}

	@Test
	public void anotherFormatCanBeChosen() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UIManager.put("FileChooserUI", OtherLook.class.getName());
			try {
				BaseIO first = new NetIO() {
					@Override
					public String getSaveSummary(Graph graph) {
						return "first";
					}
				};
				BaseIO second = new XMLBIFIO();
				FileExtensionIODelegator io = new FileExtensionIODelegator() {
					{
						setDelegators(new ArrayList<BaseIO>(Arrays.asList(first, second)));
					}
				};
				SaveFormatPanel formats = SaveFormatPanel.of(io, new File("model"), new ProbabilisticNetwork("n"), new GuiResources());
				SaveFileChooser chooser = new SaveFileChooser(new File("."), new GuiResources(), f -> Collections.emptyList());
				chooser.setFormats(formats);
				FileFilter filter = chooser.getFileFilter();
				java.util.List<AbstractButton> buttons = new ArrayList<AbstractButton>();
				collect(formats, buttons);
				assertEquals(2, buttons.size());
				for (AbstractButton button : buttons) {
					button.doClick(0);
					assertSame("the filter stays, so the name does too", filter, chooser.getFileFilter());
				}
			} finally {
				UIManager.put("FileChooserUI", null); // back to what the look itself says
			}
		});
	}

	private static void collect(java.awt.Container in, java.util.List<AbstractButton> buttons) {
		for (java.awt.Component part : in.getComponents()) {
			if (part instanceof javax.swing.JRadioButton) {
				buttons.add((AbstractButton) part);
			} else if (part instanceof java.awt.Container) {
				collect((java.awt.Container) part, buttons);
			}
		}
	}
}
