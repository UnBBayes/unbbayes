package unbbayes.prs.mebn.prowl2.procurement;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Edge;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;

/**
 * A small builder over the public API of the MEBN classes, so that an MTheory reads as a list of MFrags (issue #1983).
 * It follows what the learner's exporter does (unbbayes.learning.mebn.TheoryExporter), for PR-OWL 2.
 */
final class MTheoryDsl {

	final MultiEntityBayesianNetwork mebn;

	MTheoryDsl(String name) {
		mebn = new MultiEntityBayesianNetwork(name);
	}

	MTheoryDsl(MultiEntityBayesianNetwork existing) {
		mebn = existing;
	}

	/** An entity type under the root entity. */
	ObjectEntity type(String name) {
		try {
			ObjectEntity e = mebn.getObjectEntityContainer().createObjectEntity(name,
					mebn.getObjectEntityContainer().getRootObjectEntity());
			mebn.getNamesUsed().add(name);
			return e;
		} catch (Exception e) {
			throw new IllegalStateException("entity type " + name, e);
		}
	}

	MFrag mfrag(String name) {
		MFrag m = new MFrag(name, mebn);
		mebn.getNamesUsed().add(name);
		mebn.addDomainMFrag(m);
		return m;
	}

	OrdinaryVariable ov(MFrag mfrag, String name, String type) {
		OrdinaryVariable v = new OrdinaryVariable(name, mebn.getObjectEntityContainer().getObjectEntityByName(type).getType(), mfrag);
		mfrag.addOrdinaryVariable(v);
		return v;
	}

	/** A resident node with the given arguments; states are set by {@link #bool}, {@link #states} or {@link #entity}. */
	ResidentNode resident(MFrag mfrag, String name, OrdinaryVariable... args) {
		ResidentNode node = new ResidentNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		mfrag.addResidentNode(node);
		try {
			for (OrdinaryVariable a : args) {
				node.addArgument(a, true);
			}
		} catch (Exception e) {
			throw new IllegalStateException("arguments of " + name, e);
		}
		return node;
	}

	ResidentNode bool(ResidentNode node) {
		node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
		return node;
	}

	/** Categorical states named {@code node_state}, so that two nodes never share a state name. */
	List<String> states(ResidentNode node, String... names) {
		node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		List<String> full = new ArrayList<String>();
		for (String n : names) {
			String state = node.getName() + "_" + n;
			CategoricalStateEntity value = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state);
			mebn.getNamesUsed().add(state);
			node.addPossibleValueLink(value);
			value.addNodeToListIsPossibleValueOf(node);
			full.add(state);
		}
		return full;
	}

	/** A node whose value is an entity of {@code target}. */
	ResidentNode entity(ResidentNode node, String target) {
		ObjectEntity t = mebn.getObjectEntityContainer().getObjectEntityByName(target);
		node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
		node.addPossibleValueLink(t);
		t.addNodeToListIsPossibleValueOf(node);
		return node;
	}

	/** An input node that stands for {@code parent} on the given variables, with the edge to {@code child}. */
	InputNode input(MFrag mfrag, ResidentNode child, ResidentNode parent, String name, OrdinaryVariable... args) {
		InputNode input = new InputNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		mfrag.addInputNode(input);
		try {
			input.setInputInstanceOf(parent);
			for (int i = 0; i < args.length; i++) {
				input.getResidentNodePointer().addOrdinaryVariable(args[i], i);
			}
			mfrag.addEdge(new Edge(input, child));
		} catch (Exception e) {
			throw new IllegalStateException("input " + name, e);
		}
		return input;
	}

	/** The context node {@code target = relation(args...)}. */
	ContextNode ctxEquals(MFrag mfrag, String name, OrdinaryVariable target, ResidentNode relation, OrdinaryVariable... args) {
		BuiltInRV equalTo = new BuiltInRVEqualTo();
		ContextNode ctx = new ContextNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		NodeFormulaTree root = new NodeFormulaTree(equalTo.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equalTo);
		root.setMnemonic(equalTo.getMnemonic());
		root.addChild(new NodeFormulaTree(target.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, target));
		root.addChild(pointer(ctx, relation, args));
		ctx.setFormulaTree(root);
		mfrag.addContextNode(ctx);
		return ctx;
	}

	/** The context node {@code relation(args...)}, a true-or-false fact. */
	ContextNode ctxHolds(MFrag mfrag, String name, ResidentNode relation, OrdinaryVariable... args) {
		ContextNode ctx = new ContextNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		ctx.setFormulaTree(pointer(ctx, relation, args));
		mfrag.addContextNode(ctx);
		return ctx;
	}

	/** The context node {@code not(a = b)}. */
	ContextNode ctxDifferent(MFrag mfrag, String name, OrdinaryVariable a, OrdinaryVariable b) {
		BuiltInRV not = new BuiltInRVNot();
		BuiltInRV equalTo = new BuiltInRVEqualTo();
		ContextNode ctx = new ContextNode(name, mfrag);
		mebn.getNamesUsed().add(name);
		NodeFormulaTree root = new NodeFormulaTree(not.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, not);
		root.setMnemonic(not.getMnemonic());
		NodeFormulaTree eq = new NodeFormulaTree(equalTo.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equalTo);
		eq.setMnemonic(equalTo.getMnemonic());
		eq.addChild(new NodeFormulaTree(a.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, a));
		eq.addChild(new NodeFormulaTree(b.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, b));
		root.addChild(eq);
		ctx.setFormulaTree(root);
		mfrag.addContextNode(ctx);
		return ctx;
	}

	private NodeFormulaTree pointer(ContextNode ctx, ResidentNode relation, OrdinaryVariable... args) {
		ResidentNodePointer pointer = new ResidentNodePointer(relation, ctx);
		try {
			for (int i = 0; i < args.length; i++) {
				pointer.addOrdinaryVariable(args[i], i);
			}
		} catch (Exception e) {
			throw new IllegalStateException("context " + relation.getName(), e);
		}
		return new NodeFormulaTree(relation.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer);
	}
}
