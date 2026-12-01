package com.metservice.kanban.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for TreeNode and the depth-first iterator it hands out.
 *
 * <p>The fixture is a three-level tree of strings:
 * Tests cover the root, an inner node and a leaf, both {@code create} overloads, the value-class check on children,
 * defensive copying of the children, and the pre-order traversal.</p>
 */
class TreeNodeTest {

    private static final String A = "A";
    private static final String B = "B";
    private static final String C = "C";
    private static final String D = "D";
    private static final String E = "E";
    private static final String F = "F";

    private TreeNode<String> root;
    private TreeNode<String> nodeB;
    private TreeNode<String> nodeC;
    private TreeNode<String> leafD;
    private TreeNode<String> leafE;
    private TreeNode<String> leafF;

    @BeforeEach
    void buildThreeLevelTree() {
        leafD = leaf(D);
        leafE = leaf(E);
        leafF = leaf(F);
        nodeB = TreeNode.create(String.class, B, leafD, leafE);
        nodeC = TreeNode.create(String.class, C, leafF);
        root = TreeNode.create(String.class, A, nodeB, nodeC);
    }

    private static TreeNode<String> leaf(String value) {
        return TreeNode.create(String.class, value);
    }

    private static <T> List<T> drain(Iterator<T> iterator) {
        List<T> values = new ArrayList<T>();
        while (iterator.hasNext()) {
            values.add(iterator.next());
        }
        return values;
    }

    @Test
    void create_NoChildren_CreatesLeaf() {
        TreeNode<String> node = leaf(A);

        assertThat(node.getValue()).isEqualTo(A);
        assertThat(node.hasChildren()).isFalse();
        assertThat(node.getNumberOfChildren()).isZero();
        assertThat(node.getChildren()).isEmpty();
    }

    @Test
    void create_NullValue_ThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> TreeNode.create(String.class, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("value is null");
    }

    @Test
    void create_VarargsChildren_KeepsChildrenInOrder() {
        assertThat(root.getChildren()).containsExactly(nodeB, nodeC);
    }

    @Test
    void create_CollectionOfChildren_KeepsChildrenInOrder() {
        TreeNode<String> node = TreeNode.create(String.class, A, List.of(leafD, leafE, leafF));

        assertThat(node.getChildren()).containsExactly(leafD, leafE, leafF);
    }

    @Test
    void create_EmptyCollectionOfChildren_CreatesLeaf() {
        TreeNode<String> node = TreeNode.create(String.class, A, new ArrayList<TreeNode<String>>());

        assertThat(node.hasChildren()).isFalse();
    }

    @Test
    void create_ChildWithDifferentValueClass_ThrowsClassCastException() {
        TreeNode<Integer> integerChild = TreeNode.create(Integer.class, 1);

        assertThatThrownBy(() -> TreeNode.create(String.class, A, integerChild))
                .isInstanceOf(ClassCastException.class)
                .hasMessage("cannot add a class java.lang.Integer to a tree of class java.lang.String");
    }

    @Test
    void create_ChildValueClassIsSubclass_ThrowsClassCastException() {
        TreeNode<Integer> integerChild = TreeNode.create(Integer.class, 1);

        assertThatThrownBy(() -> TreeNode.create(Number.class, 0, integerChild)).isInstanceOf(ClassCastException.class);
    }

    @Test
    void create_VarargsArrayModifiedAfterCreate_ChildrenAreUnaffected() {
        @SuppressWarnings("unchecked")
        TreeNode<String>[] children = new TreeNode[] {leafD, leafE};
        TreeNode<String> node = TreeNode.create(String.class, A, children);

        children[0] = leafF;

        assertThat(node.getChildren()).containsExactly(leafD, leafE);
    }

    @Test
    void create_CollectionModifiedAfterCreate_ChildrenAreUnaffected() {
        List<TreeNode<String>> children = new ArrayList<TreeNode<String>>(List.of(leafD, leafE));
        TreeNode<String> node = TreeNode.create(String.class, A, children);

        children.add(leafF);

        assertThat(node.getChildren()).containsExactly(leafD, leafE);
    }

    // children accessors

    @Test
    void getChild_ValidIndex_ReturnsChildAtIndex() {
        assertThat(root.getChild(0)).isSameAs(nodeB);
        assertThat(root.getChild(1)).isSameAs(nodeC);
    }

    @Test
    void getChild_IndexOutOfRange_ThrowsArrayIndexOutOfBoundsException() {
        assertThatThrownBy(() -> root.getChild(2)).isInstanceOf(ArrayIndexOutOfBoundsException.class);
    }

    @Test
    void getChild_NegativeIndex_ThrowsArrayIndexOutOfBoundsException() {
        assertThatThrownBy(() -> root.getChild(-1)).isInstanceOf(ArrayIndexOutOfBoundsException.class);
    }

