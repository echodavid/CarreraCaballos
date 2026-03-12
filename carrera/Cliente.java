package carrera;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.*;

public class Cliente extends JFrame {
    // Escucha mensajes del servidor y los procesa
    private void escucharServidor() {
        new Thread(() -> {
            try {
                String linea;
                while ((linea = entrada.readLine()) != null) {
                    procesarMensaje(linea.trim());
                }
            } catch (IOException e) {
                log("❌ Error de conexión: " + e.getMessage());
                SwingUtilities.invokeLater(() ->
                    lblEstado.setText("❌ Sin conexión al servidor"));
            }
        }, "EscucharServidor").start();
    }
    /** Panel y label para stats */
    private static class StatPanel {
        public final JPanel panel;
        public final JLabel label;
        public StatPanel(JPanel panel, JLabel label) {
            this.panel = panel;
            this.label = label;
        }
    }

    // ─── Conexión ───────────────────────────────────────────────────────────────
    private String HOST   = "127.0.0.1";
    private int    PUERTO = 1234;
    private static final int    META   = 100;

    private Socket       socket;
    private PrintWriter  salida;
    private BufferedReader entrada;

    // ─── Estado ─────────────────────────────────────────────────────────────────
    private String        miId       = "...";
    private String        miEmoji    = "🐴";
    private AtomicInteger progreso   = new AtomicInteger(0);
    private AtomicInteger pulsaciones = new AtomicInteger(0);
    private AtomicBoolean carrActiva = new AtomicBoolean(false);
    private AtomicBoolean terminado  = new AtomicBoolean(false);

    // ─── GUI ────────────────────────────────────────────────────────────────────
    private JLabel       lblId;
    private JLabel       lblEstado;
    private JProgressBar barraPropia;
    private JLabel       lblPulsaciones;
    private JLabel       lblProgreso;

    // Helper class for stat panel and label
    // Duplicate StatPanel removed; use the version with 'label' property above.
    // private JButton btnAvanzar; // Removed, not used
    private JButton      btnIniciar;
    private JTextArea    logArea;
    private JLabel       lblCaballo;

    // Colores tema oscuro racing
    private static final Color BG       = new Color(0x0F0F1A);
    private static final Color PANEL_BG = new Color(0x1A1A2E);
    private static final Color ACCENT   = new Color(0xFF6B35);
    private static final Color GREEN    = new Color(0x39FF14);
    private static final Color GOLD     = new Color(0xFFD700);
    private static final Color MUTED    = new Color(0x888888);

    public Cliente() {
        super("🐴 Cliente — Carrera de Caballos");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(520, 620);
        setResizable(false);
        setLocationRelativeTo(null);
        SwingUtilities.invokeLater(() -> {
            configurarConexion();
            construirGUI();
            setVisible(true);
        });
        // conectar() will be called after config
    }

    /** Muestra un diálogo para configurar IP y puerto */
    private void configurarConexion() {
        JPanel panel = new JPanel(new GridLayout(2, 2, 8, 8));
        panel.add(new JLabel("IP del servidor:"));
        JTextField ipField = new JTextField(HOST);
        panel.add(ipField);
        panel.add(new JLabel("Puerto:"));
        JTextField portField = new JTextField(String.valueOf(PUERTO));
        panel.add(portField);
        int result = JOptionPane.showConfirmDialog(this, panel, "Configuración de conexión", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result == JOptionPane.OK_OPTION) {
            HOST = ipField.getText().trim();
            try { PUERTO = Integer.parseInt(portField.getText().trim()); } catch (NumberFormatException ignored) {}
        }
        conectar();
    }

    // ─── GUI ────────────────────────────────────────────────────────────────────
    private void construirGUI() {
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(8, 8));

