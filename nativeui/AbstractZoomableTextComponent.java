package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.text.BreakIterator;
import java.util.Objects;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;

import eutil.colors.EColors;

/**
 * Canvas-native text editor. The document is a Swing data model, never a Swing
 * widget. All offsets use UTF-16 document positions; mutate on the EDT.
 */
public abstract class AbstractZoomableTextComponent extends AbstractZoomableComponent {

    //===============
    // Static Fields
    //===============

    protected static final int PADDING = 8;

    //========
    // Fields
    //========

    private final AbstractDocument document;
    private final boolean multiline;
    private final UndoManager undoManager = new UndoManager();
    private CompoundEdit compoundEdit;
    private Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
    private Color foreground = EColors.chalk;
    private Color background = EColors.pdgray;
    private Color selectionColor = new Color(63, 98, 145);
    private boolean editable = true;
    private boolean focused;
    private boolean caretVisible = true;
    private boolean lineWrap;
    private int caret;
    private int anchor;
    private int columns = 20;
    private int rows = 1;
    private double scrollX;
    private double scrollY;
    private double desiredCaretX = Double.NaN;
    private ZoomableTextLayout textLayout;
    private double layoutWidth = -1;
    private double viewportHeight = -1;
    private boolean revealCaret = true;
    private Clipboard clipboard;

    //==============
    // Constructors
    //==============

