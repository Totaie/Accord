package dev.accords.compat;

import java.util.AbstractList;
import java.util.HashSet;
import java.util.List;
import java.util.RandomAccess;
import java.util.Set;

/**
 * A read-only view of a list whose {@code contains} is a hash lookup. Used for EMI++ (EMIxx 2.1.0):
 * after every EMI search it asks its 14,000-stack source list {@code contains(stack)} once per result,
 * which is quadratic and kept a whole core busy for long stretches whenever an inventory opened
 * (profiled 2026-10-27). EMI's stacks hash by their item/fluid key and are only equal when the keys
 * match, so the set gives the same answers as the list. The last view is reused while the source list
 * is the same object with the same size (EMIxx replaces the list rather than editing it).
 */
public final class SetBackedList<E> extends AbstractList<E> implements RandomAccess {

    private static volatile SetBackedList<?> last;

    private final List<E> base;
    private final int baseSize;
    private final Set<Object> set;

    private SetBackedList(List<E> base) {
        this.base = base;
        this.baseSize = base.size();
        this.set = new HashSet<>(base);
    }

    @SuppressWarnings("unchecked")
    public static <E> List<E> of(List<E> base) {
        if (base == null) {
            return null;
        }
        SetBackedList<?> cached = last;
        if (cached != null && cached.base == base && cached.baseSize == base.size()) {
            return (List<E>) cached;
        }
        SetBackedList<E> view = new SetBackedList<>(base);
        last = view;
        return view;
    }

    @Override
    public E get(int index) {
        return base.get(index);
    }

    @Override
    public int size() {
        return base.size();
    }

    @Override
    public boolean contains(Object o) {
        return set.contains(o);
    }
}
