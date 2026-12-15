/**
 * 
 */
package unbbayes.prm.view;

import java.io.File;
import java.io.IOException;

import javax.swing.JOptionPane;

import org.apache.log4j.Logger;

import unbbayes.gui.NetworkWindow;
import unbbayes.io.BaseIO;
import unbbayes.prm.controller.dao.IDBController;
import unbbayes.prm.controller.dao.imp.DBControllerImp;
import unbbayes.prm.controller.prm.IPrmController;
import unbbayes.prm.controller.prm.PrmController;
import unbbayes.prm.view.dialogs.DialogNewDBSchema;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Main PRM internal window.
 * 
 * @author David Saldaña
 * 
 */
public class MainInternalFrame extends UnBBayesModule {
	/**
	 * Default serial version.
	 */
	private static final long serialVersionUID = 1L;
	/**
	 * Logger
	 */
	Logger log = Logger.getLogger(MainInternalFrame.class);

	/**
	 * Module name.
	 */
	private static final String MODULE_NAME = "PRM - RU";

	/**
	 * Whether the window has asked for its data source yet: it asks once, the first time it is shown.
	 */
	private boolean dataSourceAsked = false;

	/**
	 * Builds the window. It shows no dialog: the core also builds every module only to read its
	 * file types, for the filters of File &gt; Open, and then throws it away (#2034). The data
	 * source is asked for when the window is first shown, in {@link #setVisible(boolean)}.
	 * 
	 * @param title
	 *            Window title
	 */
	public MainInternalFrame(String title) {
		setTitle(title);
	}

	/**
	 * Shows or hides the window. The first time it is shown (File &gt; New &gt; PRM - RU, or the
	 * tool bar), it asks for the database to work on; if the user cancels, the window is closed
	 * instead of shown empty.
	 * <p>
	 * Hiding it, as the core does with modules it only inspects, asks nothing (#2034).
	 * 
	 * @param visible
	 *            true to show the window
	 */
	@Override
	public void setVisible(boolean visible) {
		if (visible && !dataSourceAsked) {
			dataSourceAsked = true;
			if (!openDataSource()) {
				dispose();
				return;
			}
		}
		super.setVisible(visible);
	}

	/**
	 * Asks for a database, connects to it and fills the window with the PRM editor.
	 * 
	 * @return true if the user chose a database, false if they cancelled
	 */
	protected boolean openDataSource() {
		String urlDB = askForDataSourceUrl();
		if (urlDB == null) {
			return false;
		}

		// Database controller
		IDBController sl = new DBControllerImp();
		try {
			sl.init(urlDB);
		} catch (Exception e) {
			JOptionPane.showMessageDialog(this, unbbayes.prm.view.resources.Texts.get("dbConnectionError")
					+ e.getMessage());
		}

		// PRM controller
		IPrmController prmController = new PrmController();

		// Graphic
		// RelationalGraphicator relGraphicator = new RelationalGraphicator(
		// dbSchema);
		PRMProcessPanel relGraphicator = new PRMProcessPanel(sl,
				prmController, this);
		this.add(relGraphicator);
		return true;
	}

	/**
	 * Asks the user for the data source, in the modal "New data source" dialog.
	 * 
	 * @return the JDBC URL the user chose, or null if they cancelled
	 */
	protected String askForDataSourceUrl() {
		DialogNewDBSchema newDBSchema = new DialogNewDBSchema();
		newDBSchema.setModal(true);
		newDBSchema.setVisible(true);
		return newDBSchema.isDialogAccepted() ? newDBSchema.getUrl() : null;
	}

	/*
	 * @see unbbayes.util.extension.UnBBayesModule#getModuleName()
	 */
	public String getModuleName() {
		return MODULE_NAME;
	}

	/*
	 * @see unbbayes.util.extension.UnBBayesModule#openFile(java.io.File)
	 */
	public UnBBayesModule openFile(File file) throws IOException {
		log.debug("Open a file " + file.getName());
		// TODO open definition file file
		return null;
	}

	/*
	 * @see unbbayes.gui.IPersistenceAwareWindow#getIO()
	 */
	public BaseIO getIO() {
		// return controller.getIO();
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.IPersistenceAwareWindow#getPersistingGraph()
	 */
	public Graph getPersistingGraph() {
		return null;
		// return this.getPrm();
	}

	/**
	 * Delegate the graph to the correct window that can render the graph. It
	 * may use pluggin support.
	 * 
	 * @param graph
	 */
	public void delegateToGraphRenderer(Graph graph, IInferenceAlgorithm alg) {
		Debug.println(this.getClass(), "Opening compiled network: " + graph);
		if (graph instanceof ProbabilisticNetwork) {
			NetworkWindow bnWindow = new NetworkWindow(
					(ProbabilisticNetwork) graph);
			this.getUnbbayesFrame().addWindow(bnWindow);
			bnWindow.getController().setInferenceAlgorithm(alg);
			
			bnWindow.changeToPNCompilationPane();
			bnWindow.setVisible(true);

			updateUI();
			repaint();
		}
	}
}
