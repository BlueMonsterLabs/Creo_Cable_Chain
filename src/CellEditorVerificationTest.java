import javax.swing.*;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Verification test suite for AngleCellEditor and single-click table cell editing behavior.
 */
void main() throws Exception {
    System.out.println("Running CellEditorVerificationTest...");

    testAngleCellEditorDirectly();
    testTableConfigurationAndEditorRegistration();
    testTargetAngleOnlySelectable();
    testTabNavigationMovesToNextRowEditableCell();
    testCellEditExecutionAndValueCommit();
    testHighPrecisionValuePreservation();

    System.out.println("ALL CELL EDITOR VERIFICATION TESTS PASSED SUCCESSFULLY!");
}

private static void testAngleCellEditorDirectly() throws Exception {
        System.out.println("-> Testing AngleCellEditor properties and formatting...");
        CreoCableChainUI.AngleCellEditor editor = new CreoCableChainUI.AngleCellEditor();

        // Check single-click start
        assert editor.getClickCountToStart() == 1 : "Click count to start editing must be 1 for immediate typing";

        // Test getTableCellEditorComponent formatting retains exact precision without truncation
        JTable dummyTable = new JTable();
        Component comp = editor.getTableCellEditorComponent(dummyTable, 45.123456, true, 0, 0);
        assert comp instanceof JTextField : "Editor component must be a JTextField";
        JTextField tf = (JTextField) comp;

        assert "45.123456".equals(tf.getText()) : "Editor text should preserve exact precision entered, got: " + tf.getText();

        // Process Swing events to execute invokeLater selectAll()
        SwingUtilities.invokeAndWait(() -> {});

        // Test getCellEditorValue parsing
        tf.setText("30.751234");
        Object editorVal = editor.getCellEditorValue();
        assert editorVal instanceof Double : "getCellEditorValue should parse string to Double";
        assert Math.abs((Double) editorVal - 30.751234) < 1e-9 : "Parsed value should equal 30.751234";

        // Test empty string returns null
        tf.setText("   ");
        assert editor.getCellEditorValue() == null : "Empty string in editor should return null";
}

private static void testTableConfigurationAndEditorRegistration() {
        System.out.println("-> Testing JTable configuration and column editor assignment...");
        CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
        JTable table = ui.getAngleTable();

        assert table != null : "Angle table must not be null";
        assert table.getSurrendersFocusOnKeystroke() : "Table must surrender focus on keystroke for direct typing";
        assert Boolean.TRUE.equals(table.getClientProperty("terminateEditOnFocusLost")) :
                "Table must terminate and commit edit on focus lost";

        TableColumn targetCol = table.getColumnModel().getColumn(AngleTableModel.COL_TARGET_ANGLE);
        TableCellEditor colEditor = targetCol.getCellEditor();
        assert colEditor instanceof CreoCableChainUI.AngleCellEditor :
                "Target Angle column must have AngleCellEditor registered";

        ui.dispose();
}

