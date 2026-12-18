import com.ptc.pfc.pfcAssembly.Assembly;
import com.ptc.pfc.pfcComponentFeat.ComponentFeat;
import com.ptc.pfc.pfcDimension.Dimension;
import com.ptc.pfc.pfcDimension.DimensionType;
import com.ptc.pfc.pfcFeature.FeatureStatus;
import com.ptc.pfc.pfcFeature.FeatureType;
import com.ptc.pfc.pfcFeature.Features;
import com.ptc.pfc.pfcModel.Model;
import com.ptc.pfc.pfcModelItem.ModelItem;
import com.ptc.pfc.pfcModelItem.ModelItemType;
import com.ptc.pfc.pfcModelItem.ModelItems;
import com.ptc.pfc.pfcSession.Session;
import com.ptc.pfc.pfcSimpRep.SimpRep;
import com.ptc.pfc.pfcSimpRep.SimpRepAction;
import com.ptc.pfc.pfcSimpRep.SimpRepActionType;
import com.ptc.pfc.pfcSimpRep.SimpRepCompItemPath;
import com.ptc.pfc.pfcSimpRep.SimpRepFeatItemPath;
import com.ptc.pfc.pfcSimpRep.SimpRepInstructions;
import com.ptc.pfc.pfcSimpRep.SimpRepItem;
import com.ptc.pfc.pfcSimpRep.SimpRepItemPath;
import com.ptc.pfc.pfcSimpRep.SimpRepItems;
import com.ptc.pfc.pfcWindow.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service responsible for scanning, extracting, and modifying placement dimensions in PTC Creo.
 * <p>
 * Focuses on extracting angular placement dimensions from assembly component features,
 * updating dimension values in the active Creo model, and triggering model regeneration.
 * </p>
 */
public class CreoDimensionService {

    private static final Logger LOGGER = Logger.getLogger(CreoDimensionService.class.getName());

