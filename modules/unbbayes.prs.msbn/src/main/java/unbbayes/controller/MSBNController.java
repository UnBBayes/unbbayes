package unbbayes.controller;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.MutableTreeNode;
import javax.swing.tree.TreeNode;

import unbbayes.gui.ConditionalLikelihoodEvidenceDialogBuilder;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.msbn.MSBNWindow;
import unbbayes.gui.msbn.resources.Resources;
import unbbayes.io.BaseIO;
import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.msbn.SectionAlgorithm;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * @author Michael Onishi
 *
 * To change this generated comment edit the template variable "typecomment":
 * Window>Preferences>Java>Templates.
 * To enable and disable the creation of type comments go to
 * Window>Preferences>Java>Code Generation.
 */
public class MSBNController {
	private SingleAgentMSBN msbn;
	private MSBNWindow window;
	private NetworkWindow active;
	
	private BaseIO msbnIO = DefaultMSBNIO.newInstance();
	
	/**
	 * Creates a controller that controls a MSBNWindow.
	 * The MSBNWindows is created.
	 * @param msbn The msbn to display.
	 * 
	 */
	public MSBNController(SingleAgentMSBN msbn) {
		this.msbn = msbn;
		// TODO solve dependency inversion (a controller calling a GUI might not be very flexible)
		window = new MSBNWindow(msbn, this);
		init();
		addListeners();		
	}
	
	private JTree makeJTree() {		
		TreeNode node = getTreeNode(msbn.getNetAt(0));
		JTree tree = new JTree(node, true);
		tree.setToggleClickCount(Integer.MAX_VALUE);
		for (int i = 0; i < tree.getRowCount(); i++) {
			tree.expandRow(i);
		}
		addTreeMouseListener(tree);		
		return tree;
	}
	
	private MutableTreeNode getTreeNode(SubNetwork net) {
		DefaultMutableTreeNode node = new DefaultMutableTreeNode(net);
		for (int i = net.getAdjacentsSize()-1; i>=0; i--) {
			node.add(getTreeNode(net.getAdjacentAt(i)));						
		}
		return node;
	}
	
	/**
	 * A text of this plug-in's interface in the current language (#514). The bundle is looked up on
	 * every call, so a language chosen while UnBBayes runs is used by the next dialog.
	 *
	 * @param key a key of {@link unbbayes.gui.msbn.resources.Resources}
	 * @return the text for the current locale (English when no translation exists)
	 */
	static String text(String key) {
		return ResourceController.newInstance().getBundle(Resources.class.getName()).getString(key);
	}

