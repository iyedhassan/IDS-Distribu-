package gui;

import model.Alert;
import model.Event;
import server.IDSService;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Interface graphique Swing pour le système IDS Distribué.
 * Permet de visualiser les alertes, envoyer des événements et surveiller
 * l'état des composants (Workers, Serveur RMI).
 *
 * @author IDS Project
 * @version 1.0
 */
public class IDSDashboard extends JFrame {

    // ── Couleurs du thème ──────────────────────────────────────────────
    private static final Color BG_DARK    = new Color(15, 17, 23);
    private static final Color BG_PANEL   = new Color(22, 26, 35);
    private static final Color BG_CARD    = new Color(28, 33, 44);
    private static final Color BG_INPUT   = new Color(35, 41, 55);
    private static final Color BORDER_COL = new Color(50, 58, 78);
    private static final Color TEXT_PRI   = new Color(220, 225, 235);
    private static final Color TEXT_SEC   = new Color(120, 130, 155);
    private static final Color TEXT_DIM   = new Color(70, 80, 105);
    private static final Color RED        = new Color(255, 85, 85);
    private static final Color RED_DIM    = new Color(255, 85, 85, 30);
    private static final Color AMBER      = new Color(245, 166, 35);
    private static final Color AMBER_DIM  = new Color(245, 166, 35, 30);
    private static final Color GREEN      = new Color(61, 220, 132);
    private static final Color GREEN_DIM  = new Color(61, 220, 132, 30);
    private static final Color BLUE       = new Color(77, 159, 255);
    private static final Color BLUE_DIM   = new Color(77, 159, 255, 30);
    private static final Color PURPLE     = new Color(167, 139, 250);

    private static final Font FONT_TITLE  = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font FONT_BODY   = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font FONT_MONO   = new Font("Consolas", Font.PLAIN, 12);
    private static final Font FONT_BIG    = new Font("Segoe UI", Font.BOLD, 28);
    private static final Font FONT_LABEL  = new Font("Segoe UI", Font.PLAIN, 10);

    // ── Composants UI ─────────────────────────────────────────────────
    private JLabel lblTotal, lblScan, lblBrute, lblNormal;
    private JLabel statusW1, statusW2, statusRMI;
    private JLabel lblW1Req, lblW2Req;
    private DefaultTableModel tableModel;
    private JTable alertTable;
    private JTextArea consoleArea;
    private JProgressBar barScan, barBrute, barNormal;
    private JLabel barScanLbl, barBruteLbl, barNormalLbl;
    private JButton btnScan, btnBrute, btnMixed, btnNormal, btnAll, btnClear;
    private JLabel lblSystemStatus;

    // ── État ──────────────────────────────────────────────────────────
    private int totalCount = 0, scanCount = 0, bruteCount = 0, normalCount = 0;
    private int w1Req = 0, w2Req = 0;
    private boolean running = false;
    private IDSService rmiService = null;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private int rrIndex = 0;

    // Historique local pour simulation (si RMI non dispo)
    private final java.util.Map<String, java.util.Set<Integer>> portHistory = new java.util.HashMap<>();
    private final java.util.Map<String, Integer> failHistory = new java.util.HashMap<>();

