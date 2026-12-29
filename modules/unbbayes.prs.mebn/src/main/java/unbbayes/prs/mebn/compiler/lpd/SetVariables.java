package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;

/** What a script's sets ask about, whichever language it is in (#4192). All names are in lower case. */
public final class SetVariables {

	/** A parent that the script reads. */
	public static final class Read {
		/** without the prefix of its MFrag */
		public final String parent;
		/** its arguments as written; null in the old language, where a parent stands for all its instances */
		public final List<String> arguments;

		Read(String parent, List<String> arguments) {
			this.parent = parent;
			this.arguments = arguments;
		}
	}

	/** A set that is in no other one, with the sets inside it. */
	public static final class Outermost {
		/** the variables of the outermost set */
		public final Set<String> first = new LinkedHashSet<String>();
		/** the variables of all of them */
		public final Set<String> all = new LinkedHashSet<String>();
		/** the variables that the script gives a type, as {@code x in Crew} */
		public final Set<String> typed = new HashSet<String>();
		/** the names that stand for themselves, as {@code c} in {@code c = C1} */
		public final Set<String> compared = new HashSet<String>();
		/** the parents that they read */
		public final List<Read> reads = new ArrayList<Read>();
		/** whether a set has a variable that none of its parents has: its entities come from any other parent */
		public boolean isFindingEntities;
	}

	private final Set<String> own;
	private final Collection<String> parents;
	private final List<Outermost> sets = new ArrayList<Outermost>();
	private final List<Read> outside = new ArrayList<Read>();
	private boolean countingParents;
	private int most;
	/** the set around the part that is read now, null outside */
	private Outermost now;
	/** the variables that a parent of the innermost set has */
	private Set<String> withParent = new HashSet<String>();

	private SetVariables(Set<String> own, Collection<String> parents) {
		this.own = own;
		this.parents = parents;
	}

	/**
	 * @param script  a node's script; null for none
	 * @param own     the node's own arguments, in lower case; they don't count, because they have a single entity
	 * @param parents the names of the parents, in lower case and without the prefix of an MFrag
	 * @return its sets; none if the script has errors
	 */
	public static SetVariables of(String script, Set<String> own, Collection<String> parents) {
		SetVariables all = new SetVariables(own, parents);
		if (Lpd2Parser.isLpd2(script)) {
			Lpd2Tree.Script tree = Lpd2Parser.parse(script).getScript();
			if (tree != null) {
				all.in(tree.body, new HashSet<String>());
			}
		} else if (script != null && !script.trim().isEmpty()) {
			LpdTree.Script tree = LpdParser.parse(script).getScript();
			if (tree != null) {
				all.in(tree.body);
			}
		}
		return all;
	}

	/** @return the largest number of variables that a set has together with the sets around it; 0 if there is no set, or if the script has errors */
	public static int most(String script, Set<String> own) {
		return of(script, own, Collections.<String>emptySet()).most;
	}

	/** @return the outermost sets */
	public List<Outermost> getSets() {
		return Collections.unmodifiableList(sets);
	}

	/** @return the parents that are read outside of all sets */
	public List<Read> getOutside() {
		return Collections.unmodifiableList(outside);
	}

	/** @return whether the script uses the number of parents */
	public boolean isCountingParents() {
		return countingParents;
	}

