A5 - Simulación de Apuestas en una Carrera de Caballos con Servidor Multihilo y Socket

5 de 11

Descripción
Entrega
Actividad
A5 - Simulación de Apuestas en una Carrera de Caballos con Servidor Multihilo y Socket

Detalle
Inicia:

09/mar/2026 - 00:00 hrs

Termina:

14/mar/2026 - 23:45 hrs

Valor:

10

Prerrequisitos

---

Descripción
Actividad: Simulación de Apuestas en una Carrera de Caballos con Servidor Multihilo y Sockets


Objetivo
Desarrollar un servidor multihilo con sockets para gestionar una simulación de carreras de caballos, donde cada cliente representa un caballo y avanza en la carrera pulsando una tecla en su computadora. El servidor gestionará la comunicación entre los clientes y mostrará el progreso de la carrera en una interfaz gráfica.

Requisitos del Proyecto

Servidor
Gestión de Conexiones: Deberá aceptar múltiples clientes (caballos) y manejar cada uno en un hilo independiente.
Notificación de Inicio: Cuando haya al menos 3 jugadores conectados, el servidor enviará una notificación para comenzar la carrera.
Recepción de Eventos: Capturará la pulsación de teclas de cada cliente y actualizará el estado del caballo correspondiente.
Interfaz Gráfica: Mostrará el avance de cada caballo en la carrera mediante barras de progreso.
Detección de Ganador: Cuando un caballo llegue a la meta, el servidor notificará a todos los jugadores y finalizará la carrera.
Cliente
Conexión al Servidor: Cada cliente se conectará al servidor y recibirá su identificación como un caballo en la carrera.
Envío de Avance: Cada cliente pulsará una tecla para avanzar y enviará su progreso al servidor. Además el cliente debera llevar un registro del numero de pulsaciones enviadas al servidor, este mecanismo servirá para validar los datos contra el servidor.
Recepción de Notificaciones: Recibirá mensajes del servidor sobre el inicio de la carrera y el ganador.
Especificaciones Técnicas (sugeridas)
Lenguaje de Programación: Java (recomendado por su manejo de sockets y GUI con Swing o JavaFX).
Comunicación: Protocolo TCP.
Interfaz Gráfica (Servidor): Utilizar JProgressBar de Swing para mostrar la carrera en tiempo real.
Hilos: Uso de Thread o ExecutorService para manejar múltiples clientes.
Sincronización: Uso de synchronized o ConcurrentHashMap para manejar las actualizaciones del estado de la carrera.
Flujo de la Aplicación
Inicio del Servidor: Se inicia el servidor y espera conexiones de clientes.
Conexión de Clientes: Cada cliente que se conecta recibe una identificación de caballo.
Inicio de la Carrera: Cuando hay al menos 3 clientes conectados, el servidor envía una señal de inicio.
Competencia: Los clientes envían avances al servidor con cada pulsación de tecla.
Visualización del Progreso: El servidor actualiza la interfaz gráfica con los avances de cada caballo.
Finalización: Cuando un caballo alcanza la meta, el servidor notifica a todos los jugadores quién ha ganado.
Entrega y Evaluación
Subir por equipo un archivo PDF que contenga:

Capturas de pantalla de la interfaz gráfica del servidor en ejecución.
Registro de las conexiones y mensajes intercambiados.
Explicación del manejo de hilos y sincronización en la implementación.

Archivos adjuntos

File Icon
Servidor Sockets Multihilo.pdf

153.22 KB

09/mar/2026 - 00:00 hrs

Descargar
Ver en línea
