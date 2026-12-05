package com.metservice.kanban.model;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.apache.commons.lang.SystemUtils;
import org.junit.jupiter.api.Test;

class KanbanBoardTest {

    private KanbanBoardColumn column(String phase, WorkItemType type) {
        KanbanBoardColumn column = mock(KanbanBoardColumn.class);

        when(column.getPhase()).thenReturn(phase);
        when(column.getWorkItemType()).thenReturn(type);

        return column;
    }

    @Test
    void insertCreatesNewRowWhenColumnIsFull() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard board = new KanbanBoard(columns);

        WorkItem first = mock(WorkItem.class);
        WorkItem second = mock(WorkItem.class);

        when(first.getCurrentPhase()).thenReturn("Todo");
        when(second.getCurrentPhase()).thenReturn("Todo");

        board.insert(first, null, null, null);
        board.insert(second, null, null, null);

        assertSame(first, board.getCell(0, 0).getWorkItem());
        assertSame(second, board.getCell(1, 0).getWorkItem());
    }

    @Test
    void getCellReturnsInsertedCell() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard board = new KanbanBoard(columns);

        WorkItem item = mock(WorkItem.class);

        when(item.getCurrentPhase()).thenReturn("Todo");

        board.insert(item, null, null, null);

        KanbanCell cell = board.getCell(0, 0);

        assertSame(item, cell.getWorkItem());
    }

    @Test
    void mergeExtendsBoardToMatchLongerBoard() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard shortBoard = new KanbanBoard(columns);
        KanbanBoard longBoard = new KanbanBoard(columns);

        WorkItem item1 = mock(WorkItem.class);
        WorkItem item2 = mock(WorkItem.class);

        when(item1.getCurrentPhase()).thenReturn("Todo");
        when(item2.getCurrentPhase()).thenReturn("Todo");

        longBoard.insert(item1, null, null, null);
        longBoard.insert(item2, null, null, null);

        shortBoard.merge(longBoard);

        assertSame(item1, shortBoard.getCell(0, 0).getWorkItem());
        assertSame(item2, shortBoard.getCell(1, 0).getWorkItem());
    }

    @Test
    void stackAppendsRowsFromOtherBoard() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard board1 = new KanbanBoard(columns);
        KanbanBoard board2 = new KanbanBoard(columns);

        WorkItem first = mock(WorkItem.class);
        WorkItem second = mock(WorkItem.class);

        when(first.getCurrentPhase()).thenReturn("Todo");
        when(second.getCurrentPhase()).thenReturn("Todo");

        board1.insert(first, null, null, null);
        board2.insert(second, null, null, null);

        board1.stack(board2);

        assertSame(first, board1.getCell(0, 0).getWorkItem());
        assertSame(second, board1.getCell(1, 0).getWorkItem());
    }

    @Test
    void stackClonesRowsRatherThanSharingThem() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard source = new KanbanBoard(columns);
        KanbanBoard destination = new KanbanBoard(columns);

        WorkItem item = mock(WorkItem.class);

        when(item.getCurrentPhase()).thenReturn("Todo");

        source.insert(item, null, null, null);

        destination.stack(source);

        assertNotSame(source.getCell(0, 0), destination.getCell(0, 0));

        assertSame(source.getCell(0, 0).getWorkItem(), destination.getCell(0, 0).getWorkItem());
    }

    @Test
    void getItemsInColumnCountsItemsPerColumn() {
        WorkItemType todoType = mock(WorkItemType.class);
        WorkItemType doneType = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", todoType), column("Done", doneType));

        KanbanBoard board = new KanbanBoard(columns);

        WorkItem todo1 = mock(WorkItem.class);
        WorkItem todo2 = mock(WorkItem.class);
        WorkItem done = mock(WorkItem.class);

        when(todo1.getCurrentPhase()).thenReturn("Todo");
        when(todo2.getCurrentPhase()).thenReturn("Todo");
        when(done.getCurrentPhase()).thenReturn("Done");

        board.insert(todo1, null, null, null);
        board.insert(todo2, null, null, null);
        board.insert(done, null, null, null);

        Map<String, Integer> counts = board.getItemsInColumn();

        assertAll(() -> assertEquals(2, counts.get("Todo")), () -> assertEquals(1, counts.get("Done")));
    }

    @Test
    void getItemsInColumnReturnsEmptyMapForEmptyBoard() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard board = new KanbanBoard(columns);

        assertTrue(board.getItemsInColumn().isEmpty());
    }

    @Test
    void board_toString_ReturnsBoardRepresentation() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard board = new KanbanBoard(columns);

        WorkItem item = mock(WorkItem.class);

        when(item.getCurrentPhase()).thenReturn("Todo");
        when(item.getId()).thenReturn(1);

        board.insert(item, null, null, null);

        assertEquals("|  1|" + SystemUtils.LINE_SEPARATOR, board.toString());
    }

    @Test
    void board_insert_insertUsesExistingRowWhenAnotherColumnIsAvailable() {
        WorkItemType todoType = mock(WorkItemType.class);
        WorkItemType doneType = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", todoType), column("Done", doneType));

        KanbanBoard board = new KanbanBoard(columns);

        WorkItem todo = mock(WorkItem.class);
        WorkItem done = mock(WorkItem.class);

        when(todo.getCurrentPhase()).thenReturn("Todo");
        when(done.getCurrentPhase()).thenReturn("Done");

        board.insert(todo, null, null, null);
        board.insert(done, null, null, null);

        assertSame(todo, board.getCell(0, 0).getWorkItem());
        assertSame(done, board.getCell(0, 1).getWorkItem());
    }

    @Test
    void board_getItemsInColumn_returnsCachedMap() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoard board = new KanbanBoard(new KanbanBoardColumnList(column("Todo", type)));

        Map<String, Integer> first = board.getItemsInColumn();
        Map<String, Integer> second = board.getItemsInColumn();

        assertSame(first, second);
    }

    @Test
    void board_merge_doesNotShrinkBoard() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", type));

        KanbanBoard destination = new KanbanBoard(columns);
        KanbanBoard source = new KanbanBoard(columns);

        WorkItem item1 = mock(WorkItem.class);
        WorkItem item2 = mock(WorkItem.class);
        WorkItem item3 = mock(WorkItem.class);

        when(item1.getCurrentPhase()).thenReturn("Todo");
        when(item2.getCurrentPhase()).thenReturn("Todo");
        when(item3.getCurrentPhase()).thenReturn("Todo");

        // destination has three rows
        destination.insert(item1, null, null, null);
        destination.insert(item2, null, null, null);
        destination.insert(item3, null, null, null);

        source.insert(item1, null, null, null); // source has only one row

        destination.merge(source);

        assertAll(
                () -> assertSame(item1, destination.getCell(0, 0).getWorkItem()),
                () -> assertSame(item2, destination.getCell(1, 0).getWorkItem()),
                () -> assertSame(item3, destination.getCell(2, 0).getWorkItem()));
    }

    @Test
    void board_insert_usesExistingRowWhenAnotherColumnIsAvailable() {
        WorkItemType todoType = mock(WorkItemType.class);
        WorkItemType doneType = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(column("Todo", todoType), column("Done", doneType));

        KanbanBoard board = new KanbanBoard(columns);

        WorkItem todo = mock(WorkItem.class);
        WorkItem done = mock(WorkItem.class);

        when(todo.getCurrentPhase()).thenReturn("Todo");
        when(done.getCurrentPhase()).thenReturn("Done");

        board.insert(todo, null, null, null);
        board.insert(done, null, null, null);

        assertAll(
                () -> assertSame(todo, board.getCell(0, 0).getWorkItem()),
                () -> assertSame(done, board.getCell(0, 1).getWorkItem()));
    }
}
