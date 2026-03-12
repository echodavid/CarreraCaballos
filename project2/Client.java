import java.io.*;
import java.net.*;
import java.util.Scanner;

public class Client {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 1235;
    private String horseName;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private boolean raceStarted = false;
    private int progress = 0;
    private int keyPresses = 0;

    public Client(String horseName) {
        this.horseName = horseName;
    }

    public void start() {
        try {
            socket = new Socket(SERVER_IP, SERVER_PORT);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            // Start thread to read messages from server
            new Thread(this::readMessages).start();

            // Wait for start signal
            while (!raceStarted) {
                Thread.sleep(100);
            }

            System.out.println("Carrera iniciada! Simulando pulsaciones.");

            while (progress < 100) {
                Thread.sleep(500 + new java.util.Random().nextInt(1000)); // Simula tiempo entre pulsaciones
                keyPresses++;
                progress++;
                out.println(horseName + ":" + progress);
                System.out.println("Avance enviado. Progreso: " + progress + "%, Pulsaciones: " + keyPresses);
            }

        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }
    }

    private void readMessages() {
        try {
            String message;
            while ((message = in.readLine()) != null) {
                if ("START".equals(message)) {
                    raceStarted = true;
                } else if (message.startsWith("WINNER:")) {
                    String winner = message.substring(7);
                    System.out.println("¡Ganador: " + winner + "!");
                    if (winner.equals(horseName)) {
                        System.out.println("¡Tu caballo ganó!");
                    }
                    break;
                }
            }
        } catch (IOException e) {
            System.out.println("Conexión cerrada.");
        }
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Uso: java Client <nombre_del_caballo>");
            return;
        }
        String horseName = args[0];
        new Client(horseName).start();
    }
}