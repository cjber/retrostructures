package dev.cjber.retrostructures;

import java.util.List;

/** Splits a sorted list into chat-sized pages. Pure Java so unit tests cover the bounds. */
public final class ListPage {
	public static final int DEFAULT_PAGE_SIZE = 8;

	private ListPage() {
	}

	public static int pageCount(int itemCount, int pageSize) {
		if (itemCount <= 0 || pageSize <= 0) {
			return 1;
		}
		return (itemCount + pageSize - 1) / pageSize;
	}

	/** Returns the page's items for a 1-based page number, or an empty list when out of range. */
	public static <T> List<T> slice(List<T> items, int page, int pageSize) {
		if (page < 1 || pageSize <= 0) {
			return List.of();
		}
		int from = (page - 1) * pageSize;
		if (from >= items.size()) {
			return List.of();
		}
		int to = Math.min(items.size(), from + pageSize);
		return List.copyOf(items.subList(from, to));
	}
}
