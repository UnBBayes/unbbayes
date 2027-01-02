package unbbayes.gui;

import unbbayes.draw.UShape;
import unbbayes.draw.CanvasZoom;
import java.awt.Rectangle;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EventObject;
import java.util.Iterator;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.JViewport;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.NumericNodes;
import unbbayes.controller.CompilationThread;
import unbbayes.controller.IconController;
import unbbayes.controller.NetworkController;
import unbbayes.gui.table.CptTableModel;
import unbbayes.gui.table.ColumnGroup;
import unbbayes.gui.table.GUIPotentialTableImpl;
import unbbayes.gui.table.GroupableTableCellRenderer;
import unbbayes.gui.table.GroupableTableColumnModel;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.gui.table.ReplaceTextCellEditor;
import unbbayes.gui.table.TableKeys;
import unbbayes.gui.table.extension.IProbabilityFunctionPanelBuilder;
import unbbayes.gui.util.SplitToggleButton;
import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.FillUniformTableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.bn.cpt.impl.UniformTableFunction;
import unbbayes.util.Debug;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;
import unbbayes.util.extension.manager.CoreCPFPluginManager;
import unbbayes.util.extension.manager.CorePluginNodeManager;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * @author Rommel Novaes Carvalho, Michael Onishi
 * @version 1.0
 */

public class PNEditionPane extends JPanel {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private final NetworkWindow netWindow;

	private GlobalOptionsDialog go = null;

	private IGUIPotentialTable table;
	
	private final JTextField txtName;

	private final JTextField txtDescription;
	/** In the window of Core 5.0, the node whose name and description the row shows (#5054). */
	private Node rowNode;
	/** Whether the person changed a field of the row, and it isn't applied yet. Texts that the program puts there don't count. */
	private boolean nameTyped, descriptionTyped;

	private final NetworkController controller;

//	private final JScrollPane jspTable;

	private final JSplitPane centerPanel;
	/** how high the fields of the node wanted to be when somebody last moved the divider, or 0 since {@link #makeRoom} did */
	private int heightAtDivider;
	/** whether the divider is moved by {@link #makeRoom} */
	private boolean makingRoom;

	private Node tableOwner;

	private final JLabel status;
	/** The line at the bottom with the window of Core 5.0, instead of {@link #status}; null in today's window. */
	private NetworkStatusLine statusLine;

	private final JPanel bottomPanel;
	/** what the text on the left offers to do, such as <i>Show</i>; else it isn't visible */
	private final JButton statusOffer = DistributionPanel.link("statusOffer", "statusShow");
	private transient Runnable offered;

	private final JPanel topPanel;

	private final JToolBar jtbState;

	private final JToolBar jtbEdition;

	private final JLabel lblName;

	private final JLabel lblValues;
	/** Whether the new window's panel has the name field for what is selected, also while the row is there (#4851). */
	private boolean panelNamesSelection;

	private final Component gapAfterValues = javax.swing.Box.createHorizontalStrut(16);

	private final JLabel lblDescription;

	private final JButton btnEvaluate;

	private final JButton btnCompile;

	private final JButton btnAddState;

	private final JButton btnRemoveState;

	private final ToolBarEdition tbEdition;

	/** The tools with words in the window of Core 5.0 (#2985), which press the buttons of {@link #tbEdition}; null in today's. */
	private ModelTools modelTools;

	/** The row that takes the place of {@link #jtbEdition} in the window of Core 5.0 (#2985); null in today's. */
	private ModelHeader modelHeader;

	/** The list of the nodes, {@link #canvasPlace} and the place for the node's panel; null in today's window. */
	private ModelColumns modelColumns;
	/** In the window of Core 5.0, the canvas with the node's table under it (#2987). */
	private ModelTableDock tableDock;

	/** The canvas with the tools above it, and room for the table below; null in today's window. */
	private JPanel canvasPlace;
	/** what holds the canvas in {@link #canvasPlace}, under the tools */
	private JPanel canvasHolder;

	private final JButton btnPrintNet;

	private final JButton btnPrintTable;

	private final JButton btnPreviewNet;

	private final JButton btnPreviewTable;

	private final JButton btnSaveNetImage;

	private final JButton btnSaveTableImage;

	private final JButton btnGlobalOption;

	private final JButton btnHierarchy;

	private final Pattern wordPattern = Node.DEFAULT_NODE_NAME_PATTERN;

	private final Pattern descriptionPattern = Pattern
			.compile("[ a-zA-Z_0-9áéíóúãõçâêîôûüà(),\\.=?!_]*");

	private Matcher matcher;

	private final IconController iconController = IconController.getInstance();

	/** This is a pane to edit conditional probability functions */
	private JComponent cpfPane;

	// the window of Core 5.0 keeps the names beside a wide table while it scrolls, unless Options say otherwise (#2987)
	private boolean useFloatingColumn = WindowStyle.current() == WindowStyle.NEW;

	private JButton btnSearchNode;

	private JButton btnResizeCanvas;
	
