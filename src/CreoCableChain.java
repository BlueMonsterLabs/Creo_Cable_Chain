import com.ptc.pfc.pfcModel.Model;
import com.ptc.pfc.pfcSession.Session;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Main application controller and entry point for CreoCableChain automation.
 * <p>
 * Connects to an active PTC Creo Parametric session and presents a Swing JTable interface
 * to scan, view, edit, and apply angular placement dimensions across assembled chain components.
 * </p>
 */
public class CreoCableChain {

    private static final Logger LOGGER = Logger.getLogger(CreoCableChain.class.getName());

    private final CreoConnection creoConnection;

    /**
     * Initializes a new instance of the CreoCableChain controller.
     */
    public CreoCableChain() {
        this.creoConnection = new CreoConnection();
    }

    /**
     * Connects to the active Creo session.
     *
     * @return true if connection succeeded, false otherwise
     */
    public boolean connectToCreo() {
        boolean failed = creoConnection.ensureConnection();
        if (failed) {
            LOGGER.severe("Failed to establish connection with active Creo session.");
            return false;
        }

        Session session = creoConnection.getSession();
        if (session != null) {
            try {
                Model currentModel = creoConnection.getCurrentModel();
                if (currentModel != null) {
                    LOGGER.info("Connected to Creo. Active model: " + currentModel.GetFileName());
                    if (CreoConnection.isPartOrDrawing(currentModel)) {
                        String typeName = CreoConnection.getModelTypeName(currentModel);
                        LOGGER.warning("Active model is a " + typeName + ". CreoCableChain operates on assemblies.");
                    }
                } else {
                    LOGGER.info("Connected to Creo. No active model currently open.");
                }
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Connected to Creo session, but failed querying model status.", ex);
            }
            return true;
        }
        return false;
    }

    /**
     * Checks if the active model in Creo is an Assembly (.asm).
     *
     * @return true if an assembly is currently active, false otherwise
     */
    public boolean isActiveModelAssembly() {
        if (!creoConnection.isConnected()) {
            return false;
        }
        try {
            Model model = creoConnection.getCurrentModel();
            return CreoConnection.isAssembly(model) && !CreoConnection.isPartOrDrawing(model);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Error checking active model type", ex);
            return false;
        }
    }

    /**
     * Attempts to connect to Creo and verify that the active model is an Assembly (.asm).
     *
     * @return true if successfully connected and the active model is an assembly, false otherwise
     */
    @SuppressWarnings("unused")
    public boolean connectAndVerifyAssembly() {
        if (!connectToCreo()) {
            return false;
        }
        return isActiveModelAssembly();
    }

    /**
     * Gracefully disconnects from Creo and terminates the application process.
     */
    @SuppressWarnings("unused")
    public void exitGracefully() {
        LOGGER.info("Gracefully releasing Creo connection and shutting down CreoCableChain...");
        disconnect();
    }

    /**
     * Gets the connection manager instance.
     *
     * @return the {@link CreoConnection} instance
     */
    @SuppressWarnings("unused")
    public CreoConnection getCreoConnection() {
        return creoConnection;
    }

    /**
     * Disconnects from the Creo session.
     */
    public void disconnect() {
        creoConnection.disconnect();
    }

    /**
     * Application entry point.
     * Launches the Swing GUI and triggers initial scan if a live Creo session is detected.
     *
     * @param args command-line arguments
     */
    @SuppressWarnings("unused")
    static void main(String[] args) {
        LOGGER.info("Starting CreoCableChain application...");

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            CreoConnection connection = new CreoConnection();
            CreoCableChainUI ui = new CreoCableChainUI(connection);
            ui.setVisible(true);

            // Automatically attempt connection and scan on startup
            ui.scanCreoAssembly();
        });
    }
}
