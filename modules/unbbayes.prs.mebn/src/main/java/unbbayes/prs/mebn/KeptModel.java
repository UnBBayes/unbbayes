package unbbayes.prs.mebn;

import java.awt.geom.Point2D;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What a model holds at one moment, so that a change can be taken back (#4820). {@link #restore} puts the same objects back the
 * way they were, with every link between them: arcs, arguments, input nodes, formulas, tables, observations, states and the
 * places in the model's lists. Deleting a node changes many of these, so nothing here names them one by one.
 * <p>
 * To undo a change, keep the model with {@link #of}, make the change, and call {@link #again()} once. Undo restores the first,
 * Redo the second. From then on both hold only what differs between them: what the change didn't touch, such as the selection
 * or a listener that somebody added later, stays as it is, and a step costs little memory.
 * <p>
 * It is right only while the model is in the state of the other end of the step: the steps of a list are taken back in order.
 * What is <code>transient</code> isn't kept, so what a model last saved stays as it is and {@link MultiEntityBayesianNetwork
 * #hasUnsavedChanges()} keeps telling the truth. What lives in objects that aren't UnBBayes's, such as a PR-OWL 2 ontology,
 * isn't kept either.
 */
public final class KeptModel {

	/** The objects whose fields are read: those of the model. Windows, controllers and file formats hold the model, not it them. */
	private static final String[] NOT_OF_THE_MODEL = {"unbbayes.gui.", "unbbayes.controller.", "unbbayes.io.",
			"unbbayes.prs.mebn.ssbn.", "unbbayes.prs.mebn.kb."};

	/** The fields of each class that are kept. */
	private static final ClassValue<Field[]> FIELDS = new ClassValue<Field[]>() {
		@Override
		protected Field[] computeValue(Class<?> type) {
			List<Field> out = new ArrayList<Field>();
			for (Class<?> one = type; one != null && one.getName().startsWith("unbbayes."); one = one.getSuperclass()) {
				for (Field field : one.getDeclaredFields()) {
					int modifiers = field.getModifiers();
					// a synthetic field is the enclosing object of an inner class: it never changes
					if (!Modifier.isStatic(modifiers) && !Modifier.isTransient(modifiers) && !field.isSynthetic()) {
						field.setAccessible(true);
						out.add(field);
					}
				}
			}
			return out.toArray(new Field[0]);
		}
	};

	/**
	 * What each object holds: the values of its fields, its elements, its keys and values in turn, its coordinates, or, for an
	 * array of numbers, a copy of it.
	 */
	private Map<Object, Object[]> held = new IdentityHashMap<Object, Object[]>();

	private KeptModel(Collection<?> roots) {
		Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
		Deque<Object> open = new ArrayDeque<Object>(roots);
		while (!open.isEmpty()) {
			Object object = open.pop();
			if (seen.add(object)) {
				Object[] values = valuesOf(object);
				if (values != null) {
					held.put(object, values);
					if (isOfNumbers(object)) {
						continue; // the copy isn't an object of the model
					}
					for (Object value : values) {
						if (value != null && !(value instanceof Number || value instanceof String || value instanceof Boolean)) {
							open.push(value);
						}
					}
				}
			}
		}
	}

	/** @return what the model holds now */
	public static KeptModel of(MultiEntityBayesianNetwork model) {
		return new KeptModel(Collections.singletonList(model));
	}

	/**
	 * Call once, after the change. This and the result then keep only what differs.
	 *
	 * @return what the model holds now, and also what the objects that are no longer in it hold
	 */
	public KeptModel again() {
		KeptModel now = new KeptModel(held.keySet());
		Set<Object> changed = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
		for (Map.Entry<Object, Object[]> entry : held.entrySet()) {
			if (!same(entry.getKey(), entry.getValue(), now.held.get(entry.getKey()))) {
				changed.add(entry.getKey());
			}
		}
		// a set or map looks the same when an element's hash changed and changed back: it must be filled again all the same
		List<Object> keep = new ArrayList<Object>(changed);
		for (Map.Entry<Object, Object[]> entry : held.entrySet()) {
			if (isHashed(entry.getKey()) && !Collections.disjoint(changed, Arrays.asList(entry.getValue()))) {
				keep.add(entry.getKey());
			}
		}
		held = only(keep, held);
		now.held = only(keep, now.held);
		return now;
	}

	/** @return after {@link #again()}, whether the change left the model as it was */
	public boolean isEmpty() {
		return held.isEmpty();
	}

	/** A new map, so that the room of the whole model is given back. */
	private static Map<Object, Object[]> only(List<Object> objects, Map<Object, Object[]> from) {
		Map<Object, Object[]> out = new IdentityHashMap<Object, Object[]>(objects.size());
		for (Object object : objects) {
			out.put(object, from.get(object));
		}
		return out;
	}

	/**
	 * Puts the same objects back the way they were. If it throws, which the lists and maps of the model don't, the model is
	 * half put back: whoever holds the steps must then drop them and tell the user.
	 */
	public void restore() {
		// fields first, then lists, then sets and maps: where those put something can depend on what it holds
		for (int pass = 0; pass < 3; pass++) {
			for (Map.Entry<Object, Object[]> entry : held.entrySet()) {
				Object object = entry.getKey();
				int due = isHashed(object) ? 2 : object instanceof Collection || object.getClass().isArray() ? 1 : 0;
				if (pass == due) {
					putBack(object, entry.getValue());
				}
			}
		}
	}

	private static boolean isHashed(Object object) {
		return object instanceof Set || object instanceof Map;
	}

	private static boolean isOfTheModel(Object object) {
		String name = object.getClass().getName();
		if (!name.startsWith("unbbayes.") || object instanceof Enum || name.contains("$$Lambda")) {
			return false;
		}
		for (String prefix : NOT_OF_THE_MODEL) {
			if (name.startsWith(prefix)) {
				return false;
			}
		}
		return true;
	}

	/** @return what the object holds now; null for one that isn't kept */
	private static Object[] valuesOf(Object object) {
		if (object instanceof Collection) {
			return ((Collection<?>) object).toArray();
		} else if (object instanceof Map) {
			List<Object> out = new ArrayList<Object>();
			for (Map.Entry<?, ?> entry : ((Map<?, ?>) object).entrySet()) {
				out.add(entry.getKey());
				out.add(entry.getValue());
			}
			return out.toArray();
		} else if (isOfNumbers(object)) {
			Object copy = Array.newInstance(object.getClass().getComponentType(), Array.getLength(object));
			System.arraycopy(object, 0, copy, 0, Array.getLength(object));
			return new Object[] {copy};
		} else if (object instanceof Object[]) {
			return Arrays.copyOf((Object[]) object, ((Object[]) object).length, Object[].class);
		} else if (object instanceof Point2D) {
			return new Object[] {((Point2D) object).getX(), ((Point2D) object).getY()};
		} else if (!isOfTheModel(object)) {
			return null;
		}
		Field[] fields = FIELDS.get(object.getClass());
		Object[] out = new Object[fields.length];
		try {
			for (int i = 0; i < fields.length; i++) {
				out[i] = fields[i].get(object);
			}
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
		return out;
	}

	@SuppressWarnings("unchecked")
	private static void putBack(Object object, Object[] values) {
		Object[] now = valuesOf(object);
		if (object instanceof Set) {
			((Set<Object>) object).clear();
			Collections.addAll((Set<Object>) object, values);
		} else if (object instanceof Map) {
			((Map<Object, Object>) object).clear();
			for (int i = 0; i < values.length; i += 2) {
				((Map<Object, Object>) object).put(values[i], values[i + 1]);
			}
		} else if (same(object, values, now)) {
			return;
		} else if (object instanceof List) {
			// not with add: the parents of a node refuse one that equals another, as two input nodes can while half restored
			List<Object> list = (List<Object>) object;
			list.clear();
			for (int i = 0; i < values.length; i++) {
				list.add(new Object());
			}
			for (int i = 0; i < values.length; i++) {
				list.set(i, values[i]);
			}
		} else if (object instanceof Collection) {
			((Collection<Object>) object).clear();
			Collections.addAll((Collection<Object>) object, values);
		} else if (isOfNumbers(object)) {
			System.arraycopy(values[0], 0, object, 0, Array.getLength(object));
		} else if (object instanceof Object[]) {
			System.arraycopy(values, 0, object, 0, values.length);
		} else if (object instanceof Point2D) {
			((Point2D) object).setLocation((Double) values[0], (Double) values[1]);
		} else {
			Field[] fields = FIELDS.get(object.getClass());
			try {
				for (int i = 0; i < fields.length; i++) {
					if (!sameValue(values[i], now[i])) {
						fields[i].set(object, values[i]);
					}
				}
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	private static boolean isOfNumbers(Object object) {
		return object.getClass().isArray() && object.getClass().getComponentType().isPrimitive();
	}

	/** @return whether the object held the same both times */
	private static boolean same(Object object, Object[] some, Object[] others) {
		if (isOfNumbers(object)) {
			return Objects.deepEquals(some, others);
		}
		boolean same = others != null && some.length == others.length;
		for (int i = 0; same && i < some.length; i++) {
			same = sameValue(some[i], others[i]);
		}
		return same;
	}

	/** Objects are the same object. Numbers and the like, which reading a field wraps anew, are equal. */
	private static boolean sameValue(Object one, Object other) {
		return one == other || (one instanceof Number || one instanceof Boolean || one instanceof Character)
				&& one.equals(other);
	}
}