    /**
     * Scans the active Creo model for placement dimensions on all assembled components.
     *
     * @param connection  active Creo connection wrapper
     * @param angularOnly true to filter and return only angular placement dimensions
     * @return list of {@link AngleDimensionRow} objects matching the criteria
     * @throws IllegalStateException if not connected to Creo or if no active assembly is open
     */
    public List<AngleDimensionRow> scanPlacementDimensions(CreoConnection connection, boolean angularOnly) throws Exception {
        if (connection == null || !connection.isConnected()) {
            throw new IllegalStateException("Creo is not connected. Please ensure Creo Parametric is running and connect.");
        }

        Session session = connection.getSession();
        if (session == null) {
            throw new IllegalStateException("Unable to acquire active Creo Session handle.");
        }

        Model currentModel = session.GetCurrentModel();
        if (currentModel == null) {
            throw new IllegalStateException("No active model is currently open in the Creo workspace.");
        }

        if (CreoConnection.isPartOrDrawing(currentModel)) {
            String typeName = CreoConnection.getModelTypeName(currentModel);
            throw new IllegalStateException("Active model '" + currentModel.GetFileName()
                    + "' is a " + typeName + ". Placement dimensions are only available in Assemblies (.asm).");
        }

        if (!(currentModel instanceof Assembly assembly)) {
            throw new IllegalStateException("Active model '" + currentModel.GetFileName()
                    + "' is not an Assembly (.asm). Placement dimensions are only present in assemblies.");
        }

        List<AngleDimensionRow> resultList = new ArrayList<>();
        LOGGER.info("Scanning assembly '" + assembly.GetFileName() + "' for component placement dimensions...");

        Features features = assembly.ListFeaturesByType(Boolean.TRUE, FeatureType.FEATTYPE_COMPONENT);
        if (features == null || features.getarraysize() == 0) {
            LOGGER.warning("No component features found in assembly: " + assembly.GetFileName());
            return resultList;
        }

        int sequenceIndex = 1;
        int totalComponents = features.getarraysize();

        for (int i = 0; i < totalComponents; i++) {
            ComponentFeat compFeat = (ComponentFeat) features.get(i);
            if (compFeat == null) {
                continue;
            }

            // Exclude components that are excluded (e.g. via SimpRep) or suppressed/inactive
            if (isExcludedOrSuppressed(compFeat, assembly)) {
                LOGGER.info(String.format("Skipping excluded/suppressed component ID #%d ('%s')",
                        compFeat.GetId(), compFeat.GetName()));
                continue;
            }

            int featureId = compFeat.GetId();
            String featureName = compFeat.GetName();
            String instanceName = "";
            String modelFileName = "";

            try {
                if (compFeat.GetModelDescr() != null) {
                    instanceName = compFeat.GetModelDescr().GetInstanceName();
                    modelFileName = compFeat.GetModelDescr().GetFileName();
                }
            } catch (Exception ex) {
                LOGGER.log(Level.FINE, "Could not get ModelDescr for component feat id " + featureId, ex);
            }

            String displayCompName = (featureName != null && !featureName.trim().isEmpty())
                    ? featureName
                    : (instanceName != null && !instanceName.trim().isEmpty() ? instanceName : "COMP_" + featureId);

            ModelItems subItems = compFeat.ListSubItems(ModelItemType.ITEM_DIMENSION);
            if (subItems == null || subItems.getarraysize() == 0) {
                continue;
            }

            for (int j = 0; j < subItems.getarraysize(); j++) {
                ModelItem genericItem = subItems.get(j);
                if (genericItem instanceof Dimension jlinkDim) {
                    int dimId = jlinkDim.GetId();
                    String dimName = jlinkDim.GetName();
                    String dimSymbol = jlinkDim.GetSymbol();
                    double dimValue = Math.abs(jlinkDim.GetDimValue());

                    boolean isAngular = false;
                    try {
                        DimensionType dimType = jlinkDim.GetDimType();
                        if (dimType != null && (dimType.getValue() == DimensionType._DIM_ANGULAR || dimType == DimensionType.DIM_ANGULAR)) {
                            isAngular = true;
                        }
                    } catch (Exception ex) {
                        LOGGER.log(Level.FINE, "DimensionType check failed, falling back to name heuristics", ex);
                    }

                    // Secondary heuristic check on dimension name/symbol
                    if (!isAngular && (isAngleNameHeuristic(dimName) || isAngleNameHeuristic(dimSymbol))) {
                        isAngular = true;
                    }

                    if (angularOnly && !isAngular) {
                        continue;
                    }

                    AngleDimensionRow row = new AngleDimensionRow(
                            sequenceIndex++,
                            featureId,
                            displayCompName,
                            modelFileName.isEmpty() ? instanceName : modelFileName,
                            dimId,
                            dimName,
                            dimSymbol,
                            dimValue,
                            isAngular
                    );

                    resultList.add(row);
                }
            }
        }

        LOGGER.info("Discovered " + resultList.size() + " placement dimensions (angularOnly=" + angularOnly + ").");
        return resultList;
    }