	private void addTreeMouseListener(final JTree tree) {
		MouseListener ml = new MouseAdapter() {
		     public void mousePressed(MouseEvent e) {
		         int selRow = tree.getRowForLocation(e.getX(), e.getY());
		         if(selRow != -1) {
					 if(e.getModifiers() == MouseEvent.BUTTON1_MASK) {					 	
					 	DefaultMutableTreeNode node = (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
					 	SubNetwork net = (SubNetwork) node.getUserObject();
			            if (net == active.getSingleEntityNetwork() 
			            	 || JOptionPane.showConfirmDialog(window, text("shiftAttentionQuestion")) != JOptionPane.OK_OPTION) {
			            	return;
			            }
			            open(net);
			            tree.scrollRowToVisible(selRow);
		             }
		         }
		     }
		 };
		 
		 tree.addMouseListener(ml);	
	}
	
	/** Shows another section of the compiled MSBN. If there is no answer for the findings, a message says so, and it opens without them. */
	void open(SubNetwork net) {
		String problem = null;
		try {
			msbn.shiftAttention(net);
		} catch (Exception e) {
			Debug.println(getClass(), "No answer for the findings in " + net, e);
			problem = e.getMessage() == null ? e.toString() : e.getMessage();
		}
		// after the calculation, because likelihoods can have moved to this section
		NetworkWindow netWindow = new NetworkWindow(net);
		changeActive(netWindow);
		netWindow.changeToPNCompilationPane();
		if (problem != null) {
			showProblem(problem);
		}
	}

	/** @return the window of the section that is open */
	NetworkWindow getActive() {
		return active;
	}

	/** A test replaces it. */
	void showProblem(String problem) {
		JOptionPane.showMessageDialog(window, problem, text("findingsErrorTitle"), JOptionPane.ERROR_MESSAGE);
	}

	/** The other algorithms, and new probabilities instead of likelihoods, know only one section and would give wrong numbers (#4269). */
	private void useSectionAlgorithm() {
		SENController controller = active.getNetworkController().getSENController();
		SectionAlgorithm algorithm = new SectionAlgorithm();
		algorithm.setNetwork(active.getSingleEntityNetwork());
		algorithm.setCheck(() -> {
			if (!controller.getAnswer().getObserved().isEmpty()) {
				throw new IllegalArgumentException(text("numberInSection"));
			}
		});
		controller.setInferenceAlgorithm(algorithm);
		active.getEvidenceTree().setLikelihoodEvidenceDialogBuilder(new ConditionalLikelihoodEvidenceDialogBuilder());
	}

	/** <i>Reset beliefs</i> takes back the findings of every section (#3093). */
	private void clearFindings() {
		try {
			msbn.clearFindings();
		} catch (Exception e) {
			Debug.println(getClass(), "The findings weren't cleared", e);
			showProblem(e.getMessage() == null ? e.toString() : e.getMessage());
		}
	}

	/**
	 * Gets the MSBNWindow associated with this controller.
	 * @return JInternalFrame
	 */
	public JInternalFrame getPanel() {
		return window;	
	}
	
	private void init() {
		window.getNetList().setSelectedIndex(0);
		if (msbn.getNetCount() > 0) {
			changeActive(new NetworkWindow(msbn.getNetAt(0)));
		}	
	}
	
	private void changeActive(NetworkWindow newWindow) {				
		if (active != null) {
			SingleEntityNetwork net = active.getSingleEntityNetwork();
			for (int i = 0; i < net.getNodeCount(); i++) {
				net.getNodeAt(i).setSelected(false);			            	
			}
			window.getContentPane().remove(active.getContentPane());			
		}	
		
		active = newWindow;
		if (newWindow == null) {
			return;			
		}
		active.getNetWindowEdition().getBtnCompile().setVisible(false);
		active.getNetWindowCompilation().getEditMode().setVisible(false);
		// Swing calls the listener that was added last first, so the button's own one finds all sections cleared
		active.getNetWindowCompilation().getReset().addActionListener(e -> clearFindings());
		
		useSectionAlgorithm();
		
		window.getContentPane().add(active.getContentPane(), BorderLayout.CENTER);
		window.updateUI();
		
	}
	
	
	private void addListeners() {
		MouseListener mouseListener = new MouseAdapter() {
		     public void mouseClicked(MouseEvent e) {
		     	if (e.getModifiers() == MouseEvent.BUTTON1_MASK) {
		     		int index = window.getNetList().locationToIndex(e.getPoint());
		            if (index < 0 || window.getNetList().getModel().getElementAt(index) == active.getSingleEntityNetwork()) {
		            	return;		             	
		            } 
		            
		           	NetworkWindow netWindow = new NetworkWindow(msbn.getNetAt(index));
		            changeActive(netWindow);	            
		     	}
		     }
		};
		
		window.addListMouseListener(mouseListener);
		
		window.addEditionActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				clearFindings(); // edit mode has only the user's nodes, in every section
				active.changeToPNEditionPane();
				window.showBtnPanel(MSBNWindow.EDITION_PANE);
				window.changeToListView();
			}
		});
		
		final ActionListener newBtnAction = new ActionListener() {
			public void actionPerformed(ActionEvent e) {				
				msbn.addNetwork(new SubNetwork("new net " + msbn.getNetCount()));
				if (msbn.getNetCount() == 1) {
					changeActive(new NetworkWindow(msbn.getNetAt(0)));					
				}
				window.getNetList().updateUI();
			}
		};		
		window.addNewBtnActionListener(newBtnAction);
		
		window.addRemoveBtnActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index = window.getNetList().getSelectedIndex();
				if (index < 0) {
					return;
				}
				msbn.remove(index);
				if (msbn.getNetCount() > 0) {
					NetworkWindow netWindow = new NetworkWindow(msbn.getNetAt(0));										
					changeActive(netWindow);
				} else {
					newBtnAction.actionPerformed(null);
					changeActive(new NetworkWindow(msbn.getNetAt(0)));					
				}
				window.getNetList().setSelectedIndex(0);
				window.getNetList().repaint();
			}
		});
		
		window.addCompileBtnActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ev) {
				try {
					compile();
				} catch (Exception e) {
					JOptionPane.showMessageDialog(window, e.getMessage(), text("compilationErrorTitle"), JOptionPane.ERROR_MESSAGE);
					e.printStackTrace();			
				}
			}
		});
	}
	
	public void compile() throws Exception {
		msbn.compile((SubNetwork) active.getSingleEntityNetwork());
		
		useSectionAlgorithm(); // the options may have chosen another one in edit mode
		
		active.changeToPNCompilationPane();
		window.changeToTreeView(makeJTree());
		window.showBtnPanel(MSBNWindow.COMPILED_PANE);
	}

	/**
	 * @return the msbnIO
	 */
	public BaseIO getMsbnIO() {
		return msbnIO;
	}

	/**
	 * @param msbnIO the msbnIO to set
	 */
	public void setMsbnIO(BaseIO msbnIO) {
		this.msbnIO = msbnIO;
	}
}