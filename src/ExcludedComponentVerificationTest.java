import com.ptc.pfc.pfcAssembly.Assembly;
import com.ptc.pfc.pfcComponentFeat.ComponentFeat;
import com.ptc.pfc.pfcFeature.FeatureStatus;
import com.ptc.pfc.pfcSimpRep.*;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Verification test suite ensuring excluded and suppressed components in Creo assemblies
 * (including Simplified Representation excluded components) are strictly identified and omitted.
 */
void main() {

    testActiveComponentIsNotExcluded();
    testSimpRepSuppressedComponentIsExcluded();
    testStandardSuppressedComponentIsExcluded();
    testInactiveAndFamilyTableSuppressedComponents();
    testSimpRepExplicitExcludeRule();
    testSimpRepDefaultExcludeAction();

}

private static void testActiveComponentIsNotExcluded() {
    ComponentFeat activeComp = createMockComponentFeat(101, "LINK_1", FeatureStatus.FEAT_ACTIVE);
    boolean excluded = CreoDimensionService.isExcludedOrSuppressed(activeComp, null);
    assert !excluded : "Active component (FEAT_ACTIVE) must NOT be excluded";
}

private static void testSimpRepSuppressedComponentIsExcluded() {
    ComponentFeat simpRepComp = createMockComponentFeat(102, "LINK_2_EXCLUDED", FeatureStatus.FEAT_SIMP_REP_SUPPRESSED);
    boolean excluded = CreoDimensionService.isExcludedOrSuppressed(simpRepComp, null);
    assert excluded : "Component with FEAT_SIMP_REP_SUPPRESSED status must be excluded";
}

private static void testStandardSuppressedComponentIsExcluded() {
    ComponentFeat suppressedComp = createMockComponentFeat(103, "LINK_3_SUPPRESSED", FeatureStatus.FEAT_SUPPRESSED);
    boolean excluded = CreoDimensionService.isExcludedOrSuppressed(suppressedComp, null);
    assert excluded : "Component with FEAT_SUPPRESSED status must be excluded";
}

private static void testInactiveAndFamilyTableSuppressedComponents() {
    ComponentFeat inactiveComp = createMockComponentFeat(104, "LINK_4_INACTIVE", FeatureStatus.FEAT_INACTIVE);
    assert CreoDimensionService.isExcludedOrSuppressed(inactiveComp, null) : "FEAT_INACTIVE must be excluded";

    ComponentFeat famComp = createMockComponentFeat(105, "LINK_5_FAM", FeatureStatus.FEAT_FAMILY_TABLE_SUPPRESSED);
    assert CreoDimensionService.isExcludedOrSuppressed(famComp, null) : "FEAT_FAMILY_TABLE_SUPPRESSED must be excluded";

    ComponentFeat progComp = createMockComponentFeat(106, "LINK_6_PROG", FeatureStatus.FEAT_PROGRAM_SUPPRESSED);
    assert CreoDimensionService.isExcludedOrSuppressed(progComp, null) : "FEAT_PROGRAM_SUPPRESSED must be excluded";
}

