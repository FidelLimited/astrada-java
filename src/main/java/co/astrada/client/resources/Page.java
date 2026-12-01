package co.astrada.client.resources;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * One page of a list: {@link #getItems()}, {@link #hasMore()} and {@link #getNextCursor()}. Every
 * list call of the client returns one; {@code listAll(request)} walks every page for you.
 * Hand-written; not generated.
 *
 * <pre>{@code
 * Page<Subaccount> page = client.subaccounts().list(ListSubaccountsRequest.builder().limit(10).build());
 * for (Subaccount s : page.getItems()) { ... }
 * if (page.hasMore()) {
 *     page = client.subaccounts().list(ListSubaccountsRequest.builder().cursor(page.getNextCursor()).build());
 * }
 * }</pre>
 *
 * @param <T> the item type
 */
public final class Page<T> {
    private final List<T> items;
    private final String nextCursor;
    private final Integer nextOffset;
    private final Object body;

    private Page(List<T> items, String nextCursor, Integer nextOffset, Object body) {
        this.items = items == null ? Collections.<T>emptyList() : Collections.unmodifiableList(items);
        this.nextCursor = nextCursor;
        this.nextOffset = nextOffset;
        this.body = body;
    }

    /** A page of {@code items} read from a list body (a generated list model). */
    static <T> Page<T> of(List<T> items, Object body) {
        String cursor = null;
        Integer offset = null;
        if (body instanceof co.astrada.client.pagination.Page) {
            co.astrada.client.pagination.Page p = (co.astrada.client.pagination.Page) body;
            cursor = p.nextCursor();
            offset = p.nextOffset();
        }
        // One rule for callers: pass getNextCursor() back. An offset list's cursor is its offset.
        if (cursor == null && offset != null) {
            cursor = String.valueOf(offset);
        }
        return new Page<T>(items, cursor, offset, body);
    }

    /** The items of this page, in the API's order; empty, never null. */
    public List<T> getItems() {
        return items;
    }

    /** Whether there is a next page. */
    public boolean hasMore() {
        return nextCursor != null;
    }

    /**
     * The {@code cursor} for the next page, taken from the response (you never read a URL), or null
     * on the last page; pass it to the request builder's {@code cursor(...)}. For the lists that page
     * by offset (cards, card subscriptions, network bulk feeds) it is the next offset as text, and
     * their request builders take it the same way.
     */
    public String getNextCursor() {
        return nextCursor;
    }

    /** The next page's {@code offset} for an offset list, as a number; null on the last page or for a cursor list. */
    public Integer getNextOffset() {
        return nextOffset;
    }

    /** The list body as the API sent it (the generated list model), for anything else it carries. */
    public Object getBody() {
        return body;
    }

    /**
     * Every item of a list, page after page. {@code positionOf} gives the cursor a request starts
     * at (null for the first page) and {@code atCursor} the request for the next page; a list with
     * no paging passes null for both. Stops at the last page, and also when the API hands back a
     * cursor it already gave (the same one again, or an earlier one), so a repeating cursor can
     * never make the loop fetch forever.
     */
    static <R, T> Iterable<T> walk(R first, Function<R, Page<T>> fetch, Function<R, String> positionOf,
                                   BiFunction<R, String, R> atCursor) {
        return () -> new Iterator<T>() {
            private R request = first;
            private final java.util.Set<String> seen = new java.util.HashSet<>();
            private Iterator<T> current = Collections.emptyIterator();

            @Override
            public boolean hasNext() {
                while (!current.hasNext() && request != null) {
                    if (positionOf != null) {
                        String at = positionOf.apply(request);
                        if (at != null) {
                            seen.add(at);
                        }
                    }
                    Page<T> page = fetch.apply(request);
                    String next = page.getNextCursor();
                    request = next == null || atCursor == null || !seen.add(next) ? null : atCursor.apply(request, next);
                    current = page.getItems().iterator();
                }
                return current.hasNext();
            }

            @Override
            public T next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return current.next();
            }
        };
    }

    @Override
    public String toString() {
        return "Page{items=" + items.size() + ", nextCursor=" + nextCursor + ", nextOffset=" + nextOffset + "}";
    }
}
