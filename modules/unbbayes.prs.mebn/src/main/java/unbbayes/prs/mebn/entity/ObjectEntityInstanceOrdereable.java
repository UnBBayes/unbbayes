package unbbayes.prs.mebn.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A object entity instance ordereable is a entity instance that 
 * have a predecessor. Are instances of Object Entities objects where
 * the isOrdereable property is true; 
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 */
public class ObjectEntityInstanceOrdereable extends ObjectEntityInstance{

	private ObjectEntityInstanceOrdereable prev = null; 
	private ObjectEntityInstanceOrdereable proc = null; 
	
	protected ObjectEntityInstanceOrdereable(String name, ObjectEntity instanceOf){
		super(name, instanceOf); 
	}

	public ObjectEntityInstanceOrdereable getPrev() {
		return prev;
	}

	public void setPrev(ObjectEntityInstanceOrdereable prev) {
		this.prev = prev;
	}

	public ObjectEntityInstanceOrdereable getProc() {
		return proc;
	}

	public void setProc(ObjectEntityInstanceOrdereable proc) {
		this.proc = proc;
	}
	
	public boolean equals(Object obj){ 
		if(obj instanceof ObjectEntityInstanceOrdereable){
			return this.getName().equals(((ObjectEntityInstanceOrdereable)obj).getName()); 
		}else{
			return false; 
		}
	}
	
	/*-------------------------------------------------------------------------*/
	/* Methods for managment the ordereable list of entities                   */
	/*-------------------------------------------------------------------------*/

	/** Moves an entity one place up: A B C D becomes A C B D for C. See {@link #downEntityInstance}. */
	public static void upEntityInstance(ObjectEntityInstanceOrdereable entity) {
		move(entity, -1);
	}
	
	/**
	 * Moves an entity one place down: A B C D becomes A C B D for B. At the end it stays. The entities of its type are linked in the
	 * order that {@link #ordererList(Collection)} gives, which is what the user sees, so this also sets an order that was
	 * missing (#3550).
	 */
	public static void downEntityInstance(ObjectEntityInstanceOrdereable entity) {
		move(entity, 1);
	}
	
	private static void move(ObjectEntityInstanceOrdereable entity, int by) {
		List<ObjectEntityInstanceOrdereable> all = inOrder(entity.getInstanceOf());
		int from = all.indexOf(entity);
		if (from < 0) {
			return;
		}
		if (from + by >= 0 && from + by < all.size()) {
			Collections.swap(all, from, from + by);
		}
		link(all);
	}
	
	/**
	 * Links entities to their neighbours, in the order of the list. The ends are cleared too: a link left over from another order
	 * made a loop (#3311).
	 *
	 * @param ordered the entities, first one first
	 */
	public static void link(List<ObjectEntityInstanceOrdereable> ordered) {
		for (int i = 0; i < ordered.size(); i++) {
			ordered.get(i).setPrev(i == 0 ? null : ordered.get(i - 1));
			ordered.get(i).setProc(i == ordered.size() - 1 ? null : ordered.get(i + 1));
		}
	}
	
	/** @return all entities of an ordered type, as {@link #ordererList(Collection)} orders them; a new list */
	public static List<ObjectEntityInstanceOrdereable> inOrder(ObjectEntity type) {
		List<ObjectEntityInstanceOrdereable> all = new ArrayList<ObjectEntityInstanceOrdereable>();
		for (ObjectEntityInstance instance : type.getInstanceList()) {
			if (instance instanceof ObjectEntityInstanceOrdereable) {
				all.add((ObjectEntityInstanceOrdereable) instance);
			}
		}
		return ordererList(all);
	}
	
	/**
	 * The entities of an ordered type that have none before them. Only the first one should be here. With two or more, nobody can
	 * tell which is the first, because a program added them without {@link #link(List)} (#3550).
	 *
	 * @return in the order of {@link #inOrder(ObjectEntity)}
	 */
	public static List<ObjectEntityInstanceOrdereable> withoutPrevious(ObjectEntity type) {
		List<ObjectEntityInstanceOrdereable> firsts = inOrder(type);
		Set<ObjectEntityInstanceOrdereable> all = identitySet(firsts);
		firsts.removeIf(instance -> all.contains(instance.getPrev()));
		return firsts;
	}
	
