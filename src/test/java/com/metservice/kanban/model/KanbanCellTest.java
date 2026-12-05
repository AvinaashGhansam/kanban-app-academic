package com.metservice.kanban.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class KanbanCellTest {

    @Test
    void workItem_isEmptyCell_ReturnsTrueWhenNoWorkItemPresent() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanCell cell = new KanbanCell(type);

        assertTrue(cell.isEmptyCell());
    }

    @Test
    void workItem_setWorkItem_MakesCellNonEmpty() {
        WorkItemType type = mock(WorkItemType.class);
        WorkItem workItem = mock(WorkItem.class);

        KanbanCell cell = new KanbanCell(type);

        cell.setWorkItem(workItem);

        assertFalse(cell.isEmptyCell());
        assertSame(workItem, cell.getWorkItem());
    }

    @Test
    void workItem_setWorkItem_ThrowsWhenCellAlreadyOccupied() {
        WorkItemType type = mock(WorkItemType.class);
        WorkItem firstItem = mock(WorkItem.class);
        WorkItem secondItem = mock(WorkItem.class);

        KanbanCell cell = new KanbanCell(type);
        cell.setWorkItem(firstItem);

        IllegalArgumentException exception =
                assertThrows(IllegalArgumentException.class, () -> cell.setWorkItem(secondItem));

        assertEquals("work item already exists in this position", exception.getMessage());
    }

    @Test
    void workItem_clone_CreatesIndependentCell() {
        WorkItemType type = mock(WorkItemType.class);
        WorkItem workItem = mock(WorkItem.class);

        KanbanCell original = new KanbanCell(type);
        original.setWorkItem(workItem);

        KanbanCell clone = original.clone();

        assertNotSame(original, clone);
        assertSame(original.getWorkItem(), clone.getWorkItem());
        assertSame(original.getWorkItemType(), clone.getWorkItemType());
    }

    @Test
    void cell_toString_ReturnsEmptyCellWhenNoWorkItemPresent() {
        KanbanCell cell = new KanbanCell(mock(WorkItemType.class));

        assertEquals("empty cell", cell.toString());
    }

    @Test
    void cell_toString_ReturnsWorkItemStringWhenOccupied() {
        WorkItemType type = mock(WorkItemType.class);
        WorkItem workItem = mock(WorkItem.class);

        when(workItem.toString()).thenReturn("WI-123");

        KanbanCell cell = new KanbanCell(type);
        cell.setWorkItem(workItem);

        assertEquals("WI-123", cell.toString());
    }

    @Test
    void cell_toFixedWidthString_ReturnsSingleSpaceWhenEmpty() {
        KanbanCell cell = new KanbanCell(mock(WorkItemType.class));

        assertEquals("   ", cell.toFixedWidthString()); // copied empty cell string from KanbanCell.java
    }

    @Test
    void cell_toFixedWidthString_FormatsWorkItemId() {
        WorkItemType type = mock(WorkItemType.class);
        WorkItem workItem = mock(WorkItem.class);

        when(workItem.getId()).thenReturn(7);

        KanbanCell cell = new KanbanCell(type);
        cell.setWorkItem(workItem);

        assertEquals("  7", cell.toFixedWidthString());
    }

    @Test
    void cell_workItemsAboveBelowAndTop_AreStoredCorrectly() {
        WorkItemType type = mock(WorkItemType.class);

        WorkItem above = mock(WorkItem.class);
        WorkItem below = mock(WorkItem.class);
        WorkItem top = mock(WorkItem.class);

        KanbanCell cell = new KanbanCell(type);

        cell.setWorkItemAbove(above);
        cell.setWorkItemBelow(below);
        cell.setWorkItemTop(top);

        assertSame(above, cell.getWorkItemAbove());
        assertSame(below, cell.getWorkItemBelow());
        assertSame(top, cell.getWorkItemTop());
    }

    @Test
    void cell_getWorkItemType_ReturnsTypePassedToConstructor() {
        WorkItemType type = mock(WorkItemType.class);

        KanbanCell cell = new KanbanCell(type);

        assertSame(type, cell.getWorkItemType());
    }
}
