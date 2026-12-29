package unbbayes.learning.mebn.gui;

import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The tick <i>Also save the data</i> in the dialog of <i>Save as…</i> (#4121), and below it what the file gets. It is off each time, because the rows can be about
 * people. The rows are counted as soon as the dialog opens, so that the tick mostly has its answer at once.
 */
final class SaveDataPanel extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int WIDTH = 420, INDENT = 26;

	private final transient SaveDataWords say;
	private final boolean askLeftOut;
	private final JCheckBox tick = new JCheckBox();
	private final JPanel lines = Ui.column();
	private transient Runnable changed = new Runnable() {
		public void run() {
			// nobody listens yet
		}
	};
	private transient JSONObject facts;
	/** Why the data can't be saved, or null. */
	private String not;
	private String file = "";
	private final StringBuilder described = new StringBuilder();
	private transient Runnable counting;

	/**
	 * @param program what counts the rows, or null when the run's tables are gone
	 * @param askLeftOut whether a question of this run had to leave out linked rows
	 */
	SaveDataPanel(SaveDataWords say, DataProgram program, boolean askLeftOut) {
		this.say = say;
		this.askLeftOut = askLeftOut;
		setLayout(new java.awt.BorderLayout());
		setOpaque(false);
		setName("saveData");
		tick.setName("alsoSaveData");
		tick.setText(say.say("tick"));
		tick.setFont(Ui.font(java.awt.Font.PLAIN, Ui.BODY));
		tick.setOpaque(false);
		tick.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				refresh();
			}
		});
		add(tick, java.awt.BorderLayout.NORTH);
		add(Ui.pad(lines, 0, INDENT, 0, 0));
		if (program == null) {
			not = say.say("gone");
		} else {
			counting = program.facts(new AskProgram.Asker() {
				public void answered(AskProgram.Reply reply) {
					counted(reply);
				}
			});
		}
		fill();
	}

	private void counted(AskProgram.Reply reply) {
		counting = null;
		try {
			if (reply.written == null) {
				not = say.failed(reply);
			} else if (SaveDataWords.isTooLarge(reply.written)) {
				not = say.tooLarge(reply.written);
			} else {
				say.gets(reply.written, "", true); // a file with something missing fails here
				facts = reply.written;
			}
		} catch (JSONException e) {
			not = say.say("failed", String.valueOf(e.getMessage()));
		}
		refresh();
	}

	/** @param changed is told when the lines or {@link #isWaiting()} are other ones */
	void onChange(Runnable changed) {
		this.changed = changed;
	}

	/** @param name what stands in the dialog as the model's name now; the name of the data follows it */
	void named(String name) {
		String now = name.trim().isEmpty() ? "" : ModelSaver.dataOf(ModelSaver.named(new File(name.trim()))).getName();
		if (!now.equals(file)) {
			file = now;
			if (tick.isSelected()) {
				refresh();
			}
		}
	}

	boolean isWanted() {
		return tick.isSelected();
	}

	/** @return whether the user wants the data, but doesn't see yet what that is */
	boolean isWaiting() {
		return tick.isSelected() && facts == null;
	}

	/** The dialog is closed. */
	void close() {
		if (counting != null) {
			counting.run();
			counting = null;
		}
	}

	private void refresh() {
		fill();
		changed.run();
	}

	private void fill() {
		if (not != null) {
			tick.setSelected(false);
			tick.setEnabled(false);
		}
		lines.removeAll();
		described.setLength(0);
		Color text = Ui.palette().text(), muted = Ui.palette().mutedText();
		if (not != null) {
			line(Ui.wrapped(not, WIDTH, Ui.CAPTION, muted), "dataNot", not);
		} else if (tick.isSelected() && facts == null) {
			line(Ui.wrapped(say.say("counting"), WIDTH, Ui.CAPTION, muted), "dataCounting", say.say("counting"));
		} else if (tick.isSelected()) {
			JLabel gets = Ui.wrapped(say.gets(facts, file, false), WIDTH, Ui.BODY, text);
			String all = say.gets(facts, file, true);
			gets.setToolTipText(Ui.escaped(all));
			gets.getAccessibleContext().setAccessibleName(all);
			line(gets, "dataGets", all);
			JLabel yours = Ui.html(PageWords.html(say.say("yours")), WIDTH - 26, Ui.BODY, text);
			yours.setIcon(Ui.warning());
			yours.setIconTextGap(8);
			line(yours, "dataYours", PageWords.plain(say.say("yours")));
			line(Ui.wrapped(say.open(facts), WIDTH, Ui.CAPTION, muted), "dataOpen", say.open(facts));
			for (String more : say.more(facts, askLeftOut)) {
				line(Ui.wrapped(more, WIDTH, Ui.CAPTION, muted), "dataMore", more);
			}
		}
		tick.getAccessibleContext().setAccessibleDescription(described.toString().trim()); // a screen reader reads the lines with the tick, also when it is off
		lines.revalidate();
		lines.repaint();
	}

	private void line(JComponent c, String name, String spoken) {
		c.setName(name);
		described.append(spoken).append(' ');
		c.setAlignmentX(LEFT_ALIGNMENT);
		lines.add(Ui.gap(4));
		lines.add(c);
	}
}
