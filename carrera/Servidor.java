package carrera;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class Servidor extends JFrame {

    // ─── Constantes ─────────────────────────────────────────────────────────────
    private static final int PUERTO        = 1234;
    private static final int META          = 100;
    private static final int MIN_JUGADORES = 3;

    // ─── Colores ─────────────────────────────────────────────────────────────────
    private static final Color BG       = new Color(0x1A1A2E);
    private static final Color PANEL_BG = new Color(0x16213E);
    private static final Color GOLD     = new Color(0xFFD700);
    private static final Color GREEN    = new Color(0x00FF88);
    private static final Color[] COLORES = {
        new Color(0xFF6B6B), new Color(0x4ECDC4), new Color(0x45B7D1),
        new Color(0x96CEB4), new Color(0xFFEAA7), new Color(0xDDA0DD),
        new Color(0x98D8C8), new Color(0xF7DC6F)
    };
    private static final String[] EMOJIS = {"🐴","🦄","🐎","🏇","🎠","🐻","🦊","🐯"};

    // ─── Estado ──────────────────────────────────────────────────────────────────
    private final ConcurrentHashMap<String, HorseStat>   caballos  = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<ManejadorCliente> clientes  = new CopyOnWriteArrayList<>();
    private final AtomicBoolean carreraActiva    = new AtomicBoolean(false);
    private final AtomicBoolean ganadorDeclarado = new AtomicBoolean(false);
    private final AtomicInteger readyCount       = new AtomicInteger(0);
    private int contadorCaballos = 0;

    // ─── GUI ─────────────────────────────────────────────────────────────────────
    private JPanel        panelCarrera;
    private JLabel        lblEstado;
    private JLabel        lblContador;
    private DefaultTableModel tableModel;

    // ─── Constructor ─────────────────────────────────────────────────────────────
    public Servidor() {
        super("🏇 Servidor — Carrera de Caballos");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(920, 720);
        setLocationRelativeTo(null);
        construirGUI();
        setVisible(true);
        iniciarServidor();
    }

    // ─── GUI ─────────────────────────────────────────────────────────────────────
    private void construirGUI() {
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(8, 8));

        // Header
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(PANEL_BG);
        top.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JLabel titulo = new JLabel("🏆 CARRERA DE CABALLOS — SERVIDOR", SwingConstants.CENTER);
        titulo.setFont(new Font("Monospaced", Font.BOLD, 20));
        titulo.setForeground(GOLD);

        JPanel infoRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 4));
        infoRow.setOpaque(false);
        lblEstado   = mkLabel("⏳ Esperando jugadores...", 0xFFB347);
        lblContador = mkLabel("Conectados: 0 / " + MIN_JUGADORES, 0x4ECDC4);
        infoRow.add(lblEstado);
        infoRow.add(lblContador);

        top.add(titulo, BorderLayout.CENTER);
        top.add(infoRow, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // Panel pista (barras de progreso)
        panelCarrera = new JPanel();
        panelCarrera.setLayout(new BoxLayout(panelCarrera, BoxLayout.Y_AXIS));
        panelCarrera.setBackground(BG);
        panelCarrera.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

        JScrollPane scrollPista = new JScrollPane(panelCarrera);
        scrollPista.getViewport().setBackground(BG);
        scrollPista.setBorder(tituledBorder("  🏁 PISTA  ", GOLD));

        // Tabla de log
        String[] cols = {"Hora", "Caballo (IP)", "Progreso", "Pulsaciones", "Modo"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(tableModel);
        tabla.setBackground(new Color(0x0D0D1A));
        tabla.setForeground(GREEN);
        tabla.setFont(new Font("Monospaced", Font.PLAIN, 12));
        tabla.setGridColor(new Color(0x333344));
        tabla.getTableHeader().setBackground(new Color(0x16213E));
        tabla.getTableHeader().setForeground(GOLD);
        tabla.getTableHeader().setFont(new Font("Monospaced", Font.BOLD, 12));
        tabla.setRowHeight(22);

        JScrollPane scrollTabla = new JScrollPane(tabla);
        scrollTabla.setPreferredSize(new Dimension(920, 180));
        scrollTabla.setBorder(tituledBorder("  📋 LOG DE EVENTOS  ", GREEN));

        // Split vertical
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scrollPista, scrollTabla);
        split.setDividerLocation(420);
        split.setBackground(BG);
        split.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        add(split, BorderLayout.CENTER);
    }

    private JLabel mkLabel(String txt, int color) {
        JLabel l = new JLabel(txt);
        l.setFont(new Font("Monospaced", Font.BOLD, 13));
        l.setForeground(new Color(color));
        return l;
    }

    private TitledBorder tituledBorder(String titulo, Color color) {
        return BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(color, 2),
            titulo, TitledBorder.LEFT, TitledBorder.TOP,
            new Font("Monospaced", Font.BOLD, 13), color);
    }

    // ─── Servidor socket ─────────────────────────────────────────────────────────
    private void iniciarServidor() {
        new Thread(() -> {
            try {
                ServerSocket ss = new ServerSocket(PUERTO, 50,
                    InetAddress.getByName("0.0.0.0"));
                logTabla("—", "Servidor iniciado en puerto " + PUERTO, "—", "—", "—");
                while (!ss.isClosed()) {
                    try {
                        Socket cliente = ss.accept();
                        ManejadorCliente mc = new ManejadorCliente(cliente);
                        clientes.add(mc);
                        new Thread(mc, "Cliente-" + cliente.getInetAddress()).start();
                    } catch (SocketException ignored) { break; }
                }
            } catch (IOException e) {
                logTabla("—", "Error al iniciar: " + e.getMessage(), "—", "—", "—");
            }
        }, "Servidor-Principal").start();
    }

    // ─── Registrar caballo ───────────────────────────────────────────────────────
    private synchronized String registrarCaballo(ManejadorCliente mc, String ip) {
        int idx = contadorCaballos % EMOJIS.length;
        // Nombre visible: emoji + número (la IP va solo en el log)
        String id = EMOJIS[idx] + " Caballo-" + (contadorCaballos + 1);
        contadorCaballos++;

        HorseStat stat = new HorseStat(id, EMOJIS[idx], COLORES[idx], ip);
        caballos.put(id, stat);
        mc.setId(id);

        SwingUtilities.invokeLater(() -> agregarFilaCaballo(stat));
        actualizarContador();
        logTabla(ahora(), id + " (" + ip + ")", "0%", "0", "—");
        return id;
    }

    private void agregarFilaCaballo(HorseStat stat) {
        JPanel fila = new JPanel(new BorderLayout(10, 0));
        fila.setOpaque(false);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        fila.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

        JLabel lbl = new JLabel(stat.id, SwingConstants.LEFT);
        lbl.setFont(new Font("Monospaced", Font.BOLD, 13));
        lbl.setForeground(stat.color);
        lbl.setPreferredSize(new Dimension(190, 40));
        stat.etiqueta = lbl;

        JProgressBar bar = new JProgressBar(0, META);
        bar.setStringPainted(true);
        bar.setString("0%");
        bar.setForeground(stat.color);
        bar.setBackground(new Color(0x2D2D44));
        bar.setBorder(BorderFactory.createLineBorder(stat.color.darker(), 1));
        bar.setFont(new Font("Monospaced", Font.BOLD, 12));
        stat.barra = bar;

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

    // ─── Inicio de carrera ───────────────────────────────────────────────────────
    private synchronized void marcarReady(String id) {
        int r = readyCount.incrementAndGet();
        logTabla(ahora(), id, "READY", "—", "—");
        // Iniciar cuando TODOS los conectados estén listos (y haya mínimo MIN_JUGADORES)
        if (r >= caballos.size() && caballos.size() >= MIN_JUGADORES && !carreraActiva.get()) {
            iniciarCarrera();
        }
    }

    private void iniciarCarrera() {
        carreraActiva.set(true);
        logTabla(ahora(), "SERVIDOR", "INICIO con " + caballos.size() + " caballos", "—", "—");
        SwingUtilities.invokeLater(() -> {
            lblEstado.setText("🏁 ¡CARRERA EN CURSO!");
            lblEstado.setForeground(new Color(0x39FF14));
        });
        broadcast("START");
    }

    // ─── Actualizar progreso ─────────────────────────────────────────────────────
    private void actualizarProgreso(String id, int progreso, int pulsaciones, String modo) {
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

        logTabla(ahora(), id, progreso + "%", String.valueOf(pulsaciones), modo);

        if (progreso >= META && ganadorDeclarado.compareAndSet(false, true)) {
            declararGanador(id, pulsaciones);
        }
    }

    // ─── Ganador ─────────────────────────────────────────────────────────────────
    private void declararGanador(String id, int pulsaciones) {
        carreraActiva.set(false);
        broadcast("WIN:" + id + ":" + pulsaciones);
        logTabla(ahora(), id, "🏆 GANADOR", String.valueOf(pulsaciones), "—");
        SwingUtilities.invokeLater(() -> {
            lblEstado.setText("🏆 Ganó: " + id);
            lblEstado.setForeground(GOLD);
            HorseStat stat = caballos.get(id);
            if (stat != null && stat.etiqueta != null)
                stat.etiqueta.setText("🥇 " + stat.id);
        });
    }

    // ─── Utilidades ──────────────────────────────────────────────────────────────
    private void broadcast(String msg) {
        for (ManejadorCliente mc : clientes) mc.enviar(msg);
    }

    private void actualizarContador() {
        SwingUtilities.invokeLater(() ->
            lblContador.setText("Conectados: " + caballos.size() + " / " + MIN_JUGADORES));
    }

    private void logTabla(String hora, String caballo, String progreso, String puls, String modo) {
        SwingUtilities.invokeLater(() ->
            tableModel.addRow(new Object[]{hora, caballo, progreso, puls, modo}));
    }

    private String ahora() {
        java.time.LocalTime t = java.time.LocalTime.now();
        return String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
    }

    // ─── HorseStat ───────────────────────────────────────────────────────────────
    static class HorseStat {
        final String id, emoji, ip;
        final Color  color;
        AtomicInteger progreso    = new AtomicInteger(0);
        AtomicInteger pulsaciones = new AtomicInteger(0);
        JProgressBar  barra;
        JLabel        etiqueta;
        JLabel        lblPulsaciones;

        HorseStat(String id, String emoji, Color color, String ip) {
            this.id    = id;
            this.emoji = emoji;
            this.color = color;
            this.ip    = ip;
        }
    }

    // ─── ManejadorCliente ────────────────────────────────────────────────────────
    private class ManejadorCliente implements Runnable {
        private final Socket socket;
        private PrintWriter  salida;
        private String       id;
        private boolean      activo = true;

        ManejadorCliente(Socket socket) { this.socket = socket; }
        void setId(String id)          { this.id = id; }
        void enviar(String msg)        { if (salida != null) salida.println(msg); }

        @Override
        public void run() {
            try {
                salida = new PrintWriter(
                    new BufferedWriter(new OutputStreamWriter(socket.getOutputStream())), true);
                BufferedReader entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

                // Obtener IP del cliente
                String ip = socket.getInetAddress().getHostAddress();
                String idAsignado = registrarCaballo(this, ip);
                enviar("ID:" + idAsignado);

                // Si la carrera ya arrancó (conexión tardía)
                if (carreraActiva.get()) enviar("START");

                String linea;
                while (activo && (linea = entrada.readLine()) != null) {
                    procesarMensaje(linea.trim());
                }
            } catch (SocketException ignored) {
            } catch (IOException e) {
                logTabla(ahora(), String.valueOf(id), "Error: " + e.getMessage(), "—", "—");
            } finally {
                desconectar();
            }
        }

        private void procesarMensaje(String msg) {
            // READY:<id>
            if (msg.startsWith("READY:")) {
                marcarReady(id);

            // AVANCE:<id>:<progreso>:<pulsaciones>:<modo>
            } else if (msg.startsWith("AVANCE:")) {
                String[] p = msg.split(":");
                if (p.length >= 5) {
                    try {
                        int    prog  = Integer.parseInt(p[2]);
                        int    puls  = Integer.parseInt(p[3]);
                        String modo  = p[4];
                        actualizarProgreso(id, Math.min(prog, META), puls, modo);
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        private void desconectar() {
            activo = false;
            clientes.remove(this);
            try { socket.close(); } catch (IOException ignored) {}
            if (id != null) logTabla(ahora(), id, "DESCONECTADO", "—", "—");
        }
    }

    // ─── main ────────────────────────────────────────────────────────────────────
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(Servidor::new);
    }
}