    /**
     * Applies target angle dimension updates directly to Creo, then triggers model regeneration and window repaint.
     *
     * @param connection   active Creo connection wrapper
     * @param rowsToUpdate list of {@link AngleDimensionRow} objects containing the new target angles
     * @return number of dimensions successfully updated in Creo
     * @throws IllegalStateException if disconnected or no active assembly
     */
    public int updateDimensionsInCreo(CreoConnection connection, List<AngleDimensionRow> rowsToUpdate) throws Exception {
        if (connection == null || !connection.isConnected()) {
            throw new IllegalStateException("Creo is not connected. Cannot apply dimension changes.");
        }

        Session session = connection.getSession();
        if (session == null) {
            throw new IllegalStateException("Unable to acquire active Creo Session handle.");
        }

        Model currentModel = session.GetCurrentModel();
        if (currentModel == null) {
            throw new IllegalStateException("No active model is open in the Creo workspace. Cannot update placement dimensions.");
        }

        if (CreoConnection.isPartOrDrawing(currentModel)) {
            String typeName = CreoConnection.getModelTypeName(currentModel);
            throw new IllegalStateException("Active model '" + currentModel.GetFileName()
                    + "' is a " + typeName + ". Placement dimensions cannot be updated in non-assemblies.");
        }

        if (!(currentModel instanceof Assembly assembly)) {
            throw new IllegalStateException("Active model '" + currentModel.GetFileName()
                    + "' is not an Assembly. Cannot update placement dimensions.");
        }

        if (rowsToUpdate == null || rowsToUpdate.isEmpty()) {
            return 0;
        }

        Features features = assembly.ListFeaturesByType(Boolean.TRUE, FeatureType.FEATTYPE_COMPONENT);
        if (features == null) {
            throw new IllegalStateException("Assembly has no component features to update.");
        }

        int updatedCount = 0;

        for (AngleDimensionRow row : rowsToUpdate) {
            if (row == null || !row.isModified()) {
                continue;
            }

            boolean dimensionFound = false;

            for (int i = 0; i < features.getarraysize(); i++) {
                ComponentFeat compFeat = (ComponentFeat) features.get(i);
                if (compFeat == null || compFeat.GetId() != row.getFeatureId()) {
                    continue;
                }

                if (isExcludedOrSuppressed(compFeat, assembly)) {
                    LOGGER.warning("Skipping dimension update on excluded/suppressed component ID #" + row.getFeatureId());
                    continue;
                }

                ModelItems subItems = compFeat.ListSubItems(ModelItemType.ITEM_DIMENSION);
                if (subItems == null) {
                    continue;
                }

                for (int j = 0; j < subItems.getarraysize(); j++) {
                    ModelItem genericItem = subItems.get(j);
                    if (genericItem instanceof Dimension jlinkDim) {
                        if (jlinkDim.GetId() == row.getDimensionId()
                                || (row.getDimensionName() != null && row.getDimensionName().equalsIgnoreCase(jlinkDim.GetName()))) {

                            double newAngle = row.getTargetValue();
                            LOGGER.info(String.format(Locale.ROOT,
                                    "Updating Component '%s' (Feat #%d) Dimension '%s' (ID #%d): %.4f -> %.4f",
                                    row.getComponentName(), row.getFeatureId(), row.getDimensionName(), row.getDimensionId(),
                                    row.getCurrentValue(), newAngle));

                            jlinkDim.SetDimValue(newAngle);
                            row.setCurrentValue(newAngle);
                            row.setStatus("Updated");
                            updatedCount++;
                            dimensionFound = true;
                            break;
                        }
                    }
                }

                if (dimensionFound) {
                    break;
                }
            }

            if (!dimensionFound) {
                LOGGER.warning("Could not locate dimension ID #" + row.getDimensionId()
                        + " on Feature #" + row.getFeatureId() + " (" + row.getComponentName() + ")");
                row.setStatus("Not Found");
            }
        }

        if (updatedCount > 0) {
            LOGGER.info("Regenerating assembly '" + assembly.GetFileName() + "' after " + updatedCount + " dimension update(s)...");
            assembly.Regenerate(null);

            // Once updated and regenerated, ensure all angle dimensions in Creo and in the rows are positive
            for (AngleDimensionRow row : rowsToUpdate) {
                if (row == null || !row.isModified()) {
                    continue;
                }

                for (int i = 0; i < features.getarraysize(); i++) {
                    ComponentFeat compFeat = (ComponentFeat) features.get(i);
                    if (compFeat == null || compFeat.GetId() != row.getFeatureId()) {
                        continue;
                    }
                    if (isExcludedOrSuppressed(compFeat, assembly)) {
                        continue;
                    }
                    ModelItems subItems = compFeat.ListSubItems(ModelItemType.ITEM_DIMENSION);
                    if (subItems == null) {
                        continue;
                    }
                    for (int j = 0; j < subItems.getarraysize(); j++) {
                        ModelItem genericItem = subItems.get(j);
                        if (genericItem instanceof Dimension jlinkDim) {
                            if (jlinkDim.GetId() == row.getDimensionId()
                                    || (row.getDimensionName() != null && row.getDimensionName().equalsIgnoreCase(jlinkDim.GetName()))) {
                                try {
                                    double finalVal = jlinkDim.GetDimValue();
                                    if (finalVal < 0) {
                                        jlinkDim.SetDimValue(Math.abs(finalVal));
                                    }
                                } catch (Exception ex) {
                                    LOGGER.log(Level.FINE, "Failed to normalize dimension value to positive in Creo", ex);
                                }
                                break;
                            }
                        }
                    }
                }

                row.normalizeToPositive();
                row.setStatus("Updated");
            }

            Window currentWindow = session.GetCurrentWindow();
            if (currentWindow != null) {
                currentWindow.Activate();
                currentWindow.Repaint();
            }
            LOGGER.info("Regeneration and positive angle normalization complete.");
        }

        return updatedCount;
    }

