import java.util.ArrayList;
import java.util.List;

/**
 * Functional verification test for TableModel, AngleDimensionRow, and batch utilities.
 */
void main() {
    System.out.println("Running AngleTableModel verification test...");

    List<AngleDimensionRow> sampleRows = new ArrayList<>();
    sampleRows.add(new AngleDimensionRow(1, 101, "LINK_01", "link.prt", 501, "d12", "ANG_1", 0.0, true));
    sampleRows.add(new AngleDimensionRow(2, 102, "LINK_02", "link.prt", 502, "d12", "ANG_1", 10.0, true));
    sampleRows.add(new AngleDimensionRow(3, 103, "LINK_03", "link.prt", 503, "d12", "ANG_1", 20.0, true));

    AngleTableModel model = new AngleTableModel(sampleRows);

    assert model.getRowCount() == 3 : "Row count should be 3";
    assert model.getColumnCount() == 9 : "Column count should be 9";
    assert model.getModifiedCount() == 0 : "Initial modified count should be 0";

    // Test inline edit
    model.setValueAt(15.5, 0, AngleTableModel.COL_TARGET_ANGLE);
    assert model.getModifiedCount() == 1 : "Modified count should be 1 after editing row 0";
    assert "Modified".equals(model.getValueAt(0, AngleTableModel.COL_STATUS)) : "Status should be Modified";

    // Test Batch Uniform
    model.setAllTargetAngles(25.0);
    assert model.getModifiedCount() == 3 : "All 3 rows should be modified";
    for (AngleDimensionRow r : model.getRows()) {
        assert r.getTargetValue() == 25.0 : "Target value should be 25.0";
    }

    // Test Batch Incremental Sequence (e.g. 0, 5, 10)
    model.applyIncrementalSequence(0.0, 5.0);
    assert model.getRow(0).getTargetValue() == 0.0 : "Row 0 should be 0.0";
    assert model.getRow(1).getTargetValue() == 5.0 : "Row 1 should be 5.0";
    assert model.getRow(2).getTargetValue() == 10.0 : "Row 2 should be 10.0";

    // Test Reset to current
    model.resetAllToCurrent();
    assert model.getModifiedCount() == 0 : "Modified count should be 0 after reset to current";

    // Test Reset to original
    model.getRow(1).setCurrentValue(45.0);
    model.resetAllToOriginal();
    assert model.getRow(1).getTargetValue() == 10.0 : "Row 1 target should reset to original 10.0";

    System.out.println("ALL TABLE MODEL TESTS PASSED SUCCESSFULLY!");
}