    protected AbstractZoomableTextComponent(AbstractDocument document, boolean multiline) {
        this.document = Objects.requireNonNull(document);
        this.multiline = multiline;
        
        document.setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                throws BadLocationException
            {
                bypass.insertString(offset, normalizeText(text), attributes);
            }
            @Override
            public void replace(FilterBypass bypass, int offset, int length, String text, AttributeSet attributes)
                throws BadLocationException
            {
                bypass.replace(offset, length, normalizeText(text), attributes);
            }
        });
        
        document.addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { documentChanged(event, true); }
            @Override public void removeUpdate(DocumentEvent event) { documentChanged(event, false); }
            @Override public void changedUpdate(DocumentEvent event) { invalidateTextLayout(); }
        });
        
        document.addUndoableEditListener(event -> {
            if (compoundEdit != null) compoundEdit.addEdit(event.getEdit());
            else undoManager.addEdit(event.getEdit());
        });
    }

    //===========
    // Overrides
    //===========

    @Override public boolean isFocusable() { return true; }
    @Override public Cursor getCursorHint() { return Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR); }

    @Override
    protected Dimension computePreferredSize() {
        var metrics = font.getLineMetrics("Mg", ZoomableTextLayout.METRICS);
        double columnWidth = font.getStringBounds("m", ZoomableTextLayout.METRICS).getWidth();
        double w = Math.ceil(columns * columnWidth) + PADDING * 2;
        double h = Math.ceil(rows * metrics.getHeight()) + PADDING * 2;
        return new Dimension((int) w, (int) h);
    }

    @Override
    protected void paintComponent(Graphics2D graphics) {
        // prepare the layout and all values shared by the paint phases.
        ensureLayout();

        double width = getWidth();
        double height = getHeight();

        double innerWidth = Math.max(0, width - 1);
        double innerHeight = Math.max(0, height - 1);

        double viewportWidth = viewportWidth();
        double viewportHeight = viewportHeight();
        double textTop = textTop();

        double scrollX = this.scrollX;
        double scrollY = this.scrollY;

        int selectionStart = getSelectionStart();
        int selectionEnd = getSelectionEnd();

        boolean enabled = isEffectivelyEnabled();
        boolean hasSelection = selectionStart < selectionEnd;
        boolean drawCaret = focused && caretVisible && enabled;

        // paint the component background and focus border.
        var outer = new Rectangle2D.Double(0, 0, width, height);
        var inner = new Rectangle2D.Double(0.5, 0.5, innerWidth, innerHeight);
        Color border = (focused) ? EColors.turquoise : EColors.dgray;

        graphics.setColor(background);
        graphics.fill(outer);

        graphics.setColor(border);
        graphics.draw(inner);

        // clip and translate into the text viewport.
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            var clip = new Rectangle2D.Double(PADDING, PADDING, viewportWidth, viewportHeight);
            double translateX = PADDING - scrollX;
            double translateY = textTop - scrollY;
            double visibleBottom = scrollY + viewportHeight;

            g.clip(clip);
            g.translate(translateX, translateY);

            // paint visible selection highlights and text lines.
            for (var line : textLayout.lines) {
                double lineTop = line.top();
                double lineHeight = line.height();
                int lineStart = line.start();
                int lineEnd = line.end();

                // skip lines outside the current viewport.
                if (lineTop + lineHeight < scrollY || lineTop > visibleBottom) continue;

                if (hasSelection) {
                    int start = Math.max(lineStart, selectionStart);
                    int end = Math.min(lineEnd, selectionEnd);

                    g.setColor(selectionColor);

                    if (start < end) {
                        int highlightStart = start - lineStart;
                        int highlightEnd = end - lineStart;

                        var layout = line.layout();
                        var shape = layout.getLogicalHighlightShape(highlightStart, highlightEnd);
                        double baseline = line.baseline();
                        var translatedShape = AffineTransform.getTranslateInstance(0, baseline).createTransformedShape(shape);

                        g.fill(translatedShape);
                    }

                    if (selectionStart <= lineEnd && selectionEnd > lineEnd) {
                        double caretX = line.caretX(lineEnd);
                        var continuation = new Rectangle2D.Double(caretX, lineTop, 5, lineHeight);

                        g.fill(continuation);
                    }
                }

                if (lineEnd > lineStart) {
                    var layout = line.layout();
                    float baseline = line.baseline();

                    layout.draw(g, 0, baseline);
                }
            }

            // paint the caret after the text so it remains visible.
            if (drawCaret) {
                var line = textLayout.lineAtOffset(caret);
                double caretX = line.caretX(caret);
                double lineTop = line.top();
                double lineHeight = line.height();

                g.setColor(foreground);
                g.fill(new Rectangle2D.Double(caretX, lineTop, 1, lineHeight));
            }
        }
        finally {
            g.dispose();
        }

        // dim disabled components after all normal content has been painted.
        if (!enabled) {
            var disabledOverlay = new Rectangle2D.Double(0, 0, width, height);
            graphics.setColor(new Color(29, 34, 43, 110));
            graphics.fill(disabledOverlay);
        }
    }

    @Override
    protected void pointerPressed(double x, double y, MouseEvent event) {
        int position = viewToModel2D(new Point2D.Double(x, y));
        if (event.getClickCount() >= 3) {
            var line = textLayout.lineAtOffset(position);
            select(line.start(), line.end());
        }
        else if (event.getClickCount() == 2) {
            String text = getText();
            if (text.isEmpty()) return;
            var words = BreakIterator.getWordInstance();
            words.setText(text);
            int start = words.preceding(Math.min(text.length(), position + 1));
            int end = words.following(Math.min(position, text.length() - 1));
            select(Math.max(0, start), end < 0 ? text.length() : end);
        }
        else {
            moveCaret(position, event.isShiftDown());
        }
    }

    @Override
    protected void pointerDragged(double x, double y, MouseEvent event) {
        moveCaret(viewToModel2D(new Point2D.Double(x, y)), true);
    }

    @Override
    protected void focusChanged(boolean value) {
        focused = value;
        caretVisible = true;
        repaint();
    }

    @Override
    protected void caretTick() {
        caretVisible = !caretVisible;
        repaint();
    }

    @Override
    protected boolean mouseWheelMoved(MouseWheelEvent event) {
        if (!multiline) return false;
        ensureLayout();
        double delta = event.getPreciseWheelRotation() * font.getSize() * 3;
        if (event.isShiftDown() && !lineWrap) {
            scrollX = Math.max(0, Math.min(scrollX + delta, Math.max(0, textLayout.width + 2 - viewportWidth())));
        }
        else {
            scrollY = Math.max(0, Math.min(scrollY + delta, Math.max(0, textLayout.height - viewportHeight())));
        }
        revealCaret = false;
        repaint();
        return true;
    }

    @Override
    protected boolean keyEvent(KeyEvent event) {
        if (!isEffectivelyEnabled()) return false;
        boolean shortcut = (event.isControlDown() || event.isMetaDown()) && !event.isAltGraphDown();
        if (event.getID() == KeyEvent.KEY_TYPED) {
            char character = event.getKeyChar();
            if (!shortcut && (!event.isAltDown() || event.isAltGraphDown())
                && character != KeyEvent.CHAR_UNDEFINED && !Character.isISOControl(character)) {
                replaceSelection(String.valueOf(character));
                return true;
            }
            return false;
        }
        if (event.getID() != KeyEvent.KEY_PRESSED) return false;
        if (shortcut) {
            switch (event.getKeyCode()) {
            case KeyEvent.VK_A: selectAll(); return true;
            case KeyEvent.VK_C: copy(); return true;
            case KeyEvent.VK_X: cut(); return true;
            case KeyEvent.VK_V: paste(); return true;
            case KeyEvent.VK_Z: if (event.isShiftDown()) redo(); else undo(); return true;
            case KeyEvent.VK_Y: redo(); return true;
            default: break;
            }
        }
        switch (event.getKeyCode()) {
        case KeyEvent.VK_LEFT:
        case KeyEvent.VK_RIGHT:
            boolean right = event.getKeyCode() == KeyEvent.VK_RIGHT;
            int next = !event.isShiftDown() && anchor != caret
                ? (right ? getSelectionEnd() : getSelectionStart()) : adjacent(caret, right, shortcut);
            moveCaret(next, event.isShiftDown());
            return true;
        case KeyEvent.VK_UP:
        case KeyEvent.VK_DOWN:
            moveVertically(event.getKeyCode() == KeyEvent.VK_DOWN ? 1 : -1, event.isShiftDown());
            return true;
        case KeyEvent.VK_PAGE_UP:
        case KeyEvent.VK_PAGE_DOWN:
            ensureLayout();
            int page = Math.max(1, (int) (viewportHeight() / textLayout.lineAtOffset(caret).height()));
            moveVertically(event.getKeyCode() == KeyEvent.VK_PAGE_DOWN ? page : -page, event.isShiftDown());
            return true;
        case KeyEvent.VK_HOME:
        case KeyEvent.VK_END:
            ensureLayout();
            var line = textLayout.lineAtOffset(caret);
            boolean end = event.getKeyCode() == KeyEvent.VK_END;
            moveCaret(shortcut ? (end ? document.getLength() : 0) : (end ? line.end() : line.start()), event.isShiftDown());
            return true;
        case KeyEvent.VK_BACK_SPACE:
        case KeyEvent.VK_DELETE:
            if (editable) {
                if (anchor == caret) {
                    int other = adjacent(caret, event.getKeyCode() == KeyEvent.VK_DELETE, shortcut);
                    select(Math.min(caret, other), Math.max(caret, other));
                }
                replaceSelection("");
            }
            return true;
        case KeyEvent.VK_ENTER:
            enterPressed();
            return true;
        default:
            return false;
        }
    }

    //=========
    // Methods
    //=========

    public void select(int start, int end) {
        checkPosition(start);
        checkPosition(end);
        anchor = start;
        caret = end;
        caretMoved();
    }

    public void selectAll() { select(0, document.getLength()); }
    public void moveCaretPosition(int position) { moveCaret(position, true); }

    public void replaceSelection(String text) {
        if (!editable || !isEffectivelyEnabled()) return;
        replaceRange(text, getSelectionStart(), getSelectionEnd());
    }

    /** Programmatic replacement, independent of the user-editable flag. */
    public void replaceRange(String text, int start, int end) {
        checkPosition(start);
        checkPosition(end);
        if (end < start) throw new IllegalArgumentException("Reversed range");
        String normalized = normalizeText(text);
        int oldLength = document.getLength();
        compoundEdit = new CompoundEdit();
        try {
            document.replace(start, end - start, normalized, getInsertionAttributes());
        }
        catch (BadLocationException exception) {
            throw new IllegalArgumentException(exception);
        }
        finally {
            compoundEdit.end();
            undoManager.addEdit(compoundEdit);
            compoundEdit = null;
        }
        // Respect the actual document change, including user-installed filters.
        setCaretPosition(Math.min(document.getLength(), start + Math.max(0, document.getLength() - oldLength + end - start)));
    }

    public void undo() {
        if (editable && isEffectivelyEnabled() && undoManager.canUndo()) {
            undoManager.undo();
            caretMoved();
        }
    }

    public void redo() {
        if (editable && isEffectivelyEnabled() && undoManager.canRedo()) {
            undoManager.redo();
            caretMoved();
        }
    }

    public void copy() { copySelection(); }

    public void cut() {
        if (editable && isEffectivelyEnabled() && copySelection()) replaceSelection("");
    }

    public void paste() {
        if (!editable || !isEffectivelyEnabled()) return;
        try {
            var source = getClipboard();
            if (source.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                replaceSelection((String) source.getData(DataFlavor.stringFlavor));
            }
        }
        catch (HeadlessException | IllegalStateException | SecurityException | UnsupportedFlavorException | IOException ignored) {
            // Clipboard unavailable or owned by another application; leave the document intact.
        }
    }

    /** Local logical coordinates, including the component's internal scroll offset. */
    public Rectangle2D modelToView2D(int position) {
        checkPosition(position);
        ensureLayout();
        var line = textLayout.lineAtOffset(position);
        return new Rectangle2D.Double(PADDING + line.caretX(position) - scrollX,
            textTop() + line.top() - scrollY, 1, line.height());
    }

    public int viewToModel2D(Point2D point) {
        ensureLayout();
        int position = textLayout.hit(point.getX() - PADDING + scrollX, point.getY() - textTop() + scrollY);
        return snapToCharacter(position);
    }

    //=========
    // Getters
    //=========

    public AbstractDocument getDocument() { return document; }
    public Font getFont() { return font; }
    public Color getForeground() { return foreground; }
    public Color getBackground() { return background; }
    public boolean isEditable() { return editable; }
    public boolean isLineWrap() { return lineWrap; }
    public int getCaretPosition() { return caret; }
    public int getSelectionStart() { return Math.min(anchor, caret); }
    public int getSelectionEnd() { return Math.max(anchor, caret); }
    public int getColumns() { return columns; }
    public int getRows() { return rows; }
    public boolean canUndo() { return undoManager.canUndo(); }
    public boolean canRedo() { return undoManager.canRedo(); }

    public String getText() {
        try {
            return document.getText(0, document.getLength());
        }
        catch (BadLocationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public String getSelectedText() {
        return anchor == caret ? null : getText().substring(getSelectionStart(), getSelectionEnd());
    }

    //=========
    // Setters
    //=========

    public void setText(String text) {
        replaceRange(text, 0, document.getLength());
        setCaretPosition(0);
        undoManager.discardAllEdits();
    }

    public void setCaretPosition(int position) { moveCaret(position, false); }
    public void setSelectionStart(int position) { select(position, Math.max(position, getSelectionEnd())); }
    public void setSelectionEnd(int position) { select(Math.min(position, getSelectionStart()), position); }
    public void setEditable(boolean value) { editable = value; repaint(); }
    public void setClipboard(Clipboard value) { clipboard = value; }
    public void setBackground(Color value) { background = Objects.requireNonNull(value); repaint(); }
    public void setSelectionColor(Color value) { selectionColor = Objects.requireNonNull(value); repaint(); }

    public void setFont(Font value) {
        font = Objects.requireNonNull(value);
        invalidateTextLayout();
    }

    public void setForeground(Color value) {
        foreground = Objects.requireNonNull(value);
        invalidateTextLayout();
    }

    public void setLineWrap(boolean value) {
        if (!multiline && value) throw new IllegalArgumentException("Single-line fields cannot wrap");
        lineWrap = value;
        invalidateTextLayout();
    }

    public void setColumns(int value) {
        if (value < 1) throw new IllegalArgumentException("Columns must be positive");
        columns = value;
        invalidate();
    }

    public void setRows(int value) {
        if (value < 1 || (!multiline && value != 1)) throw new IllegalArgumentException("Invalid row count");
        rows = value;
        invalidate();
    }

    //==================
    // Internal Methods
    //==================

    protected AttributeSet getInsertionAttributes() { return null; }

    protected void enterPressed() {
        if (multiline) replaceSelection("\n");
    }

    protected final void invalidateTextLayout() {
        textLayout = null;
        revealCaret = true;
        invalidate();
    }

    private String normalizeText(String text) {
        if (text == null) return "";
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        return multiline ? normalized : normalized.replace('\n', ' ');
    }

    private void documentChanged(DocumentEvent event, boolean inserted) {
        caret = updatedPosition(caret, event, inserted);
        anchor = updatedPosition(anchor, event, inserted);
        invalidateTextLayout();
    }

    private int updatedPosition(int position, DocumentEvent event, boolean inserted) {
        if (position < event.getOffset()) return position;
        return inserted ? position + event.getLength() : Math.max(event.getOffset(), position - event.getLength());
    }

    private void checkPosition(int position) {
        if (position < 0 || position > document.getLength()) throw new IllegalArgumentException("Invalid document position: " + position);
    }

    private void moveCaret(int position, boolean extend) {
        checkPosition(position);
        caret = snapToCharacter(position);
        if (!extend) anchor = caret;
        caretMoved();
    }

    private void caretMoved() {
        desiredCaretX = Double.NaN;
        revealCaret = true;
        caretVisible = true;
        repaint();
    }

    private int snapToCharacter(int position) {
        var characters = BreakIterator.getCharacterInstance();
        characters.setText(getText());
        return characters.isBoundary(position) ? position : Math.max(0, characters.preceding(position));
    }

    private int adjacent(int position, boolean forward, boolean word) {
        var iterator = word ? BreakIterator.getWordInstance() : BreakIterator.getCharacterInstance();
        String text = getText();
        iterator.setText(text);
        int next = forward ? iterator.following(position) : iterator.preceding(position);
        if (next == BreakIterator.DONE) return forward ? text.length() : 0;
        if (word) {
            while (next > 0 && next < text.length()
                && Character.isWhitespace(text.charAt(next))) {
                int following = forward ? iterator.following(next) : iterator.preceding(next);
                if (following == BreakIterator.DONE) break;
                next = following;
            }
        }
        return next;
    }

    private void moveVertically(int direction, boolean extend) {
        if (!multiline) return;
        ensureLayout();
        var line = textLayout.lineAtOffset(caret);
        double x = Double.isNaN(desiredCaretX) ? line.caretX(caret) : desiredCaretX;
        int index = textLayout.lines.indexOf(line);
        int targetIndex = Math.max(0, Math.min(textLayout.lines.size() - 1, index + direction));
        var target = textLayout.lines.get(targetIndex);
        moveCaret(textLayout.hit(x, target.top() + target.height() / 2), extend);
        desiredCaretX = x;
    }

    private double viewportWidth() { return Math.max(1, getWidth() - PADDING * 2); }
    private double viewportHeight() { return Math.max(1, getHeight() - PADDING * 2); }
    private double textTop() { return multiline ? PADDING : PADDING + Math.max(0, (viewportHeight() - textLayout.height) / 2); }

    private void ensureLayout() {
        if (viewportHeight != getHeight()) {
            viewportHeight = getHeight();
            revealCaret = true;
        }
        if (textLayout == null || layoutWidth != getWidth()) {
            layoutWidth = getWidth();
            textLayout = new ZoomableTextLayout(document, getText(), font, foreground,
                lineWrap ? (float) viewportWidth() : Float.MAX_VALUE);
            revealCaret = true;
        }
        if (revealCaret) {
            var line = textLayout.lineAtOffset(caret);
            double x = line.caretX(caret);
            if (x < scrollX) scrollX = x;
            if (x + 2 > scrollX + viewportWidth()) scrollX = x + 2 - viewportWidth();
            if (line.top() < scrollY) scrollY = line.top();
            if (line.top() + line.height() > scrollY + viewportHeight()) scrollY = line.top() + line.height() - viewportHeight();
            revealCaret = false;
        }
        scrollX = lineWrap ? 0 : Math.max(0, Math.min(scrollX, Math.max(0, textLayout.width + 2 - viewportWidth())));
        scrollY = Math.max(0, Math.min(scrollY, Math.max(0, textLayout.height - viewportHeight())));
    }

    private Clipboard getClipboard() {
        return clipboard != null ? clipboard : Toolkit.getDefaultToolkit().getSystemClipboard();
    }

    private boolean copySelection() {
        String selected = getSelectedText();
        if (selected == null || !isEffectivelyEnabled()) return false;
        try {
            getClipboard().setContents(new StringSelection(selected), null);
            return true;
        }
        catch (HeadlessException | IllegalStateException | SecurityException ignored) {
            return false;
        }
    }
}