	private static String lower(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	private void read(String name, List<String> arguments) {
		(now == null ? outside : now.reads).add(new Read(lower(name), arguments));
		if (arguments != null) {
			withParent.addAll(arguments);
		}
	}

	private void in(LpdTree.Body body) {
		if (body instanceof LpdTree.Let) {
			((LpdTree.Let) body).entries.forEach(entry -> in(entry.value));
			in(((LpdTree.Let) body).body);
		} else if (body instanceof LpdTree.Row) {
			((LpdTree.Row) body).entries.forEach(entry -> in(entry.value));
		} else if (body instanceof LpdTree.Case) {
			for (LpdTree.Arm arm : ((LpdTree.Case) body).arms) {
				now = new Outermost();
				for (String name : arm.guard.varset) {
					add(name, now.first);
				}
				now.all.addAll(now.first);
				most = Math.max(most, now.all.size());
				sets.add(now);
				in(arm.guard.head);
				now = null;
				in(arm.body);
			}
			in(((LpdTree.Case) body).otherwise);
		}
	}

	/** A condition or a value of the old language. */
	private void in(LpdTree.Node at) {
		if (at instanceof LpdTree.And) {
			((LpdTree.And) at).operands.forEach(this::in);
		} else if (at instanceof LpdTree.Or) {
			((LpdTree.Or) at).operands.forEach(this::in);
		} else if (at instanceof LpdTree.Not) {
			in(((LpdTree.Not) at).operand);
		} else if (at instanceof LpdTree.Compare) {
			in(((LpdTree.Compare) at).left);
			in(((LpdTree.Compare) at).right);
		} else if (at instanceof LpdTree.Name) {
			String name = ((LpdTree.Name) at).name;
			if (parents.contains(lower(name))) {
				read(name, null);
			} else {
				now.compared.add(lower(name));
			}
		} else if (at instanceof LpdTree.Cardinality) {
			countingParents |= ((LpdTree.Cardinality) at).varset.isEmpty();
		} else if (at instanceof LpdTree.Negate) {
			in(((LpdTree.Negate) at).operand);
		} else if (at instanceof LpdTree.Binary) {
			in(((LpdTree.Binary) at).left);
			in(((LpdTree.Binary) at).right);
		} else if (at instanceof LpdTree.Call) {
			((LpdTree.Call) at).args.forEach(this::in);
		}
	}

	private void add(String name, Set<String> variables) {
		String lower = lower(name);
		if (!own.contains(lower)) {
			variables.add(lower);
		}
	}

	/** @param around the variables of the sets around this part */
	private void in(LpdTree.Node at, Set<String> around) {
		if (at instanceof Lpd2Tree.Block) {
			for (Lpd2Tree.Let let : ((Lpd2Tree.Block) at).lets) {
				in(let.value, around);
			}
			in(((Lpd2Tree.Block) at).distribution, around);
		} else if (at instanceof Lpd2Tree.Case) {
			for (Lpd2Tree.Arm arm : ((Lpd2Tree.Case) at).arms) {
				in(arm.guard, around);
				in(arm.body, around);
			}
			in(((Lpd2Tree.Case) at).otherwise, around);
		} else if (at instanceof Lpd2Tree.Row) {
			for (Lpd2Tree.Entry entry : ((Lpd2Tree.Row) at).entries) {
				in(entry.value, around);
			}
		} else if (at instanceof Lpd2Tree.Noisy) {
			in(((Lpd2Tree.Noisy) at).leak, around);
			for (Lpd2Tree.Cause cause : ((Lpd2Tree.Noisy) at).causes) {
				set(cause.variables, around, cause.where, cause.guard, cause.effect);
			}
		} else if (at instanceof Lpd2Tree.Bins) {
			for (Lpd2Tree.Bin bin : ((Lpd2Tree.Bins) at).bins) {
				in(bin.probability, around);
			}
		} else if (at instanceof Lpd2Tree.Value) {
			in(((Lpd2Tree.Value) at).expression, around);
		} else if (at instanceof Lpd2Tree.Quantified) {
			Lpd2Tree.Set set = ((Lpd2Tree.Quantified) at).set;
			set(set.variables, around, set.where, set.head);
		} else if (at instanceof Aggregated) {
			Lpd2Tree.Set set = ((Aggregated) at).set;
			set(set.variables, around, set.where, set.head);
		} else if (at instanceof LpdTree.And) {
			for (LpdTree.Node operand : ((LpdTree.And) at).operands) {
				in(operand, around);
			}
		} else if (at instanceof LpdTree.Or) {
			for (LpdTree.Node operand : ((LpdTree.Or) at).operands) {
				in(operand, around);
			}
		} else if (at instanceof LpdTree.Not) {
			in(((LpdTree.Not) at).operand, around);
		} else if (at instanceof Lpd2Tree.Compare) {
			in(((Lpd2Tree.Compare) at).left, around);
			in(((Lpd2Tree.Compare) at).right, around);
		} else if (at instanceof LpdTree.Negate) {
			in(((LpdTree.Negate) at).operand, around);
		} else if (at instanceof LpdTree.Binary) {
			in(((LpdTree.Binary) at).left, around);
			in(((LpdTree.Binary) at).right, around);
		} else if (at instanceof Lpd2Tree.Holds) {
			in(((Lpd2Tree.Holds) at).parent, around);
		} else if (at instanceof Application) {
			Application application = (Application) at;
			if (parents.contains(lower(application.name)) && application.args.stream().allMatch(each -> each != null && each.value instanceof LpdTree.NameValue)) {
				List<String> arguments = new ArrayList<String>();
				application.args.forEach(each -> arguments.add(lower(((LpdTree.NameValue) each.value).name)));
				read(application.name, arguments);
				return;
			}
			for (Argument argument : application.args) {
				in(argument == null ? null : argument.value, around);
			}
		} else if (at instanceof LpdTree.NameValue) {
			if (now != null) {
				now.compared.add(lower(((LpdTree.NameValue) at).name));
			}
		} else if (at instanceof Lpd2Tree.ParentCount) {
			countingParents = true;
		} else if (at instanceof Lpd2Tree.ListLiteral) {
			for (LpdTree.Node item : ((Lpd2Tree.ListLiteral) at).items) {
				in(item, around);
			}
		}
	}

	private void set(List<Variable> variables, Set<String> around, LpdTree.Node... parts) {
		Set<String> mine = new LinkedHashSet<String>(), all = new HashSet<String>(around), outer = withParent;
		for (Variable variable : variables) {
			add(variable.name, mine);
		}
		all.addAll(mine);
		most = Math.max(most, all.size());
		boolean isOutermost = now == null && !mine.isEmpty();
		if (isOutermost) {
			now = new Outermost();
			now.first.addAll(mine);
			sets.add(now);
		}
		if (now != null) {
			now.all.addAll(mine);
			variables.stream().filter(variable -> variable.type != null).forEach(variable -> now.typed.add(lower(variable.name)));
		}
		withParent = new HashSet<String>();
		for (LpdTree.Node part : parts) {
			in(part, all);
		}
		if (now != null) {
			now.isFindingEntities |= !withParent.containsAll(mine);
		}
		withParent = outer;
		if (isOutermost) {
			now = null;
		}
	}
}
