import com.ptc.pfc.pfcModel.Model;
import com.ptc.pfc.pfcModel.ModelType;

import java.lang.reflect.Proxy;
import java.util.Collections;

/**
 * Verification test suite for Reconnection and Assembly validation logic.
 */
void main() {
    System.out.println("Running ReconnectVerificationTest...");

    // 1. Verify assembly identification
    Model asmModel = createMockModel("articulated_chain.asm.1", ModelType.MDL_ASSEMBLY);
    assert CreoConnection.isAssembly(asmModel) : "asmModel must be recognized as assembly";
    assert !CreoConnection.isPartOrDrawing(asmModel) : "asmModel must not be recognized as part/drawing";

    // 2. Verify non-assembly (part and drawing) identification
    Model prtModel = createMockModel("link_bracket.prt.1", ModelType.MDL_PART);
    assert !CreoConnection.isAssembly(prtModel) : "prtModel must not be recognized as assembly";
    assert CreoConnection.isPartOrDrawing(prtModel) : "prtModel must be recognized as part/drawing";

    Model drwModel = createMockModel("chain_drawing.drw.1", ModelType.MDL_DRAWING);
    assert !CreoConnection.isAssembly(drwModel) : "drwModel must not be recognized as assembly";
    assert CreoConnection.isPartOrDrawing(drwModel) : "drwModel must be recognized as part/drawing";

    // 3. Verify AngleTableModel clear() behavior
    AngleTableModel tableModel = new AngleTableModel();
    AngleDimensionRow row = new AngleDimensionRow(1, 10, "LINK_1", "link.prt", 100, "d5", "d5", 45.0, true);
    tableModel.setRows(Collections.singletonList(row));
    assert tableModel.getRowCount() == 1 : "Table should contain 1 row before clear";

    tableModel.clear();
    assert tableModel.getRowCount() == 0 : "Table should contain 0 rows after clear()";

    // 4. Verify scanCreoAssembly() clears the table upon initiation
    CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());
    ui.getTableModel().setRows(Collections.singletonList(row));
    assert ui.getTableModel().getRowCount() == 1 : "UI table should contain 1 row prior to scan";

    ui.scanCreoAssembly();
    assert ui.getTableModel().getRowCount() == 0 : "scanCreoAssembly() must clear table immediately upon invocation";
    ui.dispose();

    System.out.println("ALL RECONNECT & ASSEMBLY VERIFICATION TESTS PASSED SUCCESSFULLY!");
}

private static Model createMockModel(String fileName, ModelType type) {
    return (Model) Proxy.newProxyInstance(
            Model.class.getClassLoader(),
            new Class<?>[]{Model.class},
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "GetFileName", "GetFullName", "GetInstanceName" -> {
                        return fileName;
                    }
                    case "GetType" -> {
                        return type;
                    }
                    case "toString" -> {
                        return "MockModel[" + fileName + "]";
                    }
                    case "equals" -> {
                        return proxy == args[0];
                    }
                    case "hashCode" -> {
                        return System.identityHashCode(proxy);
                    }
                    default -> {
                        return null;
                    }
                }
            }
    );
}
