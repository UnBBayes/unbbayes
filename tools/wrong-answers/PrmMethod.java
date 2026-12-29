import java.io.File;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMObject;
import unbbayes.prs.prm.compiler.PRMToBNCompiler;

/**
 * Probabilistic relational models ({@code PRMToBNCompiler}). Each node of the case is a class with one attribute and one row, and
 * each arc a foreign key, so that the network PRM builds has to be the case itself. The model is an SQL file, as the plug-in saves
 * it; an observation is a value in a row. PRM compiles from one cell and takes the cells related to it, so one network is compiled
 * for each part of the case that no arc joins to the others. Aggregate functions and classes with more than one row aren't tried.
 */
final class PrmMethod implements Method {

	private IPRM prm;
	private RandomCase of;
	private double[][] answers;

	@Override
	public String name() {
		return "prm";
	}

	@Override
	public boolean takes(Kind kind) {
		return kind == Kind.STATE;
	}

	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING || situation == Situation.STATE || situation == Situation.SEVERAL || situation == Situation.TAKEN_BACK
				|| situation == Situation.CLEARED || situation == Situation.CONTRADICTION;
	}

	@Override
	public void open(RandomCase newCase, Random random) throws Exception {
		of = newCase;
		File file = File.createTempFile("wrong-answers", ".sql");
		try {
			try (PrintWriter out = new PrintWriter(file, "UTF-8")) {
				for (int i = 0; i < of.states.length; i++) {
					out.println("CREATE TABLE \"N" + i + "\" (");
					out.println("\t \"id\" \t VARCHAR2(300) \t not null,");
					for (int parent : of.parents[i]) {
						out.println("\t \"P" + parent + "\" \t VARCHAR2(300) \t not null,");
					}
					out.println("\t \"X\" \t VARCHAR2(300) \t \n);");
					out.println("ALTER TABLE \"N" + i + "\" ADD CONSTRAINT PK_N" + i + " PRIMARY KEY (\"id\");");
					StringBuilder values = new StringBuilder();
					for (int s = 0; s < of.states[i]; s++) {
						values.append(s == 0 ? "'s" : ", 's").append(s).append('\'');
					}
					out.println("ALTER TABLE \"N" + i + "\" ADD CONSTRAINT CK_X CHECK ( \"X\" IN (" + values + "));");
				}
				for (int i = 0; i < of.states.length; i++) {
					for (int parent : of.parents[i]) {
						out.println("ALTER TABLE \"N" + i + "\" ADD CONSTRAINT FK_" + i + "_" + parent + " FOREIGN KEY (\"P" + parent + "\")  REFERENCES \"N"
								+ parent + "\" (\"id\");");
					}
				}
				for (int i = 0; i < of.states.length; i++) {
					StringBuilder comment = new StringBuilder();
					for (int parent : of.parents[i]) {
						comment.append(comment.length() == 0 ? "" : " , ").append("N" + parent + ".X()[ FK_" + i + "_" + parent + " ]");
					}
					comment.append(" ;  {");
					for (double value : of.tables[i]) {
						comment.append(' ').append((float) value);
					}
					out.println("COMMENT ON COLUMN N" + i + ".X IS '" + comment + " }';");
				}
				for (int i = 0; i < of.states.length; i++) {
					StringBuilder columns = new StringBuilder("id, X");
					StringBuilder values = new StringBuilder("'r', NULL");
					for (int parent : of.parents[i]) {
						columns.append(", P").append(parent);
						values.append(", 'r'");
					}
					out.println("INSERT INTO \"N" + i + "\" (" + columns + ") VALUES (" + values + ");");
				}
			}
			prm = (IPRM) new DefaultSQLPRMIO().load(file);
		} finally {
			file.delete();
		}
		calculate(0);
	}

	private IAttributeValue cell(int node) {
		IPRMObject row = prm.findPRMClassByName("N" + node).getPRMObjects().get(0);
		return row.getAttributeValueMap().get(prm.findPRMClassByName("N" + node).findAttributeDescriptorByName("X"));
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) {
		cell(node).setValue("s" + state);
	}

	@Override
	public void takeBack(int node) {
		cell(node).setValue(null);
	}

	@Override
	public void clear() {
		for (int i = 0; i < of.states.length; i++) {
			takeBack(i);
		}
		// PRM has no network to clear: the next compilation is the look without the observations
		try {
			calculate(0);
		} catch (Refused error) {
			throw new IllegalStateException(error);
		}
	}

	@Override
	public void change(RandomCase to) {
		throw new UnsupportedOperationException();
	}

	@Override
	public void saveAndOpen() {
		throw new UnsupportedOperationException();
	}

	@Override
	public Shown calculate(long samples) throws Refused {
		answers = new double[of.states.length][];
		for (int i = 0; i < of.states.length; i++) {
			if (answers[i] != null) {
				continue;
			}
			ProbabilisticNetwork network;
			try {
				network = (ProbabilisticNetwork) PRMToBNCompiler.newInstance().compile(null, prm, Collections.singleton(cell(i)));
			} catch (Exception error) {
				throw new Refused(error);
			}
			List<Node> nodes = network.getNodes();
			for (int other = i; other < of.states.length; other++) {
				String name = cell(other).toString();
				for (Node node : nodes) {
					if (node.getName().equals(name)) {
						TreeVariable variable = (TreeVariable) node;
						answers[other] = new double[variable.getStatesSize()];
						for (int s = 0; s < answers[other].length; s++) {
							answers[other][s] = variable.getMarginalAt(s);
						}
					}
				}
			}
			if (answers[i] == null) {
				throw new IllegalStateException("PRM built no node for N" + i);
			}
		}
		return shown();
	}

	@Override
	public Shown shown() {
		return new Shown(answers, null, 0);
	}

	@Override
	public String describe() {
		return "";
	}
}