	private static Set<ObjectEntityInstanceOrdereable> identitySet(Collection<ObjectEntityInstanceOrdereable> content) {
		Set<ObjectEntityInstanceOrdereable> set = Collections.newSetFromMap(new IdentityHashMap<ObjectEntityInstanceOrdereable, Boolean>());
		set.addAll(content);
		return set;
	}
	
	public static void removeEntityInstanceOrdereableReferences(ObjectEntityInstanceOrdereable entity) {
		
		if (entity.getPrev() != null){
			entity.getPrev().setProc(entity.getProc());
			if(entity.getProc() != null){
				entity.getProc().setPrev(entity.getPrev());
			}
		}else{
			if(entity.getProc() != null){
				entity.getProc().setPrev(null);
			}
		}
		
	}
	
	/**
	 * Puts entities in their order. None is left out: those that aren't linked to another come last, in the order given. It used
	 * to follow the links from one first entity, so saving lost the others (#3550).
	 *
	 * @return a new list with all the entities
	 */
	public static List<ObjectEntityInstanceOrdereable> ordererList(Collection<ObjectEntityInstanceOrdereable> originalCollection){
		Map<ObjectEntityInstanceOrdereable, List<ObjectEntityInstanceOrdereable>> next =
				new IdentityHashMap<ObjectEntityInstanceOrdereable, List<ObjectEntityInstanceOrdereable>>();
		for (ObjectEntityInstanceOrdereable instance : originalCollection) {
			if (instance.getPrev() != null) {
				next.computeIfAbsent(instance.getPrev(), key -> new ArrayList<ObjectEntityInstanceOrdereable>()).add(instance);
			}
		}
		Set<ObjectEntityInstanceOrdereable> all = identitySet(originalCollection);
		Set<ObjectEntityInstanceOrdereable> found = identitySet(Collections.<ObjectEntityInstanceOrdereable>emptySet());
		List<ObjectEntityInstanceOrdereable> ordered = new ArrayList<ObjectEntityInstanceOrdereable>();
		for (boolean linked : new boolean[] { true, false }) { // first those with one after them
			for (ObjectEntityInstanceOrdereable instance : originalCollection) {
				if (!all.contains(instance.getPrev()) && next.containsKey(instance) == linked) {
					follow(instance, next, found, ordered);
				}
			}
		}
		for (ObjectEntityInstanceOrdereable instance : originalCollection) { // links in a loop have no first one
			follow(instance, next, found, ordered);
		}
		return ordered;
	}
	
	/** Adds an entity and those after it, unless they were already found. */
	private static void follow(ObjectEntityInstanceOrdereable first, Map<ObjectEntityInstanceOrdereable, List<ObjectEntityInstanceOrdereable>> next,
			Set<ObjectEntityInstanceOrdereable> found, List<ObjectEntityInstanceOrdereable> ordered) {
		Deque<ObjectEntityInstanceOrdereable> open = new ArrayDeque<ObjectEntityInstanceOrdereable>();
		open.push(first);
		while (!open.isEmpty()) {
			ObjectEntityInstanceOrdereable instance = open.pop();
			if (found.add(instance)) {
				ordered.add(instance);
				for (ObjectEntityInstanceOrdereable after : next.getOrDefault(instance, Collections.<ObjectEntityInstanceOrdereable>emptyList())) {
					open.push(after);
				}
			}
		}
	}

	@Override
	public int compareTo(Entity ent) {
		if (ent instanceof ObjectEntityInstanceOrdereable) {
			ObjectEntityInstanceOrdereable inst = (ObjectEntityInstanceOrdereable) ent;
			
			// check if inst comes prior to this
			boolean found = false;
			ObjectEntityInstanceOrdereable prev = getPrev();
			while (prev != null) {
				if (prev.equals(inst)) {
					found = true;
					break;
				}
				prev = prev.getPrev();
			}
			if (found) {
				// inst comes before this, so this is larger than inst.
				return 1;
			}
			
			// check if inst comes after this
			found = false;
			prev = inst.getPrev();
			while (prev != null) {
				if (prev.equals(this)) {
					found = true;
					break;
				}
				prev = prev.getPrev();
			}
			if (found) {
				// inst comes after this, so this is smaller than inst.
				return -1;
			}
			
			// or else, call super.compareTo
		}
		
		return super.compareTo(ent);
	}
	
}
