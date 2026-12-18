import java.io.Serial;
import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * Table model for managing and presenting angle placement dimensions in a Swing JTable.
 * <p>
 * Supports inline editing of target angles, batch updates (constant angles or incremental sequences),
 * and dynamic state tracking (Current, Modified, Updated, Error).
 * </p>
 */
public class AngleTableModel extends AbstractTableModel {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int COL_INDEX = 0;
    public static final int COL_COMPONENT = 1;
    public static final int COL_MODEL_FILE = 2;
    public static final int COL_FEATURE_ID = 3;
    public static final int COL_DIM_NAME = 4;
    public static final int COL_DIM_ID = 5;
    public static final int COL_CURRENT_ANGLE = 6;
    public static final int COL_TARGET_ANGLE = 7;
    public static final int COL_STATUS = 8;

    private static final String[] COLUMN_NAMES = {
            "#",
            "Component",
            "Model File",
            "Feature ID",
            "Dimension",
            "Dim ID",
            "Current Angle (°)",
            "Target Angle (°)",
            "Status"
    };

    private static final Class<?>[] COLUMN_CLASSES = {
            Integer.class,
            String.class,
            String.class,
            Integer.class,
            String.class,
            Integer.class,
            Double.class,
            Double.class,
            String.class
    };

    private final ArrayList<AngleDimensionRow> rows = new ArrayList<>();

    public AngleTableModel() {
    }

    public AngleTableModel(List<AngleDimensionRow> initialRows) {
        if (initialRows != null) {
            this.rows.addAll(initialRows);
        }
    }

    public void setRows(List<AngleDimensionRow> newRows) {
        this.rows.clear();
        if (newRows != null) {
            this.rows.addAll(newRows);
        }
        fireTableDataChanged();
    }

    public void clear() {
        setRows(null);
    }

    public List<AngleDimensionRow> getRows() {
        return new ArrayList<>(this.rows);
    }

    public List<AngleDimensionRow> getModifiedRows() {
        List<AngleDimensionRow> modified = new ArrayList<>();
        for (AngleDimensionRow row : rows) {
            if (row.isModified()) {
                modified.add(row);
            }
        }
        return modified;
    }

    public int getModifiedCount() {
        int count = 0;
        for (AngleDimensionRow row : rows) {
            if (row.isModified()) {
                count++;
            }
        }
        return count;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMN_NAMES.length;
    }

    @Override
    public String getColumnName(int column) {
        if (column >= 0 && column < COLUMN_NAMES.length) {
            return COLUMN_NAMES[column];
        }
        return super.getColumnName(column);
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        if (columnIndex >= 0 && columnIndex < COLUMN_CLASSES.length) {
            return COLUMN_CLASSES[columnIndex];
        }
        return Object.class;
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return columnIndex == COL_TARGET_ANGLE;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        if (rowIndex < 0 || rowIndex >= rows.size()) {
            return null;
        }

        AngleDimensionRow row = rows.get(rowIndex);
        return switch (columnIndex) {
            case COL_INDEX -> row.getIndex();
            case COL_COMPONENT -> row.getComponentName();
            case COL_MODEL_FILE -> row.getComponentModelName();
            case COL_FEATURE_ID -> row.getFeatureId();
            case COL_DIM_NAME -> row.getDimensionName();
            case COL_DIM_ID -> row.getDimensionId();
            case COL_CURRENT_ANGLE -> row.getCurrentValue();
            case COL_TARGET_ANGLE -> row.getTargetValue();
            case COL_STATUS -> row.getStatus();
            default -> null;
        };
    }

    @Override
    public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
        if (rowIndex < 0 || rowIndex >= rows.size() || columnIndex != COL_TARGET_ANGLE) {
            return;
        }

