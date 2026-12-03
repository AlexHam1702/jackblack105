package jackblack105;

import java.io.Serializable;
import java.util.List;

public class NetworkMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Type {
        JOIN,           // Client -> Host: player joins lobby with a name
        LOBBY_UPDATE,   // Host -> Clients: updated list of connected player names
        START_GAME,     // Host -> Clients: transition from lobby to game table
        BET,            // Client -> Host: player submits their bet
        HIT,            // Client -> Host
        STAND,          // Client -> Host
        SPLIT,          // Client -> Host
        ASSURANCE,      // Client -> Host
        STATE_UPDATE    // Host -> Clients: full synced table state
        ROUND_RESULTS,  // Host -> Clients: show results overlay
        NEW_ROUND,      // Host -> Clients: start next betting phase
        GAME_OVER       // Host -> Clients: all players eliminated
    }

    public Type type;
    public String playerName;
    public int betAmount;

    // Full game state fields (used for STATE_UPDATE)
    public List<Player> players;
    public Player croupier;
    public int currentPlayerIndex;
    public String statusMessage;

    public NetworkMessage(Type type) {
        this.type = type;
    }

    public NetworkMessage(Type type, String playerName) {
        this.type = type;
        this.playerName = playerName;
    }

    public NetworkMessage(Type type, String playerName, int betAmount) {
        this.type = type;
        this.playerName = playerName;
        this.betAmount = betAmount;
    }
}