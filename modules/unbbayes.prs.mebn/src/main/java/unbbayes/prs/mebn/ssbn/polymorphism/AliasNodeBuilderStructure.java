package unbbayes.prs.mebn.ssbn.polymorphism;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.ILiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;

/**
 * Extension of {@link BuilderStructureImpl} which uses node aliases
 * ({@link ResidentNode#getAllEquivalentNodes()}) to implement simple node
 * polymorphism.
 * 
 * @author cardialfly
 */
public class AliasNodeBuilderStructure extends BuilderStructureImpl {

	/**
	 * Default constructor should not be private, or else extension will not be
	 * possible.
	 * 
	 * @see #newInstance()
	 */
	protected AliasNodeBuilderStructure() {
		// virtually remove the limit of number of nodes
		this.setMaxNumberNodes(Integer.MAX_VALUE);
	}

	/**
	 * Overwrites default constructor method of superclass.
	 * 
	 * @return : new instance of {@link AliasNodeBuilderStructure}
	 */
	public static BuilderStructureImpl newInstance() {
		return new AliasNodeBuilderStructure();
	}

	/**
	 * Override superclass' method so that aliases can be used to get multiple
	 * resident nodes from input parent.
	 */
	@Override
	protected void evaluateInputNodeParent(SimpleSSBNNode node, InputNode inputNodeParent)
			throws ImplementationRestrictionException, SSBNNodeGeneralException {
		// extract resident nodes from aliases, transitively

		// instantiate node without adding to mfrag instance,
		// so that we can check for its arguments

		// order aliases by distance of instances to expected type.
		// criteria: use 1st arg as most significative in the ordering

		// test context node

		// use 1st that context node didn't fail

		super.evaluateInputNodeParent(node, inputNodeParent);
	}

	/**
	 * Obtains all aliases of the specified resident node by visiting the
	 * {@link IResidentNode#getAllEquivalentNodes()} recursively and transitively.
	 * 
	 * @param resident : node to consider
	 * @return : all transitive aliases of resident node
	 */
	public Collection<IResidentNode> getAllAliases(IResidentNode resident) {
		Set<IResidentNode> aliases = new HashSet<>();
		fillAliasesRecursive(resident, aliases);
		aliases.remove(resident); // do not include the node itself
		return aliases;
	}

	/**
	 * Recursively access aliases of the resident node.
	 * 
	 * @param resident : the node to consider.
	 * @param aliases  : input/output argument which will be filled with
	 *                 transitive/recursive aliases of resident node
	 */
	protected void fillAliasesRecursive(IResidentNode resident, Set<IResidentNode> aliases) {

		// basic assertions
		if (resident == null) {
			return;
		}
		if (aliases == null) {
			aliases = new HashSet<>();
		}

		for (IResidentNode alias : resident.getAllEquivalentNodes()) {
			if (alias == resident) {
				continue; // ignore reference to self
			}
			if (!aliases.contains(alias)) {
				aliases.add(alias);
				this.fillAliasesRecursive(alias, aliases);
			}
		}

	}
	
	/**
	 * Obtains the object entity associated with the type
	 * of the literal which is most close to leaf type in a hierarchical
	 * type model.
	 * It assumes that hierarchy of types causes individuals to be
	 * allocated to multiple object entity, thus searching for
	 * children with no children compatible with the individuals'
	 * type should yield the desired entity.
	 * 
	 * @param mebn
	 * @param literal
	 * @return
	 */
	public Collection<ObjectEntity> getLeafEntities(MultiEntityBayesianNetwork mebn, ILiteralEntityInstance literal) {
		
		// extract the 1st match
		ObjectEntity pivot = mebn.getObjectEntityContainer().getObjectEntityByType(literal.getType());
		if (pivot == null) {
			throw new RuntimeException("No object entity is associated with type " + literal.getType().getName());
		}
		
		// make sure it has an instance with same name of literal.
		if (pivot.getInstanceByName(literal.getInstanceName()) == null) {
			throw new RuntimeException("Entity " + pivot.getName() + " has no indivdual of name" + literal.getInstanceName());
		}
		
		// first, go to top compatible entities and then go down in subtree,
		// so that we capture the entire scope
		pivot = mebn.getObjectEntityContainer().getRootObjectEntity();
		
		// visit children recursively
		return getLeafEntitiesRecursive(mebn, pivot, literal.getInstanceName());
	}

	/**
	 * Recursively visits children of provided entity until it finds
	 * no children compatible with instance's type.
	 * @param mebn : MTheory containing the entities.
	 * @param pivot : current entity being evaluated in recursive call. 
	 * It is assumed that this pivot is compatible
	 * @param instanceName : entities containing instances with this name are considered compatible
	 */
	protected Collection<ObjectEntity> getLeafEntitiesRecursive(MultiEntityBayesianNetwork mebn, ObjectEntity pivot, String instanceName) {
		
		// return pivot if all children do not match of provide instance
		Collection<ObjectEntity> compatibleChildren = new HashSet<>();
		for (ObjectEntity child : mebn.getObjectEntityContainer().getChildrenOfObjectEntity(pivot)) {
			if (child.getInstanceByName(instanceName) != null) {
				compatibleChildren.add(child);
			}
		}
		
		// current entity is the last compatible entity in the subtree,
		// because no more compatible entities were found in children
		if (compatibleChildren.isEmpty()) {
			return Collections.singleton(pivot);
		}
		
		// recursively visit compatible children
		Collection<ObjectEntity> ret = new HashSet<>();
		for (ObjectEntity child : compatibleChildren) {
			ret.addAll(getLeafEntitiesRecursive(mebn, child, instanceName));
		}
		
		return ret;
	}

}
