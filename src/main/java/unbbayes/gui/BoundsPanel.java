package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.DefaultCaret;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NumericNodes;
import unbbayes.actions.WindowBounds;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * The read-only bounds display under the evidence tree (issue #2589, C4 of the interval answers, #1335): for one
 * chance node, the lowest and the highest probability of each state over every choice of the table rows inside
 * their ranges, given the findings that the beliefs in the window include.
 * <ul>
 * <li><b>Same answer as the assistants.</b> The numbers come from {@link WindowBounds#answer}, which calls the code
 * the {@code bounds} action and the MCP tool call, so a soft, likelihood or "not" finding is refused the same way,
 * with the reason shown here.</li>
 * <li><b>Only where there are ranges.</b> The desktop keeps no provenance; the ranges are the ones saved next to the
 * window's file ({@code <file>.provenance.json}). A network with none never shows the display.</li>
 * <li><b>Never in the way.</b> It reads a copy of the network, never the window's own, and computes off the Swing
 * thread (up to 4,096 propagations for an exact answer); a result that arrives after the findings changed again
 * is dropped.</li>
 * <li><b>The method is shown with the numbers</b>, because an outer interval read as exact is the failure the
 * design note warns about.</li>
 * </ul>
 * It changes with the beliefs, through {@link EvidenceTree#addUpdateListener}: a finding that isn't propagated yet doesn't
 * count, also when another node is chosen, so no belief shows outside its own bounds (#2867). It also follows the node
 * selected in the tree.
 */
public class BoundsPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private final NetworkWindow window;
	private final JComboBox<String> nodeBox = new JComboBox<String>();
	private final DefaultTableModel model = new DefaultTableModel(new Object[] { RESOURCE.getString("boundsState"),
			RESOURCE.getString("boundsLowest"), RESOURCE.getString("boundsHighest") }, 0) {
		private static final long serialVersionUID = 1L;

		@Override
		public boolean isCellEditable(int row, int column) {
			return false; // read-only: the numbers come from the ranges, not from here
		}
	};
	private final JTable table = new JTable(model);
	/** The method or the refusal; a text area so a long reason wraps in the narrow left pane instead of being cut. */
	private final JTextArea message = new JTextArea(" ");
	/** The message always gets room for about two lines. */
	private static final int MIN_MESSAGE_HEIGHT = 40;
	/** What {@link #findingsShown} gave after the last propagation or reset; null if it has to be read again. */
	private JSONObject propagated;
	/** Counts refreshes, so a slow answer for old findings does not overwrite a newer one. */
	private int generation;
	/** True while the node box is filled in code, so its listener does not refresh for each item. */
	private boolean filling;
	/** How many copies of the network {@link #refresh} made; for tests (none for a window without a side file). */
	private int copies;
	/** The last answer shown, for tests and for screen readers' text; null before the first. */
	private ActionResult shown;

	/**
	 * @param window the network window whose findings and file to read
	 * @param tree   its evidence tree, followed for the findings and the selected node
	 */
	public BoundsPanel(NetworkWindow window, EvidenceTree tree) {
		super(new BorderLayout(0, 2));
		this.window = window;
		setBorder(BorderFactory.createTitledBorder(RESOURCE.getString("boundsTitle")));
		setToolTipText(RESOURCE.getString("boundsToolTip"));
		JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		JLabel nodeLabel = new JLabel(RESOURCE.getString("boundsNode"));
		nodeLabel.setLabelFor(nodeBox);
		top.add(nodeLabel);
		top.add(nodeBox);
		add(top, BorderLayout.NORTH);
		table.setFillsViewportHeight(true);
		table.getAccessibleContext().setAccessibleName(RESOURCE.getString("boundsTitle"));
		JScrollPane scroll = new JScrollPane(table);
		scroll.setPreferredSize(new Dimension(200, 80));
		add(scroll, BorderLayout.CENTER);
		message.setEditable(false);
		message.setFocusable(false);
		message.setLineWrap(true);
		message.setWrapStyleWord(true);
		message.setOpaque(false);
		// a message that scrolls shows its beginning: by default setText() scrolls to the end
		((DefaultCaret) message.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
		message.setFont(UIManager.getFont("Label.font"));
		message.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
		// scrolls only when getPreferredSize() had to hold the panel back (a long refusal in a small window)
		JScrollPane messageScroll = new JScrollPane(message, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				Dimension size = super.getPreferredSize();
				// at most a fifth of the column, so that the table keeps its rows
				Container column = BoundsPanel.this.getParent();
				if (column != null && column.getHeight() > 0) {
					size.height = Math.min(size.height, Math.max(MIN_MESSAGE_HEIGHT, column.getHeight() / 5));
				}
				return size;
			}
		};
		messageScroll.setBorder(null);
		messageScroll.setOpaque(false);
		messageScroll.getViewport().setOpaque(false);
		add(messageScroll, BorderLayout.SOUTH);
		// The message wraps, so this panel's height depends on its width. The first layout after setVisible(true) asks
		// for the height while the message is still 0 wide: one letter per line, taller than the window, which pushed
		// the evidence tree out of sight (#2937). Lay out again when the width is known or changes; never on a change
		// of height, which would loop.
		addComponentListener(new ComponentAdapter() {
			private int laidOutWidth;

			@Override
			public void componentResized(ComponentEvent e) {
				if (getWidth() != laidOutWidth) {
					laidOutWidth = getWidth();
					revalidate();
				}
			}
		});
		setVisible(false);
		nodeBox.addActionListener(e -> {
			if (!filling) {
				refresh();
			}
		});
		tree.addUpdateListener(() -> {
			propagated = null; // the beliefs changed: refresh() reads the findings again
			refresh();
		});
		tree.addTreeSelectionListener(e -> {
			Node selected = e.getPath() == null ? null : tree.getNodeMap(
					(javax.swing.tree.DefaultMutableTreeNode) e.getPath().getLastPathComponent());
			if (selected instanceof ProbabilisticNode && !selected.getName().equals(nodeBox.getSelectedItem())) {
				nodeBox.setSelectedItem(selected.getName()); // fires the box's listener, which refreshes
			}
		});
	}

	/**
	 * Computes the bounds of the chosen node in the background, for the findings of the last propagation. Must run
	 * on the Swing thread. Hidden when the window is not compiled or its network has no ranges.
	 */
	public void refresh() {
		final int mine = ++generation;
		if (!window.isCompiled() || !(window.getNet() instanceof ProbabilisticNetwork)) {
			setVisible(false);
			return;
		}
		final File file = window.getFile();
		if (!WindowBounds.hasSideFile(file)) {
			// no ranges can be saved for this network: hide without copying it, so a large network without ranges
			// pays nothing per finding (review of #2821)
			show(null);
			return;
		}
		final ProbabilisticNetwork net = (ProbabilisticNetwork) window.getNet();
		fillNodes(net);
		final String node = (String) nodeBox.getSelectedItem();
		if (propagated == null) {
			propagated = findingsShown(net);
		}
		final JSONObject findings = propagated;
		final ProbabilisticNetwork copy;
		try {
			copy = copy(net);
		} catch (Exception e) {
			setVisible(false);
			return;
		}
		message.setText(RESOURCE.getString("boundsWorking"));
		new SwingWorker<ActionResult, Void>() {
			@Override
			protected ActionResult doInBackground() {
				if (node == null || !WindowBounds.hasRanges(copy, file)) {
					return null;
				}
				return WindowBounds.answer(copy, file, findings, node);
			}

			@Override
			protected void done() {
				if (mine != generation) {
					return; // the findings or the node changed meanwhile; a newer refresh is on its way
				}
				try {
					show(get());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (ExecutionException e) {
					setVisible(false);
				}
			}
		}.execute();
	}

	/** Shows an answer, a refusal, or hides the display (null: no ranges). */
	private void show(ActionResult result) {
		shown = result;
		model.setRowCount(0);
		if (result == null) {
			setVisible(false);
			revalidateColumn();
			return;
		}
		if (result.isOk()) {
			JSONObject data = result.getData();
			JSONArray states = data.getJSONArray("states");
			NumberFormat percent = NumberFormat.getPercentInstance();
			percent.setMinimumFractionDigits(2);
			percent.setMaximumFractionDigits(2);
			for (int s = 0; s < states.length(); s++) {
				model.addRow(new Object[] { states.getString(s), percent.format(data.getJSONArray("lower").getDouble(s)),
						percent.format(data.getJSONArray("upper").getDouble(s)) });
			}
			message.setText(methodText(data));
		} else {
			message.setText(refusalText(result, window.getSingleEntityNetwork()));
		}
		message.setToolTipText(result.isOk() ? result.getSummary() : result.getError().getMessage());
		setVisible(true);
		revalidateColumn();
	}

	/**
	 * At most half of the column it shares with the evidence tree, so that the tree, where findings are entered, always
	 * keeps rows in sight (#2937). The table and the message scroll when that is too little for them.
	 */
	@Override
	public Dimension getPreferredSize() {
		Dimension size = super.getPreferredSize();
		if (getParent() != null && getParent().getHeight() > 0) {
			size.height = Math.min(size.height, getParent().getHeight() / 2);
		}
		return size;
	}

	/** Lays the column out again: this panel's height changes with the message and when it is shown or hidden. */
	private void revalidateColumn() {
		revalidate();
		if (getParent() != null) {
			getParent().repaint();
		}
	}

	/** "Exact: every corner of the ranges tried (8)." or the outer or "no range matters" line. */
	static String methodText(JSONObject data) {
		if (data.getJSONArray("tablesUsed").length() == 0) {
			return RESOURCE.getString("boundsNoRangeUsed");
		}
		String key = "exact".equals(data.getString("method")) ? "boundsExact" : "boundsOuter";
		return MessageFormat.format(RESOURCE.getString(key), data.getLong("vertexCombinations"));
	}

	/**
	 * The reason the bounds were refused, in the user's language where the cause is known (the error codes of
	 * {@link unbbayes.actions.ActionException}), else the action's own message.
	 *
	 * @param network the window's network, to name its node that is a number: the action refuses that with a code that says
	 *        only that a node isn't supported (#4031)
	 */
	static String refusalText(ActionResult result, SingleEntityNetwork network) {
		String code = result.getError().getCode();
		Node number = ActionException.UNSUPPORTED_NODE.equals(code) ? NumericNodes.findNumber(network) : null;
		if (number != null) {
			return MessageFormat.format(RESOURCE.getString("boundsRefused"),
					MessageFormat.format(RESOURCE.getString("boundsRefused.number"), number.getName()));
		}
		String key = "boundsRefused." + code;
		String reason = RESOURCE.containsKey(key) ? RESOURCE.getString(key) : result.getError().getMessage();
		return MessageFormat.format(RESOURCE.getString("boundsRefused"), reason);
	}

	/** Puts the chance nodes in the box, keeping the one chosen; the first one when none was. */
	private void fillNodes(ProbabilisticNetwork net) {
		List<String> names = new ArrayList<String>();
		for (Node node : net.getOwnNodes()) {
			if (node instanceof ProbabilisticNode) {
				names.add(node.getName());
			}
		}
		Object chosen = nodeBox.getSelectedItem();
		boolean same = names.size() == nodeBox.getItemCount();
		for (int i = 0; same && i < names.size(); i++) {
			same = names.get(i).equals(nodeBox.getItemAt(i));
		}
		if (same) {
			return;
		}
		filling = true;
		try {
			nodeBox.removeAllItems();
			for (String name : names) {
				nodeBox.addItem(name);
			}
			nodeBox.setSelectedItem(chosen != null && names.contains(chosen) ? chosen : names.isEmpty() ? null : names.get(0));
		} finally {
			filling = false;
		}
	}

	/**
	 * The findings shown in the window, as {@code set_evidence} takes them: {@code "Node": "state"} for a hard
	 * finding, {@code "Node": {"likelihood": [...]}} for soft evidence and for a "not" finding (a state at 0, before
	 * or after propagation), which the bounds then refuse by name instead of reading as a hard finding.
	 */
	static JSONObject findingsShown(ProbabilisticNetwork net) {
		JSONObject ret = new JSONObject();
		for (Node node : net.getNodes()) {
			if (!(node instanceof TreeVariable)) {
				continue;
			}
			TreeVariable variable = (TreeVariable) node;
			if (variable.hasLikelihood()) {
				ret.put(node.getName(), likelihood(variable.getLikelihood()));
			} else if (variable.getVectorFinding() != null) {
				// soft evidence already propagated in an influence diagram
				ret.put(node.getName(), likelihood(variable.getVectorFinding()));
			} else if (variable.hasEvidence()) {
				int state = variable.getEvidence();
				if (variable.isNegativeFinding()) {
					float[] weights = new float[node.getStatesSize()];
					for (int i = 0; i < weights.length; i++) {
						weights[i] = i == state ? 0f : 1f;
					}
					ret.put(node.getName(), likelihood(weights));
				} else {
					ret.put(node.getName(), node.getStateAt(state));
				}
			}
		}
		return ret;
	}

	private static JSONObject likelihood(float[] weights) {
		JSONArray list = new JSONArray();
		for (float w : weights) {
			list.put((double) w);
		}
		return new JSONObject().put("likelihood", list);
	}

	/** A copy without findings, through the .net format, as the assistant's reads make one. */
	private ProbabilisticNetwork copy(ProbabilisticNetwork network) throws Exception {
		copies++;
		File temp = File.createTempFile("unbbayes-bounds-", ".net");
		try {
			NetIO io = new NetIO();
			io.setToSaveEvidenceNodes(true); // or the ranges would leave the likelihood evidence out
			io.save(temp, network);
			return (ProbabilisticNetwork) io.load(temp);
		} finally {
			if (!temp.delete()) {
				temp.deleteOnExit();
			}
		}
	}

	/** @return the last answer shown (null before the first, or when there are no ranges); for tests */
	ActionResult getShown() {
		return shown;
	}

	/** @return how many copies of the network were made; for tests */
	int getCopies() {
		return copies;
	}

	/** @return the table of states and bounds; for tests */
	JTable getTable() {
		return table;
	}

	/** @return the line under the table (method or refusal); for tests */
	JTextArea getMessage() {
		return message;
	}

	/** @return the node box; for tests */
	JComboBox<String> getNodeBox() {
		return nodeBox;
	}
}
