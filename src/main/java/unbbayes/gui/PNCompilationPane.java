package unbbayes.gui;

import java.awt.event.ComponentEvent;
import java.awt.event.ComponentAdapter;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import javax.swing.Box;
import java.awt.BorderLayout;
import unbbayes.gui.util.Shortcuts;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.text.Keymap;

import unbbayes.controller.IconController;
import unbbayes.controller.NetworkController;
import unbbayes.gui.util.TextAreaDialog;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: </p>
 * @author Rommel Novaes Carvalho, Michael Onishi
 * @version 1.0
 */

public class PNCompilationPane extends JPanel {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
	private final NetworkWindow netWindow;

    private EvidenceTree evidenceTree;
    /** Drop-down choosing the order of the evidence tree's nodes (issue #57). */
    private JComboBox<EvidenceTreeOrder> evidenceTreeOrderBox;
    private final NetworkController controller;
    private final JScrollPane jspTree;
    /** The read-only bounds display under the evidence tree (#2589). */
    private final BoundsPanel boundsPanel;
    private final JSplitPane centerPanel;
    /** The tree, and the bounds below it. */
    private final JPanel leftPanel;
    private final JLabel status;
    /** The line at the bottom with the window of Core 5.0, instead of {@link #status}; null in today's window. */
    private NetworkStatusLine statusLine;
    private final JPanel bottomPanel;

	private final JPanel topPanel;
    private final JToolBar jtbCompilation;
	private final JButton propagate;
    private final JButton expand;
    private final JButton collapse;
    private final JButton editMode;
    private final JButton log;
    private final JButton reset;
    private final JButton removeEvidence;
    /** The cards of Core 5.0 (#2989), and the row above them; null if this window never shows them. */
    private NetworkBeliefs beliefs;
    private BeliefsHeader beliefsHeader;
    /** With today's view in the window of Core 5.0; null in today's window. */
    private ExplanationLine explanation;
    private final JButton printNet;
    private final JButton previewNet;
    private final JButton saveNetImage;
    
    /**
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
     */
    private final JToggleButton btnFilterNodes;

    private final IconController iconController = IconController.getInstance();

    /** Action map key (of {@link Keymap} to trigger propagation of belief 
     * @see #getPropagate()*/
	public static final String PROPAGATE_ACTION_MAP_KEY = "propagate";
	/** Action map key (of {@link Keymap} to trigger reset of beliefs 
	 * @see #getReset()*/
	public static final String RESET_ACTION_MAP_KEY = "reset";
	/** Action map key (of {@link Keymap} to trigger reset of beliefs of selected node
	 * @see #getRemoveEvidence()*/
	public static final String REMOVE_EVIDENCE_ACTION_MAP_KEY = "removeEvidence";

