package com.metservice.kanban.model;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collection;
import org.junit.jupiter.api.Test;

class KanbanBoardRowTest {

    private KanbanBoardColumn createColumn(String phase, WorkItemType type) {

        KanbanBoardColumn column = mock(KanbanBoardColumn.class);

        when(column.getPhase()).thenReturn(phase);
        when(column.getWorkItemType()).thenReturn(type);

        return column;
    }

    @Test
    void workItem_canAdd_ReturnsTrueForEmptyCell() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        assertTrue(row.canAdd(item));
    }

    @Test
    void workItem_canAdd_ReturnsFalseForOccupiedCell() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem existing = mock(WorkItem.class);
        when(existing.getCurrentPhase()).thenReturn("Todo");

        row.insert(existing, null, null, null);

        WorkItem another = mock(WorkItem.class);
        when(another.getCurrentPhase()).thenReturn("Todo");

        assertFalse(row.canAdd(another));
    }

    @Test
    void workItem_insertStores_WorkItemAndReferences() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        WorkItem above = mock(WorkItem.class);
        WorkItem below = mock(WorkItem.class);
        WorkItem top = mock(WorkItem.class);

        when(item.getCurrentPhase()).thenReturn("Todo");

        row.insert(item, above, below, top);

        KanbanCell cell = row.getCell(0);

        assertAll(
                () -> assertSame(item, cell.getWorkItem()),
                () -> assertSame(above, cell.getWorkItemAbove()),
                () -> assertSame(below, cell.getWorkItemBelow()),
                () -> assertSame(top, cell.getWorkItemTop()));
    }

    @Test
    void workItem_merge_CopiesCellsFromOtherRow() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow source = new KanbanBoardRow(columns);
        KanbanBoardRow target = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        source.insert(item, null, null, null);

        target.merge(source);

        assertSame(item, target.getCell(0).getWorkItem());
    }

    @Test
    void workItem_merge_ThrowsWhenRowsHaveDifferentColumnLists() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns1 = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardColumnList columns2 = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow row1 = new KanbanBoardRow(columns1);
        KanbanBoardRow row2 = new KanbanBoardRow(columns2);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> row1.merge(row2));

        assertEquals("rows must contain the same phases", exception.getMessage());
    }

    @Test
    void workItem_clone_CreatesIndependentRow() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow original = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        original.insert(item, null, null, null);

        KanbanBoardRow clone = original.clone();

        assertNotSame(original, clone);
        assertNotSame(original.getCell(0), clone.getCell(0));
        assertSame(original.getCell(0).getWorkItem(), clone.getCell(0).getWorkItem());
    }

    @Test
    void workItem_hasItemOfType_ReturnsTrueWhenTypeExists() {
        WorkItemType bugType = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", bugType));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        row.insert(item, null, null, null);

        assertTrue(row.hasItemOfType(bugType));
    }

    @Test
    void workItem_listOfCellsOfType_ReturnsMatchingCellsOnly() {
        WorkItemType bugType = mock(WorkItemType.class);
        WorkItemType taskType = mock(WorkItemType.class);

        KanbanBoardColumnList columns =
                new KanbanBoardColumnList(asList(createColumn("Todo", bugType), createColumn("Doing", taskType)));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem bug = mock(WorkItem.class);
        WorkItem task = mock(WorkItem.class);

        when(bug.getCurrentPhase()).thenReturn("Todo");
        when(task.getCurrentPhase()).thenReturn("Doing");

        row.insert(bug, null, null, null);
        row.insert(task, null, null, null);

        Collection<KanbanCell> result = row.listOfCellsOfType(bugType);

        assertEquals(1, result.size());

        KanbanCell cell = result.iterator().next();

        assertSame(bug, cell.getWorkItem());
    }

    @Test
    void workItem_hasItemOfType_ReturnsFalseWhenTypeDoesNotExist() {
        WorkItemType bugType = mock(WorkItemType.class);
        WorkItemType taskType = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", bugType));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        row.insert(item, null, null, null);

        assertFalse(row.hasItemOfType(taskType));
    }

    @Test
    void workItem_listOfCellsOfType_ReturnsEmptyCollectionWhenNoMatches() {
        WorkItemType bugType = mock(WorkItemType.class);
        WorkItemType taskType = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", bugType));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        assertTrue(row.listOfCellsOfType(taskType).isEmpty());
    }

    @Test
    void workItem_listOfCellsOfType_ReturnsUnmodifiableCollection() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        Collection<KanbanCell> cells = row.listOfCellsOfType(type);

        assertThrows(UnsupportedOperationException.class, () -> cells.add(mock(KanbanCell.class)));
    }

    @Test
    void workItem_merge_DoesNotReplaceExistingCellWithEmptyCell() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardColumnList columns = new KanbanBoardColumnList(createColumn("Todo", type));

        KanbanBoardRow target = new KanbanBoardRow(columns);
        KanbanBoardRow source = new KanbanBoardRow(columns);

        WorkItem item = mock(WorkItem.class);
        when(item.getCurrentPhase()).thenReturn("Todo");

        target.insert(item, null, null, null);

        target.merge(source);

        assertSame(item, target.getCell(0).getWorkItem());
    }

    @Test
    void row_iterator_DoesNotAllowModification() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanBoardRow row = new KanbanBoardRow(new KanbanBoardColumnList(createColumn("Todo", type)));

        assertThrows(UnsupportedOperationException.class, () -> row.iterator().remove());
    }

    @Test
    void row_toString_ReturnsBoardRepresentation() {
        WorkItemType bugType = mock(WorkItemType.class);
        WorkItemType taskType = mock(WorkItemType.class);

        KanbanBoardColumnList columns =
                new KanbanBoardColumnList(asList(createColumn("Todo", bugType), createColumn("Doing", taskType)));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        WorkItem bug = mock(WorkItem.class);
        WorkItem task = mock(WorkItem.class);

        when(bug.getCurrentPhase()).thenReturn("Todo");
        when(task.getCurrentPhase()).thenReturn("Doing");

        when(bug.getId()).thenReturn(1);
        when(task.getId()).thenReturn(23);

        row.insert(bug, null, null, null);
        row.insert(task, null, null, null);

        assertEquals("|  1| 23|", row.toString());
    }

    @Test
    void row_toString_ReturnsEmptyCellsForEmptyRow() {
        WorkItemType type1 = mock(WorkItemType.class);
        WorkItemType type2 = mock(WorkItemType.class);

        KanbanBoardColumnList columns =
                new KanbanBoardColumnList(asList(createColumn("Todo", type1), createColumn("Doing", type2)));

        KanbanBoardRow row = new KanbanBoardRow(columns);

        assertEquals("|   |   |", row.toString());
    }
}
