package unbbayes.prs.mebn.ssbn.polymorphism;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;

import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.ILiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MFragInstance;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.util.Debug;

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


	@Override
	protected void evaluateUnfinishedRV(final SimpleSSBNNode node)
			throws ImplementationRestrictionException, SSBNNodeGeneralException {

		// backup original resident node
		ResidentNode mainResident = node.getResidentNode();

		// extract aliases
		Collection<IResidentNode> aliases = getAllAliases(mainResident);
		if (aliases.isEmpty()) {
			// no alias to handle. Just run same code of superclass
			super.evaluateUnfinishedRV(node);
			return;
		}

		// make sure we consider all resident nodes
		if (!aliases.contains(mainResident)) {
			aliases.add(mainResident);
		}

		// sort resident nodes by how close its arguments are with argument in home
		// mfrag
		List<Set<IResidentNode>> sorted = filterAndSortByArgument(
				mainResident.getMFrag().getMultiEntityBayesianNetwork(), node, aliases);

		for (Set<IResidentNode> ties : sorted) {

			// tie-break by evaluating context nodes
			ResidentNode chosenAlias = null;
			MFragInstance chosenMFragInstance = null;

			boolean found = false;
			for (IResidentNode alias : ties) {
				ResidentNode res = alias.asResidentNode();
				if (res == null) {
					// ignore incompatible nodes
					continue;
				}
				// indicate that we'll instantiate alias, not the original resident node
				node.setResidentNode(res);

				// instantiate mfrag so that we can evaluate context nodes in it
				MFragInstance mFragInstance = newMFragInstance(node);
				MFragInstance mFragInstanceBkp = node.getMFragInstance(); // keep backup so that we can revert
				node.setMFragInstance(mFragInstance);

				// evaluate mfrag instance to see if context nodes are passing
				evaluateMFragInstance(mFragInstance, node);

				// ignore this alias if context is not passing
				if (mFragInstance.isUsingDefaultDistribution()) {
					// revert change and go to next alias
					node.setMFragInstance(mFragInstanceBkp);
					continue;
				}

				// if code reached this point, we found a compatible mfrag

				if (!found) {
					// indicate that we found a compatible mfrag instance
					found = true;
					chosenAlias = res;
					chosenMFragInstance = mFragInstance;
				} else {
					// this is the second compatible mfrag instance. A consistent MTheory should
					// have only 1 within tie ranks.
					throw new ImplementationRestrictionException(
							"Error in evaluating simple polymorphism. No distinguishable MFrags found: "
									+ ties.toString());
				}

			}

			if (chosenAlias == null || chosenMFragInstance == null) {
				// try next set
				continue;
			}

			// use the selected one
			node.setResidentNode(chosenAlias);
			node.setMFragInstance(chosenMFragInstance);

			// execute same code of superclass, but using the alias
			// I'm afraid logs may not look the same of superclass...
			evaluateNodeInMFragInstance(chosenMFragInstance, node); // will create parents
			node.setFinished(true);

			// for compatibility, make sure current mfrag is in the mappings
			node.setOVArrayForMFrag(chosenMFragInstance.getMFragOrigin(), node.getOvArray());
			node.getResidentNode().getInputInstanceFromList().addAll(mainResident.getInputInstanceFromList());

			// if we reached this point, we don't need to evaluate other aliases
			return;

		} // end of loop for each alias (until 1st compatible alias is evaluated)

		// if code reached this point without returning in previous loop, then no alias
		// was compatible with context nodes
		// if all aliases have context nodes failing, use default: distribution from
		// main resident.
		node.setResidentNode(mainResident); // revert reference to main resident
		// run same code of superclass
		super.evaluateUnfinishedRV(node);
	}

	/**
	 * Filter out aliases that are incompatible with node, and returns a list of
	 * remaining aliases ordered by how close the arguments in node are with those
	 * expected by the aliases.
	 * 
	 * @param mebn
	 * @param currentNode
	 * @param aliases
	 * @return list of nodes ordered by type rank. Contents of list are sets because
	 *         there can be draw ranks.
	 */
	protected List<Set<IResidentNode>> filterAndSortByArgument(MultiEntityBayesianNetwork mebn,
			SimpleSSBNNode currentNode, Collection<IResidentNode> aliases) {

		// create a map representing the distance by argument
		final Map<IResidentNode, List<Integer>> distMap = new TreeMap<>();

		// iteration on each alias
		for (IResidentNode alias : aliases) {
			// TODO this assumes that number of arguments in aliases are the same of number
			// of arguments of node

			// iteration on arguments of alias
			for (int argIndex = 0; argIndex < currentNode.getEntityArray().length; argIndex++) {

				// the entity that represents the type expected by alias
				ObjectEntity aliasArgEntity = mebn.getObjectEntityContainer()
						.getObjectEntityByType(alias.getOrdinaryVariableByIndex(argIndex).getValueType());

				// iterate on the leaf entities of the argument in node
				int min = -1;
				for (ObjectEntity currentArgEntity : getLeafEntities(mebn, currentNode.getEntityArray()[argIndex])) {

					// will find minimum of the distances between entity of node and entity of alias
					int distance = getAncestorObjectEntityDistrance(mebn, currentArgEntity, aliasArgEntity);
					if (distance < 0) {
						continue; // ignore
					}
					if (min < 0 || distance < min) {
						// track minimum value
						min = distance;
					}
				}

				List<Integer> argDistances = distMap.get(alias);
				if (argDistances == null) {
					argDistances = new ArrayList<>();
				}
				argDistances.add(argIndex, min);
				distMap.put(alias, argDistances);

			}
		}

		// filter out aliases with incompatible arguments (i.e., those containing -1 in
		// any argument)
		Collection<IResidentNode> aliasesToRemove = new ArrayList<>();
		for (Entry<IResidentNode, List<Integer>> entry : distMap.entrySet()) {
			boolean hasNegative = false;
			for (Integer dist : entry.getValue()) {
				if (dist < 0) {
					// found an argument incompatible with current node
					hasNegative = true;
					break;
				}
			}
			if (hasNegative) {
				// this node must be filtered out
				aliasesToRemove.add(entry.getKey());
			}
		}

		// convert aliases to list
		List<IResidentNode> aliasList = new ArrayList<>(aliases);

		// filter out the incompatible aliases.
		aliasList.removeAll(aliasesToRemove);
		// no need to keep track of distances of removed aliases
		for (IResidentNode key : aliasesToRemove) {
			distMap.remove(key);
		}

		// sort the alias accordingly to calculated distance
		Comparator<IResidentNode> comparator = new Comparator<IResidentNode>() {
			public int compare(IResidentNode r1, IResidentNode r2) {
				// extract the list of distances per each arg
				List<Integer> distByArg1 = distMap.get(r1);
				List<Integer> distByArg2 = distMap.get(r2);

				// find index of 1st argument with different value
				int indexToCompare = -1;
				for (int index = 0; index < distByArg1.size(); index++) {
					if (distByArg1.get(index).intValue() != distByArg2.get(index).intValue()) {
						indexToCompare = index;
						break;
					}
				}
				if (indexToCompare < 0) {
					// all distances were identical
					return 0;
				}

				// compare the distance at specified index
				return distByArg1.get(indexToCompare).intValue() - distByArg2.get(indexToCompare).intValue();
			}
		};
		aliasList.sort(comparator);

		// organize by putting ties in same set
		List<Set<IResidentNode>> ret = new ArrayList<>(aliasList.size()); // preallocate enough space to hold all
																			// aliases.
		for (int aliasIndex = 0; aliasIndex < aliasList.size(); aliasIndex++) {
			// collect all aliases which is a tie to current alias
			Set<IResidentNode> ties = new HashSet<>();
			ties.add(aliasList.get(aliasIndex));
			int tieIndex = aliasIndex + 1;
			for (; tieIndex < aliasList.size(); tieIndex++) {
				if (comparator.compare(aliasList.get(aliasIndex), aliasList.get(tieIndex)) == 0) {
					ties.add(aliasList.get(tieIndex));
				} else {
					break;
				}
			}
			aliasIndex = tieIndex - 1; // -1, so that in next loop we have aliasIndex == tieIndex
			ret.add(ties);
		}

		return ret;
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

				// Make sure they have same number of arguments,
				// TODO make sure possible values are also "compatible"
				// (in terms of type hierarchy)
				if (resident.getOrdinaryVariableList().size() == alias.getOrdinaryVariableList().size()) {
					aliases.add(alias);
				} else {
					Debug.println(getClass(), "Ignoring alias with incompatible argument size: " + alias);
				}

				this.fillAliasesRecursive(alias, aliases);
			}
		}

	}

	/**
	 * Obtains the object entity associated with the type of the literal which is
	 * most close to leaf type in a hierarchical type model. It assumes that
	 * hierarchy of types causes individuals to be allocated to multiple object
	 * entity, thus searching for children with no children compatible with the
	 * individuals' type should yield the desired entity.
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
			throw new RuntimeException(
					"Entity " + pivot.getName() + " has no indivdual of name " + literal.getInstanceName());
		}

		// first, go to top compatible entities and then go down in subtree,
		// so that we capture the entire scope
		pivot = mebn.getObjectEntityContainer().getRootObjectEntity();

		// visit children recursively
		return getLeafEntitiesRecursive(mebn, pivot, literal.getInstanceName());
	}

	/**
	 * Recursively visits children of provided entity until it finds no children
	 * compatible with instance's type.
	 * 
	 * @param mebn         : MTheory containing the entities.
	 * @param pivot        : current entity being evaluated in recursive call. It is
	 *                     assumed that this pivot is compatible
	 * @param instanceName : entities containing instances with this name are
	 *                     considered compatible
	 */
	protected Collection<ObjectEntity> getLeafEntitiesRecursive(MultiEntityBayesianNetwork mebn, ObjectEntity pivot,
			String instanceName) {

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

	/**
	 * Calculates a metric which indicates the distance between two object entities
	 * in the type tree.
	 * 
	 * @param mebn     :
	 *                 {@link MultiEntityBayesianNetwork#getObjectEntityContainer()}
	 *                 will be used to access the tree of types.
	 * @param entity   : the entity to consider
	 * @param ancestor : the target. This will be an ancestor of the other entity if
	 *                 path is found.
	 * @return non-negative integer indicating how many steps are required to reach
	 *         an object entity from the other, or -1 if the target was not an
	 *         ancestor.
	 */
	public int getAncestorObjectEntityDistrance(MultiEntityBayesianNetwork mebn, ObjectEntity entity,
			ObjectEntity ancestor) {

		return getAncestorObjectEntityDistranceRec(mebn, entity, ancestor, 0);

	}

	/**
	 * Recursively visits ancestors in type tree until reaches root or target.
	 * 
	 * @param current     : current entity in recursion
	 * @param target      : target to find
	 * @param currentStep : current step in recursion
	 * @return how many steps it took to reach target, or -1 if reached root without
	 *         reaching target
	 */
	protected int getAncestorObjectEntityDistranceRec(MultiEntityBayesianNetwork mebn, ObjectEntity current,
			ObjectEntity target, int currentStep) {

		if (current.equals(target)) {
			return currentStep;
		}

		// go recursively on parents, return smallest non-negative
		int smallestNonNegative = -1;
		for (ObjectEntity parent : mebn.getObjectEntityContainer().getParentsOfObjectEntity(current)) {

			if (parent.equals(target)) {
				// found
				return currentStep + 1;
			}
			if (parent.equals(mebn.getObjectEntityContainer().getRootObjectEntity())) {
				// reached end of type tree without finding target.
				return -1;
			}

			// go recursive, and check if this path is smaller
			int ret = getAncestorObjectEntityDistranceRec(mebn, parent, target, currentStep + 1);
			if (smallestNonNegative < 0) {
				// first evaluation
				smallestNonNegative = ret;
				// this will still be negative if ret < 0
			} else if (ret >= 0 && ret < smallestNonNegative) {
				// first non-negative value
				smallestNonNegative = ret;
			} // if ret < 0, smallestNonNegative is unchanged
		}

		return smallestNonNegative;

	}

	/**
	 * Will check that all aliases are also disconnected.
	 */
	@Override
	public boolean isDisconnectedNode(IResidentNode residentNode) {

		// check if all aliases are disconnected
		for (IResidentNode alias : residentNode.getAllEquivalentNodes()) {
			if (!super.isDisconnectedNode(alias)) {
				return false;
			}
		}

		// at this point, all aliases are disconnected.
		// if main node is disconnected, everything is (return true).
		// if main node isn't disconnected, at least one is connected (return false)
		return super.isDisconnectedNode(residentNode);
	}
	
	

}
