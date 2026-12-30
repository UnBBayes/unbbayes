package unbbayes.controller;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.PrinterException;
import java.io.File;
import java.text.Normalizer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import unbbayes.evaluation.controller.EvaluationController;
import unbbayes.gui.FileIcon;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.SaveFileChooser;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.util.TextAreaDialog;
import unbbayes.io.BaseIO;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * This class is responsible for delegating instructions that is going to be
 * executed in a SingleEntityNetwork or MultiEntityBayesianNetwork. Insert node
 * and propagate evidences, for instance.
 * <p>
 * Its methods change nodes and arcs only. They don't calculate the tables that come from a distribution (numeric nodes, issue
 * #2803) and refuse nothing for them; the canvas does that. A plug-in that calls them in a network with such nodes brings the
 * tables up to date itself, with {@link unbbayes.prs.bn.numeric.NumericEdit#update}.
 * 
 * @author Rommel Novaes Carvalho
 * @author Michael S. Onishi
 * @created 27 de Junho de 2001
 * @version 1.5 2006/09/12
 */

public class NetworkController implements KeyListener, INetworkMediator {

	private NetworkWindow screen;

	private SingleEntityNetwork singleEntityNetwork;

	private Node selectedNode;

	private SENController senController;

	private BaseIO baseIO;

	// TODO ROMMEL - CHANGE THIS!! NEW MODELING!!
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getInferenceAlgorithm()
	 */
	public IInferenceAlgorithm getInferenceAlgorithm() {
		if (senController != null) {
			return senController.getInferenceAlgorithm();
		}
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#setInferenceAlgorithm(unbbayes.util
	 * .extension.bn.inference.IInferenceAlgorithm)
	 */
	public void setInferenceAlgorithm(IInferenceAlgorithm inferenceAlgorithm) {
		if (senController != null) {
			senController.setInferenceAlgorithm(inferenceAlgorithm);
		}
	}

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.controller.resources.ControllerResources.class
							.getName());

	/**
	 * This is the default constructor, initializing nothing. This is made
	 * protected in order to make it easier to extend.
	 */
	protected NetworkController() {
	}

	/***************** BEGIN CONTROLLING SINGLE ENTTITY NETWORK *********************/

	/**
	 * Constructs a controller for SingleEntityNetwork.
	 * 
	 */
	public NetworkController(SingleEntityNetwork singleEntityNetwork,
			NetworkWindow screen) {
		this.singleEntityNetwork = singleEntityNetwork;
		this.screen = screen;
		this.senController = new SENController(singleEntityNetwork, screen);
		this.setBaseIO(PluginAwareFileExtensionIODelegator.newInstance());
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getSENController()
	 */
	public SENController getSENController() {
		return this.senController;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getSingleEntityNetwork()
	 */
	public SingleEntityNetwork getSingleEntityNetwork() {
		// TODO VERIFICAR SE POSSO RETIRAR ESSE M�TODO!!
		return this.singleEntityNetwork;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getNetwork()
	 */
	public Network getNetwork() {
		return singleEntityNetwork;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getGraph()
	 */
	public Graph getGraph() {
		return singleEntityNetwork;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#initialize()
	 */
	public void initialize() {
		if (senController != null)
			senController.initialize();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#removeEvidence(unbbayes.prs.Node)
	 */
	public void removeEvidence(Node node) {
		if (senController != null)
			senController.removeEvidence(node);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#createTable(unbbayes.prs.Node)
	 */
	public void createTable(Node node) {
		if (node == null) {
			return;
		}
		// a number that is still being typed belongs to the table that shows now, so it counts before the next one is made (#2987)
		screen.endTableEditing();
		if (node.getType() == Node.CONTINUOUS_NODE_TYPE) {
			createContinuousDistribution((ContinuousNode) node);
		} else {
			createDiscreteTable(node);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#createContinuousDistribution(unbbayes
	 * .prs.hybridbn.ContinuousNode)
	 */
	/**
	 * @deprecated Continuous node is no longer supported in UnBBayes core. It
	 *             has now been replaced by the CPS plugin available at
	 *             http://sourceforge.net/projects/prognos/.
	 */
	public void createContinuousDistribution(ContinuousNode node) {
		if (senController != null)
			senController.createContinuousDistribution(node);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#createDiscreteTable(unbbayes.prs
	 * .Node)
	 */
	public void createDiscreteTable(Node node) {
		if (senController != null)
			senController.createDiscreteTable(node);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#makeTable(unbbayes.prs.Node)
	 */
	public IGUIPotentialTable makeTable(final Node node) {
		if (senController != null)
			return senController.makeTable(node);
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#propagate()
	 */
	public void propagate() {
		if (senController != null)
			senController.propagate();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#compileNetwork()
	 */
	public boolean compileNetwork() {
		if (senController != null)
			return senController.compileNetwork();
		return false;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#evaluateNetwork()
	 */
	public void evaluateNetwork() {
		String refusal = EvaluationController.getRefusal(singleEntityNetwork);
		if (refusal == null) {
			if (senController != null) {
				senController.takeBackEvidenceOfOldStates();
			}
			EvaluationController evaluationController = new EvaluationController(
					(ProbabilisticNetwork) singleEntityNetwork);
			screen.changeToPNEvaluationPane(evaluationController.getView());
		} else {
			// The texts of the evaluation dialog are in GuiResources (#74).
			ResourceBundle guiResource = unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName());
			JOptionPane.showMessageDialog(screen,
					refusal,
					guiResource.getString("evaluationErrorTitle"), JOptionPane.ERROR_MESSAGE);
		}
	}

	public Node insertNode(Node newNode){
		if(senController != null)
			return senController.insertNode(newNode);
		return null;
	}
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#insertContinuousNode(double,
	 * double)
	 */
	public Node insertContinuousNode(double x, double y) {
		if (senController != null)
			return senController.insertContinuousNode(x, y);
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#insertProbabilisticNode(double,
	 * double)
	 */
	public Node insertProbabilisticNode(double x, double y) {
		if (senController != null)
			return senController.insertProbabilisticNode(x, y);
		return null;
	}

	/**
	 * Adds a chance node as the window of Core 5.0 does (#2985): <i>Node 1</i>, with the states <i>yes</i> and <i>no</i>, half and
	 * half. Its short name has no space, as in files.
	 *
	 * @return the node, or null if this is not a network with a single entity
	 */
	public Node insertChanceNode(double x, double y) {
		return senController == null ? null : senController.insertChanceNode(x, y);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#insertDecisionNode(double,
	 * double)
	 */
	public Node insertDecisionNode(double x, double y) {
		if (senController != null)
			return added(senController.insertDecisionNode(x, y));
		return null;
	}

	/** The decision and utility nodes added here and not read from a file (#2985); by identity, because a node equals its namesake. */
	private final Set<Node> addedHere = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());

	private Node added(Node node) {
		addedHere.add(node);
		return node;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#insertUtilityNode(double,
	 * double)
	 */
	public Node insertUtilityNode(double x, double y) {
		if (senController != null)
			return added(senController.insertUtilityNode(x, y));
		return null;
	}
	

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#showExplanationProperties(unbbayes
	 * .prs.bn.ProbabilisticNode)
	 */
	public void showExplanationProperties(ProbabilisticNode node) {
		if (senController != null)
			senController.showExplanationProperties(node);
	}

	/***************** END CONTROLLING SINGLE ENTTITY NETWORK *********************/

	/***************** BEGIN CONTROLLING BOTH *********************/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#insertEdge(unbbayes.prs.Edge)
	 */
	public boolean insertEdge(Edge edge) throws Exception {
		if (senController != null)
			return senController.insertEdge(edge);
		return false;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#insertState(unbbayes.prs.Node)
	 */
	public void insertState(Node node) {
		if (senController != null)
			senController.insertState(node);
	}

	/** Moves a state or option to another place: see {@link SENController#moveState(Node, int, int)}. */
	public void moveState(Node node, int from, int to) {
		if (senController != null) {
			senController.moveState(node, from, to);
		}
	}

	/** Removes one state or option of a node, any of them: see {@link SENController#removeState(Node, int)}. */
	public void removeState(Node node, int index) {
		if (senController != null) {
			senController.removeState(node, index);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#removeState(unbbayes.prs.Node)
	 */
	public void removeState(Node node) {
		if (senController != null)
			senController.removeState(node);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#deleteSelected(java.lang.Object)
	 */
	// by young
	public void deleteSelected(Object selected) {
		if (senController != null)
			senController.deleteSelected(selected);
	}

	/***************** END CONTROLLING BOTH *********************/

	/****************** BEGIN KEY LISTENER METHODS *********************/

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#keyTyped(java.awt.event.KeyEvent)
	 */
	public void keyTyped(KeyEvent e) {
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#keyPressed(java.awt.event.KeyEvent)
	 */
	public void keyPressed(KeyEvent e) {

		// by young
		/*
		 * if (e.getKeyCode() == KeyEvent.VK_DELETE) { Object selecionado =
		 * screen.getGraphPane().getSelected(); deleteSelected(selecionado);
		 * 
		 * for (int i = 0; i < screen.getGraphPane().getSelectedGroup().size();
		 * i++) { selecionado = screen.getGraphPane().getSelectedGroup().get(i);
		 * deleteSelected(selecionado); } } screen.getGraphPane().update();
		 */
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#keyReleased(java.awt.event.KeyEvent)
	 */
	public void keyReleased(KeyEvent e) {
	}

	/****************** END KEY LISTENER METHODS *********************/

	/****************** BEGIN GENERIC METHODS *********************/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getScreen()
	 */
	public NetworkWindow getScreen() {
		return this.screen;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#saveNetImage()
	 */
	public void saveNetImage() {
		saveImage(file -> {
			Rectangle r = calculateNetRectangle();
			Component comp = screen.getGraphPane().getGraphViewport();
			
			// the canvas dot grid is for editing only: leave it out of the image, without
			// touching the canvas's own grid setting (it may follow the View menu)
			screen.getGraphPane().setGridSuppressed(true);
			final boolean[] imageSaved = new boolean[1];
			try {
				// the image shows the network at its real size, whatever the zoom (#59)
				screen.getGraphPane().runAtActualSize(
						() -> imageSaved[0] = saveComponentAsImage(comp, r.width, r.height, file));
			} finally {
				screen.getGraphPane().setGridSuppressed(false);
			}
			return imageSaved[0];
		});
	}

	/**
	 * Asks for a file and saves a picture of the network in it, for a view that paints the network in its own way (#2989).
	 *
	 * @param picture paints it, and has the size of the picture. It doesn't have to be on the screen
	 */
	public void saveNetImage(JComponent picture) {
		saveImage(file -> saveComponentAsImage(picture, picture.getWidth(), picture.getHeight(), file));
	}

	/** Asks for a file, and says so when the picture is saved. @param save saves the picture, and says whether it did */
	private void saveImage(java.util.function.Predicate<File> save) {
		String images[] = { "PNG", "JPG", "GIF", "BMP" };
		JFileChooser chooser = new SaveFileChooser(FileHistoryController.getInstance().getCurrentDirectory(),
				unbbayes.util.ResourceController.newInstance().getBundle(GuiResources.class.getName()),
				chosen -> { // asks before a picture replaces a file (#4581)
					File file = pictureFile(chosen);
					return file.isFile() && hasEnding(file, images) ? Collections.singletonList(file) : Collections.emptyList();
				});
		chooser.setMultiSelectionEnabled(false);

		chooser.setFileView(new FileIcon(screen));
		SimpleFileFilter fileFilter = new SimpleFileFilter(images, resource.getString("imageFileFilter"));
		chooser.addChoosableFileFilter(fileFilter);
		// make sure this is selected by default
		chooser.setFileFilter(fileFilter);	

		int opcao = chooser.showSaveDialog(screen);
		if (opcao == JFileChooser.APPROVE_OPTION) {
			File file = new File(chooser.getSelectedFile().getPath());
			
			if(save.test(file)){
				FileHistoryController.getInstance().setCurrentDirectory(
						chooser.getCurrentDirectory());

				JOptionPane.showMessageDialog(screen,
						resource.getString("saveSucess"));
			}
		}
	}

	/** @return the file that a picture is written to: a name without an ending gets .png */
	private static File pictureFile(File chosen) {
		return chosen.getName().contains(".") ? chosen : new File(chosen.getAbsolutePath() + ".png");
	}

	/** @return whether a picture is written to this file: only its last letters count, as in saveComponentAsImage */
	private static boolean hasEnding(File file, String[] endings) {
		String name = file.getName().toUpperCase(Locale.ROOT);
		return Arrays.stream(endings).anyMatch(ending -> name.endsWith(ending));
	}

	protected boolean saveComponentAsImage(Component comp, int width, int height,
			File file) {
		BufferedImage bufferedImage = new BufferedImage(width, height,
				BufferedImage.TYPE_INT_ARGB);

		Graphics2D g2d = bufferedImage.createGraphics();
		comp.paint(g2d);
		g2d.dispose();

		//Remove transparency and shadow options. This don't work well in windows. 
		//Analyse the reason and if fixed the problems, include this options in a 
		//initial panel with options for save the image. 
		
//		int option = JOptionPane.showConfirmDialog(screen,
//				resource.getString("useTransparencyMessage"),
//				resource.getString("useTransparencyTitle"),
//				JOptionPane.YES_NO_OPTION);
//
//		if (option == JOptionPane.YES_OPTION) {
//			// Make the image transparent
//			// Image image =
//			// Transparency.transformColorToTransparency(bufferedImage, new
//			// Color(250, 250, 255), Color.WHITE);
//			Image image = Transparency.transformColorToTransparency(
//					bufferedImage, Color.WHITE, Color.WHITE);
//			bufferedImage = Transparency.imageToBufferedImage(image,
//					bufferedImage.getWidth(), bufferedImage.getHeight());
//		}
//
//		option = JOptionPane
//				.showConfirmDialog(screen,
//						resource.getString("useShadowMessage"),
//						resource.getString("useShadowTitle"),
//						JOptionPane.YES_NO_OPTION);
//
//		if (option == JOptionPane.YES_OPTION) {
//			boolean askAgain = false;
//			String answer;
//			int size = 2;
//			do {
//				try {
//					answer = JOptionPane.showInputDialog(screen,
//							resource.getString("shadowSizeInputMessage"));
//					size = Integer.parseInt(answer);
//					askAgain = false;
//				} catch (NumberFormatException e) {
//					JOptionPane.showMessageDialog(screen,
//							resource.getString("shadowSizeInputErrorMessage"),
//							resource.getString("shadowSizeInputErrorTitle"),
//							JOptionPane.ERROR_MESSAGE);
//					askAgain = true;
//				}
//			} while (askAgain);
//
//			float opacity = .5f;
//			do {
//				try {
//					answer = JOptionPane.showInputDialog(screen,
//							resource.getString("shadowOpacityInputMessage"));
//					opacity = Float.parseFloat(answer);
//					askAgain = false;
//					if (opacity < 0 || opacity > 1) {
//						JOptionPane
//								.showMessageDialog(
//										screen,
//										resource.getString("shadowOpacityInputErrorMessage"),
//										resource.getString("shadowOpacityInputErrorTitle"),
//										JOptionPane.ERROR_MESSAGE);
//						askAgain = true;
//					}
//				} catch (NumberFormatException e) {
//					JOptionPane.showMessageDialog(screen, resource
//							.getString("shadowOpacityInputErrorMessage"),
//							resource.getString("shadowOpacityInputErrorTitle"),
//							JOptionPane.ERROR_MESSAGE);
//					askAgain = true;
//				}
//			} while (askAgain);
//			bufferedImage = DropShadowDemo.addDropShadow(bufferedImage, size,
//					opacity);
//		}

		boolean wrongName = false;

		//Save as .png as default
		file = pictureFile(file);
		String fileName = file.getName();
		
		if (fileName.length() > 4) {
			String fileExt = fileName.substring(fileName.length() - 3);
			try {
				String format = fileExt.toLowerCase(Locale.ROOT);
				if (!Arrays.asList("png", "jpg", "gif", "bmp").contains(format)) {
					showPictureError("wrongImageFormat");
					return false; 
				}
				if (format.equals("jpg") || format.equals("bmp")) {
					// Java writes no picture with transparency in these formats (#4577)
					BufferedImage opaque = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
					Graphics2D g = opaque.createGraphics();
					g.drawImage(bufferedImage, 0, 0, Color.WHITE, null);
					g.dispose();
					bufferedImage = opaque;
				}
				if (!ImageIO.write(bufferedImage, format, file)) { // it says so, and throws nothing, if it can't write the format
					showPictureError("saveImageError");
					return false;
				}
				return true;
				
			} catch (IOException e1) {
				showPictureError("saveImageError");
				Debug.println(getClass(), "Error saving image", e1);
				return false; 
			}
		} else {
			showPictureError("invalidImageName");
			return false; 
		}
		
	}

	/** Tells the user why no picture was saved. @param key the key of the message */
	void showPictureError(String key) {
		JOptionPane.showMessageDialog(screen, resource.getString(key), resource.getString("error"), JOptionPane.ERROR_MESSAGE);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#saveTableImage()
	 */
	public void saveTableImage() {
		saveImage(file -> {
			// TODO MAKE IT SHOW THE HEADER ALSO
			Component comp = screen.getTable().getTable();
			return saveComponentAsImage(comp, comp.getWidth(), comp.getHeight(), file);
		});
	}

	/**
	 * Asks for a file and saves a picture of a node's table in it, also when the window doesn't show the table (#2989).
	 *
	 * @param node a node with a table
	 */
	public void saveTableImage(Node node) {
		JTable table = makeTable(node).getTable();
		table.setSize(table.getPreferredSize());
		table.doLayout();
		saveImage(file -> saveComponentAsImage(table, table.getWidth(), table.getHeight(), file));
	}

	/**
	 * This method is called inside {@link #showLog()} to retrieve the content
	 * of LOG. Extend this method in order to customize the log message (e.g.
	 * customize where the log content is stored, and how to retrieve it)
	 * 
	 * @return a non null string. If {@link #singleEntityNetwork} is null, it
	 *         returns an empty string.
	 */
	protected String getLogContent() {
		if (singleEntityNetwork != null) {
			return singleEntityNetwork.getLog();
		}
		return "";
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getLog()
	 */
	public String getLog() {
		return this.getLogContent();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#showLog()
	 */
	public JDialog showLog() {
		TextAreaDialog dialog = new TextAreaDialog(this.getScreen()
				.getUnbbayesFrame(), false);
		dialog.setTextContent(this.getLog());
		return dialog;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#openWarningDialog()
	 */
	public void openWarningDialog() {
		Debug.println("Not implemented yet");
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#closeWarningDialog()
	 */
	public void closeWarningDialog() {
		Debug.println("Not implemented yet");
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#previewPrintLog(javax.swing.JTextArea
	 * , javax.swing.JDialog)
	 */
	public void previewPrintLog(final JTextArea texto, final JDialog dialog) {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// a print preview only builds Swing components: build it on the EDT (#117)
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				PrintText it = new PrintText(texto, new PageFormat());
				PrintPreviewer pp = new PrintPreviewer(it, 0);

				JDialog dlg = new JDialog(dialog,
						resource.getString("previewLogToolTip"));
				dlg.getContentPane().add(pp);
				dlg.setSize(640, 480);
				dlg.setVisible(true);
			}
		});
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#previewPrintTable()
	 */
	public void previewPrintTable() {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// a print preview only builds Swing components: build it on the EDT (#117)
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				List<JTable> tabelas = new ArrayList<JTable>();
				List<Object> donos = new ArrayList<Object>();
				List<Node> temp = screen.getGraphPane().getSelectedGroup();
				if (temp.size() == 0) {
					tabelas.add(screen.getTable().getTable());
					donos.add(screen.getTableOwner());
				} else {
					for (int i = 0; i < temp.size(); i++) {
						donos.add(((Node) temp.get(i)).toString());
						tabelas.add(makeTable((Node) temp.get(i)).getTable());
					}
				}

				PrintTable tp = new PrintTable(tabelas, donos, new PageFormat());
				PrintPreviewer pp = new PrintPreviewer(tp, 0);
				JDialog dlg = new JDialog();
				dlg.getContentPane().add(pp);
				dlg.setSize(400, 300);
				dlg.setVisible(true);
			}
		});
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#previewPrintNet(javax.swing.JComponent
	 * , java.awt.Rectangle)
	 */
	public void previewPrintNet(final JComponent rede, final Rectangle retangulo) {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// a print preview only builds Swing components: build it on the EDT (#117)
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				String rotulo = JOptionPane.showInputDialog(screen,
						resource.getString("askTitle"),
						resource.getString("informationText"),
						JOptionPane.INFORMATION_MESSAGE);
				if (rotulo == null) {
					rotulo = "";
				}
				PrintNet it = new PrintNet(rotulo, rede, retangulo,
						new PageFormat());
				PrintPreviewer pp = new PrintPreviewer(it, 0);

				JDialog dlg = new JDialog();
				dlg.getContentPane().add(pp);
				dlg.setSize(640, 480);
				dlg.setVisible(true);
			}
		});
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#printNet(javax.swing.JComponent,
	 * java.awt.Rectangle)
	 */
	public void printNet(final JComponent network, final Rectangle rectangle) {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		Thread t = new Thread(new Runnable() {
			public void run() {
				String rotulo = JOptionPane.showInputDialog(screen,
						resource.getString("askTitle"),
						resource.getString("informationText"),
						JOptionPane.INFORMATION_MESSAGE);
				if (rotulo == null) {
					rotulo = "";
				}
				PrintNet it = new PrintNet(rotulo, network, rectangle,
						new PageFormat());
				PrintMonitor pm = new PrintMonitor(it);
				try {
					pm.performPrint(true);
				} catch (PrinterException pe) {
					JOptionPane.showMessageDialog(
							screen,
							resource.getString("printException")
									+ pe.getMessage());
				}
			}
		});
		t.start();
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#printTable()
	 */
	public void printTable() {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		Thread t = new Thread(new Runnable() {
			public void run() {
				List<JTable> tabelas = new ArrayList<JTable>();
				List<Object> donos = new ArrayList<Object>();
				List<Node> temp = screen.getGraphPane().getSelectedGroup();
				if (temp.size() == 0) {
					tabelas.add(screen.getTable().getTable());
					donos.add(screen.getTableOwner());
				} else {
					for (int i = 0; i < temp.size(); i++) {
						donos.add(((Node) temp.get(i)).toString());
						tabelas.add(makeTable((Node) temp.get(i)).getTable());
					}
				}
				PrintTable impressora = new PrintTable(tabelas, donos,
						new PageFormat());
				PrintMonitor pm = new PrintMonitor(impressora);
				try {
					pm.performPrint(true);
				} catch (PrinterException pe) {
					JOptionPane.showMessageDialog(
							screen,
							resource.getString("printException")
									+ pe.getMessage());
				}
			}
		});
		t.start();
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/**
	 * Print the log contained in the given <code>JTextArea</code>.
	 * 
	 * @param textArea
	 *            The text area containing the log.
	 * @deprecated this method was moved to
	 *             {@link unbbayes.gui.util.TextAreaDialog}
	 */
	protected void printLog(final JTextArea textArea) {
		Thread t = new Thread(new Runnable() {
			public void run() {
				PrintText it = new PrintText(textArea, new PageFormat());
				PrintMonitor pm = new PrintMonitor(it);
				try {
					pm.performPrint(true);
				} catch (PrinterException pe) {
					JOptionPane.showMessageDialog(
							screen,
							resource.getString("printException")
									+ pe.getMessage());
				}
			}
		});
		t.start();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#calculateNetRectangle()
	 */
	public Rectangle calculateNetRectangle() {

		// by young
		/*
		 * ArrayList<Node> nos; List vetorAux =
		 * screen.getGraphPane().getSelectedGroup();
		 * 
		 * if (vetorAux.size() == 0) { nos = new ArrayList<Node>(); for (int i =
		 * 0; i < singleEntityNetwork.getNodeCount(); i++) { nos.add(i,
		 * singleEntityNetwork.getNodeAt(i)); } } else { nos = new
		 * ArrayList<Node>(); for (int i = 0; i < vetorAux.size(); i++) { if
		 * (vetorAux.get(i) instanceof Node) { nos.add((Node)vetorAux.get(i)); }
		 * } } int maiorX = 0; int menorX = Integer.MAX_VALUE; int maiorY = 0;
		 * int menorY = Integer.MAX_VALUE; Node noAux; Point2D pontoAux; int
		 * xAux; int yAux; for (int i = 0; i < nos.size(); i++) { noAux =
		 * (Node)nos.get(i); pontoAux = noAux.getPosition(); xAux =
		 * (int)pontoAux.getX(); yAux = (int)pontoAux.getY(); if (xAux > maiorX)
		 * { maiorX = xAux; } if (xAux < menorX) { menorX = xAux; } if (yAux >
		 * maiorY) { maiorY = yAux; } if (yAux < menorY) { menorY = yAux; } }
		 * //by young
		 * 
		 * double nodeWidth = noAux.getWidth(); maiorX += nodeWidth; maiorY +=
		 * nodeWidth; menorX -= nodeWidth; menorY -= nodeWidth;
		 * 
		 * return new Rectangle(menorX, menorY, maiorX - menorX, maiorY -
		 * menorY);
		 */

		return new Rectangle(0, 0, (int) screen.getGraphPane()
				.getBiggestPoint().x, (int) screen.getGraphPane()
				.getBiggestPoint().y);

	}

	public Node getSelectedNode() {
		return selectedNode;
	}

	public void selectNode(Node node) {
		this.selectedNode = node;
	}

	public void unselectAll() {
		this.selectedNode = null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#getBaseIO()
	 */
	public BaseIO getBaseIO() {
		return baseIO;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.INetworkMediator#setBaseIO(unbbayes.io.BaseIO)
	 */
	public void setBaseIO(BaseIO baseIO) {
		this.baseIO = baseIO;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.INetworkMediator#setScreen(unbbayes.gui.NetworkWindow
	 * )
	 */
	public void setScreen(NetworkWindow screen) {
		this.screen = screen;
	}

	/**
	 * Renames a node. A description that was just the name, or the <i>Node 1</i> of a new node, follows it, and the node stays in its folder
	 * (#2985, as {@code rename_node} does). The description stays as it is where a folder already has the new name.
	 *
	 * @throws IllegalArgumentException if another node has this name
	 */
	public void setNodeName(Node node, String name) {
		Node existingNode = getNetwork().getNode(name);
		if (existingNode != null
				&& !existingNode.equals(node)) {
			// there is node with same name. Avoid duplicate
			throw new IllegalArgumentException(resource.getString("duplicateName"));
		}
		String oldName = node.getName();
		NodeHierarchy folders = getNetwork() instanceof SingleEntityNetwork ? ((SingleEntityNetwork) getNetwork()).getNodeHierarchy()
				: null;
		node.setName(name);
		String oldDescription = node.getDescription();
		if (oldName != null && (oldName.equals(oldDescription) || SENController.isNameOfNewNode(oldName, oldDescription)) && (folders == null || !folders.hasFolder(name))) {
			node.setDescription(name);
			if (folders != null) {
				folders.relabel(node, oldDescription);
			}
		}
	}

	/**
	 * @return whether the node still has the names it was added with (<i>Node 1</i>, or <i>D1</i> for both). A decision or
	 *         utility node counts only if this controller added it: in a file, a script may use <i>D1</i>
	 */
	public boolean isNewNode(Node node) {
		return SENController.isNameOfNewNode(node.getName(), node.getDescription())
				|| addedHere.contains(node) && node.getName().equals(node.getDescription()) && node.getName().matches("[DU][0-9]+");
	}

	/**
	 * Names a node that still has the names it was added with (<i>Node 1</i>, or <i>D1</i> for both) with a full name, such as <i>Rain?</i>
	 * (#2985). A decision or utility node counts only if this controller added it: in a file, a script may use <i>D1</i>. The short name is made from it: <i>Rain</i>, or <i>Rain_2</i> if another node has that. A text without a letter
	 * from A to Z, such as <i>???</i> or a name in Cyrillic, leaves the short name as it is.
	 *
	 * @return false, with nothing changed, if the node has a name of its own, the text is empty or a short name already, or a
	 *         folder has this name; {@link #setNodeName(Node, String)} is for those
	 */
	public boolean nameNewNode(Node node, String typed) {
		String full = typed.trim();
		if (!isNewNode(node) || Node.DEFAULT_NODE_NAME_PATTERN.matcher(full).matches()) {
			return false;
		}
		String latin = full.replace("\u00df", "ss").replace("\u00e6", "ae").replace("\u00c6", "Ae").replace("\u0153", "oe")
				.replace("\u0152", "Oe").replace('\u00f8', 'o').replace('\u00d8', 'O').replace('\u0142', 'l').replace('\u0141', 'L');
		String base = Normalizer.normalize(latin, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-zA-Z0-9]+", "_")
				.replaceAll("^_|_$", "");
		NodeHierarchy folders = getNetwork() instanceof SingleEntityNetwork ? ((SingleEntityNetwork) getNetwork()).getNodeHierarchy()
				: null;
		if (folders != null && folders.hasFolder(full)) {
			return false;
		}
		if (!base.matches(".*[a-zA-Z].*")) {
			base = node.getName();
		}
		String name = base;
		for (int i = 2; getNetwork().getNode(name) != null && getNetwork().getNode(name) != node; i++) {
			name = base + "_" + i;
		}
		String oldDescription = node.getDescription();
		node.setName(name);
		node.setDescription(full);
		if (folders != null) {
			folders.relabel(node, oldDescription);
		}
		return true;
	}

	

	/****************** END GENERIC METHODS *********************/
}
