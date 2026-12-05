package com.metservice.kanban.model;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Comparator;
import org.junit.jupiter.api.Test;

class KanbanBoardBuilderTest {

    @Test
    void workItem_buildKanbanBacklog_SetsAboveBelowAndTopReferences() {

        WorkItemType featureType = new WorkItemType("Todo", "Done");
        featureType.setName("Feature");

        TreeNode<WorkItemType> root = TreeNode.create(WorkItemType.class, featureType);

        WorkItemTypeCollection types = new WorkItemTypeCollection(root);

        WorkItem item1 = new WorkItem(1, featureType);
        item1.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItem item2 = new WorkItem(2, featureType);
        item2.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItem item3 = new WorkItem(3, featureType);
        item3.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItemTree tree = mock(WorkItemTree.class);

        when(tree.getChildrenWithType(WorkItem.ROOT_WORK_ITEM_ID, featureType, null))
                .thenReturn(asList(item1, item2, item3));

        KanbanBoardColumn column = mock(KanbanBoardColumn.class);
        when(column.getPhase()).thenReturn("Todo");

        KanbanBoardBuilder builder = new KanbanBoardBuilder(new KanbanBoardColumnList(column), types, tree);

        KanbanBacklog backlog = builder.buildKanbanBacklog(null);

        assertEquals(3, backlog.size());

        KanbanCell first = backlog.get(0);
        KanbanCell second = backlog.get(1);
        KanbanCell third = backlog.get(2);

        assertAll(
                () -> assertNull(first.getWorkItemAbove()),
                () -> assertEquals(item2, first.getWorkItemBelow()),
                () -> assertEquals(item1, second.getWorkItemAbove()),
                () -> assertEquals(item3, second.getWorkItemBelow()),
                () -> assertEquals(item1, third.getWorkItemTop()));
    }

    @Test
    void workItem_buildKanbanBacklog_FiltersItemsNotOnBoard() {

        WorkItemType featureType = new WorkItemType("Todo", "Done");
        featureType.setName("Feature");

        TreeNode<WorkItemType> root = TreeNode.create(WorkItemType.class, featureType);

        WorkItemTypeCollection types = new WorkItemTypeCollection(root);

        WorkItem visible = new WorkItem(1, featureType);
        visible.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItem hidden = new WorkItem(2, featureType);
        hidden.setDate("Done", org.joda.time.LocalDate.now());

        WorkItemTree tree = mock(WorkItemTree.class);

        when(tree.getChildrenWithType(WorkItem.ROOT_WORK_ITEM_ID, featureType, null))
                .thenReturn(asList(visible, hidden));

        KanbanBoardColumn todoColumn = mock(KanbanBoardColumn.class);
        when(todoColumn.getPhase()).thenReturn("Todo");

        KanbanBoardBuilder builder = new KanbanBoardBuilder(new KanbanBoardColumnList(todoColumn), types, tree);

        KanbanBacklog backlog = builder.buildKanbanBacklog(null);

        assertEquals(1, backlog.size());
        assertEquals(visible, backlog.get(0).getWorkItem());
    }

    @Test
    void workItem_buildKanbanBacklog_FiltersByWorkStream() {

        WorkItemType featureType = new WorkItemType("Todo", "Done");
        featureType.setName("Feature");

        TreeNode<WorkItemType> root = TreeNode.create(WorkItemType.class, featureType);

        WorkItemTypeCollection types = new WorkItemTypeCollection(root);

        WorkItem platformItem = new WorkItem(1, featureType);
        platformItem.setDate("Todo", org.joda.time.LocalDate.now());
        platformItem.setWorkStreams(asList("Platform"));

        WorkItemTree tree = mock(WorkItemTree.class);

        when(tree.getChildrenWithType(WorkItem.ROOT_WORK_ITEM_ID, featureType, "Platform"))
                .thenReturn(asList(platformItem));

        KanbanBoardColumn column = mock(KanbanBoardColumn.class);
        when(column.getPhase()).thenReturn("Todo");

        KanbanBoardBuilder builder = new KanbanBoardBuilder(new KanbanBoardColumnList(column), types, tree);

        KanbanBacklog backlog = builder.buildKanbanBacklog("Platform");

        assertEquals(1, backlog.size());
        assertEquals(platformItem, backlog.get(0).getWorkItem());
    }