	/** Load resource file from this package */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.gui.resources.GuiResources.class.getName());

    public PNCompilationPane(NetworkWindow _netWindow,
                          NetworkController _controller) {
        super();
        this.netWindow     = _netWindow;
        this.controller    = _controller;
        this.setLayout(new BorderLayout());


        topPanel       = new JPanel(new GridLayout(0,1));
        jtbCompilation = new JToolBar();
        centerPanel    = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        evidenceTree   = new EvidenceTree(netWindow.getSingleEntityNetwork(), netWindow);
        jspTree        = new JScrollPane(evidenceTree);
        bottomPanel    = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 1));
        status         = new JLabel(resource.getString("statusReadyLabel"));

        //criar bot_es que ser_o usados nodeList toolbars
        propagate         = new JButton(iconController.getPropagateIcon());
        expand            = new JButton(iconController.getExpandIcon());
        collapse          = new JButton(iconController.getColapseIcon());
        editMode          = new JButton(iconController.getEditIcon());
        log               = new JButton(iconController.getInformationIcon());
        reset             = new JButton(iconController.getInitializeIcon());
        removeEvidence    = new JButton(iconController.getRemoveEvidenceIcon());
        printNet          = new JButton(iconController.getPrintNetIcon());
        previewNet        = new JButton(iconController.getPrintPreviewNetIcon());
        saveNetImage      = new JButton(iconController.getSaveNetIcon());
        btnFilterNodes    = new JToggleButton(iconController.getFiterNodeIcon());
        evidenceTreeOrderBox = EvidenceTreeOrderControls.createComboBox(resource);

        //setar tooltip para esses bot_es
        propagate.setToolTipText(resource.getString("propagateToolTip")
        		+ (WindowStyle.current() == WindowStyle.NEW ? " (Ctrl + Enter)" : " (Ctrl + P)"));
        expand.setToolTipText(resource.getString("expandToolTip"));
        collapse.setToolTipText(resource.getString("collapseToolTip"));
        editMode.setToolTipText(resource.getString("editToolTip"));
        log.setToolTipText(resource.getString("logToolTip"));
        reset.setToolTipText(resource.getString("resetBeliefsToolTip") + " (Ctrl + R)");
        removeEvidence.setToolTipText(resource.getString("removeEvidenceToolTip") + " (Ctrl + Shift + R)");
        printNet.setToolTipText(resource.getString("printNetToolTip"));
        previewNet.setToolTipText(resource.getString("previewNetToolTip"));
        saveNetImage.setToolTipText(resource.getString("saveNetImageToolTip"));
        btnFilterNodes.setToolTipText(resource.getString("filterNodeToolTip"));

		// add key bindings so that we can press ⌘P / Ctrl+P to propagate; in the window of Core 5.0 it prints, and ⌘↩ /
		// Ctrl+Enter propagates (#2998)
		this.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(Shortcuts.menuKey(WindowStyle.current() == WindowStyle.NEW ? KeyEvent.VK_ENTER : KeyEvent.VK_P),
						PROPAGATE_ACTION_MAP_KEY);
		this.getActionMap().put(PROPAGATE_ACTION_MAP_KEY, new AbstractAction() {
			private static final long serialVersionUID = 7216994160743385022L;
			@Override
			public void actionPerformed(ActionEvent e) {
				checkIfFilterIsOn();
				propagate.doClick();
			}
		});
		// add key bindings so that we can press ⌘R / Ctrl+R to reset
		this.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(Shortcuts.menuKey(KeyEvent.VK_R), RESET_ACTION_MAP_KEY);
		this.getActionMap().put(RESET_ACTION_MAP_KEY, new AbstractAction() {
			private static final long serialVersionUID = -89744080114248016L;
			@Override
			public void actionPerformed(ActionEvent e) {
				checkIfFilterIsOn();
				reset.doClick();
			}
		});
		// add key bindings so that we can press ⇧⌘R / Ctrl+Shift+R to reset current
		// node
		this.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(Shortcuts.menuKey(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK),
						REMOVE_EVIDENCE_ACTION_MAP_KEY);
		this.getActionMap().put(REMOVE_EVIDENCE_ACTION_MAP_KEY, new AbstractAction() {
			private static final long serialVersionUID = -2375321675077766777L;
			@Override
			public void actionPerformed(ActionEvent e) {
				checkIfFilterIsOn();
				removeEvidence.doClick();
			}
		});

        //mostra o log da rede compilada
        log.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
            	checkIfFilterIsOn();
            	//by young2
                netWindow.getGraphPane().compiled(false, null);
                TextAreaDialog jd = new TextAreaDialog(netWindow.getUnbbayesFrame(), false);
                jd.setTextContent(controller.getLog());
                jd.pack();
                jd.setLocationRelativeTo(PNCompilationPane.this); 