	/**
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
     */
	private JToggleButton btnFilterNodes;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName());

	/** What the values of the node are, states or a number, and its distribution (issue #2804). */
	private final NumberEditing numbers;

	public PNEditionPane(NetworkWindow _netWindow, NetworkController _controller) {
		super();
		this.netWindow = _netWindow;
		this.numbers = new NumberEditing(_netWindow);
		if (_netWindow.getGraphPane() != null) {
			_netWindow.getGraphPane().setNumbers(numbers);
		}
		this.controller = _controller;
		this.setLayout(new BorderLayout());
		
		final JTable jtable = new JTable();
		// setar o auto resize off para que a tabela fique do tamanho ideal
		jtable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		table = new GUIPotentialTableImpl(jtable);
		
		topPanel = new JPanel(new GridLayout(0, 1));
		jtbState = new JToolBar() {
			private static final long serialVersionUID = 1L;
			private int highest;

			/** As high as it was with <i>Values</i>, or the first node that is selected would push its table together (#2804). */
			@Override
			public Dimension getPreferredSize() {
				Dimension size = super.getPreferredSize();
				highest = Math.max(highest, size.height);
				size.height = highest;
				return size;
			}
		};
		jtbEdition = new JToolBar();
		centerPanel = new JSplitPane(JSplitPane.VERTICAL_SPLIT) {
			private static final long serialVersionUID = 1L;

			/** The tools stay above the canvas also when a plug-in's window puts it here itself, as OOBN's does (#2985). */
			@Override
			public void setRightComponent(Component c) { // setBottomComponent calls it too
				if (c != null && c != modelColumns && modelTools != null
						&& javax.swing.SwingUtilities.isDescendingFrom(netWindow.getGraphPane(), c)) {
					showCanvas(c);
				} else {
					super.setRightComponent(c);
				}
			}
		};
		centerPanel.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY, e -> {
			if (!makingRoom) {
				heightAtDivider = cpfPane == null ? 0 : cpfPane.getPreferredSize().height;
			}
		});
		bottomPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 1));
		status = new JLabel(resource.getString("statusReadyLabel"));

		// create labels and textfields which will be used in jtbState
		lblName = new JLabel(resource.getString("nameLabel") + " ");
		lblDescription = new JLabel(resource.getString("descriptionLabel")
				+ " ");
		txtName = new JTextField(10);
		txtDescription = new JTextField(15);

		// Create buttons that are going to be used in the nodeList tool bar
		btnEvaluate = new JButton(iconController.getEvaluateIcon());
		btnCompile = new JButton(iconController.getCompileIcon());
		btnAddState = new JButton(iconController.getMoreIcon());
		btnRemoveState = new JButton(iconController.getLessIcon());
		btnPrintNet = new JButton(iconController.getPrintNetIcon());
		btnPrintTable = new JButton(iconController.getPrintTableIcon());
		btnPreviewNet = new JButton(iconController.getPrintPreviewNetIcon());
		btnPreviewTable = new JButton(iconController.getPrintPreviewTableIcon());
		btnSaveNetImage = new JButton(iconController.getSaveNetIcon());
		btnSaveTableImage = new JButton(iconController.getSaveTableIcon());
		btnGlobalOption = new JButton(iconController.getGlobalOptionIcon());
		btnHierarchy = new JButton(iconController.getHierarchyIcon());
		// button to show a popup to search for a node
		btnSearchNode = new JButton(iconController.getEditFind());
		// button to resize canvas
		btnResizeCanvas = new JButton(iconController.getFillIcon());
		// button to show a popup to filter nodes
		btnFilterNodes = new JToggleButton(iconController.getFiterNodeIcon());
		// Set tool tip for the following buttons
		setTooltips();

		addListeners();

		// colocar botoes e controladores do look-and-feel no toolbar e esse no
		// topPanel
		jtbEdition.add(btnPrintNet);
		jtbEdition.add(btnPreviewNet);
		jtbEdition.add(btnSaveNetImage);
		jtbEdition.add(btnPrintTable);
		jtbEdition.add(btnPreviewTable);
		jtbEdition.add(btnSaveTableImage);

		tbEdition = new ToolBarEdition();
		if (netWindow.getGraphPane() != null && WindowStyle.current() == WindowStyle.NEW) {
			modelTools = new ModelTools(this, netWindow.getGraphPane(), resource);
		} else {
			jtbEdition.addSeparator();
			jtbEdition.add(tbEdition);
		}

		jtbEdition.addSeparator();

		jtbEdition.add(btnCompile);
		jtbEdition.add(btnEvaluate);

		jtbEdition.addSeparator();

		jtbEdition.add(btnGlobalOption);
		jtbEdition.add(btnHierarchy);
		
		jtbEdition.addSeparator();
		
		jtbEdition.add(btnSearchNode);
		jtbEdition.add(btnFilterNodes);
		jtbEdition.add(btnResizeCanvas);

		if (modelTools == null) {
			topPanel.add(jtbEdition);
		} else {
			modelHeader = new ModelHeader(this, netWindow, resource);
			topPanel.add(modelHeader);
		}

		// put buttons, labels and textfields in toolbar 
		// and add them into the topPanel
		jtbState.add(lblName);
		jtbState.add(txtName);

		jtbState.addSeparator();
		jtbState.addSeparator();

		lblValues = new JLabel(resource.getString("valuesLabel") + " ");
		lblValues.setLabelFor(numbers.getValues());
		if (modelTools == null) { // the new window has it in the node's panel (#4851)
			jtbState.add(lblValues);
			jtbState.add(numbers.getValues());
			jtbState.add(gapAfterValues);
		}
		if (modelTools != null) {
			jtbState.add(numbers.getValues()); // only to be measured: the row must not grow when a press brings the choice
		}
		jtbState.getPreferredSize(); // with the choice in it
		if (modelTools != null) {
			jtbState.remove(numbers.getValues());
		}
		setNodeOfNumbers(null); // no node is shown yet

		jtbState.add(btnAddState);
		jtbState.add(btnRemoveState);

		jtbState.addSeparator();
		jtbState.addSeparator();

		jtbState.add(lblDescription);
		jtbState.add(txtDescription);

		topPanel.add(jtbState);
		// The new window's panel does all of this (#4851). The row stays in the window, unseen, for the code that reads its
		// fields; showCanvas shows it for a canvas whose nodes the panel has no fields for
		jtbState.setVisible(modelTools == null);
		if (modelTools != null) {
			topPanel.setLayout(new BorderLayout()); // a grid keeps a place for the unseen row
			topPanel.add(modelHeader, BorderLayout.CENTER);
			topPanel.add(jtbState, BorderLayout.SOUTH);
		}

		// setar o preferred size do jspTable para ser usado pelo SplitPanel
		table.getTopComponent().setPreferredSize(new Dimension(150, 50));

		// adicionar tela da tabela(JScrollPane) da tabela de estados para o
		// painel do centro
		centerPanel.setTopComponent(table.getTopComponent());

		// setar o tamanho do divisor entre o jspGraph(vem do NetWindow) e
		// jspTable
		centerPanel.setDividerSize(7);

		// setar os tamanho de cada jsp(tabela e graph) para os seus
		// PreferredSizes
		centerPanel.resetToPreferredSizes();

		if (netWindow.getGraphPane() != null && WindowStyle.current() == WindowStyle.NEW) {
			statusLine = new NetworkStatusLine(netWindow.getGraphPane(), resource);
			bottomPanel.setLayout(new BorderLayout());
			bottomPanel.add(statusLine);
		} else if (netWindow.getGraphPane() != null) {
			// status on the left, zoom level on the right (#59)
			ZoomIndicator.addToStatusBar(bottomPanel, status, netWindow.getGraphPane(), resource);
			JPanel left = new JPanel();
			left.setLayout(new BoxLayout(left, BoxLayout.LINE_AXIS));
			status.setMinimumSize(new Dimension(0, status.getPreferredSize().height)); // the text is cut before the offer
			left.add(status);
			left.add(statusOffer);
			statusOffer.setVisible(false);
			statusOffer.addActionListener(e -> offered.run());
			bottomPanel.add(left, BorderLayout.CENTER);
		} else {
			bottomPanel.add(status);
		}

		// adiciona containers para o contentPane
		this.add(topPanel, BorderLayout.NORTH);
		this.add(centerPanel, BorderLayout.CENTER);
		this.add(bottomPanel, BorderLayout.SOUTH);
		setVisible(true);

	}

	/** Puts the cursor in the name of the node that was just placed: in the node's panel, or without one in the row (#4851). */
	public void startNaming() {
		if (modelColumns != null) {
			modelColumns.lookNow(); // the selection, as it is now
		}
		if (modelColumns != null && panelNamesSelection) {
			modelColumns.startNaming();
		} else {
			txtName.requestFocusInWindow();
			txtName.selectAll();
		}
	}

	/**
	 * Set tooltips for buttons
	 */
	private void setTooltips() {
		btnEvaluate.setToolTipText(resource.getString("evaluateToolTip"));
		btnCompile.setToolTipText(resource.getString("compileToolTip"));
		btnAddState.setToolTipText(resource.getString("moreToolTip"));
		btnRemoveState.setToolTipText(resource.getString("lessToolTip"));
		btnPrintNet.setToolTipText(resource.getString("printNetToolTip"));
		btnPrintTable.setToolTipText(resource.getString("printTableToolTip"));
		btnPreviewNet.setToolTipText(resource.getString("previewNetToolTip"));
		btnPreviewTable.setToolTipText(resource
				.getString("previewTableToolTip"));
		btnSaveNetImage.setToolTipText(resource
				.getString("saveNetImageToolTip"));
		btnSaveTableImage.setToolTipText(resource
				.getString("saveTableImageToolTip"));
		btnGlobalOption.setToolTipText(resource.getString("globalOptionTitle"));
		btnHierarchy.setToolTipText(resource.getString("hierarchyToolTip"));

		btnSearchNode.setToolTipText(resource.getString("searchNodeToolTip"));
		btnResizeCanvas.setToolTipText(resource.getString("resizeCanvasToolTip"));
		btnFilterNodes.setToolTipText(resource.getString("filterNodeToolTip"));
	}

	/**
	 * Add listeners for all the elements.
	 */
	private void addListeners() {
		// ao clicar no botao btnGlobalOption, mostra-se o menu para escolha das
		// opcoes
		btnGlobalOption.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				checkIfFilterIsOn();
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (go == null) {
					go = new GlobalOptionsDialog(controller);
				}
				go.setVisible(true);
				netWindow.getGraphPane().update();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}
		});

		// ao clicar no botao btnHierarchy, chama-se a tela para definicao de
		// hierarquia
		btnHierarchy.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				checkIfFilterIsOn();
				netWindow.changeToHierarchy();
			}
		});

		// Compile the network when this button is pressed
		btnCompile.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				if (netWindow.isCompiling()) {
					return; // one compilation at a time (issue #121)
				}
				checkIfFilterIsOn();
				netWindow.applyTypedText(); // a shortcut doesn't leave the field
				if (numbers.showsUnfinished()) {
					return; // a field has text that isn't a number yet (issue #2804)
				}
				new CompilationThread(controller, netWindow);

			}
		});

		// Call the evaluate method in the controller
		btnEvaluate.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				checkIfFilterIsOn();
				controller.evaluateNetwork();
			}
		});

		// listener responsible for updating the node's name.
		txtName.addKeyListener(new KeyAdapter() {
			public void keyPressed(KeyEvent e) {
				checkIfFilterIsOn();
				// get selected object
				Object selected = netWindow.getGraphPane().getSelected();

				// if the selected object is a node.
				if (selected instanceof Node) {
					final Node nodeAux = (Node) selected;

					// Event is the key ENTER.
					if ((e.getKeyCode() == KeyEvent.VK_ENTER)
							&& (txtName.getText().length() > 0)) {
						applyName(nodeAux, true);
					}

				}
			}
		});

		// listener responsavel pela atualizacao do texo da descricao do no
		txtDescription.addKeyListener(new KeyAdapter() {
			public void keyPressed(KeyEvent e) {
				checkIfFilterIsOn();
				Object selected = netWindow.getGraphPane().getSelected();
				if (selected instanceof Node) {
					final Node nodeAux = (Node) selected;
					if ((e.getKeyCode() == KeyEvent.VK_ENTER)
							&& (txtDescription.getText().length() > 0)) {
						applyDescription(nodeAux, true);
					}
				}
			}
		});
		// what was typed and not confirmed goes to the node it was typed for (#5054)
		FocusAdapter leaving = new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) {
					commitRow();
				}
			}
		};
		txtName.addFocusListener(leaving);
		txtDescription.addFocusListener(leaving);
		onTyping(txtName, () -> nameTyped = true);
		onTyping(txtDescription, () -> descriptionTyped = true);

		// ao clicar no botao btnRemoveState, chama-se o metodo removerEstado do
		// controller
		// para que esse remova um estado do no
		btnRemoveState.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				checkIfFilterIsOn();
				if (netWindow.getGraphPane().getSelected() instanceof Node) {
					final Node node = (Node) netWindow.getGraphPane().getSelected();
					// one "Remove State" undo step, tables included (issue #12)
					netWindow.getGraphPane().recordingNodeEdit(node, "removeStateEdit", new Runnable() {
						public void run() {
							controller.removeState(node);
						}
					});
				}
			}
		});

		// ao clicar no botao btnRemoveState, chama-se o metodo inserirEstado do
		// controller
		// para que esse insira um novo estado no no
		btnAddState.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				checkIfFilterIsOn();
				if (netWindow.getGraphPane().getSelected() instanceof Node) {
					final Node node = (Node) netWindow.getGraphPane().getSelected();
					// one "Add State" undo step, tables included (issue #12)
					netWindow.getGraphPane().recordingNodeEdit(node, "addStateEdit", new Runnable() {
						public void run() {
							controller.insertState(node);
						}
					});
				}
			}
		});

		// action para imprimir a rede
		btnPrintNet.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				controller.printNet(netWindow.getGraphPane(),
						controller.calculateNetRectangle());
			}
		});

		// action para imprimir a tabela
		btnPrintTable.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				controller.printTable();
			}
		});

		// action para visualizar a tabela
		btnPreviewTable.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				controller.previewPrintTable();
			}
		});

		// action para visualizar a rede.
		btnPreviewNet.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				controller.previewPrintNet(netWindow.getGraphPane(),
						controller.calculateNetRectangle());
			}
		});

		btnSaveNetImage.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				controller.saveNetImage();
			}
		});

		btnSaveTableImage.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				controller.saveTableImage();
			}
		});
		
		btnSearchNode.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent event) {
				checkIfFilterIsOn();
				try {
					netWindow.getGraphPane().new SearchNodeKeyManager()
							.showSearchPopup();
				} catch (Exception e) {
					handleCommonException(e);
				}
			}
		});
		
		btnFilterNodes.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent event) {
				try {
					if (btnFilterNodes.isSelected() && Boolean.FALSE.equals(netWindow.getGraphPane().isFilterNodeFunctionality())) {
						netWindow.getGraphPane().new SearchNodeKeyManager()
							.showFilterNodePopup();
					} else {
						if (netWindow.getGraphPane().getSearchPopup() != null) {
							netWindow.getGraphPane().getSearchPopup().dispose();
						}
					}
				} catch (Exception e) {
					handleCommonException(e);
				}
			}
		});
		
		btnResizeCanvas.addActionListener(event -> {
			try {
				JPanel resizePanel = new JPanel();
				resizePanel.setLayout(new GridLayout(0, 2));

				// in network (model) units, whatever the zoom (#59)
				Dimension preferredSize = PNEditionPane.this.netWindow
						.getGraphPane().getModelPreferredSize();

				resizePanel.add(new JLabel("X: "));
				JTextField xField = new JTextField(
						String.valueOf(preferredSize.width));
				resizePanel.add(xField);
				resizePanel.add(new JLabel("Y: "));
				JTextField yField = new JTextField(
						String.valueOf(preferredSize.height));
				resizePanel.add(yField);

				// show the dialog
				int option = JOptionPane.showConfirmDialog(null,
						resizePanel, getBtnResizeCanvas().getToolTipText(),
						JOptionPane.OK_CANCEL_OPTION);
				if (option != JOptionPane.OK_OPTION) {
					Debug.println(getClass(),
							"Canceling request to resize canvas");
					return;
				}

				// extract the information
				boolean changed = false;
				int width = Integer.parseInt(xField.getText());
				// never decrease
				if (width < preferredSize.width) {
					Debug.println(getClass(),
							"Width will not be decreased from current value: "
									+ preferredSize.width);
					width = preferredSize.width;
				} else if (width > preferredSize.width) {
					changed = true;
				}
				int height = Integer.parseInt(yField.getText());
				// never decrease
				if (height < preferredSize.height) {
					Debug.println(getClass(),
							"Height will not be decreased from current value: "
									+ preferredSize.height);
					height = preferredSize.height;
				} else if (height > preferredSize.height) {
					changed = true;
				}

				if (changed) {
					// Update client's preferred size
					// because the area has changed
					PNEditionPane.this.netWindow.getGraphPane()
							.setModelPreferredSize(new Dimension(width, height));
					// Acknowledge the scroll pane
					PNEditionPane.this.netWindow.getGraphPane().revalidate();
					PNEditionPane.this.netWindow.getGraphPane().repaint();
					Debug.println(getClass(),
							"Changed canvas size to "
									+ PNEditionPane.this.netWindow
											.getGraphPane().getPreferredSize());
				} else {
					Debug.println(getClass(),
							"Canvas size will not be changed: "
									+ PNEditionPane.this.netWindow
											.getGraphPane().getPreferredSize());
				}

			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
				// print the exception to string
				ByteArrayOutputStream stream = new ByteArrayOutputStream();
				PrintStream ps = new PrintStream(stream);
				e.printStackTrace(ps);
				JOptionPane.showMessageDialog(PNEditionPane.this,
						stream.toString(), resource.getString("warningFound"),
						JOptionPane.WARNING_MESSAGE);

			}
		});
		
	}

	/**
	 * Retorna a tabela de probabilidades.
	 * 
	 * @return retorna a table (<code>IGUIPotentialTable</code>)
	 * @see IGUIPotentialTable
	 */
	public IGUIPotentialTable getTable() {
		return table;
	}

	/**
	 * Retorna o text field da descricao do no.
	 * 
	 * @return retorna a txtDescricao (<code>JTextField</code>)
	 * @see JTextField
	 */
	public JTextField getTxtDescription() {
		return this.txtDescription;
	}

	public JTextField getTxtName() {
		return this.txtName;
	}

	public void setDistributionPane(JPanel distributionPane) {
		// the center panel was forced to be a scroll pane since the edition
		// pane may be larger than monitor...
		JScrollPane scrollPane = new JScrollPane(distributionPane);
		putTable(scrollPane);

		this.fitCPFDividerLocationToComponent(distributionPane);
	}

	/**
	 * Resizes (sets the divider location) of the split pane containing the
	 * current Conditional Probability Function panel
	 * 
	 * @param distributionPane
	 *            : panel to fit
	 */
	protected void fitCPFDividerLocationToComponent(JComponent distributionPane) {
		// ajusting divider's location
		// int location = table.getPreferredSize().height +
		// centerPanel.getDividerSize() + 2 + btnCPS.getPreferredSize().height;
		int origLocation = centerPanel.getDividerLocation();
		int location = 60;
		if (distributionPane != null) {
			location += distributionPane.getPreferredSize().height
					+ centerPanel.getDividerSize();
		}
		if (distributionPane instanceof JTable) {
			if (((JTable) distributionPane).getTableHeader() != null) {
				location += ((JTable) distributionPane).getTableHeader()
						.getPreferredSize().height;
			}
			JScrollPane jspTable = getTable().getTopComponent();
			if (jspTable.getVisibleRect().width < distributionPane
					.getPreferredSize().width) {
				jspTable.createHorizontalScrollBar();
				location += jspTable.getHorizontalScrollBar().getHeight() - 10;
			}
			JLabel line = calculatedLine(getTableOwner());
			if (line != null) { // it stands above the table
				location += line.getPreferredSize().height;
			}
			location += tableHeader == null ? 0 : tableHeader.getPreferredSize().height;
		}
		// ignore configuration if height is not set
		// (some GUI initializes height with zero until updated)
		if (netWindow.getHeight() > 0) {
			//max height so the BN will not disappear
			if (location >= (netWindow.getHeight() / 3)) {
				location = (netWindow.getHeight() / 3);
			}
		}
		// do not make it smaller than it was, unless that hides the canvas below it
		// (issue #100: a divider stuck at the bottom must not be kept on every click)
		Component canvas = centerPanel.getBottomComponent();
		boolean canvasHidden = canvas != null && centerPanel.getHeight() > 0
				&& canvas.getHeight() <= 0;
		if (origLocation > location && !canvasHidden) {
			location = origLocation;
		}
		centerPanel.setDividerLocation(location);
		centerPanel.setLastDividerLocation(location);
	}

	/** A table that is built again, after <i>Fill</i> or <i>Undo</i>, opens on the page that was there (#2987). */
	private void keepPage(IGUIPotentialTable built, Node owner) {
		if (WindowStyle.current() != WindowStyle.NEW || built == table || owner != getTableOwner()
				|| !(built instanceof PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl)
				|| !(table instanceof PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl)) {
			return;
		}
		int cell = ((PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) table).getCurrentPageCell();
		PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl pages
				= (PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) built;
		if (cell > 0 && cell < pages.getPotentialTable().tableSize()) {
			pages.setCurrentPageCell(cell);
		}
	}

	/**
	 * Change the shown table to the given one. {@link #setTableOwner(Node)}
	 * must be called before this method...
	 * 
	 * @param table
	 *            The new table to show.
	 * @param tableOwner
	 *            : the node owning table
	 */
	public void setTable(final IGUIPotentialTable table, Node tableOwner) {


		keepPage(table, tableOwner);
		this.table = table;

		// the below line is for backward compatibility
		this.setTableOwner(tableOwner);

		showWhatIsCalculated(tableOwner);
		// cell and state-name edits in this table can be undone (issue #12, slice 5)
		if (netWindow.getGraphPane() != null && table != null && table.getTable() != null) {
			netWindow.getGraphPane().recordTableEdits(table.getTable().getModel(), tableOwner);
			if (WindowStyle.current() == WindowStyle.NEW
					&& table instanceof PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) {
				// each page is a model of its own
				((PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) table).setWhenBuilt(
						page -> netWindow.getGraphPane().recordTableEdits(page.getModel(), tableOwner));
			}
		}

		// the below code was moved into
		// unbbayes.cps.gui.extension.CPSPanelBuilder
		// young2010
		// JButton btnCPS = new JButton(this.resource.getString("editCPS"));
		// btnCPS.addActionListener(new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// new CPSController(controller, getTableOwner());
		// setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		// }
		//
		// });
		// JPanel tPanel = new JPanel();
		// tPanel.setLayout(new BoxLayout(tPanel, BoxLayout.Y_AXIS));
		// btnCPS.setAlignmentX(Component.LEFT_ALIGNMENT);
		// tPanel.add ( btnCPS ) ;
		
		
		if (isUseFloatingColumn()
				&& (table.getTable().getColumnModel() instanceof GroupableTableColumnModel)
				// a table in pages has no first column that stays, whatever the option that was kept for the others says
				&& !(WindowStyle.current() == WindowStyle.NEW
						&& table instanceof PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl)) {
			// this table uses some classes declared in unbbayes.gui.table package, so we can do some special treatments here

			//this will be the RowHeader of the scroll view
			//it is made so the States name won't be scrolled
			final TableModel frozenModel = new DefaultTableModel(table.getTable().getRowCount(), 1);
			
			
			//populate the frozen model
			for (int i = 0; i < table.getTable().getRowCount(); i++) {
				String value = (String) table.getTable().getValueAt(i, 0);
				frozenModel.setValueAt(value, i, 0);
			}
			frozenModel.addTableModelListener(new TableModelListener(){
				public void tableChanged(TableModelEvent e) {
					Object typed = frozenModel.getValueAt(e.getLastRow(), e.getColumn());
					if (typed != null && typed.equals(table.getTable().getValueAt(e.getFirstRow(), e.getColumn()))) {
						return; // the table has it already
					}
					table.getTable().setValueAt(typed, e.getFirstRow(), e.getColumn());
					Object kept = table.getTable().getValueAt(e.getFirstRow(), e.getColumn());
					if (kept != null && !kept.equals(typed)) { // a name that was refused, such as one that is taken
						frozenModel.setValueAt(kept, e.getFirstRow(), e.getColumn());
					}
				}
			});
			JTable frozenTable = new JTable(frozenModel);
		    
		    //This bit of code get the name of the parent nodes recursively and builds the header table with it
		    GroupableTableColumnModel cm = (GroupableTableColumnModel)table.getTable().getColumnModel();
	        TableColumn tableColumn = (TableColumn) cm.getColumns().nextElement();
	       
	        List<Object> headerValues  = new ArrayList<Object>();
	        // este eh o nome do primeiro pai
	        Iterator iterator = cm.getColumnGroups(tableColumn);
	        while (iterator != null && iterator.hasNext()) {
	        	ColumnGroup group = (ColumnGroup) iterator.next();
	        	// este eh o nome do ultimo pai, penultimo pai, antepenultimo pai, e assim por diante.
	        	headerValues.add(group.getHeaderValue());
	        }
	        headerValues.add(tableColumn.getHeaderValue());
	        
	        TableModel header;
	        if(tableOwner.getParents().size() == 0){ 
	        	header = new DefaultTableModel(tableOwner.getParents().size(), 1);
	        	((DefaultTableModel) header).addRow(new Object[] {});
	        } else {
	        	header = new DefaultTableModel(headerValues.size(), 1);
	        }
	        int i=0;
	        for (Object headerValue : headerValues) {
	        	header.setValueAt(headerValue, i, 0);
	        	i++;
	        }
	         
	        
	        //format cornerTable
	        JTable cornerTable = new JTable(header);
			cornerTable.getColumnModel().getColumn(0).setCellRenderer(new GroupableTableCellRenderer());
			cornerTable.setRowHeight((int) table.getTable().prepareRenderer(table.getTable().getCellRenderer(0,0), 0, 0).getPreferredSize().getHeight());
			cornerTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		    cornerTable.setEnabled(false);
		    
		    //format the frozen table
		    frozenTable.addMouseMotionListener(new ColumnResizedListener(frozenTable));
		    cornerTable.addMouseMotionListener(new HeaderResizedListener(cornerTable, frozenTable));
		    	
		    
		    frozenTable.getColumnModel().getColumn(0).setCellRenderer(new GroupableTableCellRenderer(Color.BLACK, Color.YELLOW));
		    frozenTable.getColumnModel().getColumn(0).setCellEditor(new ReplaceTextCellEditor());
		    frozenTable.setSurrendersFocusOnKeystroke(true);
		    frozenTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		    frozenTable.setRowHeight(table.getTable().getRowHeight()); // each name stays beside its numbers
		    frozenTable.setEnabled(CptTableModel.statesRefusal(tableOwner) == null);
		    frozenTable.setToolTipText(CptTableModel.statesRefusal(tableOwner));
		    if (WindowStyle.current() == WindowStyle.NEW) {
		    	int width = keptColumnWidth(frozenTable, headerValues, cornerTable);
		    	TableColumn names = frozenTable.getColumnModel().getColumn(0);
		    	names.setPreferredWidth(width);
		    	names.setWidth(width); // it is read below, before the first layout
		    	cornerTable.getColumnModel().getColumn(0).setPreferredWidth(width);
		    	// each name of a node stands beside its own row of the heading
		    	cornerTable.setRowHeight(Math.max(1, table.getTable().getTableHeader().getPreferredSize().height / header.getRowCount()));
		    	TableKeys.namesBeside(table.getTable(), frozenTable); // its own first column has no width
		    } else if (NumericNodes.isNumber(tableOwner)) {
		    	fitFirstColumn(frozenTable);
		    	TableColumn names = frozenTable.getColumnModel().getColumn(0);
		    	names.setWidth(names.getPreferredWidth()); // it is read below, before the first layout
		    	cornerTable.getColumnModel().getColumn(0).setPreferredWidth(names.getPreferredWidth());
		    } else if (tableOwner.getParents().stream().anyMatch(NumericNodes::isNumber)) { // the other headings aren't cut either
		    	TableColumn names = frozenTable.getColumnModel().getColumn(0);
		    	fitNodeNames(names, headerValues, cornerTable);
		    	names.setWidth(names.getPreferredWidth()); // it is read below, before the first layout
		    	cornerTable.getColumnModel().getColumn(0).setPreferredWidth(names.getPreferredWidth());
		    }
	
//	    	cornerTable.getColumnModel().getColumn(0).setPreferredWidth(10);
//	    	cornerTable.getColumnModel().getColumn(0).setPreferredWidth(10);
		    
	
		    //remove the frozen columns from the original table
		    table.getTable().getColumnModel().getColumn(0).setMinWidth(0);
		    table.getTable().getColumnModel().getColumn(0).setPreferredWidth(0);
		    table.getTable().getColumnModel().getColumn(0).setResizable(false);
		    
		    //refill with the Listener
		    
		    //set frozen table as row header view
		    JViewport frozenViewport = new JViewport();
		    frozenViewport.setView(frozenTable);
		    frozenViewport.setPreferredSize(frozenTable.getPreferredSize());
		    
		    JScrollPane jspTable = table.getTopComponent();
		    jspTable.setViewportView(table.getTable());
		    jspTable.setRowHeaderView(frozenViewport);
		    jspTable.setCorner(ScrollPaneConstants.UPPER_LEFT_CORNER, cornerTable);
		    jspTable.getRowHeader().setPreferredSize(new Dimension(frozenTable.getColumnModel().getColumn(0).getWidth(), (int) (table.getTable().getRowHeight() * table.getTable().getRowCount())));
		    jspTable.setAlignmentX(Component.LEFT_ALIGNMENT);
		    jspTable.validate();
		    jspTable.updateUI();
		    jspTable.repaint();
		} else { // we must display the table "as is"
			
			// force the frozen table and the corner table to "dissapear", or else the ones form previously selected node will be shown
//			JScrollPane jspTable = table.getTopComponent();
//			jspTable.setRowHeaderView(null);
//			jspTable.setCorner(ScrollPaneConstants.UPPER_LEFT_CORNER, null);
//			jspTable.getRowHeader().setPreferredSize(new Dimension(0, 0));
//			
//			// simply display the table "as is"
//			jspTable.setViewportView(table.getTable());
//			jspTable.setAlignmentX(Component.LEFT_ALIGNMENT);
			if (NumericNodes.isNumber(tableOwner)) {
				fitFirstColumn(table.getTable());
			} else if (tableOwner.getParents().stream().anyMatch(NumericNodes::isNumber)) {
				TableColumn names = table.getTable().getColumnModel().getColumn(0);
				fitNodeNames(names, Collections.singletonList(names.getHeaderValue()), table.getTable().getTableHeader());
			}
		}
		
		if (tableOwner.getParents().stream().anyMatch(NumericNodes::isNumber)) {
			fitHeadings(table.getTable());
		}
		
		cpfPane = this.buildCPFPaneFromPlugin(tableOwner);

		// the line below was moved into buildCPFPaneFromPlugin
		// cpfPane.add(jspTable);

		// this.centerPanel.setTopComponent(jspTable);
		int divider = centerPanel.getDividerLocation(); // another component moves it
		putTable(cpfPane);

		// ajusting divider's locationint location =
		// table.getPreferredSize().height + centerPanel.getDividerSize() + 30;
		if (numbers.isEditable(tableOwner)) {
			centerPanel.setDividerLocation(divider);
			makeRoom();
		} else {
			this.fitCPFDividerLocationToComponent(table.getTable());
		}
	}

	/**
	 * Moves the divider down until all fields of the node are in view, but leaves at least half of the window to the network. It
	 * never moves it up, so the network doesn't jump when somebody clicks from node to node.
	 */
	void makeRoom() {
		if (cpfPane != null && numbers.isEditable(tableOwner)) {
			int height = Math.max(centerPanel.getDividerLocation(), Math.min(cpfPane.getPreferredSize().height, netWindow.getHeight() / 2));
			makingRoom = true;
			try {
				centerPanel.setDividerLocation(height);
			} finally {
				makingRoom = false;
			}
			centerPanel.setLastDividerLocation(height);
			heightAtDivider = 0;
		}
	}

	/**
	 * Makes room, but only if the fields of the node are taller than when somebody last moved the divider (#4086). So who made
	 * them small to see the network keeps that while typing, also when a sentence goes away and comes back.
	 */
	void makeRoomIfTaller() {
		if (cpfPane != null && cpfPane.getPreferredSize().height > heightAtDivider) {
			makeRoom();
		}
	}

	/**
	 * Builds a JTabbedPane containing panels to edit conditional probability
	 * functions, from plugins.
	 * 
	 * @param tableOwner
	 *            : owner of the table
	 * @return A JTabbedPane containing all loaded plugins
	 */
	protected JComponent buildCPFPaneFromPlugin(Node tableOwner) {
		final JTabbedPane ret = new JTabbedPane(JTabbedPane.TOP,
				JTabbedPane.SCROLL_TAB_LAYOUT);
		
		// fill content and listeners of CPF tabbed pane
		this.resetCPFTabbedPane(ret, tableOwner);
		this.resetCPTTabbedPaneChangeListeners(ret, tableOwner);
		
		return ret;
	}
	
	
	/**
	 * Simply reset the content of tabbed pane and fill it with new content.
	 * This can be used to reset content of tabbed pane created at {@link #buildCPFPaneFromPlugin(Node)}
	 * @param tabs : tabbed pane to be filled
	 * @param node : owner of the CPT which will be edited by "tabs"
	 */
	protected void resetCPFTabbedPane(JTabbedPane tabs, Node node) {
		// there is nothing to do if no tab or table owner is set
		if (node == null || tabs == null) {
			return;
		}
		
		// delete listeners before calling removeAll(), because removeAll will trigger a change event
		for (ChangeListener cl : tabs.getChangeListeners()) {
			tabs.removeChangeListener(cl);
		}
		
		// delete everything, so that we can fill them again
		tabs.removeAll();
		
		// just convert to final variables, so that we can reference them inside the listeners
		final JTabbedPane ret = tabs;
		final Node tableOwner = node;

		if (numbers.isEditable(node) && !NumericNodes.isNumber(node)) {
			ret.addTab(resource.getString("CPFTableTitle"), iconController.getTableIcon(), numbers.buildPanel(),
					resource.getString("limitsTabToolTip"));
		} else if (numbers.isEditable(node)) { // a number has a distribution where the others have a table (issue #2804)
			ret.addTab(resource.getString("distributionTab"), null, numbers.buildPanel(), resource.getString("distributionTabToolTip"));
			ret.addTab(resource.getString("accuracyTab"), null, numbers.buildAccuracy(), resource.getString("accuracyTabToolTip"));
			if (numbers.isAccuracyOpen(node)) {
				ret.setSelectedIndex(ACCURACY_TAB); // nobody listens yet
			}
		} else {
			// initializing pane with the basic discrete node's JTable
			ret.addTab(this.resource.getString("CPFTableTitle"),
					iconController.getTableIcon(), 
					this.getCPTPane(),
					this.resource.getString("CPFTableToolTip"));
		}

		// getting singleton instance of plugin manager
		CoreCPFPluginManager cpfManager = CoreCPFPluginManager.newInstance();
		try {
			cpfManager.loadPlugin();
		} catch (IOException e) {
			Debug.println(this.getClass(), "Could not load plugin for CPF pane");
		} catch (Exception e) {
			Debug.println(this.getClass(), "Failed when loading plugin for CPF pane", e);
		}

		// obtain the plug-ins of CPTs
		List<INodeClassDataTransferObject> tablePlugins = new ArrayList<INodeClassDataTransferObject>(
				cpfManager
						.getPluginInformation(tableOwner.getClass().getName()));
		
		// make sure their ordering is kept constant by sorting them by name.
		Collections.sort(tablePlugins, new Comparator<INodeClassDataTransferObject>() {
			@Override
			public int compare(INodeClassDataTransferObject o1,
					INodeClassDataTransferObject o2) {
				return o1.getName().compareTo(o2.getName());
			}
		});

		// adding plugin tabs
		for (INodeClassDataTransferObject dto : tablePlugins) {

			// extract panel builder
			IProbabilityFunctionPanelBuilder builder = dto
					.getProbabilityFunctionPanelBuilder();
			if (builder == null) {
				// if no builder is set, there is something wrong... But we just
				// ignore wrong plugins
				Debug.println(this.getClass(),
						"A DTO with no panel builder was found for "
								+ tableOwner.toString());
				continue;
			}

			// initialize panel builder
			builder.setProbabilityFunctionOwner(tableOwner);
			try {
				builder.setNetwork(controller.getGraph());
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to set network of panel builder", e);
			}

			// add panel as tab
			try {
				ret.addTab(dto.getName(), dto.getIcon(), new JScrollPane(
						builder.buildProbabilityFunctionEditionPanel()), dto
						.getDescription());
			} catch (Exception e) {
				Debug.println(this.getClass(),
						"A panel builder is not building panel for "
								+ tableOwner.toString(), e);
				continue;
			}
		}
	}
	
	/**
	 * This is called by {@link #buildCPFPaneFromPlugin(Node)} in order to fill the listeners of the tabbed pane.
	 * @param ret : tabbed pane whose listeners will be initialized
	 * @param tableOwner
	 */
	protected void resetCPTTabbedPaneChangeListeners(final JTabbedPane ret, final Node tableOwner) {
		ret.addChangeListener(new ChangeListener() {
			public void stateChanged(ChangeEvent e) {
				try {
					if (e.getSource().equals(ret)) {
						// get what tab is selected
						int selectedIndex = ret.getSelectedIndex();
						if (selectedIndex >= 0) {
							numbers.setAccuracyOpen(tableOwner, selectedIndex == ACCURACY_TAB && numbers.isEditableNumber(tableOwner));
//							// rebuild tab
//							resetCPFTabbedPane(ret, tableOwner);
//							// select the tab which was selected prior to rebuild
//							ret.setSelectedIndex(selectedIndex);
//							// rebuild listeners of tab
//							resetCPTTabbedPaneChangeListeners(ret, tableOwner);
							
							// purge listener and components in old tabs
							for (ChangeListener changeListener : ret.getChangeListeners()) {
								// remove listeners first, because removeAll may trigger change listener
								ret.removeChangeListener(changeListener);
							}
							ret.removeAll();
//							ret.updateUI();
//							ret.repaint();
							
							// rebuild tabs. This should update content of getCpfPane()
							controller.createTable(tableOwner);
							
							// extract the new tabs 
							if (getCpfPane() instanceof JTabbedPane) {
								JTabbedPane tabs = (JTabbedPane) getCpfPane();
								// backup change listeners of tab that was rebuild, so that we can disble them temporary
								ChangeListener[] listeners = tabs.getChangeListeners();
								// temporary disable all listeners
								for (ChangeListener changeListener : listeners) {
									tabs.removeChangeListener(changeListener);
								}
								// change selected tab to the one which was selected before rebuild
								tabs.setSelectedIndex(selectedIndex);
								
								// restore listeners
								for (ChangeListener changeListener : listeners) {
									tabs.addChangeListener(changeListener);
								}
							}
							
						}
					}
					// change divider position
//					fitCPFDividerLocationToComponent((JComponent) ((JTabbedPane) centerPanel
//							.getTopComponent()).getSelectedComponent());
				} catch (Exception exc) {
					Debug.println(getClass(), "Could not reset CPT", exc);
				}
			}
		});}

	/** where the steps of a number are, beside its distribution (issue #2804) */
	private static final int ACCURACY_TAB = 1;

	private int selectedFunction = 0;
	/** what stands above the table of a node below a number, or null (issue #2804) */
	private JComponent tableHeader;

	/** Scrolls the table that is shown to a column, and selects it. @param index its number in the node's table, from 0 */
	void showColumn(int index) {
		IGUIPotentialTable shown = getTable();
		if (shown == null || shown.getTable() == null) {
			return;
		}
		int column = index + 1; // the names of the states come first
		if (shown instanceof PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) {
			PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl pages
					= (PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) shown;
			int states = getTableOwner().getStatesSize();
			int page = index * states / pages.getPageSize() * pages.getPageSize();
			if (page != pages.getCurrentPageCell()) {
				pages.setCurrentPageCell(page);
			}
			column = (index * states - pages.getCurrentPageCell()) / states + 1; // the last page is a whole one
		}
		JTable cells = shown.getTable();
		int seen = cells.convertColumnIndexToView(column);
		if (seen < 0 || seen >= cells.getColumnCount() || cells.getRowCount() == 0) {
			return;
		}
		cells.changeSelection(0, seen, false, false); // it scrolls there too
		if (seen == 1 && shown instanceof PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) {
			// the names are a column of a page: a table that was just built would scroll them away
			cells.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
		}
		cells.requestFocusInWindow();
	}

	public JPanel getCPTPane() {
		final JPanel pane = new JPanel(new BorderLayout());
		// Only add the combo box with table functions for nodes with
		// probabilistic tables
		if (getTableOwner() instanceof IRandomVariable) {
			if (((IRandomVariable) getTableOwner()).getProbabilityFunction() instanceof ProbabilisticTable
					&& modelTools == null) { // the window of Core 5.0 has these in its menu Fill (#2987)
				final ProbabilisticTable table = (ProbabilisticTable) ((IRandomVariable) getTableOwner())
						.getProbabilityFunction();

				// TODO Add an extension point to allow the implementation of
				// new functions as plugins
				// Add existing functions to combo box
				Set<ITableFunction> functions = new TreeSet<ITableFunction>();
				ITableFunction function = new NormalizeTableFunction();
				functions.add(function);
				function = new UniformTableFunction();
				functions.add(function);
				function = new FillUniformTableFunction();
				functions.add(function);

				// Create the combo box based on the list of functions
				final JComboBox cmbFunction = new JComboBox(functions.toArray());
				cmbFunction.setSelectedIndex(selectedFunction);

				JButton btnRun = new JButton(resource.getString("apply"));

				// Run function on selected table
				btnRun.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent e) {
						checkIfFilterIsOn();
						// Store selected function
						selectedFunction = cmbFunction.getSelectedIndex();
						final ITableFunction selected = (ITableFunction) cmbFunction.getSelectedItem();
						// Apply it as one undo step (#484); the table is redrawn afterwards
						PNEditionPane.this.netWindow.getGraphPane().recordingNodeEdit(getTableOwner(),
								"tableFunctionEdit", new Runnable() {
									public void run() {
										selected.applyFunction(table);
									}
								});
						// Update the change made to the table
						PNEditionPane.this.netWindow.getController()
								.createTable(getTableOwner());
					}
				});

				String refusal = CptTableModel.tableRefusal(getTableOwner());
				if (refusal != null) { // its numbers come from the distribution (#3483)
					cmbFunction.setEnabled(false);
					cmbFunction.setToolTipText(refusal);
					btnRun.setEnabled(false);
					btnRun.setToolTipText(refusal);
				}

				JPanel functionPane = new JPanel();

				functionPane.add(cmbFunction);
				functionPane.add(btnRun);

				pane.add(functionPane, BorderLayout.WEST);

			}
		}

		pane.add(getTable().getTopComponent(), BorderLayout.CENTER);
		JLabel line = calculatedLine(getTableOwner());
		if (line != null) {
			pane.add(line, BorderLayout.NORTH);
		}
		tableHeader = numbers.buildTableHeader(getTableOwner());
		if (tableHeader != null) {
			pane.add(tableHeader, BorderLayout.NORTH);
		}

		return pane;
	}

	/**
	 * Makes the column with the names of the states wide enough for the longest one. The steps of a number are only told apart by
	 * their ends, and those have many digits (issue #2804).
	 */
	private static void fitFirstColumn(JTable cells) {
		TableColumn names = cells.getColumnModel().getColumn(0);
		int width = names.getPreferredWidth();
		for (int row = 0; row < cells.getRowCount(); row++) {
			width = Math.max(width, cells.prepareRenderer(cells.getCellRenderer(row, 0), row, 0).getPreferredSize().width
					+ cells.getColumnModel().getColumnMargin());
		}
		names.setPreferredWidth(width);
	}

	/**
	 * @return how wide the column that stays in place has to be for the names of the states and of the nodes above (#2987). A
	 *         very long name is cut, so that the numbers keep their room
	 */
	private static int keptColumnWidth(JTable states, List<Object> nodeNames, JTable corner) {
		fitFirstColumn(states);
		FontMetrics font = corner.getFontMetrics(corner.getFont().deriveFont(Font.BOLD));
		int width = nodeNames.stream().mapToInt(name -> font.stringWidth(String.valueOf(name))).max().orElse(0) + UIScale.scale(20);
		return Math.min(UIScale.scale(320), Math.max(states.getColumnModel().getColumn(0).getPreferredWidth(), width));
	}

	/** Makes the first column wide enough for the names of the nodes above, but at most twice as wide as it was (issue #2804). */
	private static void fitNodeNames(TableColumn column, List<Object> names, JComponent shownIn) {
		FontMetrics font = shownIn.getFontMetrics(shownIn.getFont().deriveFont(Font.BOLD));
		int width = names.stream().mapToInt(name -> font.stringWidth(String.valueOf(name))).max().orElse(0) + UIScale.scale(20);
		column.setPreferredWidth(Math.max(column.getPreferredWidth(), Math.min(width, 2 * column.getPreferredWidth())));
	}

	/** Makes the columns wide enough for the ends of a number's step (issue #2804): the same width for all, so that they stay easy to compare. */
	private static void fitHeadings(JTable cells) {
		FontMetrics font = cells.getTableHeader().getFontMetrics(cells.getTableHeader().getFont());
		int width = 0;
		for (int i = 1; i < cells.getColumnCount(); i++) {
			width = Math.max(width, font.stringWidth(String.valueOf(cells.getColumnModel().getColumn(i).getHeaderValue())));
		}
		for (int i = 1; i < cells.getColumnCount(); i++) {
			TableColumn column = cells.getColumnModel().getColumn(i);
			column.setPreferredWidth(Math.max(column.getPreferredWidth(), width + UIScale.scale(20)));
		}
	}

	/**
	 * The line above a table that is calculated: that this version shows a number and can't change it, or, for a node with states,
	 * that its table comes from its distribution (issue #2804).
	 * 
	 * @return the line, or null if the table was filled in by hand
	 */
	private JLabel calculatedLine(Node node) {
		if (!NumericNodes.isCalculated(node)) {
			return null;
		}
		String text = NumericNodes.isNumber(node) ? resource.getString("numberIsReadOnly") : CptTableModel.tableRefusal(node);
		JLabel line = new JLabel(text);
		line.setName("calculatedLine");
		line.setToolTipText(text); // whole, also where a narrow window cuts the line
		line.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		return line;
	}

	/** Gives a node the name in the field, and says so if it can't be one. */
	private void applyName(final Node node, boolean confirmed) {
		nameTyped = false; // taken: otherwise an Undo would be applied again when the field is left
		final String name = txtName.getText();
		matcher = wordPattern.matcher(name);
		if (netWindow.getGraphPane().nameNewNode(node, name)) {
			txtName.setText(node.getName());
			txtDescription.setText(node.getDescription());
		} else if (matcher.matches()) {
			try {
				// one "Rename" undo step (issue #12)
				netWindow.getGraphPane().recordingNodeEdit(node, "renameEdit", new Runnable() {
					public void run() {
						if (controller != null) {
							controller.setNodeName(node, name);
						} else {
							node.setName(name);
						}
					}
				});
			} catch (IllegalArgumentException e) { // another node has this name; nothing was changed
				refuse(txtName, e.getMessage(), node.getName(), confirmed);
				return;
			}
		} else {
			refuse(txtName, resource.getString("nameError"), node.getName(), confirmed);
			return;
		}
		redraw(node, confirmed);
		numbers.nameChanged();
	}

	/** Gives a node the description in the field, and says so if it can't be one. */
	private void applyDescription(final Node node, boolean confirmed) {
		descriptionTyped = false; // as in applyName
		final String description = txtDescription.getText();
		matcher = descriptionPattern.matcher(description);
		if (!matcher.matches()) {
			refuse(txtDescription, resource.getString("descriptionError"), node.getDescription(), confirmed);
			return;
		}
		if (!description.equals(node.getDescription()) && isTakenAmongFolders(node, description)) {
			refuse(txtDescription, resource.getString("descriptionTaken"), node.getDescription(), confirmed);
			return;
		}
		// one "Edit Description" undo step (issue #12)
		netWindow.getGraphPane().recordingNodeEdit(node, "editDescriptionEdit", new Runnable() {
			public void run() {
				String oldDescription = node.getDescription();
				node.setDescription(description);
				// files link a node to its folder by the description (#4331)
				if (controller != null && controller.getGraph() instanceof SingleEntityNetwork) {
					((SingleEntityNetwork) controller.getGraph()).getNodeHierarchy().relabel(node, oldDescription);
				}
			}
		});
		redraw(node, confirmed);
	}

	/**
	 * @return whether the network has folders, and another node or a folder has this description already. The file links nodes to
	 *         folders by their descriptions, so it could not tell them apart, nor could Undo (#4331).
	 */
	private boolean isTakenAmongFolders(Node node, String description) {
		if (controller == null || !(controller.getGraph() instanceof SingleEntityNetwork)) {
			return false;
		}
		SingleEntityNetwork network = (SingleEntityNetwork) controller.getGraph();
		NodeHierarchy folders = network.getNodeHierarchy();
		if (folders.getRoot().getChildren().stream().allMatch(NodeHierarchy.Entry::isLeaf)) {
			return false; // no folders: nothing to lose
		}
		return folders.hasFolder(description) || network.getNodes().stream()
				.anyMatch(other -> other != node && description.equals(other.getDescription()));
	}

	/**
	 * Says why a text of the row can't be taken. After Enter it stays to be corrected; after the field was only left, the node's
	 * text is back. The message comes once the event of now has ended, as it may be a press on the canvas.
	 */
	private void refuse(JTextField field, String why, String kept, boolean confirmed) {
		if (confirmed) {
			field.selectAll();
		} else {
			field.setText(kept);
		}
		SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(netWindow, why, resource.getString("nameException"),
				JOptionPane.ERROR_MESSAGE));
	}

	/**
	 * Draws what was applied. After a field was only left, only that node is drawn again: {@link GraphPane#update()} builds
	 * the canvas anew, which would take the selection away from what was just clicked.
	 */
	private void redraw(Node node, boolean confirmed) {
		GraphPane canvas = netWindow.getGraphPane();
		if (confirmed) {
			// by young3
			canvas.updateSelectedNode();
			canvas.update();
		} else {
			canvas.redraw(node);
			if (modelColumns != null) {
				modelColumns.lookLater(); // the panel and the list still show the old texts
			}
		}
	}

	/** Says when the person changes a field: only a field with the keyboard is theirs to change. */
	private static void onTyping(final JTextField field, final Runnable typed) {
		field.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				changedUpdate(e);
			}

			public void removeUpdate(DocumentEvent e) {
				changedUpdate(e);
			}

			public void changedUpdate(DocumentEvent e) {
				if (field.isFocusOwner()) {
					typed.run();
				}
			}
		});
	}

	/**
	 * Call it before the row is filled for another node, and when a field is left: in the window of Core 5.0, what was typed
	 * and not confirmed goes to the node it was typed for (#5054). Today's window is as it was.
	 */
	void commitRow() {
		Node node = rowNode;
		if (node == null || controller == null || !(controller.getGraph() instanceof Network)
				|| !((Network) controller.getGraph()).getNodes().contains(node)) {
			return;
		}
		String name = txtName.getText();
		String description = txtDescription.getText();
		boolean renamed = nameTyped && name.length() > 0 && !name.equals(node.getName());
		boolean described = descriptionTyped && description.length() > 0 && !description.equals(node.getDescription());
		// taken as applied first: a message about a refused text takes the focus, which asks again
		nameTyped = false;
		descriptionTyped = false;
		if (described) {
			applyDescription(node, false);
		}
		if (renamed) {
			txtName.setText(name); // applying the description takes the node's texts
			applyName(node, false);
		}
	}

	/** Call it after the row was filled for a node. */
	void rowShows(Node node) {
		rowNode = modelTools == null ? null : node;
		nameTyped = false;
		descriptionTyped = false;
	}

	/** In the window of Core 5.0 the row names the one selected node, and takes no typing without one (#5054). */
	private void fillRow(Node one) {
		if (one != rowNode) {
			commitRow();
			txtName.setText(one == null ? "" : one.getName());
			txtDescription.setText(one == null ? "" : one.getDescription());
			rowShows(one);
		}
		txtName.setEnabled(one != null);
		txtDescription.setEnabled(one != null);
	}

	public Node getTableOwner() {
		return tableOwner;
	}

	/** Applies what was typed for the node before, and shows <i>Values</i> for this one. */
	private void setNodeOfNumbers(Node node) {
		numbers.setNode(node);
		lblValues.setVisible(numbers.getValues().isVisible());
		gapAfterValues.setVisible(numbers.getValues().isVisible());
	}

	/**
	 * Puts the table of a node where this window shows tables: above the canvas in today's window, under it in the window of
	 * Core 5.0, where it is seen only once it is opened (#2987).
	 */
	private void putTable(Component table) {
		if (tableDock == null) {
			centerPanel.setTopComponent(table);
			return;
		}
		tableDock.show(table, getTableOwner());
	}

	/**
	 * Opens the table of the node that is shown, under the canvas of Core 5.0.
	 *
	 * @return false in today's window, where the table is always there, and if no node's table is there to open
	 */
	boolean openTable() {
		return tableDock != null && tableDock.open();
	}

	/** @return the canvas with the table under it, or null in today's window */
	ModelTableDock getTableDock() {
		return tableDock;
	}

	/** @return the part of this pane that edits numbers */
	NumberEditing getNumbers() {
		return numbers;
	}

	/**
	 * Switches off what can't be done with a node whose table is calculated from a distribution, with the reason as tooltip
	 * (issue #3483). The cells that can't be edited come from {@link CptTableModel}.
	 */
	private void showWhatIsCalculated(Node node) {
		String states = node == null ? null : CptTableModel.statesRefusal(node);
		btnAddState.setEnabled(states == null);
		btnAddState.setToolTipText(states == null ? resource.getString("moreToolTip") : states);
		btnRemoveState.setEnabled(states == null);
		btnRemoveState.setToolTipText(states == null ? resource.getString("lessToolTip") : states);
		if (node != null && table != null && table.getTable() != null && NumericNodes.isCalculated(node)) {
			table.getTable().setToolTipText(CptTableModel.tableRefusal(node));
		}
	}

	/**
	 * Shows an empty table and empties the name and description fields, as when no node
	 * has been selected yet. Used after undo or redo removed the node shown here, so the
	 * panel does not keep showing (and editing) a node that is no longer in the network
	 * (issue #12).
	 */
	public void clearTable() {
		JTable empty = new JTable();
		empty.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		this.table = new GUIPotentialTableImpl(empty);
		this.table.getTopComponent().setPreferredSize(new Dimension(150, 50));
		setTableOwner(null);
		showWhatIsCalculated(null);
		this.cpfPane = null;
		// keep the divider where the user left it
		int divider = centerPanel.getDividerLocation();
		putTable(this.table.getTopComponent());
		centerPanel.setDividerLocation(divider);
		txtName.setText("");
		txtDescription.setText("");
	}

	public void setTableOwner(Node node) {
		this.tableOwner = node;
		setNodeOfNumbers(node); // every kind of node comes through here, also one with a panel of its own
	}

	/**
	 * Seta o status exibido na barra de status.
	 * 
	 * @param status
	 *            mensagem de status.
	 */
	public void setStatus(String status) {
		this.status.setText(status);
		statusOffer.setVisible(false); // it belonged to the text before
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

	/** @return whether the text on the left still offers to do something about it */
	boolean isOffering() {
		return statusLine != null ? statusLine.isOffering() : statusOffer.isVisible();
	}

	/** Shows a text with one thing to do about it: <i>… needs correcting now. &middot; Show</i>. It goes with the next text. */
	void setStatus(String status, Runnable show) {
		if (statusLine != null) {
			statusLine.say(status, show);
			return;
		}
		setStatus(status + " \u00b7");
		offered = show;
		statusOffer.getAccessibleContext().setAccessibleDescription(status);
		statusOffer.setVisible(true);
	}

	/**
	 * Retorna o painel do centro onde fica o graph e a table.
	 * 
	 * @return retorna o centerPanel (<code>JSplitPane</code>)
	 * @see JSplitPane
	 */
	public JSplitPane getCenterPanel() {
		return this.centerPanel;
	}

	public JButton getBtnCompile() {
		return this.btnCompile;
	}

	/** The controls {@link #setEditingEnabled(boolean)} disabled. */
	private final List<Component> disabledForEditing = new ArrayList<Component>();

	/**
	 * Disables ({@code false}) or enables again ({@code true}) everything in the tool bars:
	 * compile, evaluate, the node and edge tools, name, description, states... Used while
	 * the network compiles on a background thread (issue #121). Enabling again only enables
	 * the controls that disabling found enabled.
	 */
	public void setEditingEnabled(boolean enabled) {
		if (enabled) {
			for (Component control : disabledForEditing) {
				control.setEnabled(true);
			}
			disabledForEditing.clear();
		} else if (disabledForEditing.isEmpty()) {
			disableTree(topPanel);
			if (modelTools != null) {
				disableTree(tbEdition); // its tools go off with the buttons that they press
				disableTree(modelTools); // and what a plug-in added
				disableTree(jtbEdition); // and so do the header's
			}
		}
	}

	private void disableTree(Container root) {
		for (Component child : root.getComponents()) {
			if (child.isEnabled()) {
				child.setEnabled(false);
				disabledForEditing.add(child);
			}
			if (child instanceof Container) {
				disableTree((Container) child);
			}
		}
	}

	public JLabel getLblDescription() {
		return this.lblDescription;
	}

	public JButton getBtnGlobalOption() {
		return this.btnGlobalOption;
	}

	public JButton getBtnRemoveState() {
		return this.btnRemoveState;
	}

	public JButton getBtnAddState() {
		return this.btnAddState;
	}

	public JButton getBtnPreviewNet() {
		return this.btnPreviewNet;
	}

	public JButton getBtnPreviewTable() {
		return this.btnPreviewTable;
	}

	public JButton getBtnPrintNet() {
		return this.btnPrintNet;
	}

	public JButton getBtnPrintTable() {
		return this.btnPrintTable;
	}

	public JButton getBtnSaveNetImage() {
		return this.btnSaveNetImage;
	}

	public JButton getBtnSaveTableImage() {
		return this.btnSaveTableImage;
	}

	public JLabel getLblName() {
		return this.lblName;
	}

	public JButton getBtnHierarchy() {
		return this.btnHierarchy;
	}

	/**
	 * This is the toolbar containing buttons in order to edit a network, such
	 * as "new probabilistic node" button, "add edge" button, etc.
	 * 
	 * @version 2010/01/02 - added support for plugin nodes
	 * @author Shou Matsumoto
	 * @see #buildAddPluginSplitButtonMenu()
	 * @see CorePluginNodeManager
	 */
	public class ToolBarEdition extends JToolBar {

		private static final long serialVersionUID = 1L;

		private final JToggleButton btnResetCursor;

		private final JToggleButton btnAddEdge;

		// @deprecated Continuous node is no longer supported in UnBBayes core.
		// It has
		// now been replaced by the CPS plugin available at
		// http://sourceforge.net/projects/prognos/.
		// private final JToggleButton btnAddContinuousNode;
		private final JToggleButton btnAddProbabilisticNode;

		private final JToggleButton btnAddDecisionNode;

		private final JToggleButton btnAddUtilityNode;

		private final JToggleButton btnDeleteSelectedItem;

		// by young2
		// private final JToggleButton btnSelectObject;

		private final ButtonGroup groupEditionButtons;

		private SplitToggleButton btnAddPluginButton;

		/**
		 * Refreshes {@link #getBtnAddPluginButton()} when plugins are
		 * reloaded. This field is the only strong reference to the listener,
		 * because it is registered with
		 * {@link UnBBayesPluginContextHolder#addWeakListener(UnBBayesPluginContextHolder.OnReloadActionListener)}
		 * (so that closed windows are not kept alive by the singleton holder).
		 */
		private UnBBayesPluginContextHolder.OnReloadActionListener pluginReloadListener;

		/** What a plug-in adds to this bar goes to the tools with words, where the user sees it (#2985). */
		@Override
		protected void addImpl(Component added, Object constraints, int index) {
			if (modelTools == null) {
				super.addImpl(added, constraints, index);
			} else {
				modelTools.addPlugInPart(added);
			}
		}

		@Override
		public void remove(Component part) {
			if (modelTools == null || !modelTools.removePlugInPart(part)) {
				super.remove(part);
			}
		}

		public ToolBarEdition() {

			super();
			setFloatable(false);

			btnAddProbabilisticNode = new JToggleButton(
					iconController.getEllipsisIcon());
			btnAddDecisionNode = new JToggleButton(
					iconController.getDecisionNodeIcon());
			btnAddUtilityNode = new JToggleButton(
					iconController.getUtilityNodeIcon());
			// @deprecated Continuous node is no longer supported in UnBBayes
			// core. It has
			// now been replaced by the CPS plugin available at
			// http://sourceforge.net/projects/prognos/.
			// btnAddContinuousNode = new
			// JToggleButton(iconController.getContinousNodeIcon());
			btnAddEdge = new JToggleButton(iconController.getEdgeIcon());
			// by young2
			// btnSelectObject = new
			// JToggleButton(iconController.getSelectionIcon());
			btnResetCursor = new JToggleButton(iconController.getArrowIcon());
			btnDeleteSelectedItem = new JToggleButton(
					iconController.getEditDelete());

			btnAddEdge.setToolTipText(resource.getString("arcToolTip"));
			// @deprecated Continuous node is no longer supported in UnBBayes
			// core. It has
			// now been replaced by the CPS plugin available at
			// http://sourceforge.net/projects/prognos/.
			// btnAddContinuousNode.setToolTipText(resource.getString("continuousNodeInsertToolTip"));
			btnAddProbabilisticNode.setToolTipText(resource
					.getString("probabilisticNodeInsertToolTip"));
			btnAddDecisionNode.setToolTipText(resource
					.getString("decisionNodeInsertToolTip"));
			btnAddUtilityNode.setToolTipText(resource
					.getString("utilityNodeInsertToolTip"));
			;
			// by young2
			// btnSelectObject.setToolTipText(resource.getString("selectToolTip"));
			btnResetCursor.setToolTipText(resource.getString("resetToolTip"));
			btnDeleteSelectedItem.setToolTipText(resource
					.getString("deleteSelectedItemToolTip"));

			// set of buttons (split buttons) for nodes implemented by plugin
			// @deprecated Continuous node is no longer supported in UnBBayes
			// core. It has
			// now been replaced by the CPS plugin available at
			// http://sourceforge.net/projects/prognos/.
			// this.setBtnAddPluginButton(new
			// SplitToggleButton(btnAddContinuousNode, SwingConstants.SOUTH));
			this.setBtnAddPluginButton(new SplitToggleButton());
			// the split button shows no text: a screen reader reads these (#1853)
			this.getBtnAddPluginButton().setToolTipText(resource.getString("pluginNodeToolTip"));
			this.getBtnAddPluginButton().getMainButton().setToolTipText(resource.getString("pluginNodeToolTip"));
			this.getBtnAddPluginButton().getDropDownButton().setToolTipText(resource.getString("pluginNodeMenuToolTip"));
			this.getBtnAddPluginButton().setMenu(
					this.buildAddPluginSplitButtonMenu());

			// ajust size of plugin button
			this.ajustPluginButtonSize();

			// adding a listener to be called when a "reload plugin" event is
			// dispatched (in order to refresh split button).
			// The listener is kept in a field and added weakly: the holder is a
			// singleton, so a strongly referenced listener would keep this
			// pane (and its whole window) alive after the window is closed
			// (issue #35).
			pluginReloadListener = new UnBBayesPluginContextHolder.OnReloadActionListener() {
				public void onReload(EventObject eventObject) {
					getBtnAddPluginButton().setMenu(
							buildAddPluginSplitButtonMenu());
				}
			};
			UnBBayesPluginContextHolder.newInstance()
					.addWeakListener(pluginReloadListener);

			// show plugin node's button only if there are 1 or more node types.
			this.getBtnAddPluginButton()
					.setVisible(
							this.getBtnAddPluginButton().getMenu()
									.getComponentCount() > 0);

			groupEditionButtons = new ButtonGroup();
			groupEditionButtons.add(btnResetCursor);
			groupEditionButtons.add(btnAddEdge);
			// groupEditionButtons.add(btnAddContinuousNode);
			groupEditionButtons.add(this.getBtnAddPluginButton()
					.getMainButton());
			groupEditionButtons.add(btnAddProbabilisticNode);
			groupEditionButtons.add(btnAddDecisionNode);
			groupEditionButtons.add(btnAddUtilityNode);
			// by young2
			// groupEditionButtons.add(btnSelectObject);
			groupEditionButtons.add(btnDeleteSelectedItem);

			// Show the first plug-in node type on the main half of the split button. Without
			// this the button was an empty box with only an arrow until the user picked a
			// type from its menu (visual review, "empty split button"). Needs the button
			// group, so it comes after it.
			this.showFirstPluginNodeType();
			this.ajustPluginButtonSize();

			add(btnResetCursor);
			add(btnAddProbabilisticNode);
			add(btnAddDecisionNode);
			add(btnAddUtilityNode);
			// add(btnAddContinuousNode);
			add(this.getBtnAddPluginButton());
			add(btnAddEdge);
			add(btnDeleteSelectedItem);
			// by young2
			// add(btnSelectObject);

			btnResetCursor.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					checkIfFilterIsOn();
					netWindow.getGraphPane().setAction(GraphAction.NONE);
				}
			});

			// when clicking the button btnAddEdge, this will set the boolean vars
			// and the states of the buttons.
			btnAddEdge.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					checkIfFilterIsOn();
					netWindow.getGraphPane().setAction(GraphAction.CREATE_EDGE);
				}
			});

			// @deprecated Continuous node is no longer supported in UnBBayes
			// core. It has
			// now been replaced by the CPS plugin available at
			// http://sourceforge.net/projects/prognos/.
			// Creates a continuous node
			// btnAddContinuousNode.addActionListener(new ActionListener() {
			// public void actionPerformed(ActionEvent ae) {
			// netWindow.getGraphPane().setAction(GraphAction.CREATE_CONTINUOUS_NODE);
			// }
			// });

			// when clicking the button, it will switch the flag
			btnAddProbabilisticNode.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					checkIfFilterIsOn();
					netWindow.getGraphPane().setAction(
							GraphAction.CREATE_PROBABILISTIC_NODE);
				}
			});

			// when clicking the button, it will switch the flag
			btnAddDecisionNode.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					checkIfFilterIsOn();
					netWindow.getGraphPane().setAction(
							GraphAction.CREATE_DECISION_NODE);
				}
			});

			// when clicking the button, it will switch the flag
			btnAddUtilityNode.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					checkIfFilterIsOn();
					netWindow.getGraphPane().setAction(
							GraphAction.CREATE_UTILITY_NODE);
				}
			});

			// by young2
			/*
			 * // when clicking the button, it will switch the flag
			 * btnSelectObject.addActionListener(new
			 * ActionListener() { public void actionPerformed(ActionEvent ae) {
			 * netWindow
			 * .getGraphPane().setAction(GraphAction.SELECT_MANY_OBJECTS); } });
			 */

			btnDeleteSelectedItem.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					checkIfFilterIsOn();
					// same path as the Delete key and Edit > Delete, so it can be undone (#12)
					netWindow.getGraphPane().deleteSelection();
				}
			});
		}

		/**
		 * This method is called at constructor in order to ajust plugin node's
		 * split button's size.
		 */
		protected void ajustPluginButtonSize() {
			// adds an horizontal gap at left and right, measuring 5 px each.
			// That would need 10px extra for width
			this.getBtnAddPluginButton()
					.setPreferredSize(
							new Dimension(55, this.getBtnAddPluginButton()
									.getHeight()));
			this.getBtnAddPluginButton().setSize(
					this.getBtnAddPluginButton().getPreferredSize());
			this.getBtnAddPluginButton().setMaximumSize(
					this.getBtnAddPluginButton().getPreferredSize());
			this.getBtnAddPluginButton().setBorder(
					BorderFactory.createEmptyBorder(0, 5, 0, 5));
			// this.getBtnAddPluginButton().updateUI();
			// this.updateUI();
			// this.repaint();
		}

		/**
		 * Builds up the menu to be shown (and its action listeners) when a
		 * {@link #getBtnAddPluginButton()}'s right side arrow is pressed (which
		 * contents should reflect nodes loaded from plugins).
		 * 
		 * @return a JPopupMenu containing all plugin nodes
		 */
		public JPopupMenu buildAddPluginSplitButtonMenu() {

			JPopupMenu ret = new JPopupMenu(
					resource.getString("selectNodeType"));

			// @deprecated Continuous node is no longer supported in UnBBayes
			// core. It has
			// now been replaced by the CPS plugin available at
			// http://sourceforge.net/projects/prognos/.
			// JMenuItem continuousNodeItem = new
			// JMenuItem(resource.getString("continuousNodeLabel"),iconController.getContinousNodeIcon());
			// continuousNodeItem.setToolTipText(resource.getString("continuousNodeInsertToolTip"));
			// continuousNodeItem.addActionListener(new ActionListener() {
			// public void actionPerformed(ActionEvent e) {
			// getBtnAddPluginButton().setMainButton(getBtnAddContinuousNode());
			// groupEditionButtons.remove(getBtnAddContinuousNode());
			// groupEditionButtons.add(getBtnAddContinuousNode());
			// getBtnAddPluginButton().getMenu().setVisible(false);
			// updateUI();
			// getBtnAddPluginButton().getMainButton().doClick();
			// Debug.println(this.getClass(), "Plugin button set to " +
			// getBtnAddPluginButton().getMainButton().getToolTipText());
			// }
			// });
			//
			// ret.add(continuousNodeItem);

			// load plugin and add buttons into the plugin node's split button
			for (INodeClassDataTransferObject dto : netWindow.getGraphPane()
					.getPluginNodeManager().getAllLoadedPluginNodes()) {
				JMenuItem stubItem = new JMenuItem(dto.getName(),
						((dto.getIcon() == null) ? (iconController
								.getChangeNodeTypeIcon()) : (dto.getIcon())));
				stubItem.setToolTipText(dto.getDescription());
				// the action listener below just updates the split button and
				// the button group
				stubItem.addActionListener(new DtoAwareListItemActionListener(
						dto));
				ret.add(stubItem);
			}

			return ret;
		}

		public JToggleButton getBtnAddEdge() {
			return btnAddEdge;
		}

		// @deprecated Continuous node is no longer supported in UnBBayes core.
		// It has
		// now been replaced by the CPS plugin available at
		// http://sourceforge.net/projects/prognos/.
		// public JToggleButton getBtnAddContinuousNode() {
		// return btnAddContinuousNode;
		// }

		public JToggleButton getBtnAddProbabilisticNode() {
			return btnAddProbabilisticNode;
		}

		public JToggleButton getBtnAddDecisionNode() {
			return btnAddDecisionNode;
		}

		public JToggleButton getBtnAddUtilityNode() {
			return btnAddUtilityNode;
		}

		// by young2
		/*
		 * public JToggleButton getBtnSelectObject() { return btnSelectObject; }
		 */

		/**
		 * @return the btnResetCursor
		 */
		public JToggleButton getBtnResetCursor() {
			return btnResetCursor;
		}

		/**
		 * @return the btnDeleteSelectedItem
		 */
		public JToggleButton getBtnDeleteSelectedItem() {
			return btnDeleteSelectedItem;
		}

		public ButtonGroup getGroupEditionButtons() {
			return groupEditionButtons;
		}

		/**
		 * This button is a split button which responsible for nodes implemented
		 * by plugins.
		 * 
		 * @return the btnAddPluginButton
		 */
		public SplitToggleButton getBtnAddPluginButton() {
			return btnAddPluginButton;
		}

		/**
		 * This button is a split button which responsible for nodes implemented
		 * by plugins.
		 * 
		 * @param btnAddPluginButton
		 *            the btnAddPluginButton to set
		 */
		public void setBtnAddPluginButton(SplitToggleButton btnAddPluginButton) {
			this.btnAddPluginButton = btnAddPluginButton;
		}

		/**
		 * This is an action listener for a list item, which is listed when we
		 * press the arrow at the right side of the plugin node's split button.
		 * 
		 * @author Shou Matsumoto
		 * 
		 */
		protected class DtoAwareListItemActionListener implements
				ActionListener {
			private INodeClassDataTransferObject dto;

			/** Default constructor initializing the dto. @param dto */
			public DtoAwareListItemActionListener(
					INodeClassDataTransferObject dto) {
				this.dto = dto;
			}

			public void actionPerformed(ActionEvent e) {
				usePluginNodeType(dto, true);
			}
		}

		/**
		 * Puts the first loaded plug-in node type on the split button's main half, without
		 * selecting it. Does nothing if no plug-in node is loaded (the button is hidden then).
		 */
		protected void showFirstPluginNodeType() {
			for (INodeClassDataTransferObject dto : netWindow.getGraphPane()
					.getPluginNodeManager().getAllLoadedPluginNodes()) {
				usePluginNodeType(dto, false);
				return;
			}
		}

		/**
		 * Makes {@code dto} the node type the plug-in split button's main half adds: shows its
		 * icon and description on that half and wires it to the "add plug-in node" action.
		 *
		 * @param dto      the plug-in node type
		 * @param activate true to also press the button (the user picked the type from the
		 *                 menu), false to only show it
		 */
		protected void usePluginNodeType(final INodeClassDataTransferObject dto, boolean activate) {
			// this is the button to be shown when we press the list item
			JToggleButton button = new JToggleButton(
					((dto.getIcon() == null) ? (iconController
							.getChangeNodeTypeIcon()) : (dto.getIcon())));
			button.setToolTipText(dto.getDescription());
			button.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					checkIfFilterIsOn();
					netWindow.getGraphPane().setAction(
							GraphAction.ADD_PLUGIN_NODE, dto);
				}
			});

			// update button group, avoiding duplicate buttons.
			// This is in order to unselect another button within same group
			// after clicking this new button
			groupEditionButtons.remove(button);
			groupEditionButtons.add(button);

			// change the main button in the split button
			getBtnAddPluginButton().setMainButton(button);

			// hide menu, since user has pressed
			getBtnAddPluginButton().getMenu().setVisible(false);
			updateUI();

			if (!activate) {
				return;
			}
			// click the button automatically
			getBtnAddPluginButton().getMainButton().doClick();

			Debug.println(this.getClass(), "Plugin button set to "
					+ getBtnAddPluginButton().getMainButton()
							.getToolTipText());
		}
	}

	/** @return where the selected node is drawn on the canvas, or null */
	private Rectangle selectedShapeBox() {
		UShape shape = netWindow.getGraphPane().getSelectedShape();
		return shape == null ? null : CanvasZoom.toView(shape.getBounds(), netWindow.getGraphPane().getZoom());
	}

	/**
	 * In the window of Core 5.0 the row shows only for what the panel has no fields for (#4851): a node of a kind the panel
	 * doesn't edit, such as a learned one or Noisy-Max, and the nodes of an editor with a canvas of its own, as OOBN's.
	 */
	private void showRowFor(Node selected) {
		GraphPane canvas = netWindow.getGraphPane();
		boolean ordinary = canvas.getClass() == GraphPane.class;
		panelNamesSelection = ordinary && (selected == null || NodePanel.editsAllOf(selected));
		// by the network, not by the selection: a row that came with a press would move the canvas under the pointer
		Graph graph = netWindow.getController() == null ? null : netWindow.getController().getGraph();
		boolean row = !ordinary || graph instanceof Network
				&& ((Network) graph).getNodes().stream().anyMatch(node -> !NodePanel.editsAllOf(node));
		if (row != jtbState.isVisible()) {
			jtbState.setVisible(row);
			topPanel.revalidate();
		}
		if (modelColumns == null) {
			return;
		}
		// the panel does not show such a node, so its Values choice goes with the row
		Component values = numbers.getValues();
		if (selected != null && !NodePanel.editsAllOf(selected)) {
			if (values.getParent() != jtbState) {
				jtbState.add(values, jtbState.getComponentIndex(btnAddState)); // where the classic window has it
				jtbState.revalidate();
			}
		} else {
			modelColumns.getAboutNode().takeValuesBack();
		}
	}

	/** Puts the canvas in this pane, in the window of Core 5.0 with its tools above it. */
	void showCanvas(Component canvas) {
		if (modelTools == null) {
			centerPanel.setBottomComponent(canvas);
			return;
		}
		showRowFor(null);
		if (canvasPlace == null) {
			canvasPlace = new JPanel(new BorderLayout());
			canvasPlace.add(modelTools, BorderLayout.NORTH);
			canvasPlace.putClientProperty(PartKeys.FIRST, netWindow.getGraphPane());
			tableDock = new ModelTableDock(canvasPlace, resource);
			canvasHolder = new JPanel(new BorderLayout());
			tableDock.setNetworkParts(modelTools, canvasHolder);
			// the line that says why the network didn't compile stands between the tools and the canvas
			if (netWindow.getJspGraph() instanceof CanvasScrollPane) {
				((CanvasScrollPane) netWindow.getJspGraph()).setKeys(KeysLine.model(netWindow.getGraphPane(), resource).onlyIn(canvasHolder),
						this::selectedShapeBox);
			}
			canvasPlace.add(tableDock.getRefusalLine().above(canvasHolder), BorderLayout.CENTER);
			tableDock.setWhenRefused(shown -> {
				if (modelHeader != null) {
					modelHeader.setSeeBeliefsMain(!shown);
				}
			});
			tableDock.setRepair(columns -> netWindow.getGraphPane().makeColumnsAddUpTo1(columns));
			tableDock.setFill((node, entry) -> {
				checkIfFilterIsOn();
				netWindow.getGraphPane().fillTable(node, entry);
			});
			tableDock.setWhenClosed(() -> netWindow.getGraphPane().requestFocusInWindow());
			modelColumns = new ModelColumns(netWindow.getGraphPane(), tableDock, resource);
			modelColumns.getAboutNode().setValuesLine(lblValues, numbers.getValues());
			modelColumns.setWhenSelected(one -> {
				fillRow(one);
				showRowFor(one);
				numbers.showValuesFor(one);
				lblValues.setVisible(numbers.getValues().isVisible());
			});
			modelColumns.getAboutNode().setTableOpener(netWindow::openTable);
			modelColumns.setSection(netWindow.getPanelSection());
			ModelColumns columns = modelColumns;
			tableDock.setWhenChecked(() -> {
				columns.getAboutNode().tableChanged(); // what the panel says about the table
				columns.lookLater();
			});
			Component above = centerPanel.getTopComponent();
			if (above != null) { // the constructor put the empty table there
				centerPanel.setTopComponent(null);
				tableDock.show(above, getTableOwner());
			}
			centerPanel.setDividerSize(0);
			modelColumns.findIn(this);
			modelHeader.follow(modelColumns);
		}
		Component before = ((BorderLayout) canvasHolder.getLayout()).getLayoutComponent(BorderLayout.CENTER);
		if (before != null && before != canvas) {
			canvasHolder.remove(before);
		}
		canvasHolder.add(canvas, BorderLayout.CENTER);
		if (centerPanel.getBottomComponent() != modelColumns) {
			centerPanel.setBottomComponent(modelColumns);
		}
		canvasPlace.revalidate();
	}

	/** @return whether the canvas is in this pane now, and not in another one */
	boolean hasCanvas(Component canvas) {
		return canvas.getParent() == centerPanel || canvasHolder != null && canvas.getParent() == canvasHolder;
	}

	/** @return the list of the nodes, the canvas and the node's panel, or null in today's window */
	ModelColumns getModelColumns() {
		return modelColumns;
	}

	/** @return the row with <i>More</i> and <i>See beliefs</i>, or null in today's window */
	ModelHeader getModelHeader() {
		return modelHeader;
	}

	/** @return the tools with words, or null in today's window */
	ModelTools getModelTools() {
		return modelTools;
	}

	public ToolBarEdition getTbEdition() {
		return tbEdition;
	}

	/**
	 * @return the btnEvaluate
	 */
	public JButton getBtnEvaluate() {
		return btnEvaluate;
	}

	/**
	 * @return the jtbState
	 */
	public JToolBar getJtbState() {
		return jtbState;
	}

