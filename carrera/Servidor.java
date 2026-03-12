package carrera;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class Servidor extends JFrame {

    // ─── Constantes ────────────────────────────────────────────────────────────
    private static final String HOST     = "127.0.0.1";
    private static final int    PUERTO   = 1234;
    private static final int    BACKLOG  = 50;
    private static final int    META     = 100;   // progreso máximo
    private static final int    MIN_JUGADORES = 3;

    // ─── Estado de la carrera ───────────────────────────────────────────────────
    private final ConcurrentHashMap<String, HorseStat>   caballos   = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<ManejadorCliente> clientes   = new CopyOnWriteArrayList<>();
    private final AtomicBoolean carrераActiva  = new AtomicBoolean(false);
    private final AtomicBoolean ganadorDeclarado = new AtomicBoolean(false);
    private int contadorCaballos = 0;

    // ─── GUI ────────────────────────────────────────────────────────────────────
    private JPanel       panelCarrera;
    private JTextArea    logArea;
    private JLabel       lblEstado;
    private JLabel       lblContador;
    private ServerSocket serverSocket;

    // Emojis de caballos
    private static final String[] EMOJIS = {"🐴","🦄","🐎","🏇","🎠","🐻","🦊","🐯"};
    private static final Color[]  COLORES = {
        new Color(0xFF6B6B), new Color(0x4ECDC4), new Color(0x45B7D1),
        new Color(0x96CEB4), new Color(0xFFEAA7), new Color(0xDDA0DD),
        new Color(0x98D8C8), new Color(0xF7DC6F)
    };

    // ─── Constructor / GUI setup ────────────────────────────────────────────────
    public Servidor() {
        super("🏇 Servidor — Carrera de Caballos");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);
        construirGUI();
        setVisible(true);
        iniciarServidor();
    }

    private void construirGUI() {
        // Fondo oscuro general
        getContentPane().setBackground(new Color(0x1A1A2E));
        setLayout(new BorderLayout(10, 10));

        // ── Panel superior (título + estado) ──────────────────────────────────
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(new Color(0x16213E));
        top.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JLabel titulo = new JLabel("🏆 CARRERA DE CABALLOS — MULTIHILO", SwingConstants.CENTER);
        titulo.setFont(new Font("Monospaced", Font.BOLD, 22));
        titulo.setForeground(new Color(0xFFD700));

        JPanel infoRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 0));
        infoRow.setOpaque(false);

        lblEstado   = crearLabel("⏳ Esperando jugadores...", 0xFFB347);
        lblContador = crearLabel("Conectados: 0", 0x4ECDC4);

        infoRow.add(lblEstado);
        infoRow.add(lblContador);

        top.add(titulo,  BorderLayout.CENTER);
        top.add(infoRow, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // ── Panel central (caballos) ──────────────────────────────────────────
        panelCarrera = new JPanel();
        panelCarrera.setLayout(new BoxLayout(panelCarrera, BoxLayout.Y_AXIS));
        panelCarrera.setBackground(new Color(0x1A1A2E));
        panelCarrera.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

        JScrollPane scrollCarrera = new JScrollPane(panelCarrera);
        scrollCarrera.setBackground(new Color(0x1A1A2E));
        scrollCarrera.getViewport().setBackground(new Color(0x1A1A2E));
        scrollCarrera.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(0xFFD700), 2),
            "  🏁 PISTA  ", TitledBorder.LEFT, TitledBorder.TOP,
            new Font("Monospaced", Font.BOLD, 14), new Color(0xFFD700)));

        // ── Panel inferior (log) ──────────────────────────────────────────────
        logArea = new JTextArea(8, 50);
        logArea.setEditable(false);
        logArea.setBackground(new Color(0x0D0D1A));
        logArea.setForeground(new Color(0x00FF88));
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JScrollPane scrollLog = new JScrollPane(logArea);
        scrollLog.setPreferredSize(new Dimension(900, 160));
        scrollLog.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(0x00FF88), 1),
            "  📋 LOG DEL SERVIDOR  ", TitledBorder.LEFT, TitledBorder.TOP,
            new Font("Monospaced", Font.BOLD, 12), new Color(0x00FF88)));

        // ── Split ─────────────────────────────────────────────────────────────
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scrollCarrera, scrollLog);
        split.setDividerLocation(420);
        split.setBackground(new Color(0x1A1A2E));
        split.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        add(split, BorderLayout.CENTER);
    }

    private JLabel crearLabel(String texto, int color) {
        JLabel l = new JLabel(texto);
        l.setFont(new Font("Monospaced", Font.BOLD, 13));
        l.setForeground(new Color(color));
        return l;
    }

    // ─── Servidor socket ────────────────────────────────────────────────────────
    private void iniciarServidor() {
        new Thread(() -> {
            try {
                InetAddress ip = InetAddress.getByName(HOST);
                serverSocket = new ServerSocket(PUERTO, BACKLOG, ip);
                log("✅ Servidor iniciado en " + HOST + ":" + PUERTO);
                log("⏳ Esperando mínimo " + MIN_JUGADORES + " jugadores...");

                while (!serverSocket.isClosed()) {
                    try {
                        Socket cliente = serverSocket.accept();
                        ManejadorCliente mc = new ManejadorCliente(cliente);
                        clientes.add(mc);
                        new Thread(mc).start();
                    } catch (SocketException ignored) { break; }
                }
            } catch (IOException e) {
                log("❌ Error al iniciar servidor: " + e.getMessage());
            }
        }, "Servidor-Principal").start();
    }

    // ─── Registrar nuevo caballo ────────────────────────────────────────────────
    private synchronized String registrarCaballo(ManejadorCliente mc) {
        int idx = contadorCaballos % EMOJIS.length;
        String id = "Caballo-" + (contadorCaballos + 1);
        String emoji = EMOJIS[idx];
        Color color  = COLORES[idx];
        contadorCaballos++;

        HorseStat stat = new HorseStat(id, emoji, color);
        caballos.put(id, stat);
        mc.setId(id);

        // Crear fila visual en el panel
        SwingUtilities.invokeLater(() -> agregarFilaCaballo(stat));

        actualizarContador();
        log("🐴 " + emoji + " " + id + " se unió a la carrera!");

        // Si ya hay suficientes y aún no inició → esperar un momento y arrancar
        if (caballos.size() >= MIN_JUGADORES && !carrераActiva.get() && !ganadorDeclarado.get()) {
            javax.swing.Timer t = new javax.swing.Timer(2000, e -> iniciarCarrera());
            t.setRepeats(false);
            t.start();
        }

        return id;
    }

    private void agregarFilaCaballo(HorseStat stat) {
        JPanel fila = new JPanel(new BorderLayout(10, 0));
        fila.setOpaque(false);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        fila.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

        // Etiqueta izquierda
        JLabel lbl = new JLabel(stat.emoji + "  " + stat.id, SwingConstants.LEFT);
        lbl.setFont(new Font("Monospaced", Font.BOLD, 14));
        lbl.setForeground(stat.color);
        lbl.setPreferredSize(new Dimension(160, 40));
        stat.etiqueta = lbl;

        // Barra de progreso
        JProgressBar bar = new JProgressBar(0, META);
        bar.setValue(0);
        bar.setStringPainted(true);
        bar.setString("0%");
        bar.setForeground(stat.color);
        bar.setBackground(new Color(0x2D2D44));
        bar.setBorder(BorderFactory.createLineBorder(stat.color.darker(), 1));
        bar.setFont(new Font("Monospaced", Font.BOLD, 12));
        bar.setPreferredSize(new Dimension(0, 36));
        stat.barra = bar;

        // Pulsaciones
        JLabel lblPuls = new JLabel("0 puls", SwingConstants.RIGHT);
        lblPuls.setFont(new Font("Monospaced", Font.PLAIN, 11));
        lblPuls.setForeground(new Color(0xAAAAAA));
        lblPuls.setPreferredSize(new Dimension(70, 40));
        stat.lblPulsaciones = lblPuls;

        fila.add(lbl,     BorderLayout.WEST);
        fila.add(bar,     BorderLayout.CENTER);
        fila.add(lblPuls, BorderLayout.EAST);

        panelCarrera.add(fila);
        panelCarrera.add(Box.createVerticalStrut(2));
        panelCarrera.revalidate();
        panelCarrera.repaint();
    }

    // ─── Inicio de la carrera ────────────────────────────────────────────────────
    private void iniciarCarrera() {
        if (carrераActiva.get()) return;
        carrераActiva.set(true);
        log("🚦 ¡CARRERA INICIADA con " + caballos.size() + " caballos!");
        SwingUtilities.invokeLater(() ->
            lblEstado.setText("🏁 ¡CARRERA EN CURSO!"));

        // Notificar a todos los clientes
        broadcast("START");
    }

    // ─── Actualizar progreso ─────────────────────────────────────────────────────
    private void actualizarProgreso(String id, int progreso, int pulsaciones) {
        HorseStat stat = caballos.get(id);
        if (stat == null || ganadorDeclarado.get()) return;

        stat.progreso.set(progreso);
        stat.pulsaciones.set(pulsaciones);

        SwingUtilities.invokeLater(() -> {
            if (stat.barra != null) {
                stat.barra.setValue(progreso);
                stat.barra.setString(progreso + "%");
            }
            if (stat.lblPulsaciones != null)
                stat.lblPulsaciones.setText(pulsaciones + " puls");
        });

        if (progreso >= META && ganadorDeclarado.compareAndSet(false, true)) {
            declararGanador(id, pulsaciones);
        }
    }

    // ─── Ganador ────────────────────────────────────────────────────────────────
    private void declararGanador(String id, int pulsaciones) {
        HorseStat stat = caballos.get(id);
        String msg = "🏆 GANADOR: " + stat.emoji + " " + id + " con " + pulsaciones + " pulsaciones!";
        log(msg);
        broadcast("WIN:" + id + ":" + pulsaciones);
        carrераActiva.set(false);

        SwingUtilities.invokeLater(() -> {
            lblEstado.setText("🏆 " + id + " GANÓ!");
            lblEstado.setForeground(new Color(0xFFD700));
            if (stat.etiqueta != null)
                stat.etiqueta.setText(stat.emoji + " 🥇 " + id);
        });
    }

    // ─── Utilidades ─────────────────────────────────────────────────────────────
    private void broadcast(String mensaje) {
        for (ManejadorCliente mc : clientes) mc.enviar(mensaje);
    }

    private void actualizarContador() {
        SwingUtilities.invokeLater(() ->
            lblContador.setText("Conectados: " + caballos.size()));
    }

    public synchronized void log(String mensaje) {
        SwingUtilities.invokeLater(() -> {
            logArea.append("[" + ahora() + "] " + mensaje + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private String ahora() {
        java.time.LocalTime t = java.time.LocalTime.now();
        return String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
    }

    // ─── Inner: estadísticas de cada caballo ────────────────────────────────────
    static class HorseStat {
        final String id, emoji;
        final Color  color;
        AtomicInteger progreso    = new AtomicInteger(0);
        AtomicInteger pulsaciones = new AtomicInteger(0);
        // referencias GUI (asignadas en EDT)
        JProgressBar barra;
        JLabel etiqueta;
        JLabel lblPulsaciones;

        HorseStat(String id, String emoji, Color color) {
            this.id    = id;
            this.emoji = emoji;
            this.color = color;
        }
    }

    // ─── Inner: manejador por cliente ────────────────────────────────────────────
    private class ManejadorCliente implements Runnable {
        private final Socket socket;
        private PrintWriter  salida;
        private String       id;
        private boolean      activo = true;

        ManejadorCliente(Socket socket) { this.socket = socket; }
        void setId(String id)          { this.id = id; }

        void enviar(String msg) {
            if (salida != null) salida.println(msg);
        }

        @Override
        public void run() {
            try {
                salida = new PrintWriter(
                    new BufferedWriter(new OutputStreamWriter(socket.getOutputStream())), true);
                BufferedReader entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

                // Primer mensaje: asignar ID
                String idAsignado = registrarCaballo(this);
                enviar("ID:" + idAsignado);

                // Si la carrera ya arrancó (conexión tardía)
                if (carrераActiva.get()) enviar("START");

                String linea;
                while (activo && (linea = entrada.readLine()) != null) {
                    procesarMensaje(linea.trim());
                }
            } catch (SocketException ignored) {
            } catch (IOException e) {
                log("⚠️  Error con cliente " + id + ": " + e.getMessage());
            } finally {
                desconectar();
            }
        }

        private void procesarMensaje(String msg) {
            // Protocolo: "AVANCE:<id>:<progreso>:<pulsaciones>"
            if (msg.startsWith("AVANCE:")) {
                String[] p = msg.split(":");
                if (p.length == 4) {
                    try {
                        String  cid  = p[1];
                        int     prog = Integer.parseInt(p[2]);
                        int     puls = Integer.parseInt(p[3]);
                        actualizarProgreso(cid, Math.min(prog, META), puls);
                    } catch (NumberFormatException ignored) {}
                }
            } else if (msg.equalsIgnoreCase("bye")) {
                activo = false;
            }
        }

        private void desconectar() {
            activo = false;
            clientes.remove(this);
            try { socket.close(); } catch (IOException ignored) {}
            if (id != null) log("❌ " + id + " se desconectó.");
        }
    }

    // ─── main ───────────────────────────────────────────────────────────────────
    public static void main(String[] args) {
        // Look & feel del sistema
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}

        SwingUtilities.invokeLater(Servidor::new);
    }
}