//                jd.setAlwaysOnTop(true);
                jd.setVisible(true);
            }
        });

        //ao clicar no bot_o reset, chama-se o m_todo de inicia__o de cren_as da rede
        reset.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
            	checkIfFilterIsOn();
            	if (isWithCards()) {
            		beliefs.clear();
            		return;
            	}
                controller.initialize();
            }
        });
        
        // Remove the finding of the selected node
        removeEvidence.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
            	checkIfFilterIsOn();
            	if (isWithCards()) {
            		beliefs.takeBackSelected();
            		return;
            	}
            	controller.removeEvidence(controller.getSelectedNode());
            }
        });

        //volta para o modo de edi__o e constru__o da rede
        editMode.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
            	checkIfFilterIsOn();
                netWindow.changeToPNEditionPane();
            }
        });

        //ao clicar nesse bot_o, chama-se o m_todo do controller respons_vel por
        //propagar as evidencias
        propagate.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent ae) {
                	checkIfFilterIsOn();
                	if (isWithCards()) {
                		if (beliefs.getUpdates().isNetworkChanging()) {
                			beliefs.updateCopy(); // the key of the blue button
                		} else {
                			beliefs.getUpdates().update();
                		}
                		return;
                	}
                    controller.propagate();
                }
        });

        //ao clicar nesse bot_o, chama-se o m_todo do controller respons_vel por
        //contrair _rvore de evid_ncias
        collapse.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent ae) {
                	checkIfFilterIsOn();
                    setCursor(new Cursor(Cursor.WAIT_CURSOR));
                    evidenceTree.collapseTree();
                    setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
                }
        });

        //ao clicar nesse bot_o, chama-se o m_todo do controller respons_vel por
        //expandir _rvore de evid_ncias
        expand.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent ae) {
                	checkIfFilterIsOn();
                    setCursor(new Cursor(Cursor.WAIT_CURSOR));
                    evidenceTree.expandTree();
                    setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
                }
        });


        // action para imprimir a rede
        printNet.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
                controller.printNet(netWindow.getGraphPane(), controller.calculateNetRectangle());
            }
        });

        // action para visualizar a rede.
        previewNet.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
                controller.previewPrintNet(netWindow.getGraphPane(), controller.calculateNetRectangle());
            }
        });

        saveNetImage.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                controller.saveNetImage();
            }
        });
        
    	btnFilterNodes.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent event) {
				try {
					if (btnFilterNodes.isSelected()  && Boolean.FALSE.equals(netWindow.getGraphPane().isFilterNodeFunctionality())) {
						netWindow.getGraphPane().new SearchNodeKeyManager()
							.showFilterNodePopup();
					} else {
						if (netWindow.getGraphPane().getSearchPopup() != null) {
							netWindow.getGraphPane().getSearchPopup().dispose();
						}
					}
				} catch (Exception e) {
					// print the exception to string
					ByteArrayOutputStream stream = new ByteArrayOutputStream();
					PrintStream ps = new PrintStream(stream);
					e.printStackTrace(ps);
					System.err.println(stream.toString());
					JOptionPane.showMessageDialog(PNCompilationPane.this,
							stream.toString(), resource.getString("warningFound"),
							JOptionPane.WARNING_MESSAGE);

				}
			}
		});

        //colocar bot_es e controladores do look-and-feel no toolbar e esse no topPanel
        jtbCompilation.add(printNet);
        jtbCompilation.add(previewNet);
        jtbCompilation.add(saveNetImage);

        jtbCompilation.addSeparator();

        jtbCompilation.add(collapse);
        jtbCompilation.add(expand);
        // next to the tree's other buttons: the order of its nodes (issue #57)
        jtbCompilation.add(evidenceTreeOrderBox);
        jtbCompilation.add(propagate);

        jtbCompilation.addSeparator();

        jtbCompilation.add(editMode);
        jtbCompilation.add(log);
        jtbCompilation.add(reset);
        jtbCompilation.add(removeEvidence);
        jtbCompilation.add(btnFilterNodes);

        topPanel.add(jtbCompilation);

        //setar a estrutura da _rvore para falso, j_ que ainda n_o foi compilada
        //jspTree.setVisible(true);

        //adicionar tela da _rvore(JScrollPane) na esquerda do centerPanel
        // under it, the bounds from the tables' ranges, shown only for a network saved with ranges (#2589)
        boundsPanel = new BoundsPanel(netWindow, evidenceTree);
        leftPanel = new JPanel(new BorderLayout());
        leftPanel.add(jspTree, BorderLayout.CENTER);
        leftPanel.add(boundsPanel, BorderLayout.SOUTH);
        centerPanel.setLeftComponent(leftPanel);

        //setar o tamanho do divisor entre o jspGraph(vem do NetWindow) e jspTree
        centerPanel.setDividerSize(7);

        if (netWindow.getGraphPane() != null && WindowStyle.current() == WindowStyle.NEW) {
        	statusLine = new NetworkStatusLine(netWindow.getGraphPane(), resource);
        	bottomPanel.setLayout(new BorderLayout());
        	bottomPanel.add(statusLine);
        } else if (netWindow.getGraphPane() != null) {
        	// status on the left, zoom level on the right (#59)
        	ZoomIndicator.addToStatusBar(bottomPanel, status, netWindow.getGraphPane(), resource);
        } else {
        	bottomPanel.add(status);
        }

        beliefs = NetworkBeliefs.of(netWindow, resource);
        if (beliefs != null) {
        	evidenceTree.addUpdateListener(beliefs::lookLater);
        	beliefsHeader = new BeliefsHeader(this, beliefs, resource);
        	explanation = new ExplanationLine(iconController.getInformationIcon(), resource);
        	changeTodaysRow();
        }

        //adiciona containers para o contentPane
        if (explanation == null) {
        	this.add(topPanel, BorderLayout.NORTH);
        } else {
        	JPanel north = new JPanel(new BorderLayout());
        	north.add(topPanel, BorderLayout.NORTH);
        	north.add(explanation, BorderLayout.SOUTH);
        	this.add(north, BorderLayout.NORTH);
        }
        this.add(centerPanel, BorderLayout.CENTER);
        this.add(bottomPanel, BorderLayout.SOUTH);
        setVisible(true);
    }
    
    /** @return the cards of Core 5.0, or null if this window never shows them */
    NetworkBeliefs getBeliefs() {
    	return beliefs;
    }

    /**
     * Where the window of Core 5.0 keeps today's view, its row gets <i>Model &middot; Beliefs</i> at the left, in the place
     * of the icon for edit mode, and <i>Options&hellip;</i> at its right end, which is where the cards come back.
     */
    private void changeTodaysRow() {
    	ViewSwitch views = new ViewSwitch(resource.getString("modelView"), resource.getString("viewModel"), resource.getString("viewBeliefs"));
    	views.setNameAt(0, "todayToModel");
    	views.setNameAt(1, "todayBeliefs");
    	views.setSelectedIndex(1);
    	views.addChangeListener(e -> {
    		if (views.getSelectedIndex() == 0) {
    			views.setSelectedIndex(1); // this row is only with the compiled network
    			editMode.doClick(0);
    		}
    	});
    	// an MSBN window hides the button for edit mode, because a section leaves with the MSBN's own: so does this choice
    	editMode.addComponentListener(new ComponentAdapter() {
    		@Override
    		public void componentHidden(ComponentEvent e) {
    			views.setVisible(false);
    		}

    		@Override
    		public void componentShown(ComponentEvent e) {
    			views.setVisible(true);
    		}
    	});
    	jtbCompilation.remove(editMode);
    	jtbCompilation.add(views, 0);
    	jtbCompilation.add(Box.createHorizontalGlue());
    	JButton button = new JButton(resource.getString("moreOptions"));
    	button.setName("todayOptions");
    	button.addActionListener(e -> beliefs.showOptions());
    	jtbCompilation.add(button);
    }

    private boolean isWithCards() {
    	return beliefs != null && beliefs.isOpen();
    }

    /** Shows the cards of Core 5.0 with their row of buttons, or today's row. For today's, {@link #showCanvas} is next. */
    void showCards(boolean cards) {
    	if (cards != (beliefsHeader.getParent() == topPanel)) { // a plug-in may have taken today's row away, or added one
    		topPanel.remove(cards ? jtbCompilation : beliefsHeader);
    		topPanel.add(cards ? beliefsHeader : jtbCompilation, 0);
    		topPanel.revalidate();
    		topPanel.repaint();
    	}
    	IInferenceAlgorithm algorithm = netWindow.getController().getInferenceAlgorithm();
    	explanation.setVisible(!cards && NetworkBeliefs.isExplanation(algorithm));
    	if (explanation.isVisible()) {
    		explanation.explain(((JunctionTreeAlgorithm) algorithm).isLeastProbableExplanation());
    	}
    	if (statusLine != null) {
    		statusLine.showZoomOf(cards ? beliefs.getCanvas() : netWindow.getGraphPane());
    	}
    	if (cards != (beliefs.getParent() == this)) { // Beliefs has its own list, in the place of the tree
    		remove(cards ? centerPanel : beliefs);
    		add(cards ? beliefs : centerPanel, BorderLayout.CENTER);
    		if (cards) {
    			beliefs.getDetails().setBelow(boundsPanel);
    		} else {
    			leftPanel.add(boundsPanel, BorderLayout.SOUTH);
    		}
    		revalidate();
    		repaint();
    	}
    }

    /** Puts a canvas beside the tree. The divider stays where it is. */
    void showCanvas(JComponent canvas) {
    	if (centerPanel.getRightComponent() != canvas) {
    		int divider = centerPanel.getDividerLocation();
    		centerPanel.setRightComponent(canvas);
    		centerPanel.setDividerLocation(divider);
    	}
    }

    public void updateToPreferredSize() {
    	// Put the divider just after the width of the evidence tree
    	int width = evidenceTree.getPreferredSize().width + centerPanel.getDividerSize() + 20;
  		if (width < 200) {
  			width = 200;
  		}
        centerPanel.setDividerLocation(width);
    }

    /**
     *  Retorna o painel da _rvore.
     *
     *@return    retorna o jspTree (<code>JScrollPane</code>)
     *@see       JScrollPane
     */
    public JScrollPane getJspTree() {
        return this.jspTree;
    }

    /** @return the bounds display under the evidence tree (#2589); hidden for a network without ranges */
    public BoundsPanel getBoundsPanel() {
        return this.boundsPanel;
    }

    /**
     * Seta o status exibido na barra de status.
     *
     * @param status mensagem de status.
     */
    public void setStatus(String status) {
        this.status.setText(status);
        if (statusLine != null) {
        	statusLine.say(status);
        }
        explainStatus(null); // what it said about the text before
    }

    /** @param text what the status line of Core 5.0 says, with a bar, until it is called with null */
    void setStatusWait(String text) {
        if (statusLine != null) {
            statusLine.setWait(text);
        }
    }

    /** @param explanation what the tooltip says about the status, until the next one; null for nothing */
    void explainStatus(String explanation) {
        this.status.setToolTipText(explanation);
        if (statusLine != null) {
        	statusLine.explain(explanation);
        }
    }

    /**
     *  Retorna a _rvore de evidencias.
     *
     *@return    retorna o evidenceTree (<code>JTree</code>)
     *@see       JTree
     */
    public EvidenceTree getEvidenceTree()
    {
        return evidenceTree;
    }

    /**
     * @return the toolbar's drop-down that chooses the order of the evidence tree's nodes
     *         (issue #57); it shows, and saves, the user's choice for every window
     */
    public JComboBox<EvidenceTreeOrder> getEvidenceTreeOrderBox()
    {
        return evidenceTreeOrderBox;
    }

    /**
     *  Retorna o painel do centro onde fica o graph e a tree.
     *
     *@return    retorna o centerPanel (<code>JSplitPane</code>)
     *@see       JSplitPane
     */
    public JSplitPane getCenterPanel() {
        return this.centerPanel;
    }

	public JButton getCollapse() {
		return this.collapse;
	}

	public JButton getEditMode() {
		return this.editMode;
	}

	public JButton getExpand() {
		return this.expand;
	}

	public JButton getLog() {
		return this.log;
	}

	public JButton getPreviewNet() {
		return this.previewNet;
	}

	public JButton getPrintNet() {
		return this.printNet;
	}

	public JButton getPropagate() {
		return this.propagate;
	}

	public JButton getReset() {
		return this.reset;
	}

	public JButton getRemoveEvidence() {
		return removeEvidence;
	}

	public JButton getSaveNetImage() {
		return this.saveNetImage;
	}

	/**
	 * @return the btnFilterNodes
	 */
	public JToggleButton getBtnFilterNodes() {
		return btnFilterNodes;
	}

	/**
	 * @return the jtbCompilation
	 */
	public JToolBar getJtbCompilation() {
		return jtbCompilation;
	}

	/**
	 * @return the topPanel
	 */
	public JPanel getTopPanel() {
		return topPanel;
	}
	
	private void checkIfFilterIsOn() {
		if (btnFilterNodes.isSelected() && netWindow.getGraphPane().getSearchPopup() != null) {
			netWindow.getGraphPane().getSearchPopup().dispose();
		}
	}
}