//	/**
//	 * @return the jspTable
//	 */
//	public JScrollPane getJspTable() {
//		return jspTable;
//	}

	/**
	 * This is a pane to edit conditional probability functions
	 * 
	 * @return the cpfPane
	 */
	public JComponent getCpfPane() {
		return cpfPane;
	}

	/**
	 * This is a pane to edit conditional probability functions
	 * 
	 * @param cpfPane
	 *            the cpfPane to set
	 */
	public void setCpfPane(JComponent cpfPane) {
		this.cpfPane = cpfPane;
	}
	
	/**
	 * @return the useFloatingColumn : if true, then {@link #setTable(JTable, Node)} will force the 1st column of the JTable to follow the scroll pane
	 * (i.e. the 1st column will "float"). If false, then the table at {@link #setTable(JTable, Node)} will be displayed as-is.
	 */
	public boolean isUseFloatingColumn() {
		return useFloatingColumn;
	}

	/**
	 * @param useFloatingColumn the useFloatingColumn to set : if true, then {@link #setTable(JTable, Node)} will force the 1st column of the JTable to follow the scroll pane
	 * (i.e. the 1st column will "float"). If false, then the table at {@link #setTable(JTable, Node)} will be displayed as-is.
	 */
	public void setUseFloatingColumn(boolean useFloatingColumn) {
		this.useFloatingColumn = useFloatingColumn;
	}

	/**
	 * @return the btnSearchNode
	 */
	public JButton getBtnSearchNode() {
		return btnSearchNode;
	}

	/**
	 * @param btnSearchNode the btnSearchNode to set
	 */
	public void setBtnSearchNode(JButton btnSearchNode) {
		this.btnSearchNode = btnSearchNode;
	}

	/**
	 * @return the btnResizeCanvas
	 */
	public JButton getBtnResizeCanvas() {
		return btnResizeCanvas;
	}

	/**
	 * @param btnResizeCanvas the btnResizeCanvas to set
	 */
	public void setBtnResizeCanvas(JButton btnResizeCanvas) {
		this.btnResizeCanvas = btnResizeCanvas;
	}
	
	/**
	 * @return the btnFilterNodes
	 */
	public JToggleButton getBtnFilterNodes() {
		return btnFilterNodes;
	}

	/**
	 * @param btnFilterNode to set btnFilterNodes
	 */
	public void setBtnFilterNodes(JToggleButton btnFilterNodes) {
		this.btnFilterNodes = btnFilterNodes;
	}
	
	/*Listeners to deal with the resizing of the first row*/
	private class ColumnResizedListener implements MouseMotionListener{
		JTable rows;
		public ColumnResizedListener(JTable rows){
			super();
			this.rows = rows;
		}
		
    	public void mouseDragged(MouseEvent e) {
            // Set the list cell width as mouse is dragged.
    		rows.getColumnModel().getColumn(0).setPreferredWidth(e.getX());
    		JScrollPane jspTable = getTable().getTopComponent();
    		jspTable.getRowHeader().setPreferredSize(new Dimension(e.getX(), (int) jspTable.getColumnHeader().getSize().getHeight()));
    		jspTable.getCorner(ScrollPaneConstants.UPPER_LEFT_CORNER).setPreferredSize(new Dimension(e.getX(), (int) jspTable.getColumnHeader().getSize().getHeight()));
    		jspTable.validate();
    		jspTable.repaint();
      }
        public void mouseMoved(MouseEvent e) {
            // If the mouse pointer is near the end region of the 
            // list cell then change the mouse cursor to a resize cursor.
        	if ((e.getX()>= (rows.getColumnModel().getColumn(0).getWidth() - 5)) && (e.getX()<= rows.getColumnModel().getColumn(0).getWidth())){
            	rows.setCursor(new Cursor(Cursor.E_RESIZE_CURSOR));
            } 
            // If the mouse pointer is not near the end region of a cell 
            // then change the pointer back to its default.
            else {
            	rows.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));       

            }
        }
    }
	
	private class HeaderResizedListener implements MouseMotionListener{
		JTable header, rows;
		public HeaderResizedListener(JTable header, JTable rows){
			super();
			this.rows = rows;
			this.header = header;
		}
		
    	public void mouseDragged(MouseEvent e) {
            // Set the list cell width as mouse is dragged.
    		rows.getColumnModel().getColumn(0).setPreferredWidth(e.getX());
    		JScrollPane jspTable = getTable().getTopComponent();
    		jspTable.getRowHeader().setPreferredSize(new Dimension(e.getX(), (int) jspTable.getColumnHeader().getSize().getHeight()));
    		jspTable.getCorner(ScrollPaneConstants.UPPER_LEFT_CORNER).setPreferredSize(new Dimension(e.getX(), (int) jspTable.getColumnHeader().getSize().getHeight()));
    		jspTable.validate();
    		jspTable.repaint();
      }
        public void mouseMoved(MouseEvent e) {
            // If the mouse pointer is near the end region of the 
            // list cell then change the mouse cursor to a resize cursor.
        	if ((e.getX()>= (header.getColumnModel().getColumn(0).getWidth() - 5)) && (e.getX()<= header.getColumnModel().getColumn(0).getWidth())){
        		header.setCursor(new Cursor(Cursor.E_RESIZE_CURSOR));
            } 
            // If the mouse pointer is not near the end region of a cell 
            // then change the pointer back to its default.
            else {
            	header.setCursor(new Cursor(Cursor.DEFAULT_CURSOR)); 

            }
        }
    }
	
	/**
	 * common exception handler
	 * @param e
	 */
	private void handleCommonException(Exception e) {
		ByteArrayOutputStream stream = new ByteArrayOutputStream();
		PrintStream ps = new PrintStream(stream);
		e.printStackTrace(ps);
		System.err.println(stream.toString());
		JOptionPane.showMessageDialog(PNEditionPane.this,
				stream.toString(), resource.getString("warningFound"),
				JOptionPane.WARNING_MESSAGE);
	}
	
	public void checkIfFilterIsOn() {
		if (btnFilterNodes.isSelected() && netWindow.getGraphPane().getSearchPopup() != null) {
			netWindow.getGraphPane().getSearchPopup().dispose();
		}
	}
}
