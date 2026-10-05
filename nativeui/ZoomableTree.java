package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import javax.swing.AbstractListModel;
import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

/** TreeModel-backed expandable rows. Flattening occurs on changes, not every paint. */
public class ZoomableTree extends ZoomableContainer {
    //========
    // Fields
    //========

    private TreeModel model;
    private final Set<TreePath> expanded = new HashSet<>();
    private final Rows rows = new Rows();
    private final ZoomableList<TreePath> list;
    private final TreeModelListener listener = new TreeModelListener() {
        @Override public void treeNodesChanged(TreeModelEvent event) { rebuild(); }
        @Override public void treeNodesInserted(TreeModelEvent event) { rebuild(); }
        @Override public void treeNodesRemoved(TreeModelEvent event) {
            if (event.getChildren() != null) {
                for (var child : event.getChildren()) {
                    var removed = event.getTreePath().pathByAddingChild(child);
                    expanded.removeIf(removed::isDescendant);
                }
            }
            rebuild();
        }
        @Override public void treeStructureChanged(TreeModelEvent event) { expanded.clear(); rebuild(); }
    };

    //==============
    // Constructors
    //==============

    public ZoomableTree() { this(new DefaultTreeModel(new DefaultMutableTreeNode("Root"))); }
    public ZoomableTree(TreeModel model) {
        list = new ZoomableList<TreePath>(rows) {
            @Override protected void pointerPressed(double x, double y, MouseEvent event) {
                int index = (int) (y / getRowHeight());
                if (index < 0 || index >= rows.getSize()) return;
                var path = rows.getElementAt(index);
                super.pointerPressed(x, y, event);
                if (x < path.getPathCount() * 18 || event.getClickCount() == 2) toggle(path);
            }
            @Override protected boolean keyEvent(KeyEvent event) {
                var path = getSelectionPath();
                if (event.getID() == KeyEvent.KEY_PRESSED && path != null) {
                    if (event.getKeyCode() == KeyEvent.VK_RIGHT) {
                        if (!isExpanded(path)) expandPath(path);
                        else if (!ZoomableTree.this.model.isLeaf(path.getLastPathComponent())) {
                            int index = rows.paths.indexOf(path) + 1;
                            if (index < rows.getSize()) setSelectedIndex(index);
                        }
                        return true;
                    }
                    if (event.getKeyCode() == KeyEvent.VK_LEFT) {
                        if (isExpanded(path)) collapsePath(path);
                        else if (path.getParentPath() != null) setSelectionPath(path.getParentPath());
                        return true;
                    }
                    if (event.getKeyCode() == KeyEvent.VK_ENTER) {
                        toggle(path);
                        return true;
                    }
                }
                return super.keyEvent(event);
            }
        };
        list.setCellRenderer((g, path, row, selected, focused, width, height) -> {
            ZoomableList.paintDefaultCell(g, "", row, selected, focused, width, height);
            int indent = (path.getPathCount() - 1) * 18;
            Object node = path.getLastPathComponent();
            if (!this.model.isLeaf(node)) g.drawString(isExpanded(path) ? "−" : "+", indent + 5, (float) height / 2 + 5);
            g.drawString(Objects.toString(node, ""), indent + 23, (float) height / 2 + 5);
        });
        add(list);
        setModel(model);
    }
    public TreeModel getModel() { return model; }
    public TreePath getSelectionPath() { return list.getSelectedValue(); }
    public int getVisibleRowCount() { return rows.getSize(); }
    public ZoomableList<TreePath> getRowView() { return list; }
    public boolean isExpanded(TreePath path) { return expanded.contains(path); }
    public void setModel(TreeModel value) {
        Objects.requireNonNull(value);
        if (model != null) model.removeTreeModelListener(listener);
        model = value;
        expanded.clear();
        if (model.getRoot() != null) expanded.add(new TreePath(model.getRoot()));
        model.addTreeModelListener(listener);
        rebuild();
    }
    public void setSelectionPath(TreePath path) {
        if (path == null) { list.setSelectedIndex(-1); return; }
        for (var parent = path.getParentPath(); parent != null; parent = parent.getParentPath()) expanded.add(parent);
        rebuild();
        list.setSelectedIndex(rows.paths.indexOf(path));
    }
    public void expandPath(TreePath path) {
        if (path != null && !model.isLeaf(path.getLastPathComponent()) && expanded.add(path)) rebuild();
    }
    public void collapsePath(TreePath path) {
        var selected = getSelectionPath();
        if (expanded.remove(path)) {
            rebuild();
            if (selected != null && path.isDescendant(selected)) list.setSelectedIndex(rows.paths.indexOf(path));
        }
    }
    private void toggle(TreePath path) {
        if (isExpanded(path)) collapsePath(path);
        else expandPath(path);
    }
    private void rebuild() {
        TreePath selected = list == null ? null : list.getSelectedValue();
        rows.paths.clear();
        if (model.getRoot() != null) {
            var pending = new java.util.ArrayDeque<TreePath>();
            pending.push(new TreePath(model.getRoot()));
            while (!pending.isEmpty()) {
                var path = pending.pop();
                rows.paths.add(path);
                if (expanded.contains(path)) {
                    Object node = path.getLastPathComponent();
                    for (int i = model.getChildCount(node) - 1; i >= 0; i--) pending.push(path.pathByAddingChild(model.getChild(node, i)));
                }
            }
        }
        rows.changed();
        if (list != null) list.setSelectedIndex(rows.paths.indexOf(selected));
        invalidate();
    }
    @Override public void layoutTree() { list.setBounds(0, 0, getWidth(), getHeight()); }
    @Override protected Dimension computePreferredSize() { return list.getPreferredSize(); }
    @Override public void dispose() { model.removeTreeModelListener(listener); super.dispose(); }

    private static final class Rows extends AbstractListModel<TreePath> {
        private final List<TreePath> paths = new ArrayList<>();
        @Override public int getSize() { return paths.size(); }
        @Override public TreePath getElementAt(int index) { return paths.get(index); }
        private void changed() { fireContentsChanged(this, 0, Math.max(0, paths.size() - 1)); }
    }
}
