package com.metservice.kanban.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.metservice.kanban.web.KanbanPersistence;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang.NotImplementedException;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for DefaultKanbanProject.
 *
 * <p>The project is mostly a facade over a {@link WorkItemTree} and a {@link KanbanPersistence}, so both are Mockito
 * mocks and most tests verify that a call is forwarded with the right arguments. Tests that need real tree behavior
 * ({@code addWorkItem}, {@code getWorkStreams}, {@code getStartDate}) use a spy on a real {@link DefaultWorkItemTree}.
 *
 * <p>The work item type hierarchy is four levels deep so that {@code getChildType} can be asked about a type below
 * the root's direct children:
 *
 * <pre>
 * feature
 *  story
 *       task
 *          subtask
 * </pre>
 */
class DefaultKanbanProjectTest {

    private static final String PROJECT_NAME = "Test Project";
    private static final String BACKLOG = "Backlog";
    private static final String IN_PROGRESS = "In Progress";
    private static final String COMPLETED = "Completed";

    private static final int ROOT_ID = WorkItem.ROOT_WORK_ITEM_ID;
    private static final LocalDate BACKLOG_DATE = new LocalDate(2026, 3, 2);
    private static final LocalDate LATER_DATE = new LocalDate(2026, 3, 9);
    private static final String JOURNAL_DATE = "2026-03-02T09:30:00";

    private WorkItemType featureType;
    private WorkItemType storyType;
    private WorkItemType taskType;
    private WorkItemType subtaskType;
    private WorkItemTypeCollection workItemTypes;

    private KanbanBoardColumnList wallColumns;
    private KanbanBoardConfiguration boards;

    private WorkItemTree tree;
    private KanbanPersistence persistence;
    private DefaultKanbanProject project;

    @BeforeEach
    void buildProjectWithMockedTreeAndPersistence() {
        featureType = makeType("feature");
        storyType = makeType("story");
        taskType = makeType("task");
        subtaskType = makeType("subtask");
        workItemTypes = new WorkItemTypeCollection(TreeNode.create(
                WorkItemType.class,
                featureType,
                TreeNode.create(
                        WorkItemType.class,
                        storyType,
                        TreeNode.create(
                                WorkItemType.class, taskType, TreeNode.create(WorkItemType.class, subtaskType)))));

        wallColumns = new KanbanBoardColumnList(new KanbanBoardColumn(featureType, IN_PROGRESS));
        boards = new KanbanBoardConfiguration();
        boards.add(BoardIdentifier.WALL, wallColumns);

        tree = mock(WorkItemTree.class);
        persistence = mock(KanbanPersistence.class);
        project = new DefaultKanbanProject(workItemTypes, boards, tree, persistence, PROJECT_NAME);
    }

    private static WorkItemType makeType(String name) {
        WorkItemType type = new WorkItemType(BACKLOG, IN_PROGRESS, COMPLETED);
        type.setName(name);
        return type;
    }

    private DefaultKanbanProject makeProjectWithRealTree(DefaultWorkItemTree realTree) {
        return new DefaultKanbanProject(workItemTypes, boards, realTree, persistence, PROJECT_NAME);
    }

    private WorkItem stubItem(int id) {
        WorkItem item = mock(WorkItem.class);
        when(tree.getWorkItem(id)).thenReturn(item);
        return item;
    }

    private static WorkItem makeFeature(int id, String workStreams) {
        WorkItem item = new WorkItem(id, ROOT_ID, makeType("feature"), BACKLOG);
        item.setWorkStreamsAsString(workStreams);
        return item;
    }

    private static KanbanJournalItem makeJournalItem(Integer id, String text) {
        return new KanbanJournalItem(id, JOURNAL_DATE, text, "tester");
    }

    private List<KanbanJournalItem> stubJournal(KanbanJournalItem... items) throws IOException {
        List<KanbanJournalItem> journal = new ArrayList<KanbanJournalItem>(List.of(items));
        when(persistence.journalRead()).thenReturn(journal);
        return journal;
    }

    @SuppressWarnings("unchecked")
    private List<KanbanJournalItem> captureWrittenJournal() throws IOException {
        ArgumentCaptor<List<KanbanJournalItem>> written = ArgumentCaptor.forClass(List.class);
        verify(persistence).journalWrite(written.capture());
        return written.getValue();
    }

