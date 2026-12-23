package unbbayes.learning.mebn.sample;

import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Writes sampled worlds as relational tables in the loader's format (#1715, a CSV folder with {@code database.json}), by the link-table rule of
 * the evaluation plan (section 2.3), and writes the conditionals that the comparison report (E2, #2581) checks learned tables against (#1911).
 * <p>
 * The tables:
 * <ul>
 * <li>one table per entity type of the population, named after the type, with a key column {@code id};</li>
 * <li>a sampled variable of one entity is a column of its entity's table;</li>
 * <li>a relation given as data with one argument and an entity as value (rule V2) is a foreign key column of its argument's table, named after
 * the relation;</li>
 * <li>a true-or-false variable of one entity given as data (a gate or subclass, which contexts read) is a column of its entity's table;</li>
 * <li>a relation given as data with two arguments and a true-or-false value (rule V3) is a table of its true pairs, named after the relation, with
 * a foreign key to each entity;</li>
 * <li>a sampled variable of two or more entities is a column of the table of their tuples (V4), named after the argument types joined by
 * {@code _} ({@code Object_TimeStep}), with a foreign key to each entity; it is written for the tuples UnBBayes grounded, and a tuple that another
 * variable of the same table has but this one lacks is left blank (the loader's {@code missing}).</li>
 * </ul>
 * Several worlds go into one database as disjoint copies: entity {@code o1} of world 2 is the row {@code 2:o1}. Worlds are independent, so the
 * copies are independent too, and {@code mebn-learning learn} reads them as one data set.
 * <p>
 * Beside the tables, {@code conditionals.jsonl} has one line per sampled ground node per world:
 * {@code {"world", "resident", "arguments", "state", "p"}}, where the arguments are spelled as in the population and {@code p} is the table row the
 * state was drawn from, as float32 values (agreed with E2: rows are compared within 1e-6). Kept nodes (given relations) get no line.
 * {@code states.json} gives each sampled resident's states in table order. Every file is written the same way for the same input: keys are sorted
 * and nothing depends on time.
 */
public final class TableWriter {

	/** The name of the key column of every table. */
	public static final String KEY = "id";

	private TableWriter() {
	}

	/** One table being built: its foreign key columns, its attribute columns and its rows by key. */
	private static final class Table {
		final Map<String, String> foreignKeys = new LinkedHashMap<String, String>(); // column -> referenced type
		final List<String> attributes = new ArrayList<String>();
		final Map<String, Map<String, String>> rows; // row key -> column -> value

		Table(boolean sorted) {
			rows = sorted ? new TreeMap<String, Map<String, String>>() : new LinkedHashMap<String, Map<String, String>>();
		}

		void attribute(String column) {
			if (!attributes.contains(column)) {
				attributes.add(column);
			}
		}

		Map<String, String> row(String key) {
			Map<String, String> row = rows.get(key);
			if (row == null) {
				row = new HashMap<String, String>();
				rows.put(key, row);
			}
			return row;
		}
	}

	/**
	 * Writes the database, the conditionals and the states of {@code worlds} into {@code out}.
	 *
	 * @param ground the grounded world the samples come from
	 * @param population the population it was grounded for
	 * @param worlds the sampled worlds ({@link ForwardSampler#sample(ProbabilisticNetwork, Map, long, int)})
	 * @param given the given relations by ground node name ({@link Grounder#givenStates})
	 * @param out the folder to write; created if needed
	 * @throws IllegalArgumentException when a sampled variable has no argument, an entity name is used by two types, a given relation has none of
	 *                                  the shapes above, or two tables would have the same name
	 * @throws IOException when a file cannot be written
	 */
	public static void write(GroundWorld ground, Population population, List<Map<String, String>> worlds, Map<String, String> given, File out)
			throws IOException {
		write(java.util.Collections.nCopies(worlds.size(), ground), population, worlds, java.util.Collections.nCopies(worlds.size(), given), out);
	}

	/**
	 * Like {@link #write(GroundWorld, Population, List, Map, File)}, with a grounded world of its own for each world: the two-pass sampler grounds
	 * each world's second pass anew, since its network depends on the first pass's draws (#2741).
	 *
	 * @param grounds    world {@code k}'s grounded world at index {@code k}
	 * @param population the population they were grounded for
	 * @param worlds     the sampled worlds
	 * @param givens     world {@code k}'s given relations by its ground node names, at index {@code k}
	 * @param out        the folder to write; created if needed
	 * @throws IllegalArgumentException as the other form says, or when the lists' sizes differ
	 * @throws IOException              when a file cannot be written
	 */
	public static void write(List<GroundWorld> grounds, Population population, List<Map<String, String>> worlds, List<Map<String, String>> givens,
			File out) throws IOException {
		if (grounds.size() != worlds.size() || givens.size() != worlds.size()) {
			throw new IllegalArgumentException(worlds.size() + " worlds, " + grounds.size() + " grounded worlds and " + givens.size() + " given maps");
		}
		Names names = new Names(population);
		List<List<ProbabilisticNode>> sampled = new ArrayList<List<ProbabilisticNode>>();
		for (int k = 0; k < worlds.size(); k++) {
			sampled.add(sampledNodes(grounds.get(k).getNetwork(), givens.get(k)));
		}
		Map<String, Table> tables = new TreeMap<String, Table>();
		for (String type : population.getEntities().keySet()) {
			Table t = new Table(false);
			for (int k = 0; k < worlds.size(); k++) {
				for (String name : population.getEntities().get(type)) {
					t.row(rowKey(k, name)); // every entity is a row, with or without values
				}
			}
			tables.put(type, t);
		}
		addGivenRelations(tables, population, names, worlds.size());
		for (int k = 0; k < worlds.size(); k++) {
			addSampledVariables(tables, grounds.get(k), sampled.get(k), names, k, worlds.get(k));
		}
		Files.createDirectories(out.toPath());
		for (Map.Entry<String, Table> e : tables.entrySet()) {
			writeCsv(new File(out, e.getKey() + ".csv"), e.getValue());
		}
		writeText(new File(out, "database.json"), databaseJson(tables));
		writeConditionals(new File(out, "conditionals.jsonl"), grounds, sampled, names, worlds);
		writeText(new File(out, "states.json"), statesJson(grounds, sampled));
	}

	/** The nodes that are drawn, not kept, in sampling order. */
	static List<ProbabilisticNode> sampledNodes(ProbabilisticNetwork net, Map<String, String> given) {
		java.util.Set<String> kept = new java.util.HashSet<String>();
		for (String key : given.keySet()) {
			kept.add(key.toUpperCase());
		}
		List<ProbabilisticNode> out = new ArrayList<ProbabilisticNode>();
		for (Node n : ForwardSampler.order(net)) {
			ProbabilisticNode p = (ProbabilisticNode) n;
			if (!kept.contains(n.getName().toUpperCase()) && !p.hasEvidence()) {
				out.add(p);
			}
		}
		return out;
	}

	/** Rules V2 and V3 and gates: a foreign key column, a table of true pairs, or a true-or-false column. */
	private static void addGivenRelations(Map<String, Table> tables, Population population, Names names, int worlds) {
		for (Population.Relation r : population.getRelations()) {
			boolean truth = "true".equals(r.getValue()) || "false".equals(r.getValue());
			if (r.getArgs().size() == 1 && !truth) {
				String argType = names.type(r.getArgs().get(0));
				String valueType = names.type(r.getValue());
				Table t = tables.get(argType);
				String previous = t.foreignKeys.put(r.getNode(), valueType);
				if (previous != null && !previous.equals(valueType)) {
					throw new IllegalArgumentException(r.getNode() + " points at both " + previous + " and " + valueType);
				}
				for (int k = 0; k < worlds; k++) {
					t.row(rowKey(k, r.getArgs().get(0))).put(r.getNode(), rowKey(k, r.getValue()));
				}
			} else if (r.getArgs().size() == 1) {
				Table t = tables.get(names.type(r.getArgs().get(0)));
				t.attribute(r.getNode());
				for (int k = 0; k < worlds; k++) {
					t.row(rowKey(k, r.getArgs().get(0))).put(r.getNode(), r.getValue());
				}
			} else if (r.getArgs().size() == 2 && truth) {
				Table t = tupleTable(tables, r.getNode(), types(names, r.getArgs()));
				if ("true".equals(r.getValue())) {
					for (int k = 0; k < worlds; k++) {
						tupleRow(t, k, r.getArgs());
					}
				}
			} else {
				throw new IllegalArgumentException(r + " is neither a relation to one entity (rule V2), a gate of one entity, nor a true-or-false "
						+ "relation of two entities (rule V3), so it has no table");
			}
		}
	}

	/** A sampled variable of one entity is a column of its table; of several, a column of the table of their tuples. */
	private static void addSampledVariables(Map<String, Table> tables, GroundWorld ground, List<ProbabilisticNode> sampled, Names names, int k,
			Map<String, String> world) {
		for (ProbabilisticNode node : sampled) {
			GroundWorld.Variable v = variable(ground, node);
			List<String> args = names.canonical(v.getArgs());
			if (args.isEmpty()) {
				throw new IllegalArgumentException(node.getName() + " has no argument, so no table has a row for it");
			}
			Table t;
			if (args.size() == 1) {
				t = tables.get(names.type(args.get(0)));
			} else {
				List<String> types = types(names, args);
				t = tupleTable(tables, String.join("_", types), types);
			}
			t.attribute(v.getResident());
			Map<String, String> row = args.size() == 1 ? t.row(rowKey(k, args.get(0))) : tupleRow(t, k, args);
			row.put(v.getResident(), world.get(node.getName()));
		}
	}

	/** The table of tuples named {@code name} over {@code types}, made if missing; its foreign key columns are named after the types. */
	private static Table tupleTable(Map<String, Table> tables, String name, List<String> types) {
		Map<String, String> keys = tupleColumns(types);
		Table t = tables.get(name);
		if (t == null) {
			t = new Table(true);
			t.foreignKeys.putAll(keys);
			tables.put(name, t);
		} else if (!t.foreignKeys.equals(keys)) {
			throw new IllegalArgumentException("Two tables would be called " + name);
		}
		return t;
	}

	/** Foreign key column names for a tuple of types: the type's name, numbered from 1 when a type comes twice ({@code Person_1}, {@code Person_2}). */
	static Map<String, String> tupleColumns(List<String> types) {
		boolean repeated = new java.util.HashSet<String>(types).size() < types.size();
		Map<String, String> keys = new LinkedHashMap<String, String>();
		for (int i = 0; i < types.size(); i++) {
			keys.put(repeated ? types.get(i) + "_" + (i + 1) : types.get(i), types.get(i));
		}
		return keys;
	}

	/** The row of a tuple in world {@code k}, with its foreign keys filled in; its key is the entities' keys joined by {@code |}. */
	private static Map<String, String> tupleRow(Table t, int k, List<String> args) {
		List<String> keys = new ArrayList<String>();
		for (String a : args) {
			keys.add(rowKey(k, a));
		}
		Map<String, String> row = t.row(String.join("|", keys));
		int i = 0;
		for (String column : t.foreignKeys.keySet()) {
			row.put(column, keys.get(i++));
		}
		return row;
	}

	private static List<String> types(Names names, List<String> args) {
		List<String> types = new ArrayList<String>();
		for (String a : args) {
			types.add(names.type(a));
		}
		return types;
	}

	private static GroundWorld.Variable variable(GroundWorld ground, ProbabilisticNode node) {
		GroundWorld.Variable v = ground.variable(node.getName());
		if (v == null) {
			throw new IllegalStateException(node.getName() + " is in the ground network but not in the SSBN's node list");
		}
		return v;
	}

	/** The key of entity {@code name} in world {@code k}. */
	static String rowKey(int k, String name) {
		return k + ":" + name;
	}

	/** Entity names as the population spells them, and their types. PowerLoom upper-cases some names, so lookups ignore case. */
	static final class Names {
		private final Map<String, String> canonical = new HashMap<String, String>(); // upper case -> population spelling
		private final Map<String, String> types = new HashMap<String, String>(); // population spelling -> type

		Names(Population population) {
			for (Map.Entry<String, List<String>> e : population.getEntities().entrySet()) {
				for (String name : e.getValue()) {
					String previous = canonical.put(name.toUpperCase(), name);
					if (previous != null) {
						throw new IllegalArgumentException("The entity name " + name + " is used twice (names are compared without case)");
					}
					types.put(name, e.getKey());
				}
			}
		}

		String canonical(String name) {
			String c = canonical.get(name.toUpperCase());
			if (c == null) {
				throw new IllegalArgumentException("The population has no entity " + name);
			}
			return c;
		}

		List<String> canonical(List<String> names) {
			List<String> out = new ArrayList<String>();
			for (String n : names) {
				out.add(canonical(n));
			}
			return out;
		}

		String type(String name) {
			return types.get(canonical(name));
		}
	}

	private static void writeCsv(File file, Table t) throws IOException {
		List<String> columns = new ArrayList<String>();
		columns.add(KEY);
		columns.addAll(t.foreignKeys.keySet());
		columns.addAll(t.attributes);
		StringBuilder b = new StringBuilder();
		line(b, columns);
		for (Map.Entry<String, Map<String, String>> e : t.rows.entrySet()) {
			List<String> cells = new ArrayList<String>();
			cells.add(e.getKey());
			for (String c : columns.subList(1, columns.size())) {
				String v = e.getValue().get(c);
				cells.add(v == null ? "" : v);
			}
			line(b, cells);
		}
		writeText(file, b.toString());
	}

	/** One CSV line; a cell with a comma, a quote or a line break is quoted. */
	private static void line(StringBuilder b, List<String> cells) {
		for (int i = 0; i < cells.size(); i++) {
			String c = cells.get(i);
			if (i > 0) {
				b.append(',');
			}
			if (c.indexOf(',') >= 0 || c.indexOf('"') >= 0 || c.indexOf('\n') >= 0 || c.indexOf('\r') >= 0) {
				b.append('"').append(c.replace("\"", "\"\"")).append('"');
			} else {
				b.append(c);
			}
		}
		b.append('\n');
	}

	/** The schema file: every table keyed by {@code id}, attributes declared categorical (states are names, never numbers), and the foreign keys. */
	static String databaseJson(Map<String, Table> tables) {
		StringBuilder b = new StringBuilder("{\n  \"name\": \"sampled\",\n  \"tables\": {");
		boolean first = true;
		List<String[]> foreignKeys = new ArrayList<String[]>();
		for (Map.Entry<String, Table> e : tables.entrySet()) {
			b.append(first ? "\n" : ",\n").append("    ").append(json(e.getKey())).append(": {\"primary_key\": [\"").append(KEY).append("\"], \"columns\": {");
			first = false;
			List<String> attributes = new ArrayList<String>(e.getValue().attributes);
			Collections.sort(attributes);
			for (int i = 0; i < attributes.size(); i++) {
				b.append(i > 0 ? ", " : "").append(json(attributes.get(i))).append(": \"categorical\"");
			}
			b.append("}}");
			for (Map.Entry<String, String> fk : e.getValue().foreignKeys.entrySet()) {
				foreignKeys.add(new String[] { e.getKey(), fk.getKey(), fk.getValue() });
			}
		}
		b.append("\n  },\n  \"foreign_keys\": [");
		for (int i = 0; i < foreignKeys.size(); i++) {
			String[] fk = foreignKeys.get(i);
			b.append(i > 0 ? ",\n" : "\n").append("    {\"table\": ").append(json(fk[0])).append(", \"columns\": [").append(json(fk[1]))
					.append("], \"references\": ").append(json(fk[2])).append("}");
		}
		b.append(foreignKeys.isEmpty() ? "]\n}\n" : "\n  ]\n}\n");
		return b.toString();
	}

	private static void writeConditionals(File file, List<GroundWorld> grounds, List<List<ProbabilisticNode>> sampled, Names names,
			List<Map<String, String>> worlds) throws IOException {
		try (Writer w = new OutputStreamWriter(Files.newOutputStream(file.toPath()), StandardCharsets.UTF_8)) {
			for (int k = 0; k < worlds.size(); k++) {
				for (ProbabilisticNode node : sampled.get(k)) {
					GroundWorld.Variable v = variable(grounds.get(k), node);
					StringBuilder b = new StringBuilder("{\"world\": ").append(k).append(", \"resident\": ").append(json(v.getResident()))
							.append(", \"arguments\": [");
					List<String> args = names.canonical(v.getArgs());
					for (int i = 0; i < args.size(); i++) {
						b.append(i > 0 ? ", " : "").append(json(args.get(i)));
					}
					b.append("], \"state\": ").append(json(worlds.get(k).get(node.getName()))).append(", \"p\": [");
					double[] row = ForwardSampler.row(node, worlds.get(k));
					for (int s = 0; s < row.length; s++) {
						b.append(s > 0 ? ", " : "").append(Float.toString((float) row[s]));
					}
					w.write(b.append("]}\n").toString());
				}
			}
		}
	}

	/** Each sampled resident's states, in table order; every ground node of a resident must have the same states. */
	static String statesJson(GroundWorld ground, List<ProbabilisticNode> sampled) {
		return statesJson(java.util.Collections.singletonList(ground), java.util.Collections.singletonList(sampled));
	}

	/** {@link #statesJson(GroundWorld, List)} over every world's grounded world: a resident must have the same states in all of them. */
	static String statesJson(List<GroundWorld> grounds, List<List<ProbabilisticNode>> sampledByWorld) {
		Map<String, List<String>> states = new TreeMap<String, List<String>>();
		for (int k = 0; k < grounds.size(); k++) {
			GroundWorld ground = grounds.get(k);
			for (ProbabilisticNode node : sampledByWorld.get(k)) {
				List<String> mine = new ArrayList<String>();
				for (int s = 0; s < node.getStatesSize(); s++) {
					mine.add(node.getStateAt(s));
				}
				String resident = variable(ground, node).getResident();
				List<String> previous = states.put(resident, mine);
				if (previous != null && !previous.equals(mine)) {
					throw new IllegalStateException(resident + " has states " + previous + " in one ground node and " + mine + " in " + node.getName());
				}
			}
		}
		StringBuilder b = new StringBuilder("{");
		boolean first = true;
		for (Map.Entry<String, List<String>> e : states.entrySet()) {
			b.append(first ? "\n" : ",\n").append("  ").append(json(e.getKey())).append(": [");
			first = false;
			for (int i = 0; i < e.getValue().size(); i++) {
				b.append(i > 0 ? ", " : "").append(json(e.getValue().get(i)));
			}
			b.append("]");
		}
		return b.append(states.isEmpty() ? "}\n" : "\n}\n").toString();
	}

	/** A JSON string literal. */
	static String json(String s) {
		StringBuilder b = new StringBuilder("\"");
		for (char c : s.toCharArray()) {
			switch (c) {
			case '"':
				b.append("\\\"");
				break;
			case '\\':
				b.append("\\\\");
				break;
			case '\n':
				b.append("\\n");
				break;
			case '\r':
				b.append("\\r");
				break;
			case '\t':
				b.append("\\t");
				break;
			default:
				if (c < 0x20) {
					b.append(String.format("\\u%04x", (int) c));
				} else {
					b.append(c);
				}
			}
		}
		return b.append('"').toString();
	}

	private static void writeText(File file, String text) throws IOException {
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}
}
