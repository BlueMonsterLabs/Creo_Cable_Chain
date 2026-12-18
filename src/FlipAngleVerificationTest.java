import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Verification test suite for angle sign flipping and positive angle normalization.
 */
void main() throws Exception {
    System.out.println("=================================================");
    System.out.println("Running FlipAngleVerificationTest...");
    System.out.println("=================================================");

    testRowLevelAngleFlip();
    testTableModelFlipOperations();
    testUIFlipSelectedRows();
    testCellEditorFlipAction();
    testPositiveNormalization();
    testPrecisionPreservedDuringFlip();

    System.out.println("=================================================");
    System.out.println("ALL FLIP ANGLE VERIFICATION TESTS PASSED SUCCESSFULLY!");
    System.out.println("=================================================");
}

private static void testRowLevelAngleFlip() {
        System.out.println("-> Testing AngleDimensionRow flipTargetValue()...");
        AngleDimensionRow row = new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 10, "d10", "d10", 25.0, true);
        assert row.getTargetValue() == 25.0 : "Initial target should be 25.0";
        assert !row.isModified() : "Initial state should not be modified";

        // Flip to negative
        row.flipTargetValue();
        assert row.getTargetValue() == -25.0 : "Target should be -25.0 after flip, got: " + row.getTargetValue();
        assert row.isModified() : "Row should be modified after flipping sign";
        assert "Modified".equals(row.getStatus()) : "Status should be Modified";

        // Flip back to positive
        row.flipTargetValue();
        assert row.getTargetValue() == 25.0 : "Target should be 25.0 after second flip";
        assert !row.isModified() : "Row should be back to unmodified when restored to 25.0";
        assert "Current".equals(row.getStatus()) : "Status should be Current";
}

private static void testTableModelFlipOperations() {
        System.out.println("-> Testing AngleTableModel flipTargetAngle() and flipSelectedRows()...");
        AngleTableModel model = new AngleTableModel();
        List<AngleDimensionRow> rows = new ArrayList<>();
        rows.add(new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d1", "d1", 10.0, true));
        rows.add(new AngleDimensionRow(2, 102, "LINK_2", "link.prt", 2, "d2", "d2", 20.0, true));
        rows.add(new AngleDimensionRow(3, 103, "LINK_3", "link.prt", 3, "d3", "d3", 30.0, true));
        model.setRows(rows);

        // Flip row 0
        model.flipTargetAngle(0);
        assert model.getRow(0).getTargetValue() == -10.0 : "Row 0 should be -10.0";
        assert model.getRow(1).getTargetValue() == 20.0 : "Row 1 should remain 20.0";

        // Flip batch rows [1, 2]
        model.flipSelectedRows(new int[]{1, 2});
        assert model.getRow(1).getTargetValue() == -20.0 : "Row 1 should be -20.0";
        assert model.getRow(2).getTargetValue() == -30.0 : "Row 2 should be -30.0";

        // Flip row 0 again (back to 10.0)
        model.flipTargetAngle(0);
        assert model.getRow(0).getTargetValue() == 10.0 : "Row 0 should be 10.0";
}

private static void testUIFlipSelectedRows() throws Exception {
        System.out.println("-> Testing UI flipSelectedRowAngles() on active table selections...");
        CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
        AngleTableModel model = ui.getTableModel();
        JTable table = ui.getAngleTable();

        List<AngleDimensionRow> rows = new ArrayList<>();
        rows.add(new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d1", "d1", 15.0, true));
        rows.add(new AngleDimensionRow(2, 102, "LINK_2", "link.prt", 2, "d2", "d2", 35.0, true));
        model.setRows(rows);

        SwingUtilities.invokeAndWait(() -> {
            // Select row 0 and execute flip
            table.changeSelection(0, AngleTableModel.COL_TARGET_ANGLE, false, false);
            ui.flipSelectedRowAngles();
        });

        assert model.getRow(0).getTargetValue() == -15.0 : "Row 0 target angle should be flipped to -15.0";
        assert model.getRow(1).getTargetValue() == 35.0 : "Row 1 should be unmodified";

        ui.dispose();
}

private static void testCellEditorFlipAction() {
        System.out.println("-> Testing AngleCellEditor flipEditorValue()...");
        CreoCableChainUI.AngleCellEditor editor = new CreoCableChainUI.AngleCellEditor();
        JTextField tf = editor.getTextField();

        tf.setText("45.5");
        editor.flipEditorValue();
        assert "-45.5".equals(tf.getText()) : "Text should be flipped to -45.5, got: " + tf.getText();

        editor.flipEditorValue();
        assert "45.5".equals(tf.getText()) : "Text should be flipped back to 45.5, got: " + tf.getText();
}

private static void testPositiveNormalization() {
        System.out.println("-> Testing normalizeAllToPositive() on table and row models...");
        AngleTableModel model = new AngleTableModel();
        List<AngleDimensionRow> rows = new ArrayList<>();
        AngleDimensionRow row1 = new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d1", "d1", 15.0, true);
        row1.setTargetValue(-15.0);
        row1.setCurrentValue(-15.0);

        AngleDimensionRow row2 = new AngleDimensionRow(2, 102, "LINK_2", "link.prt", 2, "d2", "d2", -30.0, true);
        row2.setTargetValue(-30.0);

        rows.add(row1);
        rows.add(row2);
        model.setRows(rows);

        model.normalizeAllToPositive();

        assert model.getRow(0).getCurrentValue() == 15.0 : "Row 0 current value must be positive 15.0";
        assert model.getRow(0).getTargetValue() == 15.0 : "Row 0 target value must be positive 15.0";
        assert model.getRow(1).getCurrentValue() == 30.0 : "Row 1 current value must be positive 30.0";
        assert model.getRow(1).getTargetValue() == 30.0 : "Row 1 target value must be positive 30.0";
}

private static void testPrecisionPreservedDuringFlip() {
        System.out.println("-> Testing that high precision decimal values are preserved during flip...");
        AngleDimensionRow row = new AngleDimensionRow(1, 101, "LINK_1", "link.prt", 1, "d1", "d1", 12.3456789012, true);
        row.setTargetValue(12.3456789012);
        row.flipTargetValue();

        assert Math.abs(row.getTargetValue() - (-12.3456789012)) < 1e-11 :
                "High precision negative value mismatch, got: " + row.getTargetValue();

        row.flipTargetValue();
        assert Math.abs(row.getTargetValue() - 12.3456789012) < 1e-11 :
                "High precision positive restored value mismatch, got: " + row.getTargetValue();
}
