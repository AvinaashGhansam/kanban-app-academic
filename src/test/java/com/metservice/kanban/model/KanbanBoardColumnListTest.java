package com.metservice.kanban.model;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

class KanbanBoardColumnListTest {

    @Test
    void phase_getPhase_ReturnsTrueWhenPhaseExists() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);
        KanbanBoardColumn doing = mock(KanbanBoardColumn.class);

        when(todo.getPhase()).thenReturn("Todo");
        when(doing.getPhase()).thenReturn("Doing");

        KanbanBoardColumnList list = new KanbanBoardColumnList(todo, doing);

        assertTrue(list.containsPhase("Todo"));
        assertTrue(list.containsPhase("Doing"));
    }

    @Test
    void phase_getPhase_ReturnsFalseWhenPhaseDoesNotExist() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);

        when(todo.getPhase()).thenReturn("Todo");

        KanbanBoardColumnList list = new KanbanBoardColumnList(todo);

        assertFalse(list.containsPhase("Done"));
    }

    @Test
    void phase_getPhase_IndexOfPhaseReturnsCorrectIndex() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);
        KanbanBoardColumn doing = mock(KanbanBoardColumn.class);
        KanbanBoardColumn done = mock(KanbanBoardColumn.class);

        when(todo.getPhase()).thenReturn("Todo");
        when(doing.getPhase()).thenReturn("Doing");
        when(done.getPhase()).thenReturn("Done");

        KanbanBoardColumnList list = new KanbanBoardColumnList(todo, doing, done);

        assertAll(
                () -> assertEquals(0, list.getIndexOfPhase("Todo")),
                () -> assertEquals(1, list.getIndexOfPhase("Doing")),
                () -> assertEquals(2, list.getIndexOfPhase("Done")));
    }

    @Test
    void phase_getPhase_IndexOfPhaseThrowsForUnknownPhase() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);

        when(todo.getPhase()).thenReturn("Todo");

        KanbanBoardColumnList list = new KanbanBoardColumnList(todo);

        IllegalArgumentException exception =
                assertThrows(IllegalArgumentException.class, () -> list.getIndexOfPhase("Unknown"));

        assertEquals("phase not in list: Unknown", exception.getMessage());
    }

    @Test
    void phase_getPhase_filterRemovesItemsWhosePhaseIsNotOnBoard() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);
        KanbanBoardColumn doing = mock(KanbanBoardColumn.class);

        when(todo.getPhase()).thenReturn("Todo");
        when(doing.getPhase()).thenReturn("Doing");

        WorkItem todoItem = mock(WorkItem.class);
        WorkItem doingItem = mock(WorkItem.class);
        WorkItem otherItem = mock(WorkItem.class);

        when(todoItem.getCurrentPhase()).thenReturn("Todo");
        when(doingItem.getCurrentPhase()).thenReturn("Doing");
        when(otherItem.getCurrentPhase()).thenReturn("Archived");

        KanbanBoardColumnList board = new KanbanBoardColumnList(todo, doing);

        List<WorkItem> result = board.filter(List.of(todoItem, doingItem, otherItem));

        assertAll(
                () -> assertEquals(2, result.size()),
                () -> assertTrue(result.contains(todoItem)),
                () -> assertTrue(result.contains(doingItem)),
                () -> assertFalse(result.contains(otherItem)));
    }

    @Test
    void phase_getCurrentPhase_filterSortsUsingComparatorWhenProvided() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);

        when(todo.getPhase()).thenReturn("Todo");

        WorkItem firstItem = mock(WorkItem.class, "firstItem");
        WorkItem secondItem = mock(WorkItem.class, "secondItem");

        when(firstItem.getCurrentPhase()).thenReturn("Todo");
        when(secondItem.getCurrentPhase()).thenReturn("Todo");

        Comparator<WorkItem> comparator = Comparator.comparingInt(item -> item == firstItem ? 2 : 1);

        KanbanBoardColumnList board = new KanbanBoardColumnList(todo);

        List<WorkItem> result = board.filter(List.of(firstItem, secondItem), comparator);

        assertAll(
                () -> assertEquals(2, result.size()),
                () -> assertSame(secondItem, result.get(0)),
                () -> assertSame(firstItem, result.get(1)));
    }

    @Test
    void column_copyInputList_constructorCopiesInputList() {
        KanbanBoardColumn column = mock(KanbanBoardColumn.class);

        List<KanbanBoardColumn> source = new ArrayList<>();
        source.add(column);

        KanbanBoardColumnList list = new KanbanBoardColumnList(source);

        source.clear();

        assertEquals(1, list.size());
    }

    @Test
    void list_getCurrentPhase_filterWithoutComparatorPreservesInputOrder() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);
        when(todo.getPhase()).thenReturn("Todo");

        WorkItem first = mock(WorkItem.class, "first");
        WorkItem second = mock(WorkItem.class, "second");

        when(first.getCurrentPhase()).thenReturn("Todo");
        when(second.getCurrentPhase()).thenReturn("Todo");

        KanbanBoardColumnList board = new KanbanBoardColumnList(todo);

        List<WorkItem> result = board.filter(List.of(first, second));

        assertEquals(List.of(first, second), result);
    }

    @Test
    void list_filter_filterReturnsNewListInstance() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);
        when(todo.getPhase()).thenReturn("Todo");

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        List<WorkItem> input = List.of(item);

        KanbanBoardColumnList board = new KanbanBoardColumnList(todo);

        List<WorkItem> result = board.filter(input);

        assertNotSame(input, result);
    }

    @Test
    void list_listSize_listConstructorPopulatesContents() {
        KanbanBoardColumn todo = mock(KanbanBoardColumn.class);

        KanbanBoardColumnList list = new KanbanBoardColumnList(List.of(todo));

        assertEquals(1, list.size());
        assertSame(todo, list.get(0));
    }
}
