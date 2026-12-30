package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.Test;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The place in the right panel for a section of a plug-in (#3133). */
public class PanelSectionTest {

	private final List<Node> asked = new ArrayList<Node>();
	private final JTextField field = new JTextField();

	private final PanelSection section = new PanelSection() {
		@Override
		public String getTitle() {
			return "Learned from";
		}

		@Override
		public Component getContent(Node node) {
			asked.add(node);
			return field;
		}
	};

	@Test
	public void withoutACallerThePanelShowsNothingMore() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			SidePanel panel = new SidePanel();
			JLabel content = new JLabel("about");
			panel.setContent(content);
			panel.setSize(300, 400);
			int height = panel.getSectionBox().getParent().getPreferredSize().height;
			panel.getSectionBox().show(null, null, false);
			assertFalse(panel.getSectionBox().isVisible());
			assertEquals(0, panel.getSectionBox().getComponentCount());
			assertEquals(height, panel.getSectionBox().getParent().getPreferredSize().height);
			assertEquals("nothing below the content", 0, height);
		});
	}

	@Test
	public void theSectionHasItsHeadingAndIsAskedOncePerNode() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			PanelSectionBox box = new PanelSectionBox();
			box.show(section, null, false);
			assertTrue(box.isVisible());
			assertEquals("Learned from", headingOf(box).getText());
			assertEquals("Learned from", box.getAccessibleContext().getAccessibleName());
			assertSame(field, box.getComponent(1));
			box.show(section, null, false);
			assertEquals("the same node: what was typed stays", 1, asked.size());
			box.show(section, null, true);
			assertFalse("several nodes", box.isVisible());
			box.show(section, null, false);
			box.forget();
			box.show(section, null, false);
			assertEquals(3, asked.size());
		});
	}

	/** A link stands at the end of the heading's line, before the content, and only if the plug-in has one. */
	@Test
	public void aLinkStandsBesideTheHeading() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			PanelSectionBox box = new PanelSectionBox();
			box.show(section, null, false);
			assertEquals("no link by default", 1, ((Container) box.getComponent(0)).getComponentCount());
			int[] done = new int[1];
			box.forget();
			box.show(new PanelSection() {
				@Override
				public String getTitle() {
					return "Learned from";
				}

				@Override
				public Component getContent(Node node) {
					return field;
				}

				@Override
				public Action getHeadingAction(Node node) {
					return new AbstractAction("Learn again\u2026") {
						@Override
						public void actionPerformed(ActionEvent e) {
							done[0]++;
						}
					};
				}
			}, null, false);
			JButton link = (JButton) ((Container) box.getComponent(0)).getComponent(1);
			assertEquals("Learn again\u2026", link.getText());
			assertTrue(link.isFocusable());
			link.doClick();
			assertEquals(1, done[0]);
			assertSame("the line comes first, so Tab reaches the link before the content", field, box.getComponent(1));
		});
	}

	private static JLabel headingOf(PanelSectionBox box) {
		return (JLabel) ((Container) box.getComponent(0)).getComponent(0);
	}

	@Test
	public void nothingToSayHidesTheHeading() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			PanelSectionBox box = new PanelSectionBox();
			box.show(new PanelSection() {
				@Override
				public String getTitle() {
					return "Learned from";
				}

				@Override
				public Component getContent(Node node) {
					return null;
				}
			}, null, false);
			assertFalse(box.isVisible());
			assertEquals(0, box.getComponentCount());
		});
	}

	@Test
	public void theHeadingFollowsTheTheme() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			PanelSectionBox box = new PanelSectionBox();
			box.show(section, null, false);
			box.updateUI();
			assertEquals(CanvasPalette.current().text(), headingOf(box).getForeground());
		});
	}

	/** The window gives the section the selected node, in Model and in Beliefs, and takes it away again. */
	@Test
	public void theNewWindowShowsItInModelAndInBeliefs() throws Throwable {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		String styleBefore = System.getProperty(WindowStyle.PROPERTY);
		LookAndFeel lookBefore = UIManager.getLookAndFeel();
		System.setProperty(WindowStyle.PROPERTY, "new");
		JFrame[] frame = new JFrame[1];
		NetworkWindow[] window = new NetworkWindow[1];
		try {
			EdtTestSupport.runOnEdt(() -> {
				FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(false, WindowStyle.current()));
				UIManager.setLookAndFeel(new FlatLightLaf());
				frame[0] = new MainController().getScreen();
				frame[0].setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				window[0] = new NetworkWindow(network());
				((unbbayes.gui.UnBBayesFrame) frame[0]).addWindow(window[0]);
				window[0].setVisible(true);
				frame[0].validate();
			});
			settle();
			Node a = window[0].getSingleEntityNetwork().getNode("A");
			Node b = window[0].getSingleEntityNetwork().getNode("B");
			EdtTestSupport.runOnEdt(() -> window[0].getGraphPane().showNode(a));
			settle();
			EdtTestSupport.runOnEdt(() -> {
				window[0].setPanelSection(section);
				assertSame(section, window[0].getPanelSection());
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				assertSame("Model, a node that was selected already", a, asked.get(asked.size() - 1));
				assertTrue(modelBox(window[0]).isVisible());
				window[0].getGraphPane().showNode(b);
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				assertSame(b, asked.get(asked.size() - 1));
				assertTrue(window[0].getController().compileNetwork());
				window[0].changeToPNCompilationPane();
			});
			settle();
			EdtTestSupport.runOnEdt(() -> window[0].getBeliefs().getCanvas().setSelectedNode(null));
			settle();
			EdtTestSupport.runOnEdt(() -> {
				SidePanel panel = window[0].getBeliefs().getPanel();
				assertNull("Beliefs, the network", asked.get(asked.size() - 1));
				assertTrue(panel.getSectionBox().isVisible());
				window[0].getBeliefs().getCanvas().selectAll();
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				SidePanel panel = window[0].getBeliefs().getPanel();
				assertFalse("several nodes", panel.getSectionBox().isVisible());
				window[0].getBeliefs().getCanvas().setSelectedNodes(java.util.Collections.singletonList(a));
				window[0].setPanelSection(section); // a second call asks again
				assertSame(a, asked.get(asked.size() - 1));
				assertTrue(panel.getSectionBox().isVisible());
				window[0].getBeliefs().getCanvas().setSelectedNodes(java.util.Collections.emptyList());
			});
			assertTheOpenViewHasIt(window[0]);
			EdtTestSupport.runOnEdt(() -> window[0].setPanelSection(section)); // Beliefs is open: Model must not take it from there
			settle();
			EdtTestSupport.runOnEdt(() -> {
				SidePanel panel = window[0].getBeliefs().getPanel();
				assertSame("after a call in Beliefs", panel.getSectionBox(), field.getParent());
				window[0].setPanelSection(null);
				assertFalse(panel.getSectionBox().isVisible());
				assertEquals(0, panel.getSectionBox().getComponentCount());
			});
		} finally {
			if (styleBefore == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, styleBefore);
			}
			EdtTestSupport.runOnEdt(() -> {
				frame[0].dispose();
				FlatLaf.setGlobalExtraDefaults(null);
				UIManager.setLookAndFeel(lookBefore);
			});
		}
	}

	/** Model and Beliefs have a box each: the view that is open has the component, also if the plug-in returns one for both. */
	private void assertTheOpenViewHasIt(NetworkWindow window) throws Throwable {
		for (int turn = 0; turn < 4; turn++) {
			boolean beliefs = turn % 2 == 1;
			String view = (beliefs ? "Beliefs " : "Model ") + turn;
			EdtTestSupport.runOnEdt(() -> {
				if (beliefs) {
					assertTrue(window.getController().compileNetwork());
					window.changeToPNCompilationPane();
				} else {
					window.changeToPNEditionPane();
				}
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				SidePanel panel = beliefs ? window.getBeliefs().getPanel() : window.getNetWindowEdition().getModelColumns().getNodePanel();
				(beliefs ? window.getBeliefs().getColumns() : window.getNetWindowEdition().getModelColumns()).setPanelOpen(true);
				panel.validate();
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				SidePanel panel = beliefs ? window.getBeliefs().getPanel() : window.getNetWindowEdition().getModelColumns().getNodePanel();
				assertSame(view, panel.getSectionBox(), field.getParent());
			});
		}
	}

	private static void settle() throws Throwable {
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	private static PanelSectionBox modelBox(NetworkWindow window) {
		return window.getNetWindowEdition().getModelColumns().getNodePanel().getSectionBox();
	}

	private static ProbabilisticNetwork network() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("two");
		for (String name : new String[] { "A", "B" }) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.setDescription(name);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			node.getProbabilityFunction().setValue(0, .5f);
			node.getProbabilityFunction().setValue(1, .5f);
			node.setPosition(name.equals("A") ? 100 : 300, 100);
			network.addNode(node);
		}
		return network;
	}
}