    @Test
    void workItem_build_HidesItemsWhosePhaseIsNotRepresentedByBoard() {

        WorkItemType type = new WorkItemType("Todo", "Done");
        type.setName("Feature");

        TreeNode<WorkItemType> root = TreeNode.create(WorkItemType.class, type);

        WorkItemTypeCollection types = new WorkItemTypeCollection(root);

        WorkItem hidden = new WorkItem(999, type);
        hidden.setDate("Done", org.joda.time.LocalDate.now());

        WorkItemTree tree = mock(WorkItemTree.class);

        when(tree.getChildrenWithType(WorkItem.ROOT_WORK_ITEM_ID, type, null)).thenReturn(asList(hidden));

        KanbanBoardColumn todoColumn = mock(KanbanBoardColumn.class);

        when(todoColumn.getPhase()).thenReturn("Todo");
        when(todoColumn.getWorkItemType()).thenReturn(type);

        KanbanBoardBuilder builder = new KanbanBoardBuilder(new KanbanBoardColumnList(todoColumn), types, tree);

        KanbanBoard board = builder.build(null, null);

        assertFalse(board.toString().contains("999"));
    }

    @Test
    void workItem_build_PlacesStoriesUnderTheirFeature() {

        WorkItemType featureType = new WorkItemType("Todo", "Done");
        featureType.setName("Feature");

        WorkItemType storyType = new WorkItemType("Todo", "Done");
        storyType.setName("Story");

        TreeNode<WorkItemType> storyNode = TreeNode.create(WorkItemType.class, storyType);

        TreeNode<WorkItemType> featureNode = TreeNode.create(WorkItemType.class, featureType, storyNode);

        WorkItemTypeCollection types = new WorkItemTypeCollection(featureNode);

        WorkItem feature = new WorkItem(1, featureType);
        feature.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItem story = new WorkItem(101, 1, storyType);
        story.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItemTree tree = mock(WorkItemTree.class);

        when(tree.getChildrenWithType(WorkItem.ROOT_WORK_ITEM_ID, featureType, null))
                .thenReturn(asList(feature));

        when(tree.getChildrenWithType(1, storyType, null)).thenReturn(asList(story));

        KanbanBoardColumn featureColumn = mock(KanbanBoardColumn.class);

        when(featureColumn.getPhase()).thenReturn("Todo");
        when(featureColumn.getWorkItemType()).thenReturn(featureType);

        KanbanBoardBuilder builder = new KanbanBoardBuilder(new KanbanBoardColumnList(featureColumn), types, tree);

        KanbanBoard board = builder.build(null, null);

        String boardString = board.toString();

        assertTrue(boardString.contains("1"));
        assertTrue(boardString.contains("101"));
    }

    @Test
    void workItem_build_UsesComparatorToOrderItems() {
        WorkItemType type = new WorkItemType("Todo", "Done");
        type.setName("Feature");

        TreeNode<WorkItemType> root = TreeNode.create(WorkItemType.class, type);

        WorkItemTypeCollection types = new WorkItemTypeCollection(root);

        WorkItem item1 = new WorkItem(1, type);
        item1.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItem item2 = new WorkItem(2, type);
        item2.setDate("Todo", org.joda.time.LocalDate.now());

        WorkItemTree tree = mock(WorkItemTree.class);

        when(tree.getChildrenWithType(WorkItem.ROOT_WORK_ITEM_ID, type, null)).thenReturn(asList(item1, item2));

        KanbanBoardColumn column = mock(KanbanBoardColumn.class);

        when(column.getPhase()).thenReturn("Todo");
        when(column.getWorkItemType()).thenReturn(type);

        Comparator<WorkItem> comparator = (a, b) -> Integer.compare(b.getId(), a.getId());

        KanbanBoardBuilder builder = new KanbanBoardBuilder(new KanbanBoardColumnList(column), types, tree);

        KanbanBoard board = builder.build(null, comparator);

        assertEquals(item2, board.getCell(0, 0).getWorkItem());
    }
}
