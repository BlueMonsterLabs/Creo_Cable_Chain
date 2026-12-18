import com.ptc.cipjava.jxthrowable;
import com.ptc.pfc.pfcAssembly.Assembly;
import com.ptc.pfc.pfcAsyncConnection.AsyncConnection;
import com.ptc.pfc.pfcAsyncConnection.pfcAsyncConnection;
import com.ptc.pfc.pfcModel.Model;
import com.ptc.pfc.pfcModel.ModelType;
import com.ptc.pfc.pfcSession.Session;
import com.ptc.pfc.pfcWindow.Window;

import java.util.Locale;
import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Manages asynchronous IPC connection bridge to an active PTC Creo Parametric session.
 * <p>
 * Derived from CreoUpdate connection architecture to provide reliable connectivity,
 * event processing, session management, and state verification.
 * </p>
 */
public class CreoConnection {

    private static final Logger LOGGER = Logger.getLogger(CreoConnection.class.getName());

    static {
        LOGGER.setUseParentHandlers(false);
        LOGGER.setLevel(Level.ALL);
        for (java.util.logging.Handler handler : LOGGER.getHandlers()) {
            LOGGER.removeHandler(handler);
        }
        ConsoleHandler consoleHandler = new ConsoleHandler();
        consoleHandler.setLevel(Level.ALL);
        consoleHandler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                String formatted = java.text.MessageFormat.format(
                        record.getMessage(),
                        record.getParameters() == null ? new Object[0] : record.getParameters()
                );
                return formatted + System.lineSeparator();
            }
        });
        LOGGER.addHandler(consoleHandler);
    }

    /**
     * Active asynchronous Creo connection instance.
     */
    private AsyncConnection connection = null;

    /**
     * Default timeout value in seconds for connection attempt.
     */
    private static final int DEFAULT_TIMEOUT_SECONDS = 99;

    /**
     * Connects to the active Creo session and initializes the async bridge.
     *
     * @return true if the connection attempt fails, false when the session is successfully connected
     */
    @SuppressWarnings("restricted")
    public boolean ensureConnection() {
        if (isConnected()) {
            LOGGER.info("[INIT] Existing active Creo connection detected.");
            return false;
        }

        LOGGER.info("[INIT] No active session found. Connecting to Creo now...");
        try {
            System.loadLibrary("pfcasyncmt");

            LOGGER.info("[INIT] Initializing network loopback bridge...");
            LOGGER.info("[INIT] Connecting with AsyncConnection_Connect(null, null, null, " + DEFAULT_TIMEOUT_SECONDS + ")...");

            connection = pfcAsyncConnection.AsyncConnection_Connect(null, null, null, DEFAULT_TIMEOUT_SECONDS);

            if (connection == null) {
                throw new IllegalStateException("IPC Channel built as null.");
            }

            connection.EventProcess();
            LOGGER.info("[INIT] Successfully connected to Creo session.");
            return false;
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Creo connection bridge failed.", ex);
            connection = null;
            return true;
        }
    }

    /**
     * Connects to an active Creo session and returns the Session handle.
     *
     * @return the active Creo {@link Session}, or null if connection failed
     */
    @SuppressWarnings("unused")
    public Session connect() {
        if (ensureConnection()) {
            return null;
        }
        return getSession();
    }

    /**
     * Retrieves the current Creo Session from the active connection.
     *
     * @return the active Creo {@link Session}, or null if not connected
     */
    public Session getSession() {
        if (connection == null) {
            LOGGER.warning("Cannot retrieve Session: connection is not established.");
            return null;
        }
        try {
            Session session = connection.GetSession();
            if (session == null) {
                LOGGER.warning("Creo session handle returned null from active connection.");
            }
            return session;
        } catch (jxthrowable ex) {
            LOGGER.log(Level.SEVERE, "Failed to retrieve session from Creo connection.", ex);
            return null;
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Unexpected error retrieving Creo session.", ex);
            return null;
        }
    }

    /**
     * Retrieves the currently active model in Creo.
     *
     * @return the active {@link Model}, or null if none is open or connected
     */
    public Model getCurrentModel() {
        Session session = getSession();
        if (session == null) {
            return null;
        }
        try {
            return session.GetCurrentModel();
        } catch (jxthrowable ex) {
            LOGGER.log(Level.WARNING, "Failed to retrieve active model from Creo session.", ex);
            return null;
        }
    }

    /**
     * Retrieves the current graphics window in Creo.
     *
     * @return the active {@link Window}, or null if none is open or connected
     */
    @SuppressWarnings("unused")
    public Window getCurrentWindow() {
        Session session = getSession();
        if (session == null) {
            return null;
        }
        try {
            return session.GetCurrentWindow();
        } catch (jxthrowable ex) {
            LOGGER.log(Level.WARNING, "Failed to retrieve active window from Creo session.", ex);
            return null;
        }
    }

    /**
     * Checks if there is an active connection to Creo.
     *
     * @return true if connected, false otherwise
     */
    public boolean isConnected() {
        if (connection == null) {
            return false;
        }
        try {
            return connection.GetSession() != null;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Disconnects from the Creo session and releases resources.
     */
    public void disconnect() {
        if (connection != null) {
            try {
                LOGGER.info("Disconnecting from Creo session...");
                connection.Disconnect(10);
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Exception occurred while disconnecting from Creo.", ex);
            } finally {
                connection = null;
                LOGGER.info("Creo connection terminated.");
            }
        }
    }

    /**
     * Returns the underlying {@link AsyncConnection} object.
     *
     * @return the AsyncConnection instance, or null if not connected
     */
    @SuppressWarnings("unused")
    public AsyncConnection getConnection() {
        return connection;
    }

    /**
     * Determines whether the given Creo model is a Part (.prt) or Drawing (.drw).
     *
     * @param model Creo model to evaluate
     * @return true if the model is a Part or Drawing, false otherwise
     */
    public static boolean isPartOrDrawing(Model model) {
        if (model == null) {
            return false;
        }
        try {
            ModelType type = model.GetType();
            if (type != null) {
                int val = type.getValue();
                if (val == ModelType._MDL_PART || val == ModelType._MDL_DRAWING
                        || val == ModelType._MDL_CE_SOLID || val == ModelType._MDL_CE_DRAWING
                        || val == ModelType._MDL_DWG_FORMAT) {
                    return true;
                }
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "Could not determine model type via GetType()", ex);
        }

        try {
            String fileName = model.GetFileName();
            if (fileName != null) {
                String lower = fileName.toLowerCase(Locale.ROOT);
                if (lower.matches(".*\\.(prt|drw|frm|sec)(\\.\\d+)?$")
                        || lower.endsWith(".prt") || lower.endsWith(".drw")
                        || lower.contains(".prt.") || lower.contains(".drw.")) {
                    return true;
                }
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "Could not determine model type via GetFileName()", ex);
        }

        return false;
    }

    /**
     * Determines whether the given Creo model is an Assembly (.asm).
     *
     * @param model Creo model to evaluate
     * @return true if the model is an Assembly, false otherwise
     */
    public static boolean isAssembly(Model model) {
        if (model == null) {
            return false;
        }
        if (model instanceof Assembly) {
            return true;
        }
        try {
            ModelType type = model.GetType();
            if (type != null && type.getValue() == ModelType._MDL_ASSEMBLY) {
                return true;
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "Could not determine assembly type via GetType()", ex);
        }

        try {
            String fileName = model.GetFileName();
            if (fileName != null) {
                String lower = fileName.toLowerCase(Locale.ROOT);
                if (lower.matches(".*\\.asm(\\.\\d+)?$") || lower.endsWith(".asm") || lower.contains(".asm.")) {
                    return true;
                }
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "Could not determine assembly type via GetFileName()", ex);
        }

        return false;
    }

    /**
     * Returns a human-readable description of the model type.
     *
     * @param model Creo model
     * @return descriptive name such as "Part (.prt)", "Drawing (.drw)", "Assembly (.asm)", or "Model"
     */
    public static String getModelTypeName(Model model) {
        if (model == null) {
            return "Unknown/None";
        }
        try {
            ModelType type = model.GetType();
            if (type != null) {
                int val = type.getValue();
                if (val == ModelType._MDL_PART || val == ModelType._MDL_CE_SOLID) {
                    return "Part (.prt)";
                } else if (val == ModelType._MDL_DRAWING || val == ModelType._MDL_CE_DRAWING) {
                    return "Drawing (.drw)";
                } else if (val == ModelType._MDL_ASSEMBLY) {
                    return "Assembly (.asm)";
                } else if (val == ModelType._MDL_DWG_FORMAT) {
                    return "Drawing Format (.frm)";
                } else if (val == ModelType._MDL_2D_SECTION) {
                    return "2D Section (.sec)";
                }
            }
        } catch (Exception ignored) {
        }

        try {
            String fileName = model.GetFileName();
            if (fileName != null) {
                String lower = fileName.toLowerCase(Locale.ROOT);
                if (lower.contains(".prt")) {
                    return "Part (.prt)";
                } else if (lower.contains(".drw")) {
                    return "Drawing (.drw)";
                } else if (lower.contains(".asm")) {
                    return "Assembly (.asm)";
                }
            }
        } catch (Exception ignored) {
        }

        return "Model";
    }
}