private static void testTargetAngleOnlySelectable() {
        System.out.println("-> Testing that only the Target Angle column is selectable...");
        CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
        AngleTableModel model = ui.getTableModel();
        JTable table = ui.getAngleTable();

        List<AngleDimensionRow> testRows = new ArrayList<>();
        testRows.add(new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d10", "d10", 15.0, true));
        testRows.add(new AngleDimensionRow(2, 102, "LINK_2", "link.prt", 2, "d10", "d10", 20.0, true));
        model.setRows(testRows);

        // Attempt selecting non-target column (e.g. Component column index 1)
        table.changeSelection(0, AngleTableModel.COL_COMPONENT, false, false);

        assert !table.isCellSelected(0, AngleTableModel.COL_INDEX) : "Index column must not be selectable";
        assert !table.isCellSelected(0, AngleTableModel.COL_COMPONENT) : "Component column must not be selectable";
        assert !table.isCellSelected(0, AngleTableModel.COL_CURRENT_ANGLE) : "Current Angle column must not be selectable";
        assert !table.isCellSelected(0, AngleTableModel.COL_STATUS) : "Status column must not be selectable";
        assert table.isCellSelected(0, AngleTableModel.COL_TARGET_ANGLE) : "Target Angle column MUST be selected";
        assert table.getSelectedColumn() == AngleTableModel.COL_TARGET_ANGLE :
                "Selected column index must be COL_TARGET_ANGLE (7), got: " + table.getSelectedColumn();

        ui.dispose();
}

private static void testTabNavigationMovesToNextRowEditableCell() throws Exception {
        System.out.println("-> Testing Tab key navigation automatically advances to next row editable cell...");
        CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
        AngleTableModel model = ui.getTableModel();
        JTable table = ui.getAngleTable();

        List<AngleDimensionRow> testRows = new ArrayList<>();
        testRows.add(new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d10", "d10", 10.0, true));
        testRows.add(new AngleDimensionRow(2, 102, "LINK_2", "link.prt", 2, "d10", "d10", 20.0, true));
        testRows.add(new AngleDimensionRow(3, 103, "LINK_3", "link.prt", 3, "d10", "d10", 30.0, true));
        model.setRows(testRows);

        // 1. Start editing row 0
        SwingUtilities.invokeAndWait(() -> {
            boolean started = table.editCellAt(0, AngleTableModel.COL_TARGET_ANGLE);
            assert started : "Editing should begin on row 0 target angle";
            JTextField tf = (JTextField) table.getEditorComponent();
            tf.setText("12.5");
        });

        // 2. Press Tab (advance forward)
        SwingUtilities.invokeAndWait(() -> ui.advanceToNextEditableCell(true));

        SwingUtilities.invokeAndWait(() -> {
            // Row 0 should be committed to 12.5
            assert Math.abs(model.getRow(0).getTargetValue() - 12.5) < 1e-6 :
                    "Row 0 target angle should be committed to 12.5, got: " + model.getRow(0).getTargetValue();
            assert table.isEditing() : "Table should immediately be in editing mode on the next row";
            assert table.getEditingRow() == 1 : "Active editing row should be row 1, got: " + table.getEditingRow();
            assert table.getEditingColumn() == AngleTableModel.COL_TARGET_ANGLE :
                    "Active editing column should be COL_TARGET_ANGLE (7), got: " + table.getEditingColumn();

            // Type new value on row 1 and advance again
            JTextField tf = (JTextField) table.getEditorComponent();
            tf.setText("22.5");
        });

        // 3. Press Tab on row 1
        SwingUtilities.invokeAndWait(() -> ui.advanceToNextEditableCell(true));

        SwingUtilities.invokeAndWait(() -> {
            assert Math.abs(model.getRow(1).getTargetValue() - 22.5) < 1e-6 :
                    "Row 1 target angle should be committed to 22.5, got: " + model.getRow(1).getTargetValue();
            assert table.isEditing() : "Table should be in editing mode on row 2";
            assert table.getEditingRow() == 2 : "Active editing row should be row 2";
            assert table.getEditingColumn() == AngleTableModel.COL_TARGET_ANGLE;

            JTextField tf = (JTextField) table.getEditorComponent();
            tf.setText("32.5");
        });

        // 4. Press Tab on row 2 (wraps to row 0)
        SwingUtilities.invokeAndWait(() -> ui.advanceToNextEditableCell(true));

        SwingUtilities.invokeAndWait(() -> {
            assert Math.abs(model.getRow(2).getTargetValue() - 32.5) < 1e-6 :
                    "Row 2 target angle should be committed to 32.5, got: " + model.getRow(2).getTargetValue();
            assert table.isEditing() : "Table should wrap editing mode back to row 0";
            assert table.getEditingRow() == 0 : "Active editing row should be row 0 after wrap";
        });

        // 5. Shift-Tab (advance backward from row 0 to row 2)
        SwingUtilities.invokeAndWait(() -> ui.advanceToNextEditableCell(false));

        SwingUtilities.invokeAndWait(() -> {
            assert table.isEditing() : "Table should be in editing mode on row 2 after shift-tab";
            assert table.getEditingRow() == 2 : "Active editing row should be row 2";
            table.getCellEditor().cancelCellEditing();
        });

        ui.dispose();
}

private static void testCellEditExecutionAndValueCommit() throws Exception {
        System.out.println("-> Testing cell edit lifecycle and automatic text selection...");
        CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
        AngleTableModel model = ui.getTableModel();
        JTable table = ui.getAngleTable();

        List<AngleDimensionRow> testRows = new ArrayList<>();
        testRows.add(new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d10", "d10", 15.0, true));
        testRows.add(new AngleDimensionRow(2, 102, "LINK_2", "link.prt", 2, "d10", "d10", 20.0, true));
        model.setRows(testRows);

        // Simulate initiating cell edit at row 0, COL_TARGET_ANGLE
        SwingUtilities.invokeAndWait(() -> {
            boolean editStarted = table.editCellAt(0, AngleTableModel.COL_TARGET_ANGLE);
            assert editStarted : "Editing should start successfully on target angle cell";

            Component editorComp = table.getEditorComponent();
            assert editorComp instanceof JTextField : "Active editor component must be JTextField";
            JTextField tf = (JTextField) editorComp;
            assert "15".equals(tf.getText()) : "Editor component initial text should be formatted exact value 15, got: " + tf.getText();
        });

        // Let invokeLater selectAll run
        SwingUtilities.invokeAndWait(() -> {});

        SwingUtilities.invokeAndWait(() -> {
            Component editorComp = table.getEditorComponent();
            JTextField tf = (JTextField) editorComp;
            // Overwrite directly without manually clearing or selecting
            tf.setText("42.5");
            table.getCellEditor().stopCellEditing();

            AngleDimensionRow updatedRow = model.getRow(0);
            assert Math.abs(updatedRow.getTargetValue() - 42.5) < 1e-6 :
                    "Target value should be updated to 42.5, got: " + updatedRow.getTargetValue();
            assert updatedRow.isModified() : "Row should be marked modified";
        });

        ui.dispose();
}

private static void testHighPrecisionValuePreservation() throws Exception {
        System.out.println("-> Testing high precision value retention without rounding...");
        CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
        AngleTableModel model = ui.getTableModel();
        JTable table = ui.getAngleTable();

        List<AngleDimensionRow> testRows = new ArrayList<>();
        testRows.add(new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d10", "d10", 15.0, true));
        model.setRows(testRows);

        // Edit row 0 with a high-precision angle
        double highPrecisionAngle = 27.123456789;
        SwingUtilities.invokeAndWait(() -> {
            table.editCellAt(0, AngleTableModel.COL_TARGET_ANGLE);
            Component editorComp = table.getEditorComponent();
            assert editorComp instanceof JTextField;
            JTextField tf = (JTextField) editorComp;
            tf.setText("27.123456789");
            table.getCellEditor().stopCellEditing();
        });

        // Verify underlying model holds exact unrounded value
        AngleDimensionRow row = model.getRow(0);
        assert Math.abs(row.getTargetValue() - highPrecisionAngle) < 1e-11 :
                "Target value must preserve exact precision entered, expected " + highPrecisionAngle + " but got " + row.getTargetValue();
        assert row.isModified() : "Row must be marked as modified";

        // Verify table cell renderer displays rounded value with degrees symbol and exact tooltip
        SwingUtilities.invokeAndWait(() -> {
            Component rendererComp = table.prepareRenderer(
                    table.getCellRenderer(0, AngleTableModel.COL_TARGET_ANGLE), 0, AngleTableModel.COL_TARGET_ANGLE);
            assert rendererComp instanceof JLabel;
            JLabel label = (JLabel) rendererComp;
            assert "27.12°".equals(label.getText()) : "Rendered text should be rounded for display (27.12°), got: " + label.getText();
            assert "Exact: 27.123456789°".equals(label.getToolTipText()) :
                    "Tooltip should show exact precision, got: " + label.getToolTipText();
        });

        // Verify re-opening editor preserves full exact precision in the text field
        SwingUtilities.invokeAndWait(() -> {
            table.editCellAt(0, AngleTableModel.COL_TARGET_ANGLE);
            Component editorComp = table.getEditorComponent();
            JTextField tf = (JTextField) editorComp;
            assert "27.123456789".equals(tf.getText()) :
                    "Re-opened editor should contain full precision (27.123456789), got: " + tf.getText();
            table.getCellEditor().cancelCellEditing();
        });

        ui.dispose();
}
