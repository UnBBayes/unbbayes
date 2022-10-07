package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;
import javax.swing.border.TitledBorder;

import unbbayes.controller.IconController;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * Builder of a panel for probabilistic nodes so that we can edit the table of
 * absolute frequency (counts) instead of relative frequency (probabilities) to
 * model second-order uncertainty.
 * 
 * @author cardialfly
 *
 */
public class CountTablePanelBuilder implements IProbabilityFunctionPanelBuilder {

	/** This will be used to normalize a count table to values between 0 and 1 */
	private static final ITableFunction TABLE_NORMALIZER = new NormalizeTableFunction();

	private IGUIPotentialTableFactory guiTableFactory = new PagedGUIPotentialTableFactoryImpl();

	private Node node = null;

	private Graph network;

	/**
	 * Default constructor must be kept public so that the plug-in library can
	 * instantiate it.
	 */
	public CountTablePanelBuilder() {
		// there's no need to initialize anything here
	}

	@Override
	public void setProbabilityFunctionOwner(Node node) {
		this.node = node;
	}

	@Override
	public Node getProbabilityFunctionOwner() {
		return node;
	}

	@Override
	public JPanel buildProbabilityFunctionEditionPanel() {
		IGUIPotentialTableFactory factory = getGuiTableFactory();

		PotentialTable countTable = getCountTable();
		factory.setPotentialTable(countTable);

		IGUIPotentialTable table = factory.makeTable();

		JTable jTable = table.getTable();

		// Do not allow column 0 (state names) to be edited
		jTable.getColumnModel().getColumn(0).setCellEditor(null);

		if (countTable.getVariablesSize() == 1) {
			/**
			 * The owner of this table does not have any parents. The table will look like:
			 * 
			 * <pre>
			 * ==============================
			 * |	States	|	Probability	|
			 * ==============================
			 * |	false	|	.1			|
			 * |	true	|	.9			|
			 * ==============================
			 * </pre>
			 * 
			 * We shall change the header "Probability" to "Frequency".
			 */
			jTable.getColumnModel().getColumn(1).setHeaderValue("Frequency");
			jTable.getTableHeader().repaint();
		}


		// wrap to a JPanel and return it
		JPanel ret = new JPanel(new BorderLayout(0, 0));
		ret.add(table.getTopComponent(), BorderLayout.CENTER);
		ret.setSize(table.getTable().getWidth(), table.getTable().getHeight());
		ret.setPreferredSize(new Dimension(table.getTable().getWidth(), table.getTable().getHeight()));
		ret.setBorder(new TitledBorder("Absolute frequency"));
		ret.setToolTipText("Edit the absolute frequency (counts) learned from data.");
		
		// add a tool bar and button to copy the counts to CPT
		JToolBar bar = new JToolBar(SwingConstants.VERTICAL);
		JButton copytoCPTButton = new JButton("Update CPT", IconController.getInstance().getTableIcon());
		copytoCPTButton.setToolTipText("Copy the counts to the potential table");
		bar.add(copytoCPTButton);
		
		// update the original CPT
		copytoCPTButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {

				// extract the count table
				PotentialTable countTable = getCountTable();
				if (countTable == null) {
					// no change can be extracted from a null table
					Debug.println(getClass(), "No count table was found");
					return;
				}

				// normalize the count table
				// use a clone so that original is not changed
				countTable = (PotentialTable) countTable.clone();
				TABLE_NORMALIZER.applyFunction(countTable);

				// extract the CPT
				PotentialTable probTable = getProbTable();
				if (probTable == null) {
					Debug.println(getClass(), "No CPT was found");
					return;
				}

				// fill the CPT with the normalized count table
				for (int cellIndex = 0; cellIndex < countTable.tableSize(); cellIndex++) {
					// translate the index of the cells,
					// because the 2 tables may have cells in different order
					int translatedIndex = probTable.translateTableIndex(countTable, cellIndex);
					// set the current cell
					probTable.setValue(translatedIndex, countTable.getValue(cellIndex));
				}
			}
		});
		ret.add(bar, BorderLayout.WEST);
		
		return ret;
	}

	/**
	 * @return the count (absolute frequency) table of
	 *         {@link #getProbabilityFunctionOwner()}
	 */
	public PotentialTable getCountTable() {

		Node owner = getProbabilityFunctionOwner();
		if (owner == null) {
			return null;
		}

		Graph graph = getNetwork();
		if (graph != null) {
			PotentialTable countTable = (PotentialTable) graph
					.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + owner.getName());
			if (owner instanceof ProbabilisticNode) {
				// this boolean var will become true
				// if we need to create a new count table
				boolean createCountTable = false;
				if (countTable == null) {
					Debug.println(getClass(),
							"No count table found for " + owner + ". Creating a new one from its CPT...");
					createCountTable = true;
				} else if (countTable.tableSize() != ((ProbabilisticNode) owner).getProbabilityFunction().tableSize()) {
					Debug.println(getClass(),
							"Size of count table is not matching. CPT size = "
									+ ((ProbabilisticNode) owner).getProbabilityFunction().tableSize()
									+ ",  count table size = " + countTable.tableSize());
					Debug.println(getClass(), "Count table of " + owner + " will be reallocated");
					createCountTable = true;
				} // else reuse the obtained count table

				if (createCountTable) {
					Debug.println(getClass(), "Creating count table of " + owner);
					try {
						// copy the potential table and use it as the count table
						countTable = (PotentialTable) ((ProbabilisticNode) owner).getProbabilityFunction().clone();
						// store the cloned table
						graph.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + owner.getName(),
								countTable);
					} catch (Exception e) {
						Debug.println(getClass(), "Failed to create a new count table for node " + owner, e);
					}
				}
			}
			return countTable;
		}

		return null;
	}

	/**
	 * 
	 * @return the conditional probability table (relative frequency) of
	 *         {@link #getProbabilityFunctionOwner()}
	 */
	public PotentialTable getProbTable() {
		Node owner = getProbabilityFunctionOwner();
		if (owner instanceof ProbabilisticNode) {
			return ((ProbabilisticNode) owner).getProbabilityFunction();
		}

		return null;
	}

	/**
	 * @return the factory to instantiate a {@link JTable} for visualizing and
	 *         editing the count (absolute frequency) table.
	 */
	public synchronized IGUIPotentialTableFactory getGuiTableFactory() {
		if (guiTableFactory == null) {
			guiTableFactory = new PagedGUIPotentialTableFactoryImpl();
		}
		return guiTableFactory;
	}

	/**
	 * @param guiTableFactory : the factory to instantiate a {@link JTable} for
	 *                        visualizing and editing the count (absolute frequency)
	 *                        table.
	 */
	public synchronized void setGuiTableFactory(IGUIPotentialTableFactory guiTableFactory) {
		this.guiTableFactory = guiTableFactory;
	}

	@Override
	public void setNetwork(Graph network) {
		this.network = network;
	}

	/**
	 * @return the network set with {@link #setNetwork(Graph)}
	 */
	public Graph getNetwork() {
		return this.network;
	}

}
