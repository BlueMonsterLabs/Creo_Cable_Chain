import com.ptc.pfc.pfcModel.Model;
import com.ptc.pfc.pfcModel.ModelType;

import java.lang.reflect.Proxy;

/**
 * Verification test suite for model type detection and classification heuristics in CreoConnection.
 */
void main() {
    System.out.println("Running ModelClassificationTest...");

    // 1. Test Proxy Model for Part (.prt)
    Model partModel = createMockModel("link_bracket.prt.3", ModelType.MDL_PART);
    assert CreoConnection.isPartOrDrawing(partModel) : "Expected link_bracket.prt.3 to be classified as part/drawing";
    assert !CreoConnection.isAssembly(partModel) : "Part model must not be classified as assembly";
    assert "Part (.prt)".equals(CreoConnection.getModelTypeName(partModel)) : "Model type name should be Part (.prt)";

    // 2. Test Proxy Model for Drawing (.drw)
    Model drawingModel = createMockModel("cable_assembly_drawing.drw.1", ModelType.MDL_DRAWING);
    assert CreoConnection.isPartOrDrawing(drawingModel) : "Expected cable_assembly_drawing.drw.1 to be classified as part/drawing";
    assert !CreoConnection.isAssembly(drawingModel) : "Drawing model must not be classified as assembly";
    assert "Drawing (.drw)".equals(CreoConnection.getModelTypeName(drawingModel)) : "Model type name should be Drawing (.drw)";

    // 3. Test Proxy Model for Assembly (.asm)
    Model assemblyModel = createMockModel("chain_mechanism.asm.5", ModelType.MDL_ASSEMBLY);
    assert !CreoConnection.isPartOrDrawing(assemblyModel) : "Assembly model must not be classified as part/drawing";
    assert CreoConnection.isAssembly(assemblyModel) : "Expected chain_mechanism.asm.5 to be classified as assembly";
    assert "Assembly (.asm)".equals(CreoConnection.getModelTypeName(assemblyModel)) : "Model type name should be Assembly (.asm)";

    // 4. Test Filename-only heuristics (null ModelType fallback)
    Model prtFallback = createMockModel("bracket.prt", null);
    assert CreoConnection.isPartOrDrawing(prtFallback) : "Fallback check should detect .prt";
    assert !CreoConnection.isAssembly(prtFallback) : "Fallback check should not detect .prt as assembly";

    Model drwFallback = createMockModel("chain_schematic.drw", null);
    assert CreoConnection.isPartOrDrawing(drwFallback) : "Fallback check should detect .drw";
    assert !CreoConnection.isAssembly(drwFallback) : "Fallback check should not detect .drw as assembly";

    Model asmFallback = createMockModel("robot_arm.asm", null);
    assert !CreoConnection.isPartOrDrawing(asmFallback) : "Fallback check should not detect .asm as part/drawing";
    assert CreoConnection.isAssembly(asmFallback) : "Fallback check should detect .asm as assembly";

    // 5. Test Null safety
    //noinspection ConstantValue
    assert !CreoConnection.isPartOrDrawing(null) : "Null model should return false";
    //noinspection ConstantValue
    assert !CreoConnection.isAssembly(null) : "Null model should return false";
    assert "Unknown/None".equals(CreoConnection.getModelTypeName(null)) : "Null model should report Unknown/None";

    System.out.println("ALL MODEL CLASSIFICATION TESTS PASSED SUCCESSFULLY!");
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
