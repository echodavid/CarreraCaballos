package carrera;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.Random;
import java.util.concurrent.atomic.*;

public class Cliente extends JFrame {

    // ─── Constantes ──────────────────────────────────────────────────────────────
    private static final int META = 100;

    // ─── Colores ─────────────────────────────────────────────────────────────────
    private static final Color BG       = new Color(0x0F0F1A);
    private static final Color PANEL_BG = new Color(0x1A1A2E);
    private static final Color ACCENT   = new Color(0xFF6B35);
    private static final Color GREEN    = new Color(0x39FF14);
    private static final Color GOLD     = new Color(0xFFD700);
    private static final Color MUTED    = new Color(0x888888);

    // ─── Conexión ────────────────────────────────────────────────────────────────
    private String HOST   = "127.0.0.1";
    private int    PUERTO = 1234;

    private Socket         socket;
    private PrintWriter    salida;
    private BufferedReader entrada;

    // ─── Estado ──────────────────────────────────────────────────────────────────
    private String        miId        = "...";
    private boolean       modoAuto    = false;
    private AtomicInteger progreso    = new AtomicInteger(0);
    private AtomicInteger pulsaciones = new AtomicInteger(0);
    private AtomicBoolean carreraActiva = new AtomicBoolean(false);
    private AtomicBoolean terminado     = new AtomicBoolean(false);
    private final Random  rnd = new Random();

    // ─── GUI ─────────────────────────────────────────────────────────────────────
    private JLabel       lblId;
    private JLabel       lblEstado;
    private JProgressBar barraPropia;
    private JLabel       lblPulsaciones;
    private JLabel       lblProgreso;
    private JButton      btnIniciar;
    private JTextArea    logArea;
    // Botón grande para avanzar (modo manual)
    private JButton      btnAvanzar;

    // ─── Constructor ─────────────────────────────────────────────────────────────
    public Cliente() {
        super("🐴 Cliente — Carrera de Caballos");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(520, 640);
        setResizable(false);
        setLocationRelativeTo(null);

        // 1. Diálogo de configuración (modo + IP/puerto)
        if (!mostrarDialogoConfig()) {
            System.exit(0);
        }

        // 2. Construir GUI
        construirGUI();
        setVisible(true);

        // 3. Conectar
        conectar();
    }

    // ─── Diálogo de configuración ────────────────────────────────────────────────
    // ─── Toggle Switch custom ────────────────────────────────────────────────────
    /** Un toggle switch pintado a mano: izquierda = Manual, derecha = Automático */
    static class ToggleSwitch extends JComponent {
        private boolean activo = false; // false = Manual, true = Auto
        private float   animPos = 0f;   // 0.0 = izquierda, 1.0 = derecha
        private javax.swing.Timer animTimer;

        private static final Color COL_OFF  = new Color(0x555566);
        private static final Color COL_ON   = new Color(0xFF6B35);
        private static final Color COL_KNOB = Color.WHITE;