    @Test
    void getName_AnyProject_ReturnsNamePassedToConstructor() {
        assertThat(project.getName()).isEqualTo(PROJECT_NAME);
    }

    @Test
    void getWorkItemTypes_AnyProject_ReturnsCollectionPassedToConstructor() {
        assertThat(project.getWorkItemTypes()).isSameAs(workItemTypes);
    }

    @Test
    void getWorkItemTree_AnyProject_ReturnsTreePassedToConstructor() {
        assertThat(project.getWorkItemTree()).isSameAs(tree);
    }

    @Test
    void getColumns_ConfiguredBoard_ReturnsThatBoardsColumns() {
        assertThat(project.getColumns(BoardIdentifier.WALL)).isSameAs(wallColumns);
    }

    @Test
    void getWallColumns_WallConfigured_ReturnsWallColumns() {
        assertThat(project.getWallColumns()).isSameAs(wallColumns);
    }

    @Test
    void getWallColumns_WallNotConfigured_ReturnsNull() {
        DefaultKanbanProject noBoards = new DefaultKanbanProject(
                workItemTypes, new KanbanBoardConfiguration(), tree, persistence, PROJECT_NAME);

        assertThat(noBoards.getWallColumns()).isNull();
    }

    @Test
    void getWorkItemById_KnownId_ReturnsItemFromTree() {
        WorkItem item = stubItem(5);

        assertThat(project.getWorkItemById(5)).isSameAs(item);
    }

    @Test
    void getWorkItemById_UnknownId_ReturnsNull() {
        assertThat(project.getWorkItemById(99)).isNull();
    }

    @Test
    void advance_KnownId_AdvancesThatItemOnGivenDate() {
        WorkItem item = stubItem(5);

        project.advance(5, LATER_DATE);

        verify(item).advance(LATER_DATE);
    }

    @Test
    void stop_KnownId_StopsThatItem() {
        WorkItem item = stubItem(5);

        project.stop(5);

        verify(item).stop();
    }

    @Test
    void move_KnownIds_MovesItemRelativeToTarget() {
        WorkItem item = stubItem(5);
        WorkItem target = stubItem(6);

        project.move(5, 6, true);

        verify(tree).move(item, target, true);
    }

    @Test
    void move_BeforeTarget_PassesAfterFalse() {
        WorkItem item = stubItem(5);
        WorkItem target = stubItem(6);

        project.move(5, 6, false);

        verify(tree).move(item, target, false);
    }

    @Test
    void deleteWorkItem_AnyId_DeletesFromTree() {
        project.deleteWorkItem(5);

        verify(tree).delete(5);
    }

    @Test
    void reparentWorkItem_AnyIds_ReparentsInTree() {
        project.reparentWorkItem(5, 2);

        verify(tree).reparent(5, 2);
    }

    @Test
    void reorder_IdList_PassesItemsToTreeInGivenOrder() {
        WorkItem moved = stubItem(5);
        WorkItem first = stubItem(7);
        WorkItem second = stubItem(6);

        project.reorder(5, new Integer[] {7, 6});

        verify(tree).reorder(moved, List.of(first, second));
    }

    @Test
    void save_AnyProject_WritesTreeToPersistence() throws IOException {
        project.save();

        verify(persistence).write(tree);
    }

    @Test
    void save_PersistenceFails_PropagatesIOException() throws IOException {
        doThrow(new IOException("disk full")).when(persistence).write(tree);

        assertThatThrownBy(project::save).isInstanceOf(IOException.class).hasMessage("disk full");
    }

    @Test
    void addWorkItem_NewItem_ReturnsNextIdFromTree() {
        DefaultWorkItemTree realTree = spy(new DefaultWorkItemTree());
        realTree.addWorkItem(makeFeature(4, ""));

        int id = makeProjectWithRealTree(realTree)
                .addWorkItem(ROOT_ID, featureType, "New", 1, 2, 3, "", "", false, "", BACKLOG_DATE);

        verify(realTree).getNewId();
        assertThat(id).isEqualTo(5);
    }

    @Test
    void addWorkItem_NewItem_AddsItemToTreeWithEveryField() {
        DefaultWorkItemTree realTree = spy(new DefaultWorkItemTree());

        int id = makeProjectWithRealTree(realTree)
                .addWorkItem(
                        ROOT_ID,
                        featureType,
                        "Login page",
                        5,
                        8,
                        100,
                        "some notes",
                        "FF0000",
                        true,
                        "alpha,beta",
                        BACKLOG_DATE);

        WorkItem added = realTree.getWorkItem(id);
        assertThat(added.getParentId()).isEqualTo(ROOT_ID);
        assertThat(added.getType()).isSameAs(featureType);
        assertThat(added.getName()).isEqualTo("Login page");
        assertThat(added.getAverageCaseEstimate()).isEqualTo(5);
        assertThat(added.getWorstCaseEstimate()).isEqualTo(8);
        assertThat(added.getImportance()).isEqualTo(100);
        assertThat(added.getNotes()).isEqualTo("some notes");
        assertThat(added.getColour()).hasToString("#FF0000");
        assertThat(added.isExcluded()).isTrue();
        assertThat(added.getWorkStreams()).containsExactly("alpha", "beta");
    }

    @Test
    void addWorkItem_NewItem_AdvancesIntoFirstPhaseOnBacklogDate() {
        DefaultWorkItemTree realTree = spy(new DefaultWorkItemTree());

        int id = makeProjectWithRealTree(realTree)
                .addWorkItem(ROOT_ID, featureType, "New", 1, 2, 3, "", "", false, "", BACKLOG_DATE);

        WorkItem added = realTree.getWorkItem(id);
        assertThat(added.getCurrentPhase()).isEqualTo(BACKLOG);
        assertThat(added.getDate(BACKLOG)).isEqualTo(BACKLOG_DATE);
    }

    @Test
    void addWorkItem_ChildOfExistingItem_KeepsParentId() {
        DefaultWorkItemTree realTree = spy(new DefaultWorkItemTree());
        realTree.addWorkItem(makeFeature(1, ""));

        int id = makeProjectWithRealTree(realTree)
                .addWorkItem(1, storyType, "Child", 1, 2, 3, "", "", false, "", BACKLOG_DATE);

        assertThat(realTree.getWorkItem(id).getParentId()).isEqualTo(1);
        assertThat(realTree.getChildren(1)).extracting(WorkItem::getId).containsExactly(id);
    }

    @Test
    void getWorkStreams_NoItems_ReturnsEmptySet() {
        assertThat(makeProjectWithRealTree(new DefaultWorkItemTree()).getWorkStreams())
                .isEmpty();
    }

    @Test
    void getWorkStreams_ItemsWithoutWorkStreams_ReturnsEmptySet() {
        DefaultWorkItemTree realTree = new DefaultWorkItemTree();
        realTree.addWorkItems(makeFeature(1, ""), makeFeature(2, ""));

        assertThat(makeProjectWithRealTree(realTree).getWorkStreams()).isEmpty();
    }

    @Test
    void getWorkStreams_SeveralItems_ReturnsEveryWorkStreamSortedIgnoringCase() {
        DefaultWorkItemTree realTree = new DefaultWorkItemTree();
        realTree.addWorkItems(makeFeature(1, "gamma,alpha"), makeFeature(2, "Beta"));

        assertThat(makeProjectWithRealTree(realTree).getWorkStreams()).containsExactly("alpha", "Beta", "gamma");
    }

    @Test
    void getWorkStreams_SameNameDifferentCase_ReturnsOneEntryWithFirstSpelling() {
        DefaultWorkItemTree realTree = new DefaultWorkItemTree();
        realTree.addWorkItems(makeFeature(1, "Alpha"), makeFeature(2, "alpha,ALPHA"));

        assertThat(makeProjectWithRealTree(realTree).getWorkStreams()).containsExactly("Alpha");
    }

    @Test
    void getStartDate_NoItems_ReturnsNull() {
        assertThat(makeProjectWithRealTree(new DefaultWorkItemTree()).getStartDate())
                .isNull();
    }

    @Test
    void getStartDate_ItemsAddedOnDifferentDates_ReturnsEarliestDate() {
        DefaultKanbanProject realProject = makeProjectWithRealTree(new DefaultWorkItemTree());
        realProject.addWorkItem(ROOT_ID, featureType, "Later", 1, 2, 3, "", "", false, "", LATER_DATE);
        realProject.addWorkItem(ROOT_ID, featureType, "Earlier", 1, 2, 3, "", "", false, "", BACKLOG_DATE);

        assertThat(realProject.getStartDate()).isEqualTo(BACKLOG_DATE);
    }

