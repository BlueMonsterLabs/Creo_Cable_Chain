import javax.swing.*;
import java.awt.*;

/**
 * Verification test suite for UI Layout and Button Contrast / Readability.
 */
void main() {
    System.out.println("Running UILayoutVerificationTest...");

    // Ensure headless test capability or Swing component creation
    CreoCableChainUI ui = new CreoCableChainUI(new CreoConnection());

    // Validate window dimensions
    Dimension minSize = ui.getMinimumSize();
    assert minSize.width >= 900 : "Minimum width should accommodate all components comfortably";
    assert minSize.height >= 550 : "Minimum height should accommodate multi-tier layout";

    // Validate container layout
    Container contentPane = ui.getContentPane();
    assert contentPane instanceof JPanel : "Content pane should be a JPanel";
    JPanel mainPanel = (JPanel) contentPane;
    assert mainPanel.getLayout() instanceof BorderLayout : "Main panel layout must be BorderLayout";

    // Check contrast and readability of custom buttons
    CreoCableChainUI.CustomButton darkBtn = new CreoCableChainUI.CustomButton("Dark", new Color(30, 41, 59), Color.WHITE, null, 6, 14);
    assert darkBtn.getForeground().equals(Color.WHITE) : "Dark button must have white text for high contrast";

    CreoCableChainUI.CustomButton lightBtn = new CreoCableChainUI.CustomButton("Light", Color.WHITE, new Color(15, 23, 42), new Color(203, 213, 225), 6, 14);
    assert !lightBtn.getForeground().equals(Color.WHITE) : "Light button must not have white text";
    assert lightBtn.getForeground().equals(new Color(15, 23, 42)) : "Light button must have high-contrast dark text";

    ui.dispose();

    System.out.println("ALL UI LAYOUT & CONTRAST VERIFICATION TESTS PASSED SUCCESSFULLY!");
}
