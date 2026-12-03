package jackblack105;

import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class LobbyController {

    @FXML private VBox setupBox;
    @FXML private VBox waitingBox;
    @FXML private TextField pseudoField;
    @FXML private TextField ipField;
    @FXML private Label ipDisplayLabel;
    @FXML private ListView<String> playersListView;
    @FXML private Button btnStartGame;
    @FXML private Label statusLabel;

    private GameServer server; // Only non-null on the Host
    private GameClient client;
    private String localPlayerName;
    private final List<Player> lobbyPlayers = new ArrayList<>();

    @FXML
    private void handleHost() {
        String pseudo = pseudoField.getText().trim();
        if (pseudo.isEmpty()) {
            statusLabel.setText("Veuillez entrer un pseudo.");
            return;
        }
        this.localPlayerName = pseudo;

        try {
            // 1. Start the server
            server = new GameServer();
            server.setOnMessageReceived(this::onServerMessage);
            server.start();

            // 2. Connect the Host as a local client
            connectAsClient("127.0.0.1", pseudo);

            // 3. Show the Host's Wi-Fi IP and Start button
            ipDisplayLabel.setText("Votre IP Wi-Fi : " + GameServer.getLocalWifiIP());
            btnStartGame.setVisible(true);
            btnStartGame.setManaged(true);
            showWaitingRoom();

        } catch (Exception e) {
            statusLabel.setText("Erreur lors du démarrage du serveur : " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    private void handleJoin() {
        String pseudo = pseudoField.getText().trim();
        String ip = ipField.getText().trim();

        if (pseudo.isEmpty() || ip.isEmpty()) {
            statusLabel.setText("Veuillez entrer votre pseudo et l'IP de l'hôte.");
            return;
        }
        this.localPlayerName = pseudo;

        try {
            connectAsClient(ip, pseudo);
            ipDisplayLabel.setText("Connecté à " + ip + " — En attente de l'hôte...");
            showWaitingRoom();
        } catch (Exception e) {
            statusLabel.setText("Impossible de se connecter à " + ip + " (vérifiez le Wi-Fi / pare-feu).");
        }
    }

    private void connectAsClient(String ip, String pseudo) throws Exception {
        client = new GameClient();
        client.setOnMessageReceived(this::onClientMessage);
        client.connect(ip, GameServer.PORT);
        client.send(new NetworkMessage(NetworkMessage.Type.JOIN, pseudo));
    }

    private void showWaitingRoom() {
        statusLabel.setText("");
        setupBox.setVisible(false);
        setupBox.setManaged(false);
        waitingBox.setVisible(true);
        waitingBox.setManaged(true);
    }

    // --- SERVER SIDE: Handles incoming JOIN messages ---
    private void onServerMessage(NetworkMessage msg) {
        if (msg.type == NetworkMessage.Type.JOIN) {
            if (lobbyPlayers.size() < 3) {
                lobbyPlayers.add(new Player(msg.playerName, 1000));

                NetworkMessage update = new NetworkMessage(NetworkMessage.Type.LOBBY_UPDATE);
                update.players = new ArrayList<>(lobbyPlayers);
                server.broadcast(update);
            }
        }
    }

    // --- CLIENT SIDE: Updates the waiting room or launches the game ---
    private void onClientMessage(NetworkMessage msg) {
        if (msg.type == NetworkMessage.Type.LOBBY_UPDATE) {
            playersListView.getItems().clear();
            for (Player p : msg.players) {
                playersListView.getItems().add(p.getNom() + " (1000 jetons)");
            }
        } else if (msg.type == NetworkMessage.Type.START_GAME) {
            lancerTableReseau(msg.players);
        }
    }

    @FXML
    private void handleStartGame() {
        if (server == null || lobbyPlayers.isEmpty()) return;

        NetworkMessage startMsg = new NetworkMessage(NetworkMessage.Type.START_GAME);
        startMsg.players = new ArrayList<>(lobbyPlayers);
        server.broadcast(startMsg);
    }

    private void lancerTableReseau(List<Player> players) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("gameLayout.fxml"));
            Parent gameRoot = loader.load();

            GameController controller = loader.getController();
            // Next step: we will add initMultiplayerData(...) to GameController
            controller.initData(players);

            setupBox.getScene().setRoot(gameRoot);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void handleBack() {
        if (client != null) client.disconnect();
        if (server != null) server.stop();

        try {
            Parent menuRoot = FXMLLoader.load(getClass().getResource("layout.fxml"));
            setupBox.getScene().setRoot(menuRoot);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}