    @Test
    void getChild_Leaf_ThrowsArrayIndexOutOfBoundsException() {
        assertThatThrownBy(() -> leafD.getChild(0)).isInstanceOf(ArrayIndexOutOfBoundsException.class);
    }

    @Test
    void getNumberOfChildren_Root_CountsDirectChildrenOnly() {
        assertThat(root.getNumberOfChildren()).isEqualTo(2);
    }

    @Test
    void getNumberOfChildren_InnerNode_CountsDirectChildren() {
        assertThat(nodeB.getNumberOfChildren()).isEqualTo(2);
        assertThat(nodeC.getNumberOfChildren()).isEqualTo(1);
    }

    @Test
    void hasChildren_InnerNode_ReturnsTrue() {
        assertThat(nodeB.hasChildren()).isTrue();
    }

    @Test
    void hasChildren_Leaf_ReturnsFalse() {
        assertThat(leafF.hasChildren()).isFalse();
    }

    @Test
    void getChildren_InnerNode_ReturnsDirectChildrenInOrder() {
        assertThat(nodeB.getChildren()).containsExactly(leafD, leafE);
    }

    @Test
    void getChildren_CallerModifiesReturnedList_NodeIsUnaffected() {
        root.getChildren().clear();

        assertThat(root.getChildren()).containsExactly(nodeB, nodeC);
        assertThat(root.getNumberOfChildren()).isEqualTo(2);
    }

    @Test
    void getValue_InnerNode_ReturnsValue() {
        assertThat(nodeB.getValue()).isEqualTo(B);
    }

    @Test
    void toString_AnyNode_ReturnsValueToString() {
        assertThat(root.toString()).isEqualTo(A);
        assertThat(TreeNode.create(Integer.class, 42).toString()).isEqualTo("42");
    }

    @Disabled("documents bug TN-01")
    @Test
    void getNumberOfNodes_ThreeLevelTree_CountsEveryNode() {
        assertThat(root.getNumberOfNodes()).isEqualTo(6);
    }

    @Disabled("documents bug TN-01")
    @Test
    void getNumberOfNodes_SingleNode_ReturnsOne() {
        assertThat(leaf(A).getNumberOfNodes()).isEqualTo(1);
    }

    @Disabled("documents bug TN-01")
    @Test
    void getNumberOfNodes_AnyTree_MatchesDepthFirstIteratorCount() {
        assertThat(root.getNumberOfNodes())
                .isEqualTo(drain(root.depthFirstIterator()).size());
    }

    @Test
    void depthFirstIterator_ThreeLevelTree_VisitsNodesInPreOrder() {
        assertThat(drain(root.depthFirstIterator())).containsExactly(A, B, D, E, C, F);
    }

    @Test
    void depthFirstIterator_SingleNode_ReturnsOnlyThatValue() {
        assertThat(drain(leaf(A).depthFirstIterator())).containsExactly(A);
    }

    @Test
    void depthFirstIterator_Subtree_VisitsOnlyThatSubtree() {
        assertThat(drain(nodeB.depthFirstIterator())).containsExactly(B, D, E);
    }

    @Test
    void depthFirstIterator_ChainOfOnlyChildren_VisitsTopToBottom() {
        TreeNode<String> chain = TreeNode.create(String.class, A, TreeNode.create(String.class, B, leaf(C)));

        assertThat(drain(chain.depthFirstIterator())).containsExactly(A, B, C);
    }

    @Test
    void depthFirstIterator_NewIterator_HasNextIsTrue() {
        assertThat(leaf(A).depthFirstIterator().hasNext()).isTrue();
    }

    @Test
    void depthFirstIterator_AllNodesVisited_HasNextIsFalse() {
        Iterator<String> iterator = root.depthFirstIterator();
        drain(iterator);

        assertThat(iterator.hasNext()).isFalse();
    }

    @Test
    void depthFirstIterator_CalledTwice_ReturnsIndependentIterators() {
        Iterator<String> first = root.depthFirstIterator();
        first.next();
        first.next();

        assertThat(drain(root.depthFirstIterator())).containsExactly(A, B, D, E, C, F);
        assertThat(drain(first)).containsExactly(D, E, C, F);
    }

    @Test
    void depthFirstIterator_Remove_ThrowsUnsupportedOperationException() {
        Iterator<String> iterator = root.depthFirstIterator();
        iterator.next();

        assertThatThrownBy(iterator::remove).isInstanceOf(UnsupportedOperationException.class);
    }

    @Disabled("documents bug TN-02")
    @Test
    void depthFirstIterator_NextAfterLastNode_ThrowsNoSuchElementException() {
        Iterator<String> iterator = leaf(A).depthFirstIterator();
        iterator.next();

        assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class);
    }
}
