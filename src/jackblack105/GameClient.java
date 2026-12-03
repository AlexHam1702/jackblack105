package jackblack105;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.function.Consumer;
import javafx.application.Platform;

public class GameClient {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private Consumer<NetworkMessage> onMessageReceived;
    private boolean connected = false;

    public void setOnMessageReceived(Consumer<NetworkMessage> listener) {
        this.onMessageReceived = listener;
    }

    public void connect(String hostIp, int port) throws IOException {
        socket = new Socket(hostIp, port);
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
        connected = true;

        Thread listenThread = new Thread(() -> {
            try {
                while (connected) {
                    NetworkMessage msg = (NetworkMessage) in.readObject();
                    if (onMessageReceived != null) {
                        Platform.runLater(() -> onMessageReceived.accept(msg));
                    }
                }
            } catch (Exception e) {
                connected = false;
            }
        });
        listenThread.setDaemon(true);
        listenThread.start();
    }

    public synchronized void send(NetworkMessage msg) {
        if (!connected) return;
        try {
            out.reset();
            out.writeObject(msg);
            out.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void disconnect() {
        connected = false;
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {}
    }
}