    public IDSDashboard() {
        super("IDS Distribué — Dashboard de Monitoring");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 720);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);

        // Appliquer le look sombre
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}

        getContentPane().setBackground(BG_DARK);
        setLayout(new BorderLayout(0, 0));

        add(buildHeader(), BorderLayout.NORTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                buildSidebar(), buildMainContent());
        splitPane.setDividerLocation(270);
        splitPane.setDividerSize(1);
        splitPane.setBorder(null);
        splitPane.setBackground(BORDER_COL);
        add(splitPane, BorderLayout.CENTER);

        add(buildStatusBar(), BorderLayout.SOUTH);

        // Tenter la connexion RMI au démarrage
        executor.submit(this::tryConnectRMI);
    }

    // ══════════════════════════════════════════════════════════════════
    // HEADER
    // ══════════════════════════════════════════════════════════════════
    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BG_PANEL);
        header.setBorder(new MatteBorder(0, 0, 1, 0, BORDER_COL));
        header.setPreferredSize(new Dimension(0, 56));

        // Logo
        JPanel logoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        logoPanel.setOpaque(false);

        JLabel shield = new JLabel("🛡");
        shield.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 22));

        JPanel logoText = new JPanel();
        logoText.setLayout(new BoxLayout(logoText, BoxLayout.Y_AXIS));
        logoText.setOpaque(false);
        JLabel title = new JLabel("IDS Distribué");
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(TEXT_PRI);
        JLabel subtitle = new JLabel("Système de Détection d'Intrusion");
        subtitle.setFont(FONT_LABEL);
        subtitle.setForeground(TEXT_DIM);
        logoText.add(title);
        logoText.add(subtitle);

        logoPanel.add(shield);
        logoPanel.add(logoText);
        header.add(logoPanel, BorderLayout.WEST);

        // Status pills
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightPanel.setOpaque(false);
        lblSystemStatus = makeStatusPill("● Hors ligne", TEXT_DIM, BG_CARD);
        rightPanel.add(lblSystemStatus);
        rightPanel.add(makeStatusPill("RMI :1099", TEXT_SEC, BG_CARD));
        rightPanel.add(makeStatusPill("TCP :5000/:5001", TEXT_SEC, BG_CARD));
        header.add(rightPanel, BorderLayout.EAST);

        return header;
    }

    private JLabel makeStatusPill(String text, Color fg, Color bg) {
        JLabel lbl = new JLabel(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
                g2.setColor(BORDER_COL);
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 20, 20);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        lbl.setFont(FONT_MONO);
        lbl.setForeground(fg);
        lbl.setBackground(bg);
        lbl.setOpaque(false);
        lbl.setBorder(new EmptyBorder(4, 12, 4, 12));
        return lbl;
    }

    // ══════════════════════════════════════════════════════════════════
    // SIDEBAR
    // ══════════════════════════════════════════════════════════════════
    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(BG_PANEL);
        sidebar.setBorder(new EmptyBorder(16, 14, 16, 14));

        // --- Scénarios ---
        sidebar.add(sectionLabel("SCÉNARIOS"));
        sidebar.add(Box.createVerticalStrut(6));

        btnScan   = scenarioButton("🔴", "Scan de ports",    "1 IP → 5 ports distincts", RED, RED_DIM);
        btnBrute  = scenarioButton("🟡", "Brute Force",      "6 tentatives FAIL",         AMBER, AMBER_DIM);
        btnMixed  = scenarioButton("🔵", "Mixte",            "Scan + BF + Normal",        BLUE, BLUE_DIM);
        btnNormal = scenarioButton("🟢", "Trafic normal",    "Activité saine",            GREEN, GREEN_DIM);
        btnAll    = scenarioButton("⚡", "Tout lancer",      "Démo complète (4 scénarios)", PURPLE, new Color(167,139,250,25));

        btnScan.addActionListener(e   -> executor.submit(() -> runScenario("scan")));
        btnBrute.addActionListener(e  -> executor.submit(() -> runScenario("bruteforce")));
        btnMixed.addActionListener(e  -> executor.submit(() -> runScenario("mixed")));
        btnNormal.addActionListener(e -> executor.submit(() -> runScenario("normal")));
        btnAll.addActionListener(e    -> executor.submit(this::runAll));

        sidebar.add(btnScan);   sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(btnBrute);  sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(btnMixed);  sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(btnNormal); sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(btnAll);    sidebar.add(Box.createVerticalStrut(8));

        btnClear = new JButton("⟳  Effacer / Réinitialiser");
        btnClear.setFont(FONT_BODY);
        btnClear.setForeground(TEXT_SEC);
        btnClear.setBackground(BG_CARD);
        btnClear.setBorder(new CompoundBorder(
                new LineBorder(BORDER_COL, 1, true),
                new EmptyBorder(6, 10, 6, 10)));
        btnClear.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        btnClear.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnClear.setFocusPainted(false);
        btnClear.addActionListener(e -> clearAll());
        sidebar.add(btnClear);

        sidebar.add(Box.createVerticalStrut(20));
        sidebar.add(new JSeparator() {{ setForeground(BORDER_COL); setMaximumSize(new Dimension(Integer.MAX_VALUE, 1)); }});
        sidebar.add(Box.createVerticalStrut(14));

        // --- Composants ---
        sidebar.add(sectionLabel("COMPOSANTS"));
        sidebar.add(Box.createVerticalStrut(8));

        // Worker 1
        JPanel w1Panel = buildComponentRow("Worker 1", "TCP :5000", "green");
        statusW1 = (JLabel) w1Panel.getClientProperty("dot");
        lblW1Req = (JLabel) w1Panel.getClientProperty("badge");
        sidebar.add(w1Panel); sidebar.add(Box.createVerticalStrut(5));

        // Worker 2
        JPanel w2Panel = buildComponentRow("Worker 2", "TCP :5001", "green");
        statusW2 = (JLabel) w2Panel.getClientProperty("dot");
        lblW2Req = (JLabel) w2Panel.getClientProperty("badge");
        sidebar.add(w2Panel); sidebar.add(Box.createVerticalStrut(5));

        // Serveur RMI
        JPanel rmiPanel = buildComponentRow("Serveur RMI", "localhost:1099", "blue");
        statusRMI = (JLabel) rmiPanel.getClientProperty("dot");
        sidebar.add(rmiPanel);

        sidebar.add(Box.createVerticalStrut(20));
        sidebar.add(new JSeparator() {{ setForeground(BORDER_COL); setMaximumSize(new Dimension(Integer.MAX_VALUE, 1)); }});
        sidebar.add(Box.createVerticalStrut(14));

        // --- Répartition ---
        sidebar.add(sectionLabel("RÉPARTITION"));
        sidebar.add(Box.createVerticalStrut(8));

        barScan  = buildProgressBar(RED);
        barBrute = buildProgressBar(AMBER);
        barNormal= buildProgressBar(GREEN);
        barScanLbl   = barLabel("0");
        barBruteLbl  = barLabel("0");
        barNormalLbl = barLabel("0");

        sidebar.add(barRow("SCAN",        barScan,   barScanLbl));   sidebar.add(Box.createVerticalStrut(5));
        sidebar.add(barRow("BRUTE_FORCE", barBrute,  barBruteLbl));  sidebar.add(Box.createVerticalStrut(5));
        sidebar.add(barRow("NORMAL",      barNormal, barNormalLbl));

        sidebar.add(Box.createVerticalGlue());

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setPreferredSize(new Dimension(270, 0));
        wrapper.setBackground(BG_PANEL);
        wrapper.add(sidebar, BorderLayout.CENTER);
        return wrapper;
    }

    private JLabel barLabel(String text) {
        JLabel l = new JLabel(text, SwingConstants.RIGHT);
        l.setFont(FONT_MONO);
        l.setForeground(TEXT_SEC);
        l.setPreferredSize(new Dimension(28, 14));
        return l;
    }

    private JPanel barRow(String name, JProgressBar bar, JLabel countLbl) {
        JPanel p = new JPanel(new BorderLayout(5, 2));
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        JLabel lbl = new JLabel(name);
        lbl.setFont(FONT_LABEL);
        lbl.setForeground(TEXT_DIM);
        p.add(lbl, BorderLayout.NORTH);
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.setOpaque(false);
        row.add(bar, BorderLayout.CENTER);
        row.add(countLbl, BorderLayout.EAST);
        p.add(row, BorderLayout.CENTER);
        return p;
    }

    private JProgressBar buildProgressBar(Color color) {
        JProgressBar bar = new JProgressBar(0, 100) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BG_CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                if (getValue() > 0) {
                    int w = (int)(getWidth() * getValue() / 100.0);
                    g2.setColor(color);
                    g2.fillRoundRect(0, 0, w, getHeight(), 6, 6);
                }
                g2.dispose();
            }
        };
        bar.setPreferredSize(new Dimension(0, 6));
        bar.setBorderPainted(false);
        bar.setOpaque(false);
        return bar;
    }

    private JPanel buildComponentRow(String name, String detail, String colorType) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setBackground(BG_CARD);
        p.setBorder(new CompoundBorder(new LineBorder(BORDER_COL, 1, true), new EmptyBorder(7, 10, 7, 10)));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        JLabel dot = new JLabel("●");
        dot.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        dot.setForeground(TEXT_DIM);

        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setOpaque(false);
        JLabel nameLbl = new JLabel(name);
        nameLbl.setFont(FONT_BODY);
        nameLbl.setForeground(TEXT_PRI);
        JLabel detailLbl = new JLabel(detail);
        detailLbl.setFont(FONT_LABEL);
        detailLbl.setForeground(TEXT_DIM);
        info.add(nameLbl);
        info.add(detailLbl);

        JLabel badge = new JLabel("0 req");
        badge.setFont(FONT_MONO);
        badge.setForeground(TEXT_DIM);
        badge.setFont(new Font("Consolas", Font.PLAIN, 10));

        p.add(dot, BorderLayout.WEST);
        p.add(info, BorderLayout.CENTER);
        p.add(badge, BorderLayout.EAST);

        p.putClientProperty("dot", dot);
        p.putClientProperty("badge", badge);
        return p;
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Segoe UI", Font.BOLD, 10));
        l.setForeground(TEXT_DIM);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 2, 0, 0));
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrap.setOpaque(false);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 16));
        wrap.add(l);
        return l;
    }

    private JButton scenarioButton(String icon, String name, String desc, Color accent, Color bg) {
        JButton btn = new JButton() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? bg.brighter() : BG_CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                if (getModel().isRollover()) {
                    g2.setColor(accent);
                    g2.setStroke(new BasicStroke(1f));
                    g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 8, 8);
                } else {
                    g2.setColor(BORDER_COL);
                    g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 8, 8);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setLayout(new BorderLayout(8, 0));
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        // Icon badge
        JLabel iconLbl = new JLabel(icon, SwingConstants.CENTER);
        iconLbl.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 16));
        iconLbl.setPreferredSize(new Dimension(36, 36));
        iconLbl.setBorder(new EmptyBorder(0, 6, 0, 0));

        // Text
        JPanel textPanel = new JPanel();
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setOpaque(false);
        JLabel nameLbl = new JLabel(name);
        nameLbl.setFont(FONT_TITLE);
        nameLbl.setForeground(TEXT_PRI);
        JLabel descLbl = new JLabel(desc);
        descLbl.setFont(FONT_LABEL);
        descLbl.setForeground(TEXT_SEC);
        textPanel.add(nameLbl);
        textPanel.add(descLbl);
        textPanel.setBorder(new EmptyBorder(0, 0, 0, 8));

        btn.add(iconLbl, BorderLayout.WEST);
        btn.add(textPanel, BorderLayout.CENTER);
        btn.setBorder(new EmptyBorder(6, 4, 6, 4));
        return btn;
    }

    // ══════════════════════════════════════════════════════════════════
    // CONTENU PRINCIPAL
    // ══════════════════════════════════════════════════════════════════
    private JPanel buildMainContent() {
        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBackground(BG_DARK);
        content.setBorder(new EmptyBorder(16, 16, 16, 16));

        // Métriques
        content.add(buildMetrics(), BorderLayout.NORTH);

        // Table + Console
        JSplitPane splitV = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                buildAlertTable(), buildConsole());
        splitV.setDividerLocation(320);
        splitV.setDividerSize(4);
        splitV.setBorder(null);
        splitV.setBackground(BORDER_COL);
        content.add(splitV, BorderLayout.CENTER);

        return content;
    }

    private JPanel buildMetrics() {
        JPanel p = new JPanel(new GridLayout(1, 4, 10, 0));
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(0, 90));

        lblTotal  = new JLabel("0", SwingConstants.LEFT);
        lblScan   = new JLabel("0", SwingConstants.LEFT);
        lblBrute  = new JLabel("0", SwingConstants.LEFT);
        lblNormal = new JLabel("0", SwingConstants.LEFT);

        p.add(metricCard("TOTAL ÉVÉNEMENTS", lblTotal, BLUE,  "analysés"));
        p.add(metricCard("SCAN DÉTECTÉ",     lblScan,  RED,   "alertes scan"));
        p.add(metricCard("BRUTE FORCE",      lblBrute, AMBER, "attaques BF"));
        p.add(metricCard("NORMAL",           lblNormal,GREEN, "trafic sain"));
        return p;
    }

    private JPanel metricCard(String label, JLabel valueLabel, Color accent, String sub) {
        JPanel card = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(accent);
                g2.fillRect(0, 0, getWidth(), 2);
                g2.dispose();
            }
        };
        card.setBackground(BG_CARD);
        card.setBorder(new CompoundBorder(
                new LineBorder(BORDER_COL, 1),
                new EmptyBorder(10, 14, 10, 14)));

        valueLabel.setFont(FONT_BIG);
        valueLabel.setForeground(accent);

        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 9));
        lbl.setForeground(TEXT_DIM);

        JLabel subLbl = new JLabel(sub);
        subLbl.setFont(FONT_LABEL);
        subLbl.setForeground(TEXT_DIM);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        top.setOpaque(false);
        top.add(lbl);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottom.setOpaque(false);
        bottom.add(subLbl);

        card.add(top, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildAlertTable() {
        String[] cols = {"Heure", "Type", "IP Source", "Port", "Action", "Détail", "Worker"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        alertTable = new JTable(tableModel) {
            @Override public Component prepareRenderer(TableCellRenderer r, int row, int col) {
                Component c = super.prepareRenderer(r, row, col);
                String type = (String) getModel().getValueAt(row, 1);
                if (!isRowSelected(row)) {
                    c.setBackground("SCAN".equals(type) ? RED_DIM :
                                    "BRUTE_FORCE".equals(type) ? AMBER_DIM :
                                    "NORMAL".equals(type) ? GREEN_DIM : BG_CARD);
                    c.setForeground("SCAN".equals(type) ? RED :
                                    "BRUTE_FORCE".equals(type) ? AMBER :
                                    "NORMAL".equals(type) ? GREEN : TEXT_PRI);
                } else {
                    c.setBackground(BLUE_DIM);
                    c.setForeground(TEXT_PRI);
                }
                return c;
            }
        };

        alertTable.setBackground(BG_CARD);
        alertTable.setForeground(TEXT_PRI);
        alertTable.setFont(FONT_MONO);
        alertTable.setRowHeight(26);
        alertTable.setGridColor(BORDER_COL);
        alertTable.setShowHorizontalLines(true);
        alertTable.setShowVerticalLines(false);
        alertTable.setSelectionBackground(BLUE_DIM);
        alertTable.setSelectionForeground(TEXT_PRI);
        alertTable.setIntercellSpacing(new Dimension(0, 1));
        alertTable.getTableHeader().setBackground(BG_PANEL);
        alertTable.getTableHeader().setForeground(TEXT_SEC);
        alertTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 11));
        alertTable.getTableHeader().setBorder(new MatteBorder(0, 0, 1, 0, BORDER_COL));

        // Largeurs colonnes
        int[] widths = {70, 95, 110, 55, 80, 300, 70};
        for (int i = 0; i < widths.length; i++)
            alertTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        JScrollPane scroll = new JScrollPane(alertTable);
        scroll.setBackground(BG_CARD);
        scroll.getViewport().setBackground(BG_CARD);
        scroll.setBorder(new LineBorder(BORDER_COL, 1));
        scroll.getVerticalScrollBar().setBackground(BG_PANEL);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setBorder(new EmptyBorder(0, 0, 6, 0));

        JLabel title = new JLabel("  📋  Journal des alertes");
        title.setFont(FONT_TITLE);
        title.setForeground(TEXT_SEC);
        title.setBorder(new EmptyBorder(6, 4, 6, 0));

        panel.add(title, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildConsole() {
        consoleArea = new JTextArea();
        consoleArea.setBackground(new Color(10, 12, 18));
        consoleArea.setForeground(new Color(100, 220, 120));
        consoleArea.setFont(FONT_MONO);
        consoleArea.setEditable(false);
        consoleArea.setBorder(new EmptyBorder(8, 10, 8, 10));
        consoleArea.setCaretColor(GREEN);

        JScrollPane scroll = new JScrollPane(consoleArea);
        scroll.setBorder(new LineBorder(BORDER_COL, 1));
        scroll.getViewport().setBackground(new Color(10, 12, 18));

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setBorder(new EmptyBorder(4, 0, 0, 0));

        JLabel title = new JLabel("  🖥  Console système");
        title.setFont(FONT_TITLE);
        title.setForeground(TEXT_SEC);
        title.setBorder(new EmptyBorder(6, 4, 6, 0));

        panel.add(title, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);

        consoleLog("IDS Distribué — Interface graphique démarrée.");
        consoleLog("Démarrez les Workers et le Serveur RMI, puis lancez un scénario.");
        return panel;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        bar.setBackground(BG_PANEL);
        bar.setBorder(new MatteBorder(1, 0, 0, 0, BORDER_COL));
        JLabel lbl = new JLabel("IDS Distribué v1.0  |  FIGL-1  |  Java RMI + TCP Sockets");
        lbl.setFont(FONT_LABEL);
        lbl.setForeground(TEXT_DIM);
        bar.add(lbl);
        return bar;
    }

    // ══════════════════════════════════════════════════════════════════
    // LOGIQUE MÉTIER
    // ══════════════════════════════════════════════════════════════════

    /** Tente de se connecter au registre RMI */
    private void tryConnectRMI() {
        try {
            Registry registry = LocateRegistry.getRegistry("localhost", 1099);
            rmiService = (IDSService) registry.lookup("IDSService");
            SwingUtilities.invokeLater(() -> {
                setOnline(true);
                consoleLog("[RMI] Connecté au serveur d'analyse sur localhost:1099");
            });
        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> consoleLog("[RMI] Serveur non disponible — mode simulation activé."));
        }
    }

    private void setOnline(boolean on) {
        lblSystemStatus.setText(on ? "● En ligne" : "● Hors ligne");
        lblSystemStatus.setForeground(on ? GREEN : TEXT_DIM);
        Color dotColor = on ? GREEN : TEXT_DIM;
        statusW1.setForeground(dotColor);
        statusW2.setForeground(dotColor);
        statusRMI.setForeground(on ? BLUE : TEXT_DIM);
    }

    private void setButtonsEnabled(boolean enabled) {
        btnScan.setEnabled(enabled);
        btnBrute.setEnabled(enabled);
        btnMixed.setEnabled(enabled);
        btnNormal.setEnabled(enabled);
        btnAll.setEnabled(enabled);
        btnClear.setEnabled(enabled);
    }

    /** Retourne les événements du scénario */
    private Event[][] getScenarioEvents(String name) {
        switch (name) {
            case "scan":
                return new Event[][]{{
                    new Event("192.168.1.5", 22, "CONNECT"),
                    new Event("192.168.1.5", 23, "CONNECT"),
                    new Event("192.168.1.5", 80, "CONNECT"),
                    new Event("192.168.1.5", 443, "CONNECT"),
                    new Event("192.168.1.5", 8080, "CONNECT")
                }};
            case "bruteforce":
                return new Event[][]{{
                    new Event("10.0.0.1", 22, "FAIL"),
                    new Event("10.0.0.1", 22, "FAIL"),
                    new Event("10.0.0.1", 22, "FAIL"),
                    new Event("10.0.0.1", 22, "FAIL"),
                    new Event("10.0.0.1", 22, "FAIL"),
                    new Event("10.0.0.1", 22, "FAIL")
                }};
            case "normal":
                return new Event[][]{{
                    new Event("172.16.0.10", 80, "CONNECT"),
                    new Event("10.10.0.5", 443, "CONNECT"),
                    new Event("192.168.0.50", 8080, "CONNECT"),
                    new Event("10.10.0.5", 80, "CONNECT")
                }};
            default: // mixed
                return new Event[][]{{
                    new Event("192.168.1.5", 22, "CONNECT"),
                    new Event("192.168.1.5", 23, "CONNECT"),
                    new Event("192.168.1.5", 80, "CONNECT"),
                    new Event("10.0.0.1", 21, "FAIL"),
                    new Event("10.0.0.1", 21, "FAIL"),
                    new Event("10.0.0.1", 21, "FAIL"),
                    new Event("10.0.0.1", 21, "FAIL"),
                    new Event("10.0.0.1", 21, "FAIL"),
                    new Event("172.16.0.100", 80, "CONNECT"),
                    new Event("172.16.0.100", 443, "CONNECT")
                }};
        }
    }

    /** Détection locale (si RMI non dispo) */
    private Alert detectLocal(Event ev) {
        String ip = ev.getIpSource();
        portHistory.computeIfAbsent(ip, k -> new java.util.HashSet<>()).add(ev.getPort());
        if ("FAIL".equalsIgnoreCase(ev.getAction()))
            failHistory.merge(ip, 1, Integer::sum);
        else
            failHistory.remove(ip);

        if (portHistory.get(ip).size() >= 3)
            return new Alert("SCAN", "Scan de ports détecté pour " + ip + " — ports : " + portHistory.get(ip));
        if (failHistory.getOrDefault(ip, 0) >= 5)
            return new Alert("BRUTE_FORCE", "Brute force détecté pour " + ip + " — " + failHistory.get(ip) + " tentatives FAIL");
        return new Alert("NORMAL", "Activité normale — " + ip + " PORT=" + ev.getPort() + " ACTION=" + ev.getAction());
    }

    /** Exécute un scénario */
    private void runScenario(String name) {
        if (running) return;
        running = true;
        SwingUtilities.invokeLater(() -> {
            setButtonsEnabled(false);
            setOnline(true);
            consoleLog("[SCÉNARIO] Lancement : " + name.toUpperCase());
        });

        Event[][] scenarios = getScenarioEvents(name);
        Event[] events = scenarios[0];

        for (Event ev : events) {
            try { Thread.sleep(300 + (long)(Math.random() * 150)); } catch (InterruptedException ignored) {}

            int workerNum = (rrIndex % 2) + 1;
            rrIndex++;

            // Mettre le worker en "actif"
            final int wn = workerNum;
            SwingUtilities.invokeLater(() -> {
                (wn == 1 ? statusW1 : statusW2).setForeground(AMBER);
                consoleLog("[SERVER] Dispatch vers Worker-" + wn + " — " + ev.getIpSource() + ":" + ev.getPort());
            });

            try { Thread.sleep(80); } catch (InterruptedException ignored) {}

            // Analyser (RMI si dispo, sinon local)
            Alert alert;
            try {
                if (rmiService != null) alert = rmiService.submitEvent(ev);
                else alert = detectLocal(ev);
            } catch (Exception e) {
                alert = detectLocal(ev);
            }

            final Alert finalAlert = alert;
            final Event finalEv = ev;
            final String ts = new SimpleDateFormat("HH:mm:ss").format(new Date());

            SwingUtilities.invokeLater(() -> {
                // Mise à jour worker
                if (wn == 1) { w1Req++; lblW1Req.setText(w1Req + " req"); statusW1.setForeground(GREEN); }
                else         { w2Req++; lblW2Req.setText(w2Req + " req"); statusW2.setForeground(GREEN); }

                // Ajouter ligne table
                tableModel.addRow(new Object[]{
                    ts,
                    finalAlert.getType(),
                    finalEv.getIpSource(),
                    finalEv.getPort(),
                    finalEv.getAction(),
                    finalAlert.getMessage(),
                    "Worker-" + wn
                });
                // Scroll vers la dernière ligne
                alertTable.scrollRectToVisible(alertTable.getCellRect(tableModel.getRowCount()-1, 0, true));

                // Métriques
                totalCount++;
                if ("SCAN".equals(finalAlert.getType()))        scanCount++;
                else if ("BRUTE_FORCE".equals(finalAlert.getType())) bruteCount++;
                else normalCount++;

                lblTotal.setText(String.valueOf(totalCount));
                lblScan.setText(String.valueOf(scanCount));
                lblBrute.setText(String.valueOf(bruteCount));
                lblNormal.setText(String.valueOf(normalCount));

                // Barres
                int total = Math.max(1, scanCount + bruteCount + normalCount);
                barScan.setValue(scanCount * 100 / total);
                barBrute.setValue(bruteCount * 100 / total);
                barNormal.setValue(normalCount * 100 / total);
                barScanLbl.setText(String.valueOf(scanCount));
                barBruteLbl.setText(String.valueOf(bruteCount));
                barNormalLbl.setText(String.valueOf(normalCount));

                consoleLog("[" + (wn==1?"Worker-5000":"Worker-5001") + "] → " + finalAlert);
            });
        }

        SwingUtilities.invokeLater(() -> {
            setButtonsEnabled(true);
            consoleLog("[SCÉNARIO] Terminé : " + name.toUpperCase());
        });
        running = false;
    }

    private void runAll() {
        for (String s : new String[]{"scan", "bruteforce", "normal", "mixed"}) {
            runScenario(s);
            try { Thread.sleep(500); } catch (InterruptedException ignored) {}
        }
    }

    private void clearAll() {
        tableModel.setRowCount(0);
        consoleArea.setText("");
        totalCount = scanCount = bruteCount = normalCount = 0;
        w1Req = w2Req = 0;
        rrIndex = 0;
        portHistory.clear();
        failHistory.clear();
        lblTotal.setText("0"); lblScan.setText("0"); lblBrute.setText("0"); lblNormal.setText("0");
        lblW1Req.setText("0 req"); lblW2Req.setText("0 req");
        barScan.setValue(0); barBrute.setValue(0); barNormal.setValue(0);
        barScanLbl.setText("0"); barBruteLbl.setText("0"); barNormalLbl.setText("0");
        statusW1.setForeground(TEXT_DIM); statusW2.setForeground(TEXT_DIM); statusRMI.setForeground(TEXT_DIM);
        setOnline(false);
        consoleLog("Dashboard réinitialisé.");
    }

    private void consoleLog(String msg) {
        String ts = new SimpleDateFormat("HH:mm:ss").format(new Date());
        consoleArea.append("[" + ts + "] " + msg + "\n");
        consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
    }

    // ══════════════════════════════════════════════════════════════════
    // MAIN
    // ══════════════════════════════════════════════════════════════════
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            IDSDashboard dashboard = new IDSDashboard();
            dashboard.setVisible(true);
        });
    }
}
