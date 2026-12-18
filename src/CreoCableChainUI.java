import com.ptc.pfc.pfcModel.Model;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableColumn;
import java.io.Serial;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Main Swing User Interface for discovering, editing, and updating Creo component placement angles in a JTable.
 * <p>
 * Provides interactive table editing, batch sequence tools (for articulating cable chains and multi-joint assemblies),
 * live Creo connection management, and asynchronous regeneration.
 * </p>
 */
public class CreoCableChainUI extends JFrame {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER = Logger.getLogger(CreoCableChainUI.class.getName());
    private static final DecimalFormat ANGLE_FORMAT = new DecimalFormat("0.00'°'");

    private final transient CreoConnection creoConnection;
    private final transient CreoDimensionService dimensionService;
    private final AngleTableModel tableModel;

    // UI Components
    private JTable angleTable;
    private CustomButton btnReconnect;
    private CustomButton btnConnectScan;
    private CustomButton btnUpdateCreo;
    private CustomButton btnCopyAngles;
    private CustomButton btnResetCurrent;
    private CustomButton btnResetOriginal;
    private CustomButton btnApplyAll;
    private CustomButton btnApplyGradient;
    private CustomButton btnStraighten;
    private JCheckBox chkAngleOnly;
    private JSpinner spinConstantAngle;
    private JSpinner spinStartAngle;
    private JSpinner spinStepAngle;
    private JLabel lblStatus;
    private JLabel lblConnectionIndicator;
    private JLabel lblModelInfo;
    private JProgressBar progressBar;

    /**
     * Constructs the main application frame and initializes UI components.
     *
     * @param connection active or initial {@link CreoConnection}
     */
    public CreoCableChainUI(CreoConnection connection) {
        super("Creo Cable Chain - Placement Angle Controller");
        this.creoConnection = connection != null ? connection : new CreoConnection();
        this.dimensionService = new CreoDimensionService();
        this.tableModel = new AngleTableModel();

        initUI();
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(920, 600));
        setPreferredSize(new Dimension(1060, 680));

        JPanel mainPanel = new JPanel(new BorderLayout(0, 10));
        mainPanel.setBorder(new EmptyBorder(12, 14, 12, 14));
        mainPanel.setBackground(new Color(245, 246, 248));

        // 1. Top Header & Connection Bar
        mainPanel.add(buildHeaderPanel(), BorderLayout.NORTH);

        // 2. Central Table Panel
        mainPanel.add(buildTablePanel(), BorderLayout.CENTER);

        // 3. Bottom Controls & Action Bar
        mainPanel.add(buildBottomPanel(), BorderLayout.SOUTH);

        setContentPane(mainPanel);
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildHeaderPanel() {
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setOpaque(false);

        // Row 1: Title / Subtitle on Left, Connection Indicator and Model Info on Right
        JPanel topRow = new JPanel(new BorderLayout(12, 0));
        topRow.setOpaque(false);

        JPanel titlePanel = new JPanel();
        titlePanel.setLayout(new BoxLayout(titlePanel, BoxLayout.Y_AXIS));
        titlePanel.setOpaque(false);

        JLabel lblTitle = new JLabel("Cable Chain Angle Placement Controller");
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lblTitle.setForeground(new Color(15, 23, 42));

        JLabel lblSubtitle = new JLabel("Scan assembly placement angle dimensions, edit values in the table, and update Creo instantly.");
        lblSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSubtitle.setForeground(new Color(71, 85, 105));

        titlePanel.add(lblTitle);
        titlePanel.add(Box.createRigidArea(new Dimension(0, 2)));
        titlePanel.add(lblSubtitle);

        // Status badge panel
        JPanel statusBadgePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        statusBadgePanel.setOpaque(false);

        lblConnectionIndicator = new JLabel("● Disconnected");
        lblConnectionIndicator.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblConnectionIndicator.setForeground(new Color(185, 28, 28));

        lblModelInfo = new JLabel("");
        lblModelInfo.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblModelInfo.setForeground(new Color(30, 41, 59));

        statusBadgePanel.add(lblConnectionIndicator);
        statusBadgePanel.add(lblModelInfo);

        topRow.add(titlePanel, BorderLayout.WEST);
        topRow.add(statusBadgePanel, BorderLayout.EAST);

        // Row 2: Action Toolbar (Filter Checkbox on Left, Reconnect and Scan Buttons on Right)
        JPanel toolbarRow = new JPanel(new BorderLayout(10, 0));
        toolbarRow.setOpaque(false);
        toolbarRow.setBorder(new EmptyBorder(6, 0, 0, 0));

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        filterPanel.setOpaque(false);

        chkAngleOnly = new JCheckBox("Angle Dimensions Only", true);
        chkAngleOnly.setOpaque(false);
        chkAngleOnly.setFont(new Font("Segoe UI", Font.BOLD, 12));
        chkAngleOnly.setForeground(new Color(30, 41, 59));
        chkAngleOnly.setToolTipText("Filter component placement dimensions to display only angular dimensions.");
        filterPanel.add(chkAngleOnly);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonPanel.setOpaque(false);

        btnReconnect = new CustomButton(
                "Reconnect",
                new Color(30, 41, 59),
                Color.WHITE,
                new Color(15, 23, 42),
                6, 14
        );
        btnReconnect.setToolTipText("Re-establish connection to Creo and verify that the active document is an Assembly (.asm)");
        btnReconnect.addActionListener(ignoredEvent -> reconnect());

        btnConnectScan = new CustomButton(
                "Scan Active Assembly",
                new Color(14, 116, 144),
                Color.WHITE,
                new Color(8, 145, 178),
                6, 16
        );
        btnConnectScan.setToolTipText("Scan placement dimensions in the active Creo assembly");
        btnConnectScan.addActionListener(ignoredEvent -> scanCreoAssembly());

        buttonPanel.add(btnReconnect);
        buttonPanel.add(btnConnectScan);

        toolbarRow.add(filterPanel, BorderLayout.WEST);
        toolbarRow.add(buttonPanel, BorderLayout.EAST);

        headerPanel.add(topRow);
        headerPanel.add(toolbarRow);

        return headerPanel;
    }