    /**
     * Determines whether a component feature is excluded (e.g. via simplified representation)
     * or suppressed/inactive in the assembly.
     *
     * @param compFeat component feature to inspect
     * @param assembly parent assembly containing the component (optional, can be null)
     * @return true if the component is excluded or suppressed, false if actively included
     */
    public static boolean isExcludedOrSuppressed(ComponentFeat compFeat, Assembly assembly) {
        if (compFeat == null) {
            return true;
        }

        try {
            FeatureStatus status = compFeat.GetStatus();
            if (status != null) {
                int statusVal = status.getValue();
                if (statusVal != FeatureStatus._FEAT_ACTIVE) {
                    return true;
                }
            }
        } catch (Throwable ex) {
            LOGGER.log(Level.FINE, "Could not determine feature status for component feature " + compFeat, ex);
        }

        if (assembly != null) {
            try {
                if (isExcludedInActiveSimpRep(compFeat, assembly)) {
                    return true;
                }
            } catch (Throwable ex) {
                LOGGER.log(Level.FINE, "Could not check SimpRep rules for component feature " + compFeat, ex);
            }
        }

        return false;
    }

    /**
     * Checks if a component feature is explicitly marked as excluded within the active Simplified Representation.
     *
     * @param compFeat component feature to check
     * @param assembly parent assembly
     * @return true if excluded in the active SimpRep, false otherwise
     */
    public static boolean isExcludedInActiveSimpRep(ComponentFeat compFeat, Assembly assembly) {
        if (compFeat == null || assembly == null) {
            return false;
        }
        final int compFeatId;
        try {
            compFeatId = compFeat.GetId();
        } catch (Throwable t) {
            return false;
        }

        try {
            SimpRep activeRep = assembly.GetActiveSimpRep();
            if (activeRep != null) {
                SimpRepInstructions instructions = activeRep.GetInstructions();
                if (instructions != null) {
                    SimpRepActionType defaultAction = instructions.GetDefaultAction();
                    boolean defaultExcluded = (defaultAction != null && defaultAction.getValue() == SimpRepActionType._SIMPREP_EXCLUDE);

                    SimpRepItems items = instructions.GetItems();
                    if (items != null) {
                        int numItems = items.getarraysize();
                        for (int i = 0; i < numItems; i++) {
                            SimpRepItem item = items.get(i);
                            if (item != null) {
                                SimpRepItemPath itemPath = item.GetItemPath();
                                SimpRepAction action = item.GetAction();
                                if (itemPath != null && action != null) {
                                    int featId = -1;
                                    if (itemPath instanceof SimpRepFeatItemPath featPath) {
                                        featId = featPath.GetFeatId();
                                    } else if (itemPath instanceof SimpRepCompItemPath compPath) {
                                        com.ptc.cipjava.intseq seq = compPath.GetItemPath();
                                        if (seq != null && seq.getarraysize() > 0) {
                                            featId = seq.get(seq.getarraysize() - 1);
                                        }
                                    }

                                    if (featId == compFeatId) {
                                        SimpRepActionType actionType = action.GetType();
                                        if (actionType != null) {
                                            if (actionType.getValue() == SimpRepActionType._SIMPREP_EXCLUDE) {
                                                return true;
                                            } else if (actionType.getValue() == SimpRepActionType._SIMPREP_INCLUDE) {
                                                return false;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (defaultExcluded) {
                        return true;
                    }
                }
            }
        } catch (Throwable ex) {
            LOGGER.log(Level.FINE, "Could not check SimpRep instructions for component ID #" + compFeatId, ex);
        }
        return false;
    }

    /**
     * Checks whether a dimension name or symbol contains keywords suggesting an angular dimension.
     */
    private static boolean isAngleNameHeuristic(String name) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        String upper = name.toUpperCase(Locale.ROOT);
        return upper.contains("ANG") || upper.contains("DEG") || upper.contains("ROT") || upper.contains("THETA");
    }
}
