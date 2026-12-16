package dev.cjber.retrostructures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ListPageTest {
	private static final List<String> ITEMS = List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k");

	@Test
	void countsPages() {
		assertEquals(1, ListPage.pageCount(0, 10));
		assertEquals(1, ListPage.pageCount(1, 10));
		assertEquals(1, ListPage.pageCount(10, 10));
		assertEquals(2, ListPage.pageCount(11, 10));
		assertEquals(1, ListPage.pageCount(11, 0));
	}

	@Test
	void slicesPagesAndLastPartialPage() {
		assertEquals(List.of("a", "b"), ListPage.slice(ITEMS, 1, 2));
		assertEquals(List.of("i", "j"), ListPage.slice(ITEMS, 5, 2));
		assertEquals(List.of("k"), ListPage.slice(ITEMS, 6, 2));
	}

	@Test
	void rejectsOutOfRangePages() {
		assertTrue(ListPage.slice(ITEMS, 0, 10).isEmpty());
		assertTrue(ListPage.slice(ITEMS, 4, 5).isEmpty());
		assertTrue(ListPage.slice(ITEMS, 1, 0).isEmpty());
		assertTrue(ListPage.slice(List.of(), 1, 10).isEmpty());
	}
}