    private JPanel buildTablePanel() {
        JPanel tableContainer = new JPanel(new BorderLayout(0, 8));
        tableContainer.setOpaque(false);

        angleTable = new JTable(tableModel) {
            @Override
            public boolean isCellSelected(int row, int column) {
                if (column != AngleTableModel.COL_TARGET_ANGLE) {
                    return false;
                }
                return super.isCellSelected(row, column);
            }

            @Override
            public void changeSelection(int rowIndex, int columnIndex, boolean toggle, boolean extend) {
                if (rowIndex >= 0 && rowIndex < getRowCount()) {
                    super.changeSelection(rowIndex, AngleTableModel.COL_TARGET_ANGLE, toggle, extend);
                } else {
                    super.changeSelection(rowIndex, columnIndex, toggle, extend);
                }
            }
        };
        angleTable.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        angleTable.setRowHeight(26);
        angleTable.setGridColor(new Color(226, 232, 240));
        angleTable.setSelectionBackground(new Color(219, 234, 254));
        angleTable.setSelectionForeground(new Color(15, 23, 42));
        angleTable.setCellSelectionEnabled(true);
        angleTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        angleTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        angleTable.getTableHeader().setBackground(new Color(241, 245, 249));
        angleTable.getTableHeader().setForeground(new Color(51, 65, 85));
        angleTable.getTableHeader().setReorderingAllowed(false);
        angleTable.setSurrendersFocusOnKeystroke(true);
        angleTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

        configureTableKeyNavigation();
        configureTableContextMenu();
        configureTableColumns();

        JScrollPane scrollPane = new JScrollPane(angleTable);
        scrollPane.setBorder(new LineBorder(new Color(203, 213, 225), 1, true));
        scrollPane.getViewport().setBackground(Color.WHITE);

        // Batch / Sequence editing toolbar
        JPanel batchPanel = buildBatchToolsPanel();

        tableContainer.add(batchPanel, BorderLayout.NORTH);
        tableContainer.add(scrollPane, BorderLayout.CENTER);

        return tableContainer;
    }

