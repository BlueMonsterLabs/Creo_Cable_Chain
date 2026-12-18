import java.io.Serial;
import java.io.Serializable;

/**
 * Represents a single placement dimension (specifically angular) associated with an assembled component.
 * <p>
 * Encapsulates component identification, dimension attributes, original/current/target angle values,
 * and change-tracking state for presentation and editing in the Swing JTable.
 * </p>
 */
public class AngleDimensionRow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int index;
    private final int featureId;
    private final String componentName;
    private final String componentModelName;
    private final int dimensionId;
    private final String dimensionName;
    private final String dimensionSymbol;
    private final double originalValue;
    private double currentValue;
    private double targetValue;
    private final boolean isAngular;
    private String status;

    /**
     * Constructs a new AngleDimensionRow record.
     *
     * @param index              1-based sequence index
     * @param featureId          Creo assembly feature ID of the component
     * @param componentName      component instance name or feature name
     * @param componentModelName underlying CAD model name (e.g. link.prt)
     * @param dimensionId        Creo dimension ID
     * @param dimensionName      dimension identifier (e.g. d12)
     * @param dimensionSymbol    dimension symbol or alias
     * @param currentValue       current dimension value in degrees
     * @param isAngular          true if the dimension type is angular
     */
    public AngleDimensionRow(int index, int featureId, String componentName, String componentModelName,
                             int dimensionId, String dimensionName, String dimensionSymbol,
                             double currentValue, boolean isAngular) {
        this.index = index;
        this.featureId = featureId;
        this.componentName = componentName != null ? componentName : "";
        this.componentModelName = componentModelName != null ? componentModelName : "";
        this.dimensionId = dimensionId;
        this.dimensionName = dimensionName != null ? dimensionName : "";
        this.dimensionSymbol = dimensionSymbol != null ? dimensionSymbol : "";
        this.originalValue = currentValue;
        this.currentValue = currentValue;
        this.targetValue = currentValue;
        this.isAngular = isAngular;
        this.status = "Current";
    }

    public int getIndex() {
        return index;
    }

    public int getFeatureId() {
        return featureId;
    }

    public String getComponentName() {
        return componentName;
    }

    public String getComponentModelName() {
        return componentModelName;
    }

    public int getDimensionId() {
        return dimensionId;
    }

    public String getDimensionName() {
        return dimensionName;
    }

    @SuppressWarnings("unused")
    public String getDimensionSymbol() {
        return dimensionSymbol;
    }

    @SuppressWarnings("unused")
    public double getOriginalValue() {
        return originalValue;
    }

    public double getCurrentValue() {
        return currentValue;
    }

    public void setCurrentValue(double currentValue) {
        this.currentValue = currentValue;
        updateStatus();
    }

    public double getTargetValue() {
        return targetValue;
    }

    public void setTargetValue(double targetValue) {
        this.targetValue = targetValue;
        updateStatus();
    }

    @SuppressWarnings("unused")
    public boolean isAngular() {
        return isAngular;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * Checks whether the target value has been modified compared to the current Creo value.
     *
     * @return true if target value differs from current value by more than standard epsilon
     */
    public boolean isModified() {
        return Math.abs(targetValue - currentValue) > 1e-9;
    }

    /**
     * Automatically updates the status text based on current vs target values.
     */
    public void updateStatus() {
        if (isModified()) {
            this.status = "Modified";
        } else {
            this.status = "Current";
        }
    }

    /**
     * Flips the sign of the target angle value (e.g., +15.0 -> -15.0, -15.0 -> +15.0).
     */
    public void flipTargetValue() {
        this.targetValue = -this.targetValue;
        updateStatus();
    }

    /**
     * Normalizes both current and target values to positive magnitudes.
     */
    public void normalizeToPositive() {
        this.currentValue = Math.abs(this.currentValue);
        this.targetValue = Math.abs(this.targetValue);
        updateStatus();
    }

    /**
     * Resets target value back to current value.
     */
    public void resetToCurrent() {
        this.targetValue = this.currentValue;
        updateStatus();
    }

    /**
     * Resets target value back to initial scanned original value.
     */
    public void resetToOriginal() {
        this.targetValue = this.originalValue;
        updateStatus();
    }
}
