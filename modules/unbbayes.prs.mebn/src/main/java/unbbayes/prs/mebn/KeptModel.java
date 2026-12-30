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
import java.util.Set;

/**
 * What every object of a model holds at one moment, so that a change can be taken back (#4820). {@link #restore} puts the same
 * objects back the way they were, with every link between them: arcs, arguments, input nodes, formulas, tables, observations,
 * states and the places in the model's lists. Deleting a node changes many of these lists, so nothing here names them one by one.
 * <p>
 * To undo a change, keep the model before it with {@link #of}, make the change, and keep it {@link #again()}. Undo restores
 * the first, Redo the second.
 * <p>
 * It is right only while the model is in the state of the other end of the step: the steps of a list are taken back in order.
 * What is <code>transient</code> isn't kept, so what a model last saved stays as it is and {@link MultiEntityBayesianNetwork
 * #hasUnsavedChanges()} keeps telling the truth. What lives outside the model's objects, such as the links of a PR-OWL 2 node
 * in its ontology, isn't kept either.
 */
public final class KeptModel {

	/** The objects whose fields are read: those of the model. Windows, controllers and file formats hold the model, not it them. */
	private static final String[] NOT_OF_THE_MODEL = {"unbbayes.gui.", "unbbayes.controller.", "unbbayes.io.",
			"unbbayes.prs.mebn.ssbn.", "unbbayes.prs.mebn.kb."};

	private final List<Object> roots;
	/** How to put back what each object holds: the values of its fields, or its elements. */
	private final List<Runnable> fields = new ArrayList<Runnable>();
	private final List<Runnable> lists = new ArrayList<Runnable>();
	/** Sets and maps go back last: where they put something can depend on what it holds. */
	private final List<Runnable> hashed = new ArrayList<Runnable>();
	/** All objects that were read, so that the state after a change can read those that the change took out. */
	private final List<Object> read = new ArrayList<Object>();

	private KeptModel(List<Object> roots) {
		this.roots = roots;
		Map<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
		Deque<Object> open = new ArrayDeque<Object>(roots);
		while (!open.isEmpty()) {
			Object object = open.pop();
			if (seen.put(object, Boolean.TRUE) == null) {
				keep(object, open);
			}
		}
	}

	/** @return what the model holds now */
	public static KeptModel of(MultiEntityBayesianNetwork model) {
		return new KeptModel(Collections.<Object>singletonList(model));
	}

	/** @return what the model holds now, and also what the objects that are no longer in it hold */
	public KeptModel again() {
		List<Object> all = new ArrayList<Object>(roots);
		all.addAll(read);
		return new KeptModel(all);
	}

	/** Puts the same objects back the way they were. */
	public void restore() {
		for (List<Runnable> some : Arrays.asList(fields, lists, hashed)) {
			for (Runnable putBack : some) {
				putBack.run();
			}
		}
	}

	private static void later(Object value, Deque<Object> open) {
		if (value != null) {
			open.push(value);
		}
	}

	private void keep(Object object, Deque<Object> open) {
		if (object instanceof Collection) {
			keepCollection((Collection<?>) object, open);
		} else if (object instanceof Map) {
			keepMap((Map<?, ?>) object, open);
		} else if (object.getClass().isArray()) {
			keepArray(object, open);
		} else if (object instanceof Point2D) {
			final Point2D point = (Point2D) object;
			final double x = point.getX();
			final double y = point.getY();
			fields.add(() -> point.setLocation(x, y));
		} else if (isOfTheModel(object)) {
			read.add(object);
			keepFields(object, open);
		}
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

	private void keepFields(final Object object, Deque<Object> open) {
		for (Class<?> type = object.getClass(); type != null && type.getName().startsWith("unbbayes."); type = type.getSuperclass()) {
			for (final Field field : type.getDeclaredFields()) {
				if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
					continue;
				}
				field.setAccessible(true);
				try {
					final Object value = field.get(object);
					later(field.getType().isPrimitive() ? null : value, open);
					if (field.isSynthetic()) {
						continue; // the enclosing object of an inner class: it never changes
					}
					fields.add(() -> set(field, object, value));
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
			}
		}
	}

	private static void set(Field field, Object object, Object value) {
		try {
			if (field.get(object) != value) {
				field.set(object, value);
			}
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	@SuppressWarnings("unchecked")
	private void keepCollection(final Collection<?> collection, Deque<Object> open) {
		read.add(collection);
		final Object[] elements = collection.toArray();
		for (Object element : elements) {
			later(element, open);
		}
		(collection instanceof Set ? hashed : lists).add(() -> {
			if (!sameObjects(collection.toArray(), elements)) {
				collection.clear();
				Collections.addAll((Collection<Object>) collection, elements);
			}
		});
	}

	@SuppressWarnings("unchecked")
	private void keepMap(final Map<?, ?> map, Deque<Object> open) {
		read.add(map);
		final Object[] entries = entries(map);
		for (Object part : entries) {
			later(part, open);
		}
		hashed.add(() -> {
			if (!sameObjects(entries(map), entries)) {
				map.clear();
				for (int i = 0; i < entries.length; i += 2) {
					((Map<Object, Object>) map).put(entries[i], entries[i + 1]);
				}
			}
		});
	}

	/** @return keys and values in turn */
	private static Object[] entries(Map<?, ?> map) {
		List<Object> out = new ArrayList<Object>(2 * map.size());
		for (Map.Entry<?, ?> entry : map.entrySet()) {
			out.add(entry.getKey());
			out.add(entry.getValue());
		}
		return out.toArray();
	}

	private void keepArray(final Object array, Deque<Object> open) {
		read.add(array);
		final int length = Array.getLength(array);
		final Object copy = Array.newInstance(array.getClass().getComponentType(), length);
		System.arraycopy(array, 0, copy, 0, length);
		if (array instanceof Object[]) {
			for (Object element : (Object[]) array) {
				later(element, open);
			}
		}
		lists.add(() -> System.arraycopy(copy, 0, array, 0, length));
	}

	private static boolean sameObjects(Object[] some, Object[] others) {
		boolean same = some.length == others.length;
		for (int i = 0; same && i < some.length; i++) {
			same = some[i] == others[i];
		}
		return same;
	}
}