    private void configureTableKeyNavigation() {
        KeyStroke tabKey = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0);
        KeyStroke shiftTabKey = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.SHIFT_DOWN_MASK);

        Action nextCellAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ignoredEvent) {
                advanceToNextEditableCell(true);
            }
        };

        Action prevCellAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ignoredEvent) {
                advanceToNextEditableCell(false);
            }
        };

        angleTable.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(tabKey, "selectNextRowTargetCell");
        angleTable.getActionMap().put("selectNextRowTargetCell", nextCellAction);

        angleTable.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(shiftTabKey, "selectPrevRowTargetCell");
        angleTable.getActionMap().put("selectPrevRowTargetCell", prevCellAction);
    }

    private void configureTableContextMenu() {
        JPopupMenu popupMenu = new JPopupMenu();
        JMenuItem flipMenuItem = new JMenuItem("FLIP");
        flipMenuItem.setFont(new Font("Segoe UI", Font.BOLD, 12));
        flipMenuItem.addActionListener(ignoredEvent -> flipSelectedRowAngles());
        popupMenu.add(flipMenuItem);

        MouseAdapter contextMenuMouseListener = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                handleContextMenuEvent(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                handleContextMenuEvent(e);
            }

            private void handleContextMenuEvent(MouseEvent e) {
                if (e.isPopupTrigger() || SwingUtilities.isRightMouseButton(e)) {
                    int row = angleTable.rowAtPoint(e.getPoint());
                    if (row >= 0 && row < tableModel.getRowCount()) {
                        if (!angleTable.isRowSelected(row)) {
                            angleTable.changeSelection(row, AngleTableModel.COL_TARGET_ANGLE, false, false);
                        }
                        popupMenu.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        };

        angleTable.addMouseListener(contextMenuMouseListener);
    }

    /**
     * Flips the sign of the target angle for the currently selected or active row(s).
     */
    public void flipSelectedRowAngles() {
        if (angleTable.isEditing()) {
            TableCellEditor editor = angleTable.getCellEditor();
            if (editor != null) {
                editor.stopCellEditing();
            }
        }

        int[] selectedRows = angleTable.getSelectedRows();
        if (selectedRows == null || selectedRows.length == 0) {
            int editingRow = angleTable.getEditingRow();
            if (editingRow >= 0) {
                selectedRows = new int[]{editingRow};
            }
        }

        if (selectedRows != null && selectedRows.length > 0) {
            for (int row : selectedRows) {
                tableModel.flipTargetAngle(row);
            }
            updateStatusLabel(String.format(Locale.ROOT,
                    "Flipped angle sign for %d component(s).", selectedRows.length));
        }
    }

    /**
     * Advances focus and active editing to the target angle cell in the next (or previous) row.
     *
     * @param forward true to advance to next row, false for previous row
     */
    public void advanceToNextEditableCell(boolean forward) {
        int rowCount = angleTable.getRowCount();
        if (rowCount == 0) {
            return;
        }

        int currentRow = angleTable.getEditingRow();
        if (currentRow < 0) {
            currentRow = angleTable.getSelectedRow();
        }

        if (angleTable.isEditing()) {
            TableCellEditor editor = angleTable.getCellEditor();
            if (editor != null) {
                editor.stopCellEditing();
            }
        }

        int targetRow;
        if (currentRow < 0) {
            targetRow = forward ? 0 : rowCount - 1;
        } else if (forward) {
            targetRow = (currentRow + 1) % rowCount;
        } else {
            targetRow = (currentRow - 1 + rowCount) % rowCount;
        }

        angleTable.changeSelection(targetRow, AngleTableModel.COL_TARGET_ANGLE, false, false);
        if (angleTable.editCellAt(targetRow, AngleTableModel.COL_TARGET_ANGLE)) {
            Component editorComp = angleTable.getEditorComponent();
            if (editorComp != null) {
                editorComp.requestFocusInWindow();
                if (editorComp instanceof JTextField tf) {
                    SwingUtilities.invokeLater(tf::selectAll);
                }
            }
        }
    }

    private void configureTableColumns() {
        // Alignment renderers
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);

        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer();
        rightRenderer.setHorizontalAlignment(SwingConstants.RIGHT);

        // Custom angle column renderer
        DefaultTableCellRenderer angleRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.RIGHT);
                if (value instanceof Number num) {
                    double val = num.doubleValue();
                    setText(ANGLE_FORMAT.format(val));
                    setToolTipText("Exact: " + formatExactValue(val) + "°");
                }

                if (column == AngleTableModel.COL_TARGET_ANGLE && !isSelected) {
                    AngleDimensionRow rowData = tableModel.getRow(row);
                    if (rowData != null && rowData.isModified()) {
                        c.setBackground(new Color(254, 243, 199)); // Soft amber highlight for modified angles
                        c.setForeground(new Color(146, 64, 14));
                        setFont(getFont().deriveFont(Font.BOLD));
                    } else {
                        c.setBackground(new Color(240, 249, 255)); // Soft blue hint for editable cell
                        c.setForeground(new Color(3, 105, 161));
                        setFont(getFont().deriveFont(Font.PLAIN));
                    }
                } else if (!isSelected) {
                    c.setBackground(Color.WHITE);
                    c.setForeground(Color.BLACK);
                }
                return c;
            }
        };

        // Status column renderer
        DefaultTableCellRenderer statusRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                String status = value != null ? value.toString() : "";
                if (!isSelected) {
                    switch (status) {
                        case "Modified" -> {
                            c.setForeground(new Color(180, 83, 9));
                            c.setBackground(new Color(254, 243, 199));
                        }
                        case "Updated" -> {
                            c.setForeground(new Color(22, 101, 52));
                            c.setBackground(new Color(220, 252, 231));
                        }
                        case "Not Found" -> {
                            c.setForeground(new Color(153, 27, 27));
                            c.setBackground(new Color(254, 226, 226));
                        }
                        default -> {
                            c.setForeground(new Color(100, 116, 139));
                            c.setBackground(Color.WHITE);
                        }
                    }
                }
                return c;
            }
        };

        // Custom Angle Cell Editor for instant overwrite on click/focus
        AngleCellEditor angleEditor = new AngleCellEditor(this::advanceToNextEditableCell);
        angleTable.setDefaultEditor(Double.class, angleEditor);

        // Assign widths and renderers
        int[] colWidths = {45, 150, 130, 80, 85, 70, 120, 130, 95};
        for (int i = 0; i < colWidths.length && i < angleTable.getColumnCount(); i++) {
            TableColumn col = angleTable.getColumnModel().getColumn(i);
            col.setPreferredWidth(colWidths[i]);

            if (i == AngleTableModel.COL_INDEX || i == AngleTableModel.COL_FEATURE_ID || i == AngleTableModel.COL_DIM_ID) {
                col.setCellRenderer(centerRenderer);
            } else if (i == AngleTableModel.COL_CURRENT_ANGLE || i == AngleTableModel.COL_TARGET_ANGLE) {
                col.setCellRenderer(angleRenderer);
                if (i == AngleTableModel.COL_TARGET_ANGLE) {
                    col.setCellEditor(angleEditor);
                }
            } else if (i == AngleTableModel.COL_STATUS) {
                col.setCellRenderer(statusRenderer);
            }
        }
    }

    private JPanel buildBatchToolsPanel() {
        JPanel container = new JPanel();
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setBackground(new Color(238, 242, 246));
        container.setBorder(new CompoundBorder(
                new LineBorder(new Color(203, 213, 225), 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        // Row 1: Uniform Angle & Quick Reset Presets
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        row1.setOpaque(false);

        JLabel lblUniformGroup = new JLabel("Uniform Angle:");
        lblUniformGroup.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblUniformGroup.setForeground(new Color(15, 23, 42));

        JLabel lblConstant = new JLabel("Set All to:");
        lblConstant.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblConstant.setForeground(new Color(30, 41, 59));

        spinConstantAngle = new JSpinner(new SpinnerNumberModel(15.0, -360.0, 360.0, 1.0));
        spinConstantAngle.setPreferredSize(new Dimension(68, 25));

        btnApplyAll = new CustomButton(
                "Apply to All",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                4, 12
        );
        btnApplyAll.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnApplyAll.setToolTipText("Set target angle of all components to the specified uniform value");
        btnApplyAll.addActionListener(ignoredEvent -> {
            double angle = ((Number) spinConstantAngle.getValue()).doubleValue();
            tableModel.setAllTargetAngles(angle);
            updateStatusLabel("Set all target angles to " + String.format(Locale.ROOT, "%.2f°", angle));
        });

        btnStraighten = new CustomButton(
                "Straighten (0°)",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                4, 12
        );
        btnStraighten.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnStraighten.setToolTipText("Reset all target angles to 0.00°");
        btnStraighten.addActionListener(ignoredEvent -> {
            tableModel.setAllTargetAngles(0.0);
            updateStatusLabel("Reset all target angles to 0.00° (Straightened).");
        });

        btnResetCurrent = new CustomButton(
                "Reset to Current",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                4, 12
        );
        btnResetCurrent.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnResetCurrent.setToolTipText("Revert target angles to current values active in Creo");
        btnResetCurrent.addActionListener(ignoredEvent -> {
            tableModel.resetAllToCurrent();
            updateStatusLabel("Reset target angles to current values.");
        });

        btnResetOriginal = new CustomButton(
                "Reset to Baseline",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                4, 12
        );
        btnResetOriginal.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnResetOriginal.setToolTipText("Revert target angles to initial scanned baseline values");
        btnResetOriginal.addActionListener(ignoredEvent -> {
            tableModel.resetAllToOriginal();
            updateStatusLabel("Reset target angles to initial scanned baseline values.");
        });

        row1.add(lblUniformGroup);
        row1.add(lblConstant);
        row1.add(spinConstantAngle);
        row1.add(btnApplyAll);
        row1.add(new JSeparator(SwingConstants.VERTICAL));
        row1.add(btnStraighten);
        row1.add(new JSeparator(SwingConstants.VERTICAL));
        row1.add(btnResetCurrent);
        row1.add(btnResetOriginal);

        // Row 2: Chain Curve Sequence (Gradient / Articulation)
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        row2.setOpaque(false);

        JLabel lblCurveGroup = new JLabel("Curve Sequence:");
        lblCurveGroup.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblCurveGroup.setForeground(new Color(15, 23, 42));

        JLabel lblGradient = new JLabel("Start Angle:");
        lblGradient.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblGradient.setForeground(new Color(30, 41, 59));

        spinStartAngle = new JSpinner(new SpinnerNumberModel(0.0, -360.0, 360.0, 1.0));
        spinStartAngle.setPreferredSize(new Dimension(68, 25));

        JLabel lblStep = new JLabel("Step (Δ°):");
        lblStep.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblStep.setForeground(new Color(30, 41, 59));

        spinStepAngle = new JSpinner(new SpinnerNumberModel(5.0, -180.0, 180.0, 0.5));
        spinStepAngle.setPreferredSize(new Dimension(68, 25));

        btnApplyGradient = new CustomButton(
                "Apply Curve",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                4, 14
        );
        btnApplyGradient.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnApplyGradient.setToolTipText("Apply incremental angular sequence: target(i) = start + i * step");
        btnApplyGradient.addActionListener(ignoredEvent -> {
            double start = ((Number) spinStartAngle.getValue()).doubleValue();
            double step = ((Number) spinStepAngle.getValue()).doubleValue();
            tableModel.applyIncrementalSequence(start, step);
            updateStatusLabel(String.format(Locale.ROOT, "Applied curve sequence: Start=%.2f°, Step=%.2f°", start, step));
        });

        row2.add(lblCurveGroup);
        row2.add(lblGradient);
        row2.add(spinStartAngle);
        row2.add(lblStep);
        row2.add(spinStepAngle);
        row2.add(btnApplyGradient);

        container.add(row1);
        container.add(Box.createRigidArea(new Dimension(0, 3)));
        container.add(row2);

        return container;
    }

    private JPanel buildBottomPanel() {
        JPanel bottomPanel = new JPanel(new BorderLayout(14, 0));
        bottomPanel.setOpaque(false);

        // Status line & Progress in CENTER
        JPanel statusBox = new JPanel();
        statusBox.setLayout(new BoxLayout(statusBox, BoxLayout.Y_AXIS));
        statusBox.setOpaque(false);

        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        progressBar.setPreferredSize(new Dimension(280, 14));
        progressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 14));

        lblStatus = new JLabel("Ready. Click 'Scan Active Assembly' to inspect placement angles from Creo.");
        lblStatus.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblStatus.setForeground(new Color(30, 41, 59));
        lblStatus.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblStatus.setToolTipText("Click to copy status message to clipboard");
        lblStatus.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent ignoredEvent) {
                String text = lblStatus.getText();
                if (text != null && !text.isEmpty()) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                    updateStatusLabel("Copied status to clipboard: " + text);
                }
            }
        });

        statusBox.add(progressBar);
        statusBox.add(Box.createRigidArea(new Dimension(0, 4)));
        statusBox.add(lblStatus);

        // Action Buttons in EAST
        JPanel actionButtonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actionButtonPanel.setOpaque(false);

        btnUpdateCreo = new CustomButton(
                "Update Creo & Regenerate",
                new Color(21, 128, 61),
                Color.WHITE,
                new Color(22, 101, 52),
                8, 20
        );
        btnUpdateCreo.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnUpdateCreo.setToolTipText("Apply modified target angles to Creo and regenerate active assembly");
        btnUpdateCreo.addActionListener(ignoredEvent -> applyUpdatesToCreo());

        btnCopyAngles = new CustomButton(
                "Copy Angles for Excel",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                8, 16
        );
        btnCopyAngles.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnCopyAngles.setToolTipText("Copy all scanned angle values as tab-separated rows for direct paste into Excel");
        btnCopyAngles.addActionListener(ignoredEvent -> copyAnglesToClipboard());

        CustomButton btnClose = new CustomButton(
                "Close",
                Color.WHITE,
                new Color(15, 23, 42),
                new Color(203, 213, 225),
                8, 16
        );
        btnClose.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnClose.setToolTipText("Close the angle placement controller");
        btnClose.addActionListener(ignoredEvent -> dispose());

        actionButtonPanel.add(btnCopyAngles);
        actionButtonPanel.add(btnUpdateCreo);
        actionButtonPanel.add(btnClose);

        bottomPanel.add(statusBox, BorderLayout.CENTER);
        bottomPanel.add(actionButtonPanel, BorderLayout.EAST);

        return bottomPanel;
    }

    /**
     * Re-establishes connection to Creo and scans the active assembly for placement angles.
     * <p>
     * Ensures that the active document in the Creo workspace is an Assembly (.asm).
     * </p>
     */
    public void reconnect() {
        LOGGER.info("User requested reconnection to Creo...");
        if (creoConnection != null) {
            try {
                creoConnection.disconnect();
            } catch (Exception ex) {
                LOGGER.log(Level.FINE, "Error during pre-reconnect disconnect", ex);
            }
        }
        scanCreoAssembly();
    }

    /**
     * Connects to Creo, verifies that the active document is an Assembly (.asm), and scans for placement angles.
     */
    public void scanCreoAssembly() {
        tableModel.clear();
        setControlsEnabled(false);
        progressBar.setVisible(true);
        updateStatusLabel("Connecting to Creo and checking active document...");

        boolean angleOnly = chkAngleOnly.isSelected();

        new SwingWorker<List<AngleDimensionRow>, Void>() {
            private String activeModelName = "";
            private boolean noModel = false;
            private boolean isNotAssembly = false;
            private String modelTypeName = "";

            @Override
            protected List<AngleDimensionRow> doInBackground() throws Exception {
                boolean failed = creoConnection.ensureConnection();
                if (failed) {
                    throw new IllegalStateException("Could not establish connection to Creo. Ensure Creo Parametric is running and click 'Reconnect'.");
                }

                Model currentModel = creoConnection.getCurrentModel();
                if (currentModel == null) {
                    noModel = true;
                    return null;
                }

                activeModelName = currentModel.GetFileName();
                modelTypeName = CreoConnection.getModelTypeName(currentModel);

                if (CreoConnection.isPartOrDrawing(currentModel) || !CreoConnection.isAssembly(currentModel)) {
                    isNotAssembly = true;
                    return null;
                }

                return dimensionService.scanPlacementDimensions(creoConnection, angleOnly);
            }

            @Override
            protected void done() {
                setControlsEnabled(true);
                progressBar.setVisible(false);

                if (noModel) {
                    LOGGER.warning("Connected to Creo, but no model is currently open in workspace.");
                    lblConnectionIndicator.setText("● Connected (No Model Open)");
                    lblConnectionIndicator.setForeground(new Color(234, 88, 12));
                    lblModelInfo.setText("[No Model]");
                    updateStatusLabel("Connected to Creo, but no model is currently open. Please open an Assembly (.asm) and click 'Reconnect'.");
                    tableModel.clear();
                    return;
                }

                if (isNotAssembly) {
                    LOGGER.warning(String.format("Active model '%s' is a %s. Assembly (.asm) required.", activeModelName, modelTypeName));
                    lblConnectionIndicator.setText("● Incompatible Document (" + modelTypeName + ")");
                    lblConnectionIndicator.setForeground(new Color(220, 38, 38));
                    lblModelInfo.setText(activeModelName.isEmpty() ? "" : "[" + activeModelName + "]");
                    updateStatusLabel("Active document '" + activeModelName + "' is a " + modelTypeName + ". Please activate an Assembly (.asm) in Creo and click 'Reconnect'.");
                    tableModel.clear();
                    return;
                }

                try {
                    List<AngleDimensionRow> rows = get();
                    tableModel.setRows(rows);

                    lblConnectionIndicator.setText("● Connected");
                    lblConnectionIndicator.setForeground(new Color(22, 101, 52));
                    lblModelInfo.setText(activeModelName.isEmpty() ? "" : "[" + activeModelName + "]");

                    if (rows == null || rows.isEmpty()) {
                        updateStatusLabel(String.format(Locale.ROOT,
                                "Connected to assembly '%s'. No matching placement %sdimensions found.",
                                activeModelName, angleOnly ? "angle " : ""));
                    } else {
                        updateStatusLabel(String.format(Locale.ROOT,
                                "Scan complete. Found %d placement dimension(s) in assembly '%s'. Edit target angles in the table.",
                                rows.size(), activeModelName));
                    }

                } catch (Exception ex) {
                    LOGGER.log(Level.WARNING, "Scan assembly failed", ex);
                    lblConnectionIndicator.setText("● Connection Error");
                    lblConnectionIndicator.setForeground(new Color(220, 38, 38));
                    lblModelInfo.setText("");
                    tableModel.clear();
                    updateStatusLabel("Connection Error: " + getRootMessage(ex) + " - Click 'Reconnect' to retry.");

                    JOptionPane.showMessageDialog(
                            CreoCableChainUI.this,
                            "Failed to connect to Creo session or scan active model:\n" + getRootMessage(ex) + "\n\nPlease ensure Creo is running and click 'Reconnect'.",
                            "Connection Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }
        }.execute();
    }

    /**
     * Applies modified table angles to the active Creo session and triggers assembly regeneration.
     */
    public void applyUpdatesToCreo() {
        // Commit any pending edits currently in cell editor
        if (angleTable.isEditing()) {
            angleTable.getCellEditor().stopCellEditing();
        }

        List<AngleDimensionRow> modifiedRows = tableModel.getModifiedRows();
        if (modifiedRows.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "No dimensions have been modified in the table.\nEdit values in the 'Target Angle (°)' column before updating.",
                    "No Changes Detected", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                String.format(Locale.ROOT, "Apply %d modified angle dimension(s) to Creo and regenerate?", modifiedRows.size()),
                "Confirm Creo Update", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        setControlsEnabled(false);
        progressBar.setVisible(true);
        updateStatusLabel("Applying dimension updates to Creo and regenerating...");

        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return dimensionService.updateDimensionsInCreo(creoConnection, tableModel.getRows());
            }

            @Override
            protected void done() {
                setControlsEnabled(true);
                progressBar.setVisible(false);

                try {
                    int updatedCount = get();
                    tableModel.normalizeAllToPositive();
                    tableModel.fireTableDataChanged();
                    updateStatusLabel(String.format(Locale.ROOT,
                            "Successfully updated %d dimension(s) in Creo. Assembly regenerated (all angles positive).", updatedCount));
                    JOptionPane.showMessageDialog(CreoCableChainUI.this,
                            String.format(Locale.ROOT, "Successfully updated %d dimension(s) in Creo and regenerated the assembly.\nAll placement angles are positive.", updatedCount),
                            "Creo Update Succeeded", JOptionPane.INFORMATION_MESSAGE);

                } catch (Exception ex) {
                    LOGGER.log(Level.SEVERE, "Apply updates failed", ex);
                    updateStatusLabel("Update Error: " + getRootMessage(ex));
                    JOptionPane.showMessageDialog(CreoCableChainUI.this,
                            "Failed to apply dimension updates to Creo:\n" + getRootMessage(ex),
                            "Update Failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    /**
     * Copies all angle rows as tab-separated values to the system clipboard for direct paste into Excel.
     */
    private void copyAnglesToClipboard() {
        if (angleTable.isEditing()) {
            TableCellEditor editor = angleTable.getCellEditor();
            if (editor != null) {
                editor.stopCellEditing();
            }
        }

        List<AngleDimensionRow> rows = tableModel.getRows();
        if (rows.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "No scanned angle rows found.\nScan an assembly first, then copy again.",
                    "No Angles to Copy", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        StringBuilder text = new StringBuilder("Component #\tAngle (deg)\n");
        for (AngleDimensionRow row : rows) {
            text.append(row.getIndex())
                    .append('\t')
                    .append(formatExactValue(row.getTargetValue()))
                    .append('\n');
        }

        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.toString()), null);
        updateStatusLabel(String.format(Locale.ROOT,
                "Copied %d angle row(s) to clipboard. Paste directly into Excel.", rows.size()));
    }

    private void setControlsEnabled(boolean enabled) {
        btnReconnect.setEnabled(enabled);
        btnConnectScan.setEnabled(enabled);
        btnCopyAngles.setEnabled(enabled);
        btnUpdateCreo.setEnabled(enabled);
        btnApplyAll.setEnabled(enabled);
        btnApplyGradient.setEnabled(enabled);
        btnStraighten.setEnabled(enabled);
        btnResetCurrent.setEnabled(enabled);
        btnResetOriginal.setEnabled(enabled);
        chkAngleOnly.setEnabled(enabled);
        spinConstantAngle.setEnabled(enabled);
        spinStartAngle.setEnabled(enabled);
        spinStepAngle.setEnabled(enabled);
        angleTable.setEnabled(enabled);
    }

    /**
     * Gracefully disconnects from the active Creo session, disposes the UI frame, and exits the application.
     */
    @SuppressWarnings("unused")
    public void exitGracefully() {
        LOGGER.info("Initiating graceful shutdown of CreoCableChain UI...");
        try {
            if (creoConnection != null) {
                creoConnection.disconnect();
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "Error during Creo disconnect on exit", ex);
        }
        dispose();
        System.exit(0);
    }

    private void updateStatusLabel(String message) {
        lblStatus.setText(message);
        LOGGER.info("[STATUS] " + message);
    }

    private String getRootMessage(Throwable t) {
        if (t.getCause() != null) {
            return getRootMessage(t.getCause());
        }
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }

    /**
     * Custom styled button providing high-contrast readable text, clean borders,
     * smooth rounded corners, and consistent cross-platform background rendering.
     */
    public static class CustomButton extends JButton {
        @Serial
        private static final long serialVersionUID = 1L;
        private final Color normalBg;
        private final Color hoverBg;
        private final Color pressedBg;
        private final Color borderColor;
        private final Color normalFg;
        private final Color disabledBg;
        private final Color disabledFg;
        private final int cornerRadius;

        public CustomButton(String text, Color bg, Color fg, Color border, int padY, int padX) {
            this(text, bg, fg, border, padY, padX, 6);
        }

        public CustomButton(String text, Color bg, Color fg, Color border, int padY, int padX, int radius) {
            super(text);
            this.normalBg = bg != null ? bg : Color.WHITE;
            this.normalFg = fg != null ? fg : new Color(15, 23, 42);
            this.borderColor = border;
            this.cornerRadius = radius;
            this.hoverBg = computeHoverColor(this.normalBg);
            this.pressedBg = computePressedColor(this.normalBg);
            this.disabledBg = new Color(241, 245, 249);
            this.disabledFg = new Color(148, 163, 184);

            setForeground(this.normalFg);
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(padY, padX, padY, padX));
        }

        private static Color computeHoverColor(Color c) {
            if (c.getRed() > 235 && c.getGreen() > 235 && c.getBlue() > 235) {
                return new Color(241, 245, 249);
            }
            return new Color(
                    Math.min(255, (int) (c.getRed() * 1.15 + 12)),
                    Math.min(255, (int) (c.getGreen() * 1.15 + 12)),
                    Math.min(255, (int) (c.getBlue() * 1.15 + 12))
            );
        }

        private static Color computePressedColor(Color c) {
            if (c.getRed() > 235 && c.getGreen() > 235 && c.getBlue() > 235) {
                return new Color(226, 232, 240);
            }
            return new Color(
                    Math.max(0, (int) (c.getRed() * 0.85)),
                    Math.max(0, (int) (c.getGreen() * 0.85)),
                    Math.max(0, (int) (c.getBlue() * 0.85))
            );
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            boolean enabled = isEnabled();
            boolean pressed = getModel().isPressed();
            boolean rollover = getModel().isRollover();

            Color bg;
            Color fg;
            Color border;

            if (!enabled) {
                bg = disabledBg;
                fg = disabledFg;
                border = new Color(226, 232, 240);
            } else if (pressed) {
                bg = pressedBg;
                fg = normalFg;
                border = borderColor != null ? borderColor.darker() : null;
            } else if (rollover) {
                bg = hoverBg;
                fg = normalFg;
                border = borderColor != null ? borderColor.brighter() : null;
            } else {
                bg = normalBg;
                fg = normalFg;
                border = borderColor;
            }

            // Fill rounded background
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), cornerRadius, cornerRadius);

            // Draw border
            if (border != null) {
                g2.setColor(border);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, cornerRadius, cornerRadius);
            }

            // Paint text with guaranteed contrast
            setForeground(fg);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    public JTable getAngleTable() {
        return angleTable;
    }

    public AngleTableModel getTableModel() {
        return tableModel;
    }

    @SuppressWarnings("unused")
    public String getStatusMessage() {
        return lblStatus != null ? lblStatus.getText() : "";
    }

    @SuppressWarnings("unused")
    public String getConnectionIndicatorText() {
        return lblConnectionIndicator != null ? lblConnectionIndicator.getText() : "";
    }

    /**
     * Formats a double value retaining full precision entered by the user without trailing zeroes.
     *
     * @param val numeric value to format
     * @return exact string representation
     */
    public static String formatExactValue(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val)) {
            return Double.toString(val);
        }
        return BigDecimal.valueOf(val).stripTrailingZeros().toPlainString();
    }

    /**
     * Custom cell editor for angle dimension values that starts editing on a single click,
     * right-aligns input, automatically selects all contents upon activation so typing
     * immediately overwrites the existing value, and intercepts Tab navigation to advance rows.
     */
    public static class AngleCellEditor extends DefaultCellEditor {
        @Serial
        private static final long serialVersionUID = 1L;
        private final JTextField textField;
        private final transient Consumer<Boolean> tabNavigationHandler;

        public AngleCellEditor() {
            this(null);
        }

        public AngleCellEditor(Consumer<Boolean> tabNavigationHandler) {
            super(new JTextField());
            this.tabNavigationHandler = tabNavigationHandler;
            this.textField = (JTextField) getComponent();
            this.textField.setHorizontalAlignment(SwingConstants.RIGHT);
            this.textField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            this.textField.setBorder(new LineBorder(new Color(14, 116, 144), 1));
            this.textField.setFocusTraversalKeysEnabled(false);

            // Automatically select all contents whenever focus is gained (click or keyboard navigation)
            this.textField.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent ignoredEvent) {
                    SwingUtilities.invokeLater(textField::selectAll);
                }
            });

            KeyStroke tabKey = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0);
            KeyStroke shiftTabKey = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.SHIFT_DOWN_MASK);

            this.textField.getInputMap(JComponent.WHEN_FOCUSED).put(tabKey, "tabNext");
            this.textField.getActionMap().put("tabNext", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent ignoredEvent) {
                    if (AngleCellEditor.this.tabNavigationHandler != null) {
                        AngleCellEditor.this.tabNavigationHandler.accept(true);
                    }
                }
            });

            this.textField.getInputMap(JComponent.WHEN_FOCUSED).put(shiftTabKey, "tabPrev");
            this.textField.getActionMap().put("tabPrev", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent ignoredEvent) {
                    if (AngleCellEditor.this.tabNavigationHandler != null) {
                        AngleCellEditor.this.tabNavigationHandler.accept(false);
                    }
                }
            });

            // Context menu with FLIP on the cell editor text field
            JPopupMenu editorPopup = new JPopupMenu();
            JMenuItem editorFlipItem = new JMenuItem("FLIP");
            editorFlipItem.setFont(new Font("Segoe UI", Font.BOLD, 12));
            editorFlipItem.addActionListener(ignoredEvent -> flipEditorValue());
            editorPopup.add(editorFlipItem);

            this.textField.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (e.isPopupTrigger() || SwingUtilities.isRightMouseButton(e)) {
                        editorPopup.show(e.getComponent(), e.getX(), e.getY());
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (e.isPopupTrigger() || SwingUtilities.isRightMouseButton(e)) {
                        editorPopup.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            });

            // Single click to start editing immediately
            setClickCountToStart(1);
        }

        /**
         * Flips the sign of the numeric value currently in the editor text field.
         */
        public void flipEditorValue() {
            String text = textField.getText().trim();
            if (!text.isEmpty()) {
                try {
                    double val = Double.parseDouble(text);
                    textField.setText(formatExactValue(-val));
                    SwingUtilities.invokeLater(textField::selectAll);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            JTextField tf = (JTextField) super.getTableCellEditorComponent(table, value, isSelected, row, column);
            if (value instanceof Number num) {
                tf.setText(formatExactValue(num.doubleValue()));
            } else if (value != null) {
                tf.setText(value.toString());
            } else {
                tf.setText("");
            }
            // Auto-select entire contents so typing immediately overwrites without manual highlighting
            SwingUtilities.invokeLater(tf::selectAll);
            return tf;
        }

        @Override
        public Object getCellEditorValue() {
            String text = textField.getText().trim();
            if (text.isEmpty()) {
                return null;
            }
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException e) {
                return text;
            }
        }

        public JTextField getTextField() {
            return textField;
        }
    }
}