        // ── Header ───────────────────────────────────────────────────────────
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0x16213E));
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        lblCaballo = new JLabel("🐴", SwingConstants.CENTER);
        lblCaballo.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 52));

        lblId = new JLabel("Conectando...", SwingConstants.CENTER);
        lblId.setFont(new Font("Monospaced", Font.BOLD, 18));
        lblId.setForeground(GOLD);

        lblEstado = new JLabel("⏳ Esperando jugadores...", SwingConstants.CENTER);
        lblEstado.setFont(new Font("Monospaced", Font.BOLD, 13));
        lblEstado.setForeground(new Color(0xFFB347));

        JPanel headerInfo = new JPanel(new GridLayout(2, 1, 0, 4));
        headerInfo.setOpaque(false);
        headerInfo.add(lblId);
        headerInfo.add(lblEstado);

        header.add(lblCaballo,  BorderLayout.WEST);
        header.add(headerInfo, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        // ── Panel de carrera ─────────────────────────────────────────────────
        JPanel panelCarrera = new JPanel();
        panelCarrera.setLayout(new BoxLayout(panelCarrera, BoxLayout.Y_AXIS));
        panelCarrera.setBackground(PANEL_BG);
        panelCarrera.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createEmptyBorder(0, 12, 0, 12),
            BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(ACCENT, 2),
                "  🏁 MI PROGRESO  ", TitledBorder.LEFT, TitledBorder.TOP,
                new Font("Monospaced", Font.BOLD, 13), ACCENT)));

        panelCarrera.add(Box.createVerticalStrut(14));

        // Barra de progreso
        barraPropia = new JProgressBar(0, META);
        barraPropia.setValue(0);
        barraPropia.setStringPainted(true);
        barraPropia.setString("0 / " + META);
        barraPropia.setForeground(ACCENT);
        barraPropia.setBackground(new Color(0x2A2A3E));
        barraPropia.setFont(new Font("Monospaced", Font.BOLD, 14));
        barraPropia.setBorder(BorderFactory.createLineBorder(ACCENT.darker(), 2));
        barraPropia.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        barraPropia.setAlignmentX(Component.CENTER_ALIGNMENT);
        panelCarrera.add(barraPropia);

        panelCarrera.add(Box.createVerticalStrut(16));

        // Stats row
        JPanel statsRow = new JPanel(new GridLayout(1, 2, 20, 0));
        statsRow.setOpaque(false);
        statsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));

        StatPanel statPuls = crearStatPanel("🖱️ Pulsaciones", "0");
        lblPulsaciones = statPuls.label;
        StatPanel statProg = crearStatPanel("📊 Progreso", "0%");
        lblProgreso = statProg.label;
        statsRow.add(statPuls.panel);
        statsRow.add(statProg.panel);
        panelCarrera.add(statsRow);
        panelCarrera.add(Box.createVerticalStrut(20));

        // Botón INICIAR
        btnIniciar = new JButton("🚦 INICIAR CARRERA 🚦");
        btnIniciar.setFont(new Font("Monospaced", Font.BOLD, 20));
        btnIniciar.setBackground(ACCENT);
        btnIniciar.setForeground(Color.WHITE);
        btnIniciar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ACCENT.brighter(), 2),
            BorderFactory.createEmptyBorder(14, 30, 14, 30)));
        btnIniciar.setFocusPainted(false);
        btnIniciar.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnIniciar.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnIniciar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        btnIniciar.setEnabled(false); // Disabled until ID is received
        panelCarrera.add(btnIniciar);
        panelCarrera.add(Box.createVerticalStrut(8));
        JLabel hint = new JLabel("[ Todos deben dar clic en INICIAR ]", SwingConstants.CENTER);
        hint.setFont(new Font("Monospaced", Font.PLAIN, 11));
        hint.setForeground(new Color(0x555566));
        hint.setAlignmentX(Component.CENTER_ALIGNMENT);
        panelCarrera.add(hint);
        panelCarrera.add(Box.createVerticalStrut(12));
        btnIniciar.addActionListener(e -> {
            btnIniciar.setEnabled(false);
            if (salida != null && miId != null && !miId.equals("...")) salida.println("READY:" + miId);
            log("Esperando a los demás jugadores...");
        });

        add(panelCarrera, BorderLayout.CENTER);

        // ── Log ───────────────────────────────────────────────────────────────
        logArea = new JTextArea(6, 40);
        logArea.setEditable(false);
        logArea.setBackground(new Color(0x080810));
        logArea.setForeground(GREEN);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        logArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JScrollPane scrollLog = new JScrollPane(logArea);
        scrollLog.setPreferredSize(new Dimension(520, 130));
        scrollLog.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(GREEN.darker(), 1),
            "  📋 LOG  ", TitledBorder.LEFT, TitledBorder.TOP,
            new Font("Monospaced", Font.BOLD, 11), GREEN));

        add(scrollLog, BorderLayout.SOUTH);
    }

    /** Crea un mini panel de estadística con título y valor */
    private StatPanel crearStatPanel(String titulo, String valorInicial) {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBackground(new Color(0x12122A));
        outer.setBorder(BorderFactory.createLineBorder(new Color(0x333355), 1));

        JPanel inner = new JPanel(new GridLayout(2, 1));
        JLabel lblTit = new JLabel(titulo, SwingConstants.CENTER);
        lblTit.setFont(new Font("Monospaced", Font.PLAIN, 11));
        lblTit.setForeground(MUTED);
        JLabel lblVal = new JLabel(valorInicial, SwingConstants.CENTER);
        lblVal.setFont(new Font("Monospaced", Font.BOLD, 22));
        lblVal.setForeground(GOLD);
        inner.add(lblTit);
        inner.add(lblVal);
        outer.add(inner);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(outer);
        return new StatPanel(wrapper, lblVal);
    }

    // ─── Conexión ───────────────────────────────────────────────────────────────
    private void conectar() {
        new Thread(() -> {
            try {
                log("🔌 Conectando a " + HOST + ":" + PUERTO + "...");
                socket  = new Socket(HOST, PUERTO);
                salida  = new PrintWriter(new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream())), true);
                entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
                log("✅ Conectado al servidor!");
                escucharServidor();
            } catch (IOException e) {
                log("❌ No se pudo conectar: " + e.getMessage());
                SwingUtilities.invokeLater(() ->
                    lblEstado.setText("❌ Sin conexión al servidor"));
            }
        }).start();
    }

    private void procesarMensaje(String msg) {
        // ID:<nombre>
        if (msg.startsWith("ID:")) {
            miId = msg.substring(3);
            log("🐴 Identificado como: " + miId);
            SwingUtilities.invokeLater(() -> {
                lblId.setText(miId);
                setTitle("🐴 " + miId + " — Carrera");
                if (btnIniciar != null) btnIniciar.setEnabled(true);
            });

        // START
        } else if (msg.equals("START")) {
            carrActiva.set(true);
            log("🚦 ¡CARRERA INICIADA!");
            SwingUtilities.invokeLater(() -> {
                lblEstado.setText("🏁 ¡CORRE!");
                lblEstado.setForeground(GREEN);
            });

        // WIN:<id>:<pulsaciones>
        } else if (msg.startsWith("WIN:")) {
            String[] p = msg.split(":");
            String ganador = p.length > 1 ? p[1] : "?";
            String puls    = p.length > 2 ? p[2] : "?";
            terminado.set(true);
            carrActiva.set(false);
            boolean yoGane = ganador.equals(miId);
            log(yoGane
                ? "🏆 ¡GANASTE con " + puls + " pulsaciones!"
                : "🎖️  Ganó " + ganador + " con " + puls + " pulsaciones.");
            SwingUtilities.invokeLater(() -> {
                lblEstado.setText(yoGane ? "🏆 ¡GANASTE!" : "🎖️  Ganó " + ganador);
                lblEstado.setForeground(yoGane ? GOLD : MUTED);
            });
        }
    }

    // ─── Avanzar ────────────────────────────────────────────────────────────────
    // avanzar() removed: advancement is now server-controlled and random

    // habilitarBoton() removed: advancement is server-controlled

    private void log(String msg) {
        SwingUtilities.invokeLater(() -> {
            logArea.append("[" + ahora() + "] " + msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private String ahora() {
        java.time.LocalTime t = java.time.LocalTime.now();
        return String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(Cliente::new);
    }
}