        ToggleSwitch() {
            setPreferredSize(new Dimension(64, 30));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            animTimer = new javax.swing.Timer(12, e -> {
                float target = activo ? 1f : 0f;
                animPos += (target - animPos) * 0.25f;
                if (Math.abs(animPos - target) < 0.01f) {
                    animPos = target;
                    animTimer.stop();
                }
                repaint();
            });
            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) {
                    activo = !activo;
                    animTimer.start();
                    repaint();
                }
            });
        }

        boolean isActivo() { return activo; }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            int arc = h;

            // Track (fondo)
            Color track = blendColor(COL_OFF, COL_ON, animPos);
            g2.setColor(track);
            g2.fillRoundRect(0, 0, w, h, arc, arc);

            // Knob (círculo deslizante)
            int knobDiam = h - 6;
            int knobX    = 3 + (int)((w - knobDiam - 6) * animPos);
            g2.setColor(COL_KNOB);
            g2.fillOval(knobX, 3, knobDiam, knobDiam);

            g2.dispose();
        }

        private Color blendColor(Color a, Color b, float t) {
            int r = (int)(a.getRed()   + (b.getRed()   - a.getRed())   * t);
            int g = (int)(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
            int bl= (int)(a.getBlue()  + (b.getBlue()  - a.getBlue())  * t);
            return new Color(r, g, bl);
        }
    }

    /** Muestra el diálogo de configuración. Devuelve false si el usuario cancela. */
    private boolean mostrarDialogoConfig() {
        // Panel principal con fondo oscuro
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(0x1A1A2E));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.anchor = GridBagConstraints.WEST;

        // Estilos de label
        Font labelFont = new Font("Monospaced", Font.BOLD, 13);
        Color labelColor = new Color(0xCCCCDD);

        // ── IP ───────────────────────────────────────────────────────────────
        gc.gridx = 0; gc.gridy = 0;
        JLabel lIP = new JLabel("IP del servidor:");
        lIP.setFont(labelFont); lIP.setForeground(labelColor);
        panel.add(lIP, gc);

        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1;
        JTextField ipField = new JTextField(HOST, 14);
        ipField.setFont(new Font("Monospaced", Font.PLAIN, 13));
        panel.add(ipField, gc);

        // ── Puerto ───────────────────────────────────────────────────────────
        gc.gridx = 0; gc.gridy = 1; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        JLabel lPuerto = new JLabel("Puerto:");
        lPuerto.setFont(labelFont); lPuerto.setForeground(labelColor);
        panel.add(lPuerto, gc);

        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1;
        JTextField portField = new JTextField(String.valueOf(PUERTO), 14);
        portField.setFont(new Font("Monospaced", Font.PLAIN, 13));
        panel.add(portField, gc);

        // ── Toggle modo ──────────────────────────────────────────────────────
        gc.gridx = 0; gc.gridy = 2; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        JLabel lModo = new JLabel("Modo:");
        lModo.setFont(labelFont); lModo.setForeground(labelColor);
        panel.add(lModo, gc);

        // Fila con etiquetas + toggle
        JPanel toggleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toggleRow.setOpaque(false);

        JLabel lblManual = new JLabel("🖐 Manual");
        lblManual.setFont(new Font("Monospaced", Font.BOLD, 13));
        lblManual.setForeground(new Color(0xFF6B35));

        ToggleSwitch toggle = new ToggleSwitch();

        JLabel lblAuto = new JLabel("🤖 Auto");
        lblAuto.setFont(new Font("Monospaced", Font.BOLD, 13));
        lblAuto.setForeground(new Color(0x888888));

        // Al hacer clic en el toggle, cambiar colores de las etiquetas
        toggle.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                SwingUtilities.invokeLater(() -> {
                    boolean auto = toggle.isActivo();
                    lblManual.setForeground(auto ? new Color(0x888888) : new Color(0xFF6B35));
                    lblAuto.setForeground(auto   ? new Color(0xFF6B35) : new Color(0x888888));
                });
            }
        });

        toggleRow.add(lblManual);
        toggleRow.add(toggle);
        toggleRow.add(lblAuto);

        gc.gridx = 1;
        panel.add(toggleRow, gc);

        int result = JOptionPane.showConfirmDialog(
            null, panel, "⚙ Configuración", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result != JOptionPane.OK_OPTION) return false;

        HOST     = ipField.getText().trim();
        try { PUERTO = Integer.parseInt(portField.getText().trim()); }
        catch (NumberFormatException ignored) {}
        modoAuto = toggle.isActivo();
        return true;
    }

    // ─── GUI ─────────────────────────────────────────────────────────────────────
    private void construirGUI() {
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(8, 8));

        // ── Header ───────────────────────────────────────────────────────────
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0x16213E));
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JLabel lblCaballo = new JLabel("🐴", SwingConstants.CENTER);
        lblCaballo.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 48));

        lblId = new JLabel("Conectando...", SwingConstants.CENTER);
        lblId.setFont(new Font("Monospaced", Font.BOLD, 17));
        lblId.setForeground(GOLD);

        lblEstado = new JLabel("⏳ Esperando...", SwingConstants.CENTER);
        lblEstado.setFont(new Font("Monospaced", Font.BOLD, 13));
        lblEstado.setForeground(new Color(0xFFB347));

        JLabel lblModo = new JLabel("Modo: " + (modoAuto ? "🤖 Automático" : "🖐 Manual"), SwingConstants.CENTER);
        lblModo.setFont(new Font("Monospaced", Font.PLAIN, 12));
        lblModo.setForeground(MUTED);

        JPanel infoPanel = new JPanel(new GridLayout(3, 1, 0, 3));
        infoPanel.setOpaque(false);
        infoPanel.add(lblId);
        infoPanel.add(lblEstado);
        infoPanel.add(lblModo);

        header.add(lblCaballo, BorderLayout.WEST);
        header.add(infoPanel,  BorderLayout.CENTER);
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

        panelCarrera.add(Box.createVerticalStrut(12));

        // Barra de progreso
        barraPropia = new JProgressBar(0, META);
        barraPropia.setStringPainted(true);
        barraPropia.setString("0 / " + META);
        barraPropia.setForeground(ACCENT);
        barraPropia.setBackground(new Color(0x2A2A3E));
        barraPropia.setFont(new Font("Monospaced", Font.BOLD, 14));
        barraPropia.setBorder(BorderFactory.createLineBorder(ACCENT.darker(), 2));
        barraPropia.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        barraPropia.setAlignmentX(Component.CENTER_ALIGNMENT);
        panelCarrera.add(barraPropia);
        panelCarrera.add(Box.createVerticalStrut(14));

        // Stats
        JPanel statsRow = new JPanel(new GridLayout(1, 2, 20, 0));
        statsRow.setOpaque(false);
        statsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));

        JPanel pPuls = mkStatPanel("🖱️ Pulsaciones", "0");
        lblPulsaciones = (JLabel) ((JPanel)((JPanel) pPuls.getComponent(0)).getComponent(0)).getComponent(1);
        JPanel pProg = mkStatPanel("📊 Progreso", "0%");
        lblProgreso    = (JLabel) ((JPanel)((JPanel) pProg.getComponent(0)).getComponent(0)).getComponent(1);
        statsRow.add(pPuls);
        statsRow.add(pProg);
        panelCarrera.add(statsRow);
        panelCarrera.add(Box.createVerticalStrut(18));

        // Botón INICIAR
        btnIniciar = new JButton("🚦 INICIAR CARRERA");
        estilizarBoton(btnIniciar, ACCENT, 18, 60);
        btnIniciar.setEnabled(false);
        btnIniciar.addActionListener(e -> {
            btnIniciar.setEnabled(false);
            if (salida != null) salida.println("READY:" + miId);
            log("📣 Listo! Esperando a los demás jugadores...");
        });
        panelCarrera.add(btnIniciar);
        panelCarrera.add(Box.createVerticalStrut(10));

        // Botón AVANZAR (solo visible en modo manual)
        btnAvanzar = new JButton("⬆ AVANZAR  [ESPACIO]");
        estilizarBoton(btnAvanzar, new Color(0x27AE60), 17, 55);
        btnAvanzar.setEnabled(false);
        btnAvanzar.setVisible(!modoAuto);
        btnAvanzar.addActionListener(e -> avanzar());
        panelCarrera.add(btnAvanzar);
        panelCarrera.add(Box.createVerticalStrut(10));

        if (!modoAuto) {
            JLabel hint = new JLabel("Pulsa ESPACIO o el botón para avanzar", SwingConstants.CENTER);
            hint.setFont(new Font("Monospaced", Font.PLAIN, 11));
            hint.setForeground(MUTED);
            hint.setAlignmentX(Component.CENTER_ALIGNMENT);
            panelCarrera.add(hint);
            panelCarrera.add(Box.createVerticalStrut(6));
        }

        add(panelCarrera, BorderLayout.CENTER);

        // ── Log ───────────────────────────────────────────────────────────────
        logArea = new JTextArea(6, 40);
        logArea.setEditable(false);
        logArea.setBackground(new Color(0x080810));
        logArea.setForeground(GREEN);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        logArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JScrollPane scrollLog = new JScrollPane(logArea);
        scrollLog.setPreferredSize(new Dimension(520, 120));
        scrollLog.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(GREEN.darker(), 1),
            "  📋 LOG  ", TitledBorder.LEFT, TitledBorder.TOP,
            new Font("Monospaced", Font.BOLD, 11), GREEN));
        add(scrollLog, BorderLayout.SOUTH);

        // ── Tecla ESPACIO para avanzar (modo manual) ──────────────────────────
        if (!modoAuto) {
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "avanzar");
            getRootPane().getActionMap().put("avanzar", new AbstractAction() {
                public void actionPerformed(ActionEvent e) { avanzar(); }
            });
        }
    }

    /** Crea un stat panel y devuelve el wrapper; los labels se extraen luego */
    private JPanel mkStatPanel(String titulo, String valorInicial) {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBackground(new Color(0x12122A));
        outer.setBorder(BorderFactory.createLineBorder(new Color(0x333355), 1));

        JPanel inner = new JPanel(new GridLayout(2, 1));
        inner.setOpaque(false);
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
        return wrapper;
    }

    private void estilizarBoton(JButton btn, Color color, int fontSize, int height) {
        btn.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        btn.setBackground(color);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        btn.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(color.brighter(), 1),
            BorderFactory.createEmptyBorder(8, 20, 8, 20)));
    }

    // ─── Conexión ────────────────────────────────────────────────────────────────
    private void conectar() {
        new Thread(() -> {
            try {
                log("🔌 Conectando a " + HOST + ":" + PUERTO + "...");
                socket  = new Socket(HOST, PUERTO);
                salida  = new PrintWriter(new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream())), true);
                entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
                log("✅ Conectado!");
                escucharServidor();
            } catch (IOException e) {
                log("❌ No se pudo conectar: " + e.getMessage());
                SwingUtilities.invokeLater(() ->
                    lblEstado.setText("❌ Sin conexión"));
            }
        }).start();
    }

    private void escucharServidor() {
        new Thread(() -> {
            try {
                String linea;
                while ((linea = entrada.readLine()) != null) {
                    procesarMensaje(linea.trim());
                }
            } catch (IOException e) {
                log("❌ Conexión perdida.");
            }
        }, "EscucharServidor").start();
    }

    private void procesarMensaje(String msg) {
        // ID:<nombre>
        if (msg.startsWith("ID:")) {
            miId = msg.substring(3);
            log("🐴 Identificado como: " + miId);
            SwingUtilities.invokeLater(() -> {
                lblId.setText(miId);
                setTitle("🐴 " + miId);
                btnIniciar.setEnabled(true);
            });

        // START
        } else if (msg.equals("START")) {
            carreraActiva.set(true);
            log("🚦 ¡CARRERA INICIADA!");
            SwingUtilities.invokeLater(() -> {
                lblEstado.setText("🏁 ¡CORRE!");
                lblEstado.setForeground(GREEN);
                if (!modoAuto) btnAvanzar.setEnabled(true);
            });
            if (modoAuto) iniciarModoAutomatico();

        // WIN:<id>:<pulsaciones>
        } else if (msg.startsWith("WIN:")) {
            String[] p   = msg.split(":");
            String ganador = p.length > 1 ? p[1] : "?";
            String puls    = p.length > 2 ? p[2] : "?";
            terminado.set(true);
            carreraActiva.set(false);
            boolean yoGane = ganador.equals(miId);
            log(yoGane ? "🏆 ¡GANASTE con " + puls + " pulsaciones!"
                       : "🎖️  Ganó: " + ganador + " con " + puls + " pulsaciones.");
            SwingUtilities.invokeLater(() -> {
                lblEstado.setText(yoGane ? "🏆 ¡GANASTE!" : "🎖️  Ganó " + ganador);
                lblEstado.setForeground(yoGane ? GOLD : MUTED);
                btnAvanzar.setEnabled(false);
            });
        }
    }

    // ─── Avanzar (manual) ────────────────────────────────────────────────────────
    private void avanzar() {
        if (!carreraActiva.get() || terminado.get()) return;
        enviarAvance("MANUAL");
    }

    // ─── Modo automático ─────────────────────────────────────────────────────────
    private void iniciarModoAutomatico() {
        new Thread(() -> {
            while (carreraActiva.get() && !terminado.get()) {
                enviarAvance("AUTO");
                try {
                    // Pausa aleatoria entre 300ms y 1200ms para que sea interesante
                    Thread.sleep(300 + rnd.nextInt(900));
                } catch (InterruptedException ignored) {}
            }
        }, "ModoAuto").start();
    }

    // ─── Enviar avance al servidor ───────────────────────────────────────────────
    private void enviarAvance(String modo) {
        int avance = 1 + rnd.nextInt(10);      // valor aleatorio 1-10
        int nuevo  = progreso.addAndGet(avance);
        if (nuevo > META) {
            nuevo = META;
            progreso.set(META);
        }
        int puls = pulsaciones.incrementAndGet();

        final int prog = nuevo;
        final int p    = puls;

        if (salida != null) {
            salida.println("AVANCE:" + miId + ":" + prog + ":" + p + ":" + modo);
        }

        SwingUtilities.invokeLater(() -> {
            barraPropia.setValue(prog);
            barraPropia.setString(prog + " / " + META);
            lblPulsaciones.setText(String.valueOf(p));
            lblProgreso.setText(prog + "%");
        });
    }

    // ─── Log ─────────────────────────────────────────────────────────────────────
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

    // ─── main ────────────────────────────────────────────────────────────────────
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(Cliente::new);
    }
}