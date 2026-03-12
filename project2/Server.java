import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.List;

public class Server extends JFrame {
    private static final int PORT = 1235;
    private ServerSocket serverSocket;
    private Map<String, JProgressBar> progressBars = new HashMap<>();
    private Map<String, Integer> progressValues = new HashMap<>();
    private DefaultTableModel tableModel;
    private JTable table;
    private JPanel progressPanel;
    private List<ClientHandler> clients = new ArrayList<>();
    private boolean raceStarted = false;

    public Server() {
        setTitle("Carrera de Caballos - Servidor");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));

        progressPanel = new JPanel();
        progressPanel.setLayout(new BoxLayout(progressPanel, BoxLayout.Y_AXIS));
        mainPanel.add(new JScrollPane(progressPanel));

        String[] columnNames = {"Caballo", "Progreso", "Estado"};
        tableModel = new DefaultTableModel(columnNames, 0);
        table = new JTable(tableModel);
        mainPanel.add(new JScrollPane(table));

        add(mainPanel);

        setVisible(true);

        new Thread(this::startServer).start();
    }

    private void startServer() {
        try {
            serverSocket = new ServerSocket(PORT);
            System.out.println("Servidor iniciado en puerto " + PORT);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                ClientHandler clientHandler = new ClientHandler(clientSocket);
                clients.add(clientHandler);
                clientHandler.start();
                if (clients.size() >= 3 && !raceStarted) {
                    raceStarted = true;
                    broadcast("START");
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void broadcast(String message) {
        for (ClientHandler client : clients) {
            client.sendMessage(message);
        }
    }

    private void updateProgress(String horseName, int progress) {
        SwingUtilities.invokeLater(() -> {
            progressValues.put(horseName, progress);
            if (!progressBars.containsKey(horseName)) {
                JProgressBar pb = new JProgressBar(0, 100);
                pb.setStringPainted(true);
                pb.setString(horseName + ": " + progress + "%");
                progressBars.put(horseName, pb);
                progressPanel.add(pb);
                progressPanel.revalidate();
                progressPanel.repaint();

                tableModel.addRow(new Object[]{horseName, progress + "%", progress >= 100 ? "Terminado" : "Corriendo"});
            } else {
                JProgressBar pb = progressBars.get(horseName);
                pb.setValue(progress);
                pb.setString(horseName + ": " + progress + "%");
                for (int i = 0; i < tableModel.getRowCount(); i++) {
                    if (tableModel.getValueAt(i, 0).equals(horseName)) {
                        tableModel.setValueAt(progress + "%", i, 1);
                        tableModel.setValueAt(progress >= 100 ? "Terminado" : "Corriendo", i, 2);
                        break;
                    }
                }
            }
            if (progress >= 100) {
                broadcast("WINNER:" + horseName);
            }
        });
    }

    private class ClientHandler extends Thread {
        private Socket socket;
        private BufferedReader in;
        private PrintWriter out;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void sendMessage(String message) {
            if (out != null) {
                out.println(message);
            }
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);
                String message;
                while ((message = in.readLine()) != null) {
                    String[] parts = message.split(":");
                    if (parts.length == 2) {
                        String horseName = parts[0];
                        int progress = Integer.parseInt(parts[1]);
                        updateProgress(horseName, progress);
                    }
                }
            } catch (IOException e) {
                System.out.println("Cliente desconectado");
            }
        }
    }

    public static void main(String[] args) {
        new Server();
    }
}