    @Test
    void getChildType_RootType_ReturnsItsChildType() {
        assertThat(project.getChildType(featureType)).isSameAs(storyType);
    }

    @Test
    void getChildType_DirectChildOfRoot_ReturnsItsChildType() {
        assertThat(project.getChildType(storyType)).isSameAs(taskType);
    }

    @Disabled("documents bug WITC-01")
    @Test
    void getChildType_TypeBelowRootsChildren_ReturnsItsChildType() {
        assertThat(project.getChildType(taskType)).isSameAs(subtaskType);
    }

    @Test
    void getJournal_PersistenceReadsItems_ReturnsThoseItems() throws IOException {
        List<KanbanJournalItem> journal = stubJournal(makeJournalItem(1, "first"));

        assertThat(project.getJournal()).isSameAs(journal);
    }

    @Disabled("documents bug DKP-01")
    @Test
    void getJournal_PersistenceReadFails_ReturnsEmptyList() throws IOException {
        when(persistence.journalRead()).thenThrow(new IOException("unreadable"));

        assertThat(project.getJournal()).isNotNull().isEmpty();
    }

    @Test
    void addJournalItem_EmptyJournal_AssignsIdOne() throws IOException {
        stubJournal();
        KanbanJournalItem item = makeJournalItem(null, "first");

        project.addJournalItem(item);

        assertThat(item.getId()).isEqualTo(1);
    }

    @Test
    void addJournalItem_UnorderedExistingIds_AssignsLargestIdPlusOne() throws IOException {
        stubJournal(makeJournalItem(3, "a"), makeJournalItem(7, "b"), makeJournalItem(1, "c"));
        KanbanJournalItem item = makeJournalItem(null, "new");

        project.addJournalItem(item);

        assertThat(item.getId()).isEqualTo(8);
    }

    @Test
    void addJournalItem_ExistingJournal_WritesJournalWithItemAppended() throws IOException {
        KanbanJournalItem existing = makeJournalItem(1, "old");
        stubJournal(existing);
        KanbanJournalItem item = makeJournalItem(null, "new");

        project.addJournalItem(item);

        assertThat(captureWrittenJournal()).containsExactly(existing, item);
    }

    @Disabled("documents bug DKP-02")
    @Test
    void addJournalItem_PersistenceWriteFails_ReportsFailureToCaller() throws IOException {
        stubJournal();
        doThrow(new IOException("disk full")).when(persistence).journalWrite(anyList());

        assertThatThrownBy(() -> project.addJournalItem(makeJournalItem(null, "lost")))
                .isInstanceOfAny(IOException.class, UncheckedIOException.class);
    }

    @Test
    void deleteJournalItem_KnownId_WritesJournalWithoutThatItem() throws IOException {
        KanbanJournalItem first = makeJournalItem(1, "first");
        KanbanJournalItem second = makeJournalItem(2, "second");
        KanbanJournalItem third = makeJournalItem(3, "third");
        stubJournal(first, second, third);

        project.deleteJournalItem(2);

        assertThat(captureWrittenJournal()).containsExactly(first, third);
    }

    @Test
    void deleteJournalItem_UnknownId_WritesJournalUnchanged() throws IOException {
        KanbanJournalItem first = makeJournalItem(1, "first");
        stubJournal(first);

        project.deleteJournalItem(99);

        assertThat(captureWrittenJournal()).containsExactly(first);
    }

    @Disabled("documents bug DKP-02")
    @Test
    void deleteJournalItem_PersistenceWriteFails_ReportsFailureToCaller() throws IOException {
        stubJournal(makeJournalItem(1, "first"));
        doThrow(new IOException("disk full")).when(persistence).journalWrite(anyList());

        assertThatThrownBy(() -> project.deleteJournalItem(1))
                .isInstanceOfAny(IOException.class, UncheckedIOException.class);
    }

    @Test
    void updateJournalItem_AnyItem_ThrowsNotImplementedException() {
        assertThatThrownBy(() -> project.updateJournalItem(makeJournalItem(1, "edit")))
                .isInstanceOf(NotImplementedException.class);
    }
}
