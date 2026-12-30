import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.apache.ddlutils.model.Table;

import unbbayes.prm.controller.dao.imp.DBControllerImp;
import unbbayes.prm.controller.prm.PrmCompiler;
import unbbayes.prm.controller.prm.PrmController;
import unbbayes.prm.model.AggregateFunctionName;
import unbbayes.prm.model.Attribute;
import unbbayes.prm.model.ParentRel;
import unbbayes.prm.util.PathFinderAlgorithm;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * PRM (RU), the plug-in that reads its data from a database ({@code PrmCompiler}), with a Derby database in memory for each case. Two
 * ways to make one:
 * <ul>
 * <li>{@code prm-ru}: each node of the case is a table with one row, and each arc a foreign key from the child's row to the parent's
 * row, so that the network PRM builds has to be the case itself. Rows that nothing is related to give each column its states.</li>
 * <li>{@code prm-ru-family}: one table of people, each with a mother and a father who may be missing, and one type that depends on
 * both. The right answers come from the ground network, which {@link #suited} writes out.</li>
 * </ul>
 * The paths of the dependencies are those that the window offers. Aggregate functions over several rows aren't tried.
 */
final class PrmRuMethod implements Method {

	private static int databases;

	private final boolean isFamily;
	private RandomCase of;
	private String url;
	/** What is in each node's cell, null where nothing is. A database is made new for each calculation: the plug-in keeps read locks. */
	private String[] values;
	private double[][] answers;
	/** For a family: each person's mother and father, -1 if missing, and the tables of the model */
	private int[][] family;
	private float[] conditional;
	private float[][] noParent;

	PrmRuMethod(boolean isFamily) {
		this.isFamily = isFamily;
	}

	@Override
	public String name() {
		return isFamily ? "prm-ru-family" : "prm-ru";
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
	public RandomCase suited(RandomCase any, Random random) {
		if (!isFamily) {
			return any;
		}
		int people = 3 + random.nextInt(4);
		int k = 2 + random.nextInt(2);
		family = new int[people][2];
		for (int i = 0; i < people; i++) {
			for (int d = 0; d < 2; d++) {
				family[i][d] = i > 0 && random.nextInt(3) > 0 ? random.nextInt(i) : -1;
			}
			if (family[i][1] == family[i][0]) {
				family[i][1] = -1; // nobody is both
			}
		}
		conditional = RandomCase.randomTable(k, k * k * k, random);
		noParent = new float[][] { RandomCase.randomTable(k, k, random), RandomCase.randomTable(k, k, random) };
		int[] states = new int[people];
		int[][] parents = new int[people][];
		float[][] tables = new float[people][];
		for (int i = 0; i < people; i++) {
			states[i] = k;
			int mother = family[i][0];
			int father = family[i][1];
			if (mother >= 0 && father >= 0) {
				parents[i] = new int[] { mother, father };
				tables[i] = conditional;
			} else if (mother >= 0 || father >= 0) {
				int known = mother >= 0 ? 0 : 1;
				parents[i] = new int[] { family[i][known] };
				tables[i] = new float[k * k];
				for (int c = 0; c < k; c++) {
					for (int p = 0; p < k; p++) {
						for (int other = 0; other < k; other++) {
							int m = known == 0 ? p : other;
							int f = known == 0 ? other : p;
							tables[i][c + k * p] += noParent[1 - known][other] * conditional[c + k * m + k * k * f];
						}
					}
				}
			} else {
				// the table of the dependency through which the person is a parent, if only one, else the first
				boolean asMother = false;
				boolean asFather = false;
				for (int j = i + 1; j < people; j++) {
					asMother |= family[j][0] == i;
					asFather |= family[j][1] == i;
				}
				parents[i] = new int[0];
				tables[i] = noParent[asFather && !asMother ? 1 : 0];
			}
		}
		return new RandomCase(states, parents, tables);
	}

	private String table(int node) {
		return isFamily ? "PERSON" : "N" + node;
	}

	@Override
	public void open(RandomCase newCase, Random random) throws Exception {
		of = newCase;
		values = new String[of.states.length];
		calculate(0);
	}

	private String cell(int node) {
		return values[node] == null ? "NULL" : "'" + values[node] + "'";
	}

	/** Makes the database of the case with what is entered now, at {@link #url}. */
	private void create() throws SQLException {
		url = "jdbc:derby:memory:" + name().replace('-', '_') + ++databases;
		List<String> sql = new ArrayList<>();
		if (isFamily) {
			sql.add("CREATE TABLE PERSON (ID VARCHAR(20) NOT NULL PRIMARY KEY, MOTHER VARCHAR(20), FATHER VARCHAR(20), X VARCHAR(20))");
			sql.add("ALTER TABLE PERSON ADD CONSTRAINT FK_M FOREIGN KEY (MOTHER) REFERENCES PERSON (ID)");
			sql.add("ALTER TABLE PERSON ADD CONSTRAINT FK_F FOREIGN KEY (FATHER) REFERENCES PERSON (ID)");
			for (int i = 0; i < of.states.length; i++) {
				String mother = family[i][0] < 0 ? "NULL" : "'r" + family[i][0] + "'";
				String father = family[i][1] < 0 ? "NULL" : "'r" + family[i][1] + "'";
				sql.add("INSERT INTO PERSON VALUES ('r" + i + "', " + mother + ", " + father + ", " + cell(i) + ")");
			}
			for (int s = 0; s < of.states[0]; s++) {
				sql.add("INSERT INTO PERSON VALUES ('other" + s + "', NULL, NULL, 's" + s + "')");
			}
		} else {
			for (int i = 0; i < of.states.length; i++) {
				StringBuilder columns = new StringBuilder("ID VARCHAR(20) NOT NULL PRIMARY KEY, X VARCHAR(20)");
				for (int parent : of.parents[i]) {
					columns.append(", P").append(parent).append(" VARCHAR(20)");
				}
				sql.add("CREATE TABLE N" + i + " (" + columns + ")");
				for (int parent : of.parents[i]) {
					sql.add("ALTER TABLE N" + i + " ADD CONSTRAINT FK_" + i + "_" + parent + " FOREIGN KEY (P" + parent + ") REFERENCES N" + parent + " (ID)");
				}
			}
			for (int i = 0; i < of.states.length; i++) {
				StringBuilder columns = new StringBuilder("ID, X");
				StringBuilder row = new StringBuilder("'r" + i + "', " + cell(i));
				for (int parent : of.parents[i]) {
					columns.append(", P").append(parent);
					row.append(", 'r").append(parent).append('\'');
				}
				sql.add("INSERT INTO N" + i + " (" + columns + ") VALUES (" + row + ")");
				for (int s = 0; s < of.states[i]; s++) {
					sql.add("INSERT INTO N" + i + " (ID, X) VALUES ('other" + s + "', 's" + s + "')");
				}
			}
		}
		try (Connection connection = DriverManager.getConnection(url + ";create=true"); Statement statement = connection.createStatement()) {
			for (String each : sql) {
				statement.executeUpdate(each);
			}
		}
	}

	private void drop() {
		try {
			DriverManager.getConnection(url + ";drop=true");
		} catch (SQLException dropped) {
			// Derby says in an exception that it dropped the database
		}
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) {
		values[node] = "s" + state;
	}

	@Override
	public void takeBack(int node) {
		values[node] = null;
	}

	@Override
	public void clear() throws Exception {
		for (int i = 0; i < of.states.length; i++) {
			takeBack(i);
		}
		calculate(0); // PRM has no network to clear: the next compilation is the look without the observations
	}

	@Override
	public void change(RandomCase to) {
		throw new UnsupportedOperationException();
	}

	@Override
	public void saveAndOpen() {
		throw new UnsupportedOperationException();
	}

	private static Attribute attribute(DBControllerImp db, String table, String column) {
		Table found = db.getRelSchema().findTable(table);
		return new Attribute(found, found.findColumn(column));
	}

	/** @return the path of the window's list that goes through {@code through}, which it names as its columns one after another */
	private static Attribute[] path(DBControllerImp db, Attribute child, Attribute parent, String through) {
		List<String> offered = new ArrayList<>();
		for (Attribute[] path : new PathFinderAlgorithm().getPossiblePaths(db.getRelSchema(), child, parent)) {
			String name = PathFinderAlgorithm.pathToString(path).trim();
			if (name.equals(through)) {
				return path;
			}
			offered.add(name);
		}
		throw new IllegalStateException("no path " + through + " among " + offered);
	}

	private static ProbabilisticNode node(String[] states, String description) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("X");
		node.setDescription(description);
		for (String state : states) {
			node.appendState(state);
		}
		return node;
	}

	/**
	 * @param values the table with the states in the case's order
	 * @param states each variable's states in the order in which the plug-in reads them from the database, which is not sorted; the tables
	 *            of the window follow it. The child is first, then the parents
	 * @return the table for the plug-in
	 */
	private static PotentialTable potential(float[] values, String[] parentRels, String[]... states) {
		ProbabilisticNode child = node(states[0], null);
		PotentialTable table = child.getProbabilityFunction();
		table.addVariable(child);
		for (int i = 0; i < parentRels.length; i++) {
			table.addVariable(node(states[i + 1], parentRels[i]));
		}
		for (int cell = 0; cell < values.length; cell++) {
			int rest = cell;
			int index = 0;
			int step = 1;
			for (String[] each : states) {
				index += step * Integer.parseInt(each[rest % each.length].substring(1));
				rest /= each.length;
				step *= each.length;
			}
			table.setValue(cell, values[index]);
		}
		return table;
	}

	private PrmController model(DBControllerImp db) {
		PrmController prm = new PrmController();
		if (isFamily) {
			Attribute type = attribute(db, "PERSON", "X");
			String[] rels = new String[2];
			for (int d = 0; d < 2; d++) {
				ParentRel rel = new ParentRel(type, type);
				rel.setPath(path(db, type, type, "PERSON.X PERSON.ID PERSON." + (d == 0 ? "MOTHER" : "FATHER") + " PERSON.X"));
				rel.setAggregateFunction(AggregateFunctionName.values()[0]);
				prm.addParent(rel);
				rels[d] = rel.getIdRelationsShip();
			}
			String[] states = db.getPossibleValues(type);
			prm.setCPD(type, new PotentialTable[] { potential(noParent[0], new String[0], states), potential(noParent[1], new String[0], states),
					potential(conditional, rels, states, states, states) });
			return prm;
		}
		for (int i = 0; i < of.states.length; i++) {
			Attribute child = attribute(db, "N" + i, "X");
			int count = of.parents[i].length;
			String[] rels = new String[count];
			String[][] states = new String[count + 1][];
			states[0] = db.getPossibleValues(child);
			for (int d = 0; d < count; d++) {
				int p = of.parents[i][d];
				Attribute parent = attribute(db, "N" + p, "X");
				ParentRel rel = new ParentRel(parent, child);
				rel.setPath(path(db, child, parent, "N" + p + ".X N" + p + ".ID N" + i + ".P" + p + " N" + i + ".X"));
				rel.setAggregateFunction(AggregateFunctionName.values()[0]);
				prm.addParent(rel);
				rels[d] = rel.getIdRelationsShip();
				states[d + 1] = db.getPossibleValues(parent);
			}
			prm.setCPD(child, potential(of.tables[i], rels, states));
		}
		return prm;
	}

	@Override
	public Shown calculate(long samples) throws Refused {
		answers = new double[of.states.length][];
		DBControllerImp db = new DBControllerImp();
		try {
			create();
			db.init(url);
			PrmController prm = model(db);
			for (int i = 0; i < of.states.length; i++) {
				if (answers[i] != null) {
					continue;
				}
				Table table = db.getRelSchema().findTable(table(i));
				ProbabilisticNetwork network;
				try {
					network = (ProbabilisticNetwork) new PrmCompiler(prm, db).compile(table, table.findColumn("ID"), "r" + i, table.findColumn("X"), null);
				} catch (Exception error) {
					throw new Refused(error);
				}
				for (int other = i; other < of.states.length; other++) {
					Node node = network.getNode(table(other) + " r" + other + " X");
					if (node != null) {
						ProbabilisticNode variable = (ProbabilisticNode) node;
						answers[other] = new double[variable.getStatesSize()];
						for (int s = 0; s < answers[other].length; s++) {
							answers[other][Integer.parseInt(variable.getStateAt(s).substring(1))] = variable.getMarginalAt(s);
						}
					}
				}
				if (answers[i] == null) {
					throw new IllegalStateException("PRM (RU) built no node for " + table(i) + " r" + i);
				}
			}
		} catch (Refused | RuntimeException error) {
			throw error;
		} catch (Exception error) {
			throw new IllegalStateException(error);
		} finally {
			db.end();
			drop();
		}
		return shown();
	}

	@Override
	public Shown shown() {
		return new Shown(answers, null, 0);
	}

	@Override
	public String describe() {
		if (!isFamily) {
			return "";
		}
		StringBuilder ret = new StringBuilder("  mother and father of each person:");
		for (int[] each : family) {
			ret.append(' ').append(each[0]).append(',').append(each[1]);
		}
		return ret.append("\n  table of no mother ").append(java.util.Arrays.toString(noParent[0])).append(", of no father ")
				.append(java.util.Arrays.toString(noParent[1])).append("\n  table of the type ").append(java.util.Arrays.toString(conditional))
				.append('\n').toString();
	}
}
