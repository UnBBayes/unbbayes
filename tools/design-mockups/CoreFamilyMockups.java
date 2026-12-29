import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import unbbayes.gui.Theme;

/**
 * The MEBN editor and MEBN Learning as tabs of the Core 5.0 window (#1768): the same window, evidence list and node
 * panel as a Bayesian network. Compile it with MebnEditor2Mockups (#2868) and MebnLearningMockups (#2850).
 */
public class CoreFamilyMockups {

	public static void main(String[] a) throws Exception {
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			MebnLearningMockups.p = DesignKit.p;
			CoreMockups.undo = true;
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("16-mebn", () -> tab(MebnEditor2Mockups.results(true), 2, CoreMockups.t("Start", "Início"), "asia.net", "StarTrek.ubf"));
			s.put("17-learning", () -> tab(MebnLearningMockups.review(false), 3, CoreMockups.t("Start", "Início"), "asia.net", "StarTrek.ubf", CoreMockups.t("Learning: vehicle-tables", "Aprendizado: vehicle-tables")));
			s.forEach((k, v) -> DesignKit.paint(v.get(), CoreMockups.W, CoreMockups.H + (k.startsWith("17") ? 44 : 0), new File(a[0], k + ".png")));
		});
		System.exit(0);
	}

	/** A module's window without its title bar, which is what a maximised frame shows in a tab. */
	static JComponent tab(JComponent window, int on, String... open) {
		CoreMockups.undo = on == 2;
		return CoreMockups.app(on, (JComponent) frame(window).getContentPane(), null, null, open);
	}

	static JInternalFrame frame(Container c) {
		if (c instanceof JInternalFrame) {
			return (JInternalFrame) c;
		}
		for (Component x : c.getComponents()) {
			JInternalFrame f = x instanceof Container ? frame((Container) x) : null;
			if (f != null) {
				return f;
			}
		}
		return null;
	}
}