private static void testSimpRepExplicitExcludeRule() {
    ComponentFeat comp = createMockComponentFeat(201, "LINK_EXPLICIT_EXCLUDE", FeatureStatus.FEAT_ACTIVE);

    SimpRepFeatItemPath itemPath = (SimpRepFeatItemPath) Proxy.newProxyInstance(
            SimpRepFeatItemPath.class.getClassLoader(),
            new Class<?>[]{SimpRepFeatItemPath.class},
            (proxy, method, args) -> {
                if ("GetFeatId".equals(method.getName())) {
                    return 201;
                }
                return defaultProxyObjectMethod(proxy, method, args);
            }
    );

    SimpRepAction excludeAction = (SimpRepAction) Proxy.newProxyInstance(
            SimpRepAction.class.getClassLoader(),
            new Class<?>[]{SimpRepAction.class},
            (proxy, method, methodArgs) -> {
                if ("GetType".equals(method.getName())) {
                    return SimpRepActionType.SIMPREP_EXCLUDE;
                }
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    SimpRepItem simpRepItem = (SimpRepItem) Proxy.newProxyInstance(
            SimpRepItem.class.getClassLoader(),
            new Class<?>[]{SimpRepItem.class},
            (proxy, method, methodArgs) -> {
                if ("GetItemPath".equals(method.getName())) return itemPath;
                if ("GetAction".equals(method.getName())) return excludeAction;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    SimpRepItems items = new SimpRepItems(0) {
        @Override
        public int getarraysize() {
            return 1;
        }

        @Override
        public SimpRepItem get(int i) {
            return simpRepItem;
        }
    };

    SimpRepInstructions instructions = (SimpRepInstructions) Proxy.newProxyInstance(
            SimpRepInstructions.class.getClassLoader(),
            new Class<?>[]{SimpRepInstructions.class},
            (proxy, method, methodArgs) -> {
                if ("GetDefaultAction".equals(method.getName())) return SimpRepActionType.SIMPREP_INCLUDE;
                if ("GetItems".equals(method.getName())) return items;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    SimpRep activeRep = (SimpRep) Proxy.newProxyInstance(
            SimpRep.class.getClassLoader(),
            new Class<?>[]{SimpRep.class},
            (proxy, method, methodArgs) -> {
                if ("GetInstructions".equals(method.getName())) return instructions;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    Assembly assembly = (Assembly) Proxy.newProxyInstance(
            Assembly.class.getClassLoader(),
            new Class<?>[]{Assembly.class},
            (proxy, method, methodArgs) -> {
                if ("GetActiveSimpRep".equals(method.getName())) return activeRep;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    boolean excluded = CreoDimensionService.isExcludedOrSuppressed(comp, assembly);
    assert excluded : "Component with explicit SIMPREP_EXCLUDE rule in active SimpRep must be excluded";
}

private static void testSimpRepDefaultExcludeAction() {
    ComponentFeat comp = createMockComponentFeat(301, "LINK_DEF_EXCLUDE", FeatureStatus.FEAT_ACTIVE);

    SimpRepInstructions instructions = (SimpRepInstructions) Proxy.newProxyInstance(
            SimpRepInstructions.class.getClassLoader(),
            new Class<?>[]{SimpRepInstructions.class},
            (proxy, method, methodArgs) -> {
                if ("GetDefaultAction".equals(method.getName())) return SimpRepActionType.SIMPREP_EXCLUDE;
                if ("GetItems".equals(method.getName())) return null;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    SimpRep activeRep = (SimpRep) Proxy.newProxyInstance(
            SimpRep.class.getClassLoader(),
            new Class<?>[]{SimpRep.class},
            (proxy, method, methodArgs) -> {
                if ("GetInstructions".equals(method.getName())) return instructions;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    Assembly assembly = (Assembly) Proxy.newProxyInstance(
            Assembly.class.getClassLoader(),
            new Class<?>[]{Assembly.class},
            (proxy, method, methodArgs) -> {
                if ("GetActiveSimpRep".equals(method.getName())) return activeRep;
                return defaultProxyObjectMethod(proxy, method, methodArgs);
            }
    );

    boolean excluded = CreoDimensionService.isExcludedOrSuppressed(comp, assembly);
    assert excluded : "Component under default SIMPREP_EXCLUDE SimpRep action must be excluded";
}

private static ComponentFeat createMockComponentFeat(int featId, String name, FeatureStatus status) {
    return (ComponentFeat) Proxy.newProxyInstance(
            ComponentFeat.class.getClassLoader(),
            new Class<?>[]{ComponentFeat.class},
            (proxy, method, args) -> {
                String methodName = method.getName();
                return switch (methodName) {
                    case "GetId" -> featId;
                    case "GetName" -> name;
                    case "GetStatus" -> status;
                    default -> defaultProxyObjectMethod(proxy, method, args);
                };
            }
    );
}

private static Object defaultProxyObjectMethod(Object proxy, Method method, Object[] args) {
    String methodName = method.getName();
    return switch (methodName) {
        case "equals" -> proxy == (args != null && args.length > 0 ? args[0] : null);
        case "hashCode" -> System.identityHashCode(proxy);
        case "toString" -> proxy.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(proxy));
        default -> null;
    };
}
