package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;

/** Virtualized fixed-height cells, resizable columns and a reusable text editor. */
public class ZoomableTable extends ZoomableContainer {
    //========
    // Fields
    //========

    private static final int ROW_HEIGHT = 28;
    private static final int HEADER_HEIGHT = 30;
    private TableModel model;
    private int[] widths = new int[0];
    private int[] columnOrder = new int[0];
    private int[] viewRows = new int[0];
    private final Map<Integer, Comparator<Object>> comparators = new HashMap<>();
    private int sortColumn = -1;
    private boolean sortAscending = true;
    private int selectedRow = -1;
    private int selectedColumn = -1;
    private int editingRow = -1;
    private int editingColumn = -1;
    private int resizingColumn = -1;
    private int draggingColumn = -1;
    private double dragStartX;
    private boolean dragMoved;
    private boolean committing;
    private boolean focused;
    private final ZoomableTextField editor;
    private ZoomableCellRenderer<Object> renderer = ZoomableList::paintDefaultCell;
    private final TableModelListener listener = this::modelChanged;

    //==============
    // Constructors
    //==============

    public ZoomableTable() { this(new DefaultTableModel()); }
    public ZoomableTable(TableModel model) {
        editor = new ZoomableTextField() {
            private boolean hadFocus;
            @Override protected void focusChanged(boolean value) {
                boolean lostFocus = hadFocus && !value;
                hadFocus = value;
                super.focusChanged(value);
                if (lostFocus && editingRow >= 0 && !committing) {
                    if (!ZoomableTable.this.isEffectivelyEnabled() || getCanvas() == null || !stopCellEditing()) cancelCellEditing();
                }
            }
        };
        editor.setVisible(false);
        editor.setOnAction(() -> {
            if (stopCellEditing() && getCanvas() != null) requestFocus();
        });
        add(editor);
        setModel(model);
    }
    public TableModel getModel() { return model; }
    public int getSelectedRow() { return selectedRow; }
    public int getSelectedColumn() { return selectedColumn; }
    public ZoomableTextField getEditor() { return editor; }
    public boolean isEditing() { return editingRow >= 0; }
    public void setModel(TableModel value) {
        Objects.requireNonNull(value);
        cancelCellEditing();
        if (model != null) model.removeTableModelListener(listener);
        model = value;
        widths = new int[model.getColumnCount()];
        Arrays.fill(widths, 140);
        columnOrder = new int[model.getColumnCount()];
        for (int i = 0; i < columnOrder.length; i++) columnOrder[i] = i;
        rebuildViewRows();
        selectedRow = selectedColumn = -1;
        model.addTableModelListener(listener);
        invalidate();
    }
    public void setCellRenderer(ZoomableCellRenderer<Object> value) { renderer = Objects.requireNonNull(value); repaint(); }
    public int getColumnWidth(int column) { return widths[column]; }
    /** Returns model-column indexes in their current visual order. */
    public int[] getColumnOrder() { return columnOrder.clone(); }
    public int getColumnAtView(int viewColumn) {
        if (viewColumn < 0 || viewColumn >= columnOrder.length) throw new IllegalArgumentException("Invalid view column");
        return columnOrder[viewColumn];
    }
    public int getModelRowAtView(int viewRow) {
        if (viewRow < 0 || viewRow >= viewRows.length) throw new IllegalArgumentException("Invalid view row");
        return modelRow(viewRow);
    }
    public int getSortColumn() { return sortColumn; }
    public boolean isSortAscending() { return sortAscending; }
    public void setComparator(int modelColumn, Comparator<Object> comparator) {
        checkColumn(modelColumn);
        if (comparator == null) comparators.remove(modelColumn);
        else comparators.put(modelColumn, comparator);
        if (sortColumn == modelColumn) rebuildViewRows();
    }
    public Comparator<Object> getComparator(int modelColumn) { return comparators.get(modelColumn); }
    public void sortByColumn(int modelColumn, boolean ascending) {
        checkColumn(modelColumn);
        sortColumn = modelColumn;
        sortAscending = ascending;
        rebuildViewRows();
        repaint();
    }
    public void clearSort() {
        sortColumn = -1;
        rebuildViewRows();
        repaint();
    }
    public void moveColumn(int fromViewIndex, int toViewIndex) {
        if (fromViewIndex < 0 || fromViewIndex >= columnOrder.length || toViewIndex < 0 || toViewIndex >= columnOrder.length) {
            throw new IllegalArgumentException("Invalid view column");
        }
        if (fromViewIndex == toViewIndex) return;
        int column = columnOrder[fromViewIndex];
        if (fromViewIndex < toViewIndex) System.arraycopy(columnOrder, fromViewIndex + 1, columnOrder, fromViewIndex, toViewIndex - fromViewIndex);
        else System.arraycopy(columnOrder, toViewIndex, columnOrder, toViewIndex + 1, fromViewIndex - toViewIndex);
        columnOrder[toViewIndex] = column;
        invalidate();
    }
    public void setColumnWidth(int column, int width) {
        if (width < 30) throw new IllegalArgumentException("Column width must be at least 30");
        widths[column] = width;
        invalidate();
    }
    public void changeSelection(int row, int column) {
        if (row < 0 || row >= model.getRowCount() || column < 0 || column >= model.getColumnCount()) throw new IllegalArgumentException("Invalid cell");
        if (isEditing() && (row != editingRow || column != editingColumn) && !stopCellEditing()) return;
        selectedRow = row;
        selectedColumn = column;
        scrollRectToVisible(cellBounds(row, column));
        repaint();
    }
    public boolean editCellAt(int row, int column) {
        if (!isEffectivelyEnabled() || row < 0 || row >= model.getRowCount() || column < 0 || column >= model.getColumnCount()
            || !model.isCellEditable(modelRow(row), column) || !supportsEditor(modelRow(row), column)) return false;
        if (isEditing() && !stopCellEditing()) return false;
        changeSelection(row, column);
        editingRow = row;
        editingColumn = column;
        editor.setText(Objects.toString(model.getValueAt(modelRow(row), column), ""));
        editor.setVisible(true);
        layoutTree();
        editor.selectAll();
        if (getCanvas() != null) editor.requestFocus();
        return true;
    }
    public boolean stopCellEditing() {
        if (!isEditing()) return true;
        Object old = model.getValueAt(modelRow(editingRow), editingColumn);
        String text = editor.getText();
        Object value;
        try {
            Class<?> type = model.getColumnClass(editingColumn);
            if (type == Object.class && old != null) type = old.getClass();
            if (type == Integer.class || type == int.class) value = Integer.valueOf(text.trim());
            else if (type == Long.class || type == long.class) value = Long.valueOf(text.trim());
            else if (type == Double.class || type == double.class) {
                double number = Double.parseDouble(text.trim());
                if (!Double.isFinite(number)) return false;
                value = number;
            }
            else if (type == Float.class || type == float.class) {
                float number = Float.parseFloat(text.trim());
                if (!Float.isFinite(number)) return false;
                value = number;
            }
            else if (type == Short.class || type == short.class) value = Short.valueOf(text.trim());
            else if (type == Byte.class || type == byte.class) value = Byte.valueOf(text.trim());
            else if (type == Boolean.class || type == boolean.class) {
                if (!text.equalsIgnoreCase("true") && !text.equalsIgnoreCase("false")) return false;
                value = Boolean.valueOf(text);
            }
            else if (type == Object.class || type == String.class) value = text;
            else return false;
            committing = true;
            model.setValueAt(value, modelRow(editingRow), editingColumn);
        }
        catch (IllegalArgumentException exception) { return false; }
        finally { committing = false; }
        cancelCellEditing();
        return true;
    }
    public void cancelCellEditing() {
        editingRow = editingColumn = -1;
        if (editor != null) editor.setVisible(false);
        repaint();
    }
    @Override public boolean isFocusable() { return true; }
    @Override protected void focusChanged(boolean value) { focused = value; repaint(); }
    @Override protected Dimension computePreferredSize() {
        long width = 0;
        for (int size : widths) width += size;
        return new Dimension((int) Math.min(Integer.MAX_VALUE, width),
            (int) Math.min(Integer.MAX_VALUE, HEADER_HEIGHT + (long) ROW_HEIGHT * model.getRowCount()));
    }
    @Override public void layoutTree() {
        if (isEditing()) {
            var bounds = cellBounds(editingRow, editingColumn);
            editor.setBounds(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight());
        }
    }
    @Override protected void paintComponent(Graphics2D graphics) {
        layoutTree();
        graphics.setColor(new Color(29, 35, 45));
        graphics.fill(new Rectangle2D.Double(0, 0, getWidth(), getHeight()));
        var clip = graphics.getClipBounds();
        double top = clip == null ? 0 : clip.getY();
        double bottom = clip == null ? getHeight() : clip.getMaxY();
        int first = Math.max(0, (int) Math.floor((top - HEADER_HEIGHT) / ROW_HEIGHT));
        int last = Math.min(model.getRowCount(), (int) Math.ceil((bottom - HEADER_HEIGHT) / ROW_HEIGHT));
        double x = 0;
        for (int viewColumn = 0; viewColumn < widths.length; viewColumn++) {
            int column = columnOrder[viewColumn];
            int width = widths[column];
            if (clip == null || x + width > clip.getX() && x < clip.getMaxX()) {
                if (top < HEADER_HEIGHT) {
                    var header = (Graphics2D) graphics.create();
                    try {
                        header.translate(x, 0);
                        header.clip(new Rectangle2D.Double(0, 0, width, HEADER_HEIGHT));
                        header.setColor(new Color(54, 70, 91));
                        header.fillRect(0, 0, width - 1, HEADER_HEIGHT);
                        header.setColor(Color.WHITE);
                        header.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14));
                        String indicator = sortColumn == column ? (sortAscending ? " ▲" : " ▼") : "";
                        header.drawString(model.getColumnName(column) + indicator, 8, 20);
                    }
                    finally { header.dispose(); }
                }
                for (int row = first; row < last; row++) {
                    var g = (Graphics2D) graphics.create();
                    try {
                        g.translate(x, HEADER_HEIGHT + (double) row * ROW_HEIGHT);
                        g.clip(new Rectangle2D.Double(0, 0, width - 1, ROW_HEIGHT - 1));
                        int modelRow = modelRow(row);
                        renderer.paintCell(g, model.getValueAt(modelRow, column), row,
                            row == selectedRow && column == selectedColumn, focused, width, ROW_HEIGHT);
                    }
                    finally { g.dispose(); }
                }
            }
            x += width;
        }
        editor.paint(graphics);
    }
    @Override protected void pointerPressed(double x, double y, MouseEvent event) {
        int viewColumn = viewColumnAt(x);
        int column = viewColumn < 0 ? -1 : columnOrder[viewColumn];
        if (y < HEADER_HEIGHT) {
            double edge = 0;
            for (int i = 0; i < widths.length; i++) {
                edge += widths[columnOrder[i]];
                if (Math.abs(x - edge) < 5) { resizingColumn = columnOrder[i]; return; }
            }
            draggingColumn = viewColumn;
            dragStartX = x;
            dragMoved = false;
            return;
        }
        int row = (int) ((y - HEADER_HEIGHT) / ROW_HEIGHT);
        if (column < 0 || row < 0 || row >= model.getRowCount()) return;
        changeSelection(row, column);
        if (event.getClickCount() == 2) editCellAt(row, column);
    }
    @Override protected void pointerDragged(double x, double y, MouseEvent event) {
        if (draggingColumn >= 0) {
            dragMoved |= Math.abs(x - dragStartX) >= 4;
            return;
        }
        if (resizingColumn < 0) return;
        double start = 0;
        for (int i = 0; i < widths.length; i++) {
            if (columnOrder[i] == resizingColumn) break;
            start += widths[columnOrder[i]];
        }
        setColumnWidth(resizingColumn, Math.max(30, (int) (x - start)));
    }
    @Override protected void pointerReleased(double x, double y, MouseEvent event) {
        if (draggingColumn >= 0) {
            int from = draggingColumn;
            if (dragMoved) {
                int target = viewColumnAt(x);
                if (target < 0) target = x < 0 ? 0 : columnOrder.length - 1;
                moveColumn(from, target);
            }
            else if (y < HEADER_HEIGHT) {
                int modelColumn = columnOrder[from];
                sortByColumn(modelColumn, sortColumn == modelColumn ? !sortAscending : true);
            }
        }
        resizingColumn = -1;
        draggingColumn = -1;
    }
    @Override protected void pointerCancelled() { resizingColumn = -1; draggingColumn = -1; dragMoved = false; }
    @Override protected boolean keyEvent(KeyEvent event) {
        if (event.getID() != KeyEvent.KEY_PRESSED) return false;
        if (event.getKeyCode() == KeyEvent.VK_ESCAPE && isEditing()) {
            cancelCellEditing();
            if (getCanvas() != null) requestFocus();
            return true;
        }
        if (model.getRowCount() == 0 || widths.length == 0) return false;
        int row = Math.max(0, selectedRow);
        int viewColumn = selectedColumn < 0 ? 0 : viewColumnOf(selectedColumn);
        switch (event.getKeyCode()) {
        case KeyEvent.VK_UP: row--; break;
        case KeyEvent.VK_DOWN: row++; break;
        case KeyEvent.VK_LEFT: viewColumn--; break;
        case KeyEvent.VK_RIGHT: viewColumn++; break;
        case KeyEvent.VK_HOME: row = 0; viewColumn = 0; break;
        case KeyEvent.VK_END: row = model.getRowCount() - 1; viewColumn = widths.length - 1; break;
        case KeyEvent.VK_PAGE_UP: row -= 8; break;
        case KeyEvent.VK_PAGE_DOWN: row += 8; break;
        case KeyEvent.VK_ENTER: case KeyEvent.VK_F2: editCellAt(row, columnOrder[Math.max(0, Math.min(widths.length - 1, viewColumn))]); return true;
        default: return false;
        }
        viewColumn = Math.max(0, Math.min(widths.length - 1, viewColumn));
        changeSelection(Math.max(0, Math.min(model.getRowCount() - 1, row)), columnOrder[viewColumn]);
        return true;
    }
    private int viewColumnAt(double x) {
        double edge = 0;
        for (int i = 0; i < widths.length; i++) {
            edge += widths[columnOrder[i]];
            if (x < edge) return i;
        }
        return -1;
    }
    private int modelRow(int viewRow) { return viewRows.length == 0 ? viewRow : viewRows[viewRow]; }
    private int viewColumnOf(int modelColumn) {
        for (int i = 0; i < columnOrder.length; i++) if (columnOrder[i] == modelColumn) return i;
        return -1;
    }
    private void checkColumn(int column) {
        if (column < 0 || column >= model.getColumnCount()) throw new IllegalArgumentException("Invalid model column");
    }
    private void rebuildViewRows() {
        viewRows = new int[model.getRowCount()];
        for (int i = 0; i < viewRows.length; i++) viewRows[i] = i;
        if (sortColumn >= 0) {
            Comparator<Object> comparator = comparators.get(sortColumn);
            if (comparator == null) comparator = (left, right) -> {
                if (left == right) return 0;
                if (left == null) return -1;
                if (right == null) return 1;
                if (left instanceof Comparable<?> && left.getClass().isInstance(right)) {
                    @SuppressWarnings("unchecked") var comparable = (Comparable<Object>) left;
                    return comparable.compareTo(right);
                }
                return left.toString().compareToIgnoreCase(right.toString());
            };
            final Comparator<Object> chosen = sortAscending ? comparator : comparator.reversed();
            var sorted = new Integer[viewRows.length];
            for (int i = 0; i < viewRows.length; i++) sorted[i] = viewRows[i];
            Arrays.sort(sorted, (left, right) -> chosen.compare(model.getValueAt(left, sortColumn), model.getValueAt(right, sortColumn)));
            for (int i = 0; i < sorted.length; i++) viewRows[i] = sorted[i];
        }
    }
    private boolean supportsEditor(int row, int column) {
        Class<?> type = model.getColumnClass(column);
        Object value = model.getValueAt(row, column);
        if (type == Object.class && value != null) type = value.getClass();
        return type == Object.class || type == String.class || type == Integer.class || type == int.class
            || type == Long.class || type == long.class || type == Double.class || type == double.class
            || type == Float.class || type == float.class || type == Short.class || type == short.class
            || type == Byte.class || type == byte.class || type == Boolean.class || type == boolean.class;
    }
    private Rectangle2D cellBounds(int row, int column) {
        double x = 0;
        int viewColumn = viewColumnOf(column);
        for (int i = 0; i < viewColumn; i++) x += widths[columnOrder[i]];
        return new Rectangle2D.Double(x, HEADER_HEIGHT + (double) row * ROW_HEIGHT, widths[column], ROW_HEIGHT);
    }
    private void modelChanged(TableModelEvent event) {
        if (!committing) cancelCellEditing();
        if (event.getFirstRow() == TableModelEvent.HEADER_ROW || widths.length != model.getColumnCount()) {
            widths = new int[model.getColumnCount()];
            Arrays.fill(widths, 140);
            columnOrder = new int[model.getColumnCount()];
            for (int i = 0; i < columnOrder.length; i++) columnOrder[i] = i;
            selectedRow = selectedColumn = -1;
        }
        else if (event.getType() == TableModelEvent.INSERT && selectedRow >= event.getFirstRow()) {
            selectedRow += event.getLastRow() - event.getFirstRow() + 1;
        }
        else if (event.getType() == TableModelEvent.DELETE && selectedRow >= event.getFirstRow()) {
            selectedRow = selectedRow <= event.getLastRow() ? -1 : selectedRow - (event.getLastRow() - event.getFirstRow() + 1);
        }
        if (selectedRow >= model.getRowCount()) selectedRow = -1;
        rebuildViewRows();
        invalidate();
    }
    @Override public void dispose() { model.removeTableModelListener(listener); super.dispose(); }
}
