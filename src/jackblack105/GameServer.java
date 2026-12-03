package jackblack105;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import javafx.application.Platform;

public class GameServer {
    public static final int PORT = 5555;

    private ServerSocket serverSocket;
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private Consumer<NetworkMessage> onMessageReceived;
    private boolean running = false;

    public void setOnMessageReceived(Consumer<NetworkMessage> listener) {
        this.onMessageReceived = listener;
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(PORT);
        running = true;

        Thread acceptThread = new Thread(() -> {
            while (running) {
                try {
                    Socket socket = serverSocket.accept();
                    if (clients.size() >= 3) {
                        socket.close(); // Max 3 players
                        continue;
                    }
                    ClientHandler handler = new ClientHandler(socket);
                    clients.add(handler);
                    new Thread(handler).start();
                } catch (IOException e) {
                    if (running) e.printStackTrace();
                }
            }
        });
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    public void broadcast(NetworkMessage message) {
        for (ClientHandler client : clients) {
            client.send(message);
        }
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
            for (ClientHandler client : clients) {
                client.close();
            }
            clients.clear();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Finds the Host's actual local Wi-Fi IPv4 address (e.g. 192.168.1.42)
    public static String getLocalWifiIP() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp()) continue;

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "127.0.0.1";
    }

    private class ClientHandler implements Runnable {
        private final Socket socket;
        private ObjectOutputStream out;
        private ObjectInputStream in;

        public ClientHandler(Socket socket) throws IOException {
            this.socket = socket;
            // Always create ObjectOutputStream BEFORE ObjectInputStream to avoid deadlock
            this.out = new ObjectOutputStream(socket.getOutputStream());
            this.out.flush();
            this.in = new ObjectInputStream(socket.getInputStream());
        }

        @Override
        public void run() {
            try {
                while (running) {
                    NetworkMessage msg = (NetworkMessage) in.readObject();
                    if (onMessageReceived != null) {
                        Platform.runLater(() -> onMessageReceived.accept(msg));
                    }
                }
            } catch (Exception e) {
                clients.remove(this);
            }
        }

        public synchronized void send(NetworkMessage msg) {
            try {
                out.reset(); // Critical: clears Java's object cache so updated Player hands are sent fresh
                out.writeObject(msg);
                out.flush();
            } catch (IOException e) {
                clients.remove(this);
            }
        }

        public void close() {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }
}