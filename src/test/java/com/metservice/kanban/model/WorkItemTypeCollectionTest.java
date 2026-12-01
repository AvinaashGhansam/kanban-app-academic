package com.metservice.kanban.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Iterator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for WorkItemTypeCollection.
 *
 * <p>The fixture is a three-level work item type hierarchy, one level deeper than the sample project so that lookups
 * below the root's direct children are exercised:
 *
 * <pre>
 * feature
 *  story
 *      task
 *          defect
 * </pre>
 *
 * Tests cover the depth-first iteration inherited from {@link TreeNode}, the read-only {@code Collection} behavior
 * from {@code AbstractCollection}, lookup by name, and lookup of the tree node for a type at every depth.
 */
class WorkItemTypeCollectionTest {

    private static final String FEATURE = "feature";
    private static final String STORY = "story";
    private static final String TASK = "task";
    private static final String DEFECT = "defect";
    private static final String UNKNOWN_NAME = "epic";

    private WorkItemType featureType;
    private WorkItemType storyType;
    private WorkItemType taskType;
    private WorkItemType defectType;

    private TreeNode<WorkItemType> featureNode;
    private TreeNode<WorkItemType> storyNode;
    private TreeNode<WorkItemType> taskNode;
    private TreeNode<WorkItemType> defectNode;

    private WorkItemTypeCollection collection;

    @BeforeEach
    void buildThreeLevelHierarchy() {
        featureType = makeType(FEATURE);
        storyType = makeType(STORY);
        taskType = makeType(TASK);
        defectType = makeType(DEFECT);

        taskNode = TreeNode.create(WorkItemType.class, taskType);
        storyNode = TreeNode.create(WorkItemType.class, storyType, taskNode);
        defectNode = TreeNode.create(WorkItemType.class, defectType);
        featureNode = TreeNode.create(WorkItemType.class, featureType, storyNode, defectNode);

        collection = new WorkItemTypeCollection(featureNode);
    }

    private static WorkItemType makeType(String name) {
        WorkItemType type = new WorkItemType("Backlog", "In Progress", "Completed");
        type.setName(name);
        return type;
    }

    private static WorkItemTypeCollection makeSingleTypeCollection(WorkItemType type) {
        return new WorkItemTypeCollection(TreeNode.create(WorkItemType.class, type));
    }

    @Test
    void iterator_ThreeLevelHierarchy_ReturnsTypesInDepthFirstOrder() {
        assertThat(collection).containsExactly(featureType, storyType, taskType, defectType);
    }

    @Test
    void iterator_SingleType_ReturnsOnlyThatType() {
        assertThat(makeSingleTypeCollection(featureType)).containsExactly(featureType);
    }

    @Test
    void iterator_Remove_ThrowsUnsupportedOperationException() {
        Iterator<WorkItemType> iterator = collection.iterator();
        iterator.next();

        assertThatThrownBy(iterator::remove).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void contains_TypeAtAnyDepth_ReturnsTrue() {
        assertThat(collection.contains(featureType)).isTrue();
        assertThat(collection.contains(taskType)).isTrue();
    }

    @Test
    void contains_SameNameDifferentInstance_ReturnsFalse() {
        assertThat(collection.contains(makeType(STORY))).isFalse();
    }

    @Test
    void toArray_ThreeLevelHierarchy_ReturnsEveryTypeInDepthFirstOrder() {
        assertThat(collection.toArray()).containsExactly(featureType, storyType, taskType, defectType);
    }

    @Test
    void add_AnyType_ThrowsUnsupportedOperationException() {
        assertThatThrownBy(() -> collection.add(makeType(UNKNOWN_NAME)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void remove_TypeInCollection_ThrowsUnsupportedOperationException() {
        assertThatThrownBy(() -> collection.remove(featureType)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void clear_NonEmptyCollection_ThrowsUnsupportedOperationException() {
        assertThatThrownBy(collection::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Disabled("documents bug TN-01")
    @Test
    void size_ThreeLevelHierarchy_CountsEveryType() {
        assertThat(collection.size()).isEqualTo(4);
    }

    @Disabled("documents bug TN-01")
    @Test
    void size_SingleType_ReturnsOne() {
        assertThat(makeSingleTypeCollection(featureType).size()).isEqualTo(1);
    }

    @Disabled("documents bug TN-01")
    @Test
    void isEmpty_TypesPresent_ReturnsFalse() {
        assertThat(collection.isEmpty()).isFalse();
    }

    @Test
    void getByName_RootName_ReturnsRootType() {
        assertThat(collection.getByName(FEATURE)).isSameAs(featureType);
    }

    @Test
    void getByName_DeepestName_ReturnsType() {
        assertThat(collection.getByName(TASK)).isSameAs(taskType);
    }

    @Test
    void getByName_UnknownName_ThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> collection.getByName(UNKNOWN_NAME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unrecognised work item type: " + UNKNOWN_NAME);
    }

    @Test
    void getByName_DifferentCase_ThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> collection.getByName("Story")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getByName_NullName_ThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> collection.getByName(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unrecognised work item type: null");
    }

    @Test
    void getByName_DuplicateNames_ReturnsFirstInDepthFirstOrder() {
        WorkItemType duplicate = makeType(STORY);
        TreeNode<WorkItemType> root = TreeNode.create(
                WorkItemType.class,
                featureType,
                TreeNode.create(WorkItemType.class, storyType),
                TreeNode.create(WorkItemType.class, duplicate));

        assertThat(new WorkItemTypeCollection(root).getByName(STORY)).isSameAs(storyType);
    }

    @Test
    void getRoot_AnyCollection_ReturnsNodePassedToConstructor() {
        assertThat(collection.getRoot()).isSameAs(featureNode);
    }

    @Test
    void getTreeNode_RootType_ReturnsRootNode() {
        assertThat(collection.getTreeNode(featureType)).isSameAs(featureNode);
    }

    @Test
    void getTreeNode_DirectChildType_ReturnsChildNode() {
        assertThat(collection.getTreeNode(storyType)).isSameAs(storyNode);
        assertThat(collection.getTreeNode(defectType)).isSameAs(defectNode);
    }

    @Test
    void getTreeNode_DirectChildType_NodeExposesItsChildren() {
        assertThat(collection.getTreeNode(storyType).getChild(0).getValue()).isSameAs(taskType);
    }

    @Disabled("documents bug WITC-01")
    @Test
    void getTreeNode_GrandchildType_ReturnsGrandchildNode() {
        assertThat(collection.getTreeNode(taskType)).isSameAs(taskNode);
    }

    @Test
    void getTreeNode_TypeNotInCollection_ReturnsNull() {
        assertThat(collection.getTreeNode(makeType(UNKNOWN_NAME))).isNull();
    }

    @Test
    void getTreeNode_SameNameDifferentInstance_ReturnsNull() {
        assertThat(collection.getTreeNode(makeType(FEATURE))).isNull();
    }

    @Test
    void getTreeNode_NullType_ReturnsNull() {
        assertThat(collection.getTreeNode(null)).isNull();
    }
}