        AngleDimensionRow row = rows.get(rowIndex);
        try {
            double parsedVal;
            if (aValue instanceof Number number) {
                parsedVal = number.doubleValue();
            } else if (aValue != null) {
                parsedVal = Double.parseDouble(aValue.toString().trim());
            } else {
                return;
            }

            row.setTargetValue(parsedVal);
            fireTableCellUpdated(rowIndex, COL_TARGET_ANGLE);
            fireTableCellUpdated(rowIndex, COL_STATUS);
        } catch (NumberFormatException ex) {
            // Invalid numerical input, leave value unmodified
        }
    }

    public AngleDimensionRow getRow(int rowIndex) {
        if (rowIndex >= 0 && rowIndex < rows.size()) {
            return rows.get(rowIndex);
        }
        return null;
    }

    /**
     * Sets all rows to a single uniform target angle.
     *
     * @param angle uniform target angle in degrees
     */
    public void setAllTargetAngles(double angle) {
        for (int i = 0; i < rows.size(); i++) {
            AngleDimensionRow row = rows.get(i);
            row.setTargetValue(angle);
            fireTableCellUpdated(i, COL_TARGET_ANGLE);
            fireTableCellUpdated(i, COL_STATUS);
        }
    }

    /**
     * Sets an incremental angle sequence (e.g., startAngle, startAngle + delta, startAngle + 2*delta...).
     *
     * @param startAngle starting angle for the first component
     * @param deltaAngle angle increment added for each subsequent component
     */
    public void applyIncrementalSequence(double startAngle, double deltaAngle) {
        for (int i = 0; i < rows.size(); i++) {
            AngleDimensionRow row = rows.get(i);
            double val = startAngle + (i * deltaAngle);
            row.setTargetValue(val);
            fireTableCellUpdated(i, COL_TARGET_ANGLE);
            fireTableCellUpdated(i, COL_STATUS);
        }
    }

    /**
     * Flips the sign of the target angle for a single row (e.g. +15.0 -> -15.0, -15.0 -> +15.0).
     *
     * @param rowIndex row index to flip
     */
    public void flipTargetAngle(int rowIndex) {
        if (rowIndex >= 0 && rowIndex < rows.size()) {
            AngleDimensionRow row = rows.get(rowIndex);
            row.flipTargetValue();
            fireTableCellUpdated(rowIndex, COL_TARGET_ANGLE);
            fireTableCellUpdated(rowIndex, COL_STATUS);
        }
    }

    /**
     * Flips the sign of target angles for all specified row indices.
     *
     * @param rowIndices array of row indices to flip
     */
    public void flipSelectedRows(int[] rowIndices) {
        if (rowIndices == null) {
            return;
        }
        for (int rowIndex : rowIndices) {
            if (rowIndex >= 0 && rowIndex < rows.size()) {
                AngleDimensionRow row = rows.get(rowIndex);
                row.flipTargetValue();
                fireTableCellUpdated(rowIndex, COL_TARGET_ANGLE);
                fireTableCellUpdated(rowIndex, COL_STATUS);
            }
        }
    }

    /**
     * Normalizes all rows' current and target angles to positive magnitudes.
     */
    public void normalizeAllToPositive() {
        for (int i = 0; i < rows.size(); i++) {
            AngleDimensionRow row = rows.get(i);
            row.normalizeToPositive();
            fireTableCellUpdated(i, COL_CURRENT_ANGLE);
            fireTableCellUpdated(i, COL_TARGET_ANGLE);
            fireTableCellUpdated(i, COL_STATUS);
        }
    }

    /**
     * Resets all target angles to current Creo values.
     */
    public void resetAllToCurrent() {
        for (int i = 0; i < rows.size(); i++) {
            AngleDimensionRow row = rows.get(i);
            row.resetToCurrent();
            fireTableCellUpdated(i, COL_TARGET_ANGLE);
            fireTableCellUpdated(i, COL_STATUS);
        }
    }

    /**
     * Resets all target angles to initial scanned original values.
     */
    public void resetAllToOriginal() {
        for (int i = 0; i < rows.size(); i++) {
            AngleDimensionRow row = rows.get(i);
            row.resetToOriginal();
            fireTableCellUpdated(i, COL_TARGET_ANGLE);
            fireTableCellUpdated(i, COL_STATUS);
        }
    }
}
