
package E5;
import java.io.*;
import java.net.*;
public class Client {
private static final String _IP_SERVIDOR = "127.0.0.1";
private static final int _PUERTO = 1234;
private static final int _TIMEOUT = 3000;
public static void main(String[] args) throws IOException {
// Determinado en el socket del cliente
Socket socket = new Socket();
// Establezca el tiempo de espera de la conexión en 3000 ms
socket.setSoTimeout(_TIMEOUT);
// Conéctese al servidor local, el número de puerto es 2000 y el tiempo de
// espera es 3000
socket.connect(new InetSocketAddress(InetAddress.getByName(_IP_SERVIDOR), _PUERTO),
_TIMEOUT);
System.out.println("Se ha iniciado la conexion al servidor");
System.out.println("Cliente IP: " + socket.getLocalAddress() + " Puerto: " +
socket.getLocalPort());
System.out.println("Servidor IP: " + socket.getInetAddress() + " Puerto: " +
socket.getPort());
try {
send(socket);
} catch (SocketException se) {
socket.close();
System.exit(0);
} catch (Exception e) {
e.printStackTrace();
System.out.println("Error de operación");
}
socket.close();
System.out.println("El cliente termina la conexion");
}
private static void send(Socket client) throws IOException {
// Flujo de entrada del teclado
InputStream in = System.in;
BufferedReader input = new BufferedReader(new InputStreamReader(in));
// flujo de salida de socket
OutputStream outputStream = client.getOutputStream();
PrintStream socketPrintStream = new PrintStream(outputStream);
// Obtener flujo de entrada de socket
InputStream inputStream = client.getInputStream();
BufferedReader socketBufferReader = new BufferedReader(new
InputStreamReader(inputStream));
boolean flag = true;
while (flag) {
// El teclado lee una línea
String str = input.readLine();
// Enviar al servidor
socketPrintStream.println(str);
// Leer una línea del servidor
String echo = socketBufferReader.readLine();
if (echo.equalsIgnoreCase("bye")) {
flag = false;
break;
} else
System.out.println(echo);
}
outputStream.close();
socketBufferReader.close();
inputStream.close();
socketBufferReader.close();
}
}