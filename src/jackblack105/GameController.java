package jackblack105;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class GameController {

    @FXML private VBox dealerArea;
    @FXML private HBox playersContainer;
    @FXML private Button btnTirer;
    @FXML private Button btnRester;
    @FXML private Button btnAssurance;
    @FXML private Button btnSplit;
    @FXML private StackPane deckVisual;

    private boolean carteCroupierRevelee = false;
    private List<Player> players;
    private int currentPlayerIndex = 0;
    private Deck deck;
    private Player croupier;
    private final Map<String, Image> cacheImages = new HashMap<>();

    private boolean isMultiplayer = false;
    private GameServer server; // Non-null only on the Host
    private GameClient client;
    private String localPlayerName;
    private Map<String, Integer> pendingBets = new HashMap<>();
    private VBox activeOverlay = null;
    private Set<String> cartesAnimees = new HashSet<>();

    private ImageView creerImageCarte(String cheminRelatif) {
        Image img = cacheImages.computeIfAbsent(cheminRelatif, path -> {
            InputStream stream = getClass().getResourceAsStream(path);
            if (stream == null) {
                System.err.println("Image introuvable : " + path);
                return null;
            }
            return new Image(stream);
        });

        ImageView imageView = new ImageView(img);
        imageView.setFitWidth(75);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        return imageView;
    }

    public void initData(List<Player> selectedPlayers) {
        this.isMultiplayer = false;
        this.players = selectedPlayers;
        this.deck = new Deck();
        this.croupier = new Player("Croupier", 0);
        this.currentPlayerIndex = 0;

        buildPlayersUI();
        buildDealerUI();

        Platform.runLater(this::demanderMises);
    }

    public void initMultiplayerData(List<Player> selectedPlayers, GameServer server, GameClient client, String localPlayerName) {
        this.isMultiplayer = true;
        this.server = server;
        this.client = client;
        this.localPlayerName = localPlayerName;
        this.players = selectedPlayers;
        this.deck = new Deck();
        this.croupier = new Player("Croupier", 0);
        this.currentPlayerIndex = 0;

        if (this.server != null) {
            this.server.setOnMessageReceived(this::onServerMessage);
        }
        this.client.setOnMessageReceived(this::onClientMessage);

        buildPlayersUI();
        buildDealerUI();

        Platform.runLater(this::demanderMises);
    }

    // --- HOST SIDE: Validates actions, updates state, and broadcasts ---
    private void onServerMessage(NetworkMessage msg) {
        if (msg.type == NetworkMessage.Type.BET) {
            pendingBets.put(msg.playerName, msg.betAmount);
            if (pendingBets.size() >= players.size()) {
                for (Player p : players) {
                    p.miser(pendingBets.getOrDefault(p.getNom(), 10));
                }
                pendingBets.clear();
                demarrerManche();
            }
            return;
        }

        if (currentPlayerIndex >= players.size()) return;
        Player active = players.get(currentPlayerIndex);
        if (!active.getNom().equals(msg.playerName)) return;

        switch (msg.type) {
            case HIT:       executerHit(); break;
            case STAND:     executerStand(); break;
            case SPLIT:     executerSplit(); break;
            case ASSURANCE: executerAssurance(); break;
            default: break;
        }
    }

    // --- CLIENT SIDE: Receives synced state and redraws the UI ---
    private void onClientMessage(NetworkMessage msg) {
        switch (msg.type) {
            case STATE_UPDATE:
                fermerOverlayActif();
                this.players = msg.players;
                this.croupier = msg.croupier;
                this.currentPlayerIndex = msg.currentPlayerIndex;
                buildPlayersUI();
                buildDealerUI();
                updateActivePlayerUI();
                break;

            case ROUND_RESULTS:
                this.players = msg.players;
                this.croupier = msg.croupier;
                buildPlayersUI();
                afficherOverlayResultats(msg.statusMessage);
                break;

            case NEW_ROUND:
                fermerOverlayActif();
                this.players = msg.players;
                this.croupier = msg.croupier;
                this.currentPlayerIndex = 0;
                this.cartesAnimees.clear();
                this.carteCroupierRevelee = false;
                buildPlayersUI();
                buildDealerUI();
                demanderMises();
                break;

            case GAME_OVER:
                fermerOverlayActif();
                afficherFinDePartie();
                break;

            default:
                break;
        }
    }

    private void broadcastState() {
        if (!isMultiplayer || server == null) return;
        NetworkMessage state = new NetworkMessage(NetworkMessage.Type.STATE_UPDATE);
        state.players = new ArrayList<>(players);
        state.croupier = croupier;
        state.currentPlayerIndex = currentPlayerIndex;
        server.broadcast(state);
    }

    private void fermerOverlayActif() {
        if (activeOverlay != null) {
            getGameStack().getChildren().remove(activeOverlay);
            activeOverlay = null;
        }
    }

    private void animerCarte(Node cardNode) {
        cardNode.setOpacity(0);

        Platform.runLater(() -> {
            if (cardNode.getScene() == null || deckVisual == null) {
                cardNode.setOpacity(1);
                return;
            }

            Bounds deckBounds = deckVisual.localToScene(deckVisual.getBoundsInLocal());
            Bounds cardBounds = cardNode.localToScene(cardNode.getBoundsInLocal());

            double deltaX = deckBounds.getMinX() - cardBounds.getMinX();
            double deltaY = deckBounds.getMinY() - cardBounds.getMinY();

            cardNode.setTranslateX(deltaX);
            cardNode.setTranslateY(deltaY);

            TranslateTransition slide = new TranslateTransition(Duration.millis(400), cardNode);
            slide.setFromX(deltaX);
            slide.setFromY(deltaY);
            slide.setToX(0);
            slide.setToY(0);

            FadeTransition fade = new FadeTransition(Duration.millis(250), cardNode);
            fade.setFromValue(0.0);
            fade.setToValue(1.0);

            new ParallelTransition(slide, fade).play();
        });
    }

    private void animerRetournement(Node cardNode) {
        ScaleTransition flip = new ScaleTransition(Duration.millis(250), cardNode);
        flip.setFromX(0.0);
        flip.setToX(1.0);
        flip.play();
    }

    private void demanderMises() {
        VBox overlay = new VBox(20);
        overlay.setStyle("-fx-background-color: rgba(0, 0, 0, 0.85); -fx-alignment: center; -fx-padding: 50;");

        Label titre = new Label("Phase de Mise");
        titre.setStyle("-fx-text-fill: gold; -fx-font-size: 36px; -fx-font-weight: bold;");

        Label erreurLabel = new Label("");
        erreurLabel.setStyle("-fx-text-fill: #ff5252; -fx-font-size: 16px; -fx-font-weight: bold;");

        VBox champsMises = new VBox(15);
        champsMises.setStyle("-fx-alignment: center;");

        Map<Player, TextField> inputs = new HashMap<>();

        for (Player p : players) {
            if (isMultiplayer && !p.getNom().equals(localPlayerName)) {
                continue;
            }
            HBox ligne = new HBox(15);
            ligne.setStyle("-fx-alignment: center;");

            Label infoJoueur = new Label(p.getNom() + " (Solde : " + p.getPorteMonnaie() + ") :");
            infoJoueur.setStyle("-fx-text-fill: white; -fx-font-size: 18px; -fx-min-width: 260;");

            TextField champMise = new TextField("10");
            champMise.setMaxWidth(120);
            champMise.setStyle("-fx-font-size: 16px;");

            inputs.put(p, champMise);
            ligne.getChildren().addAll(infoJoueur, champMise);
            champsMises.getChildren().add(ligne);
        }

        Button btnValider = new Button("Valider les mises");
        btnValider.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-background-color: #4CAF50; -fx-text-fill: white; -fx-padding: 10 25; -fx-background-radius: 5;");

        btnValider.setOnAction(e -> {
            // 1. Validate inputs first
            Map<Player, Integer> montantsValides = new HashMap<>();

            for (Player p : inputs.keySet()) {
                try {
                    int montant = Integer.parseInt(inputs.get(p).getText().trim());
                    if (montant <= 0 || montant > p.getPorteMonnaie()) {
                        erreurLabel.setText("Mise invalide pour " + p.getNom() + " (1 à " + p.getPorteMonnaie() + ").");
                        return;
                    }
                    montantsValides.put(p, montant);
                } catch (NumberFormatException ex) {
                    erreurLabel.setText("Veuillez entrer un nombre entier pour " + p.getNom() + ".");
                    return;
                }
            }

            // 2. Apply bets (Network vs Single-player)
            if (isMultiplayer) {
                Player localP = inputs.keySet().iterator().next();
                int montant = montantsValides.get(localP);
                btnValider.setDisable(true);
                erreurLabel.setStyle("-fx-text-fill: #4CAF50; -fx-font-size: 16px; -fx-font-weight: bold;");
                erreurLabel.setText("Mise envoyée ! En attente des autres joueurs...");
                client.send(new NetworkMessage(NetworkMessage.Type.BET, localPlayerName, montant));
            } else {
                for (Map.Entry<Player, Integer> entry : montantsValides.entrySet()) {
                    entry.getKey().miser(entry.getValue());
                }
                fermerOverlayActif();
                demarrerManche();
            }
        });

        overlay.getChildren().addAll(titre, champsMises, erreurLabel, btnValider);
        activeOverlay = overlay;
        getGameStack().getChildren().add(overlay);
        if (btnRetourMenu != null) btnRetourMenu.toFront();
    }

    private void demarrerManche() {
        for (int i = 0; i < 2; i++) {
            for (Player p : players) {
                p.ajouterCarte(deck.tirerCarte());
            }
            croupier.ajouterCarte(deck.tirerCarte());
        }

        buildPlayersUI();
        buildDealerUI();
        updateActivePlayerUI();

        verifierScoreActuel();
        broadcastState();
    }

    private void buildDealerUI() {
        dealerArea.getChildren().clear();

        boolean isDealerTurn = (currentPlayerIndex >= players.size());

        int scoreAffiche = 0;
        if (!croupier.getMain().isEmpty()) {
            scoreAffiche = isDealerTurn ? croupier.calculerScore() : croupier.getMain().get(0).getValeur();
        }

        Label nameLabel = new Label("Croupier - Score : " + scoreAffiche);
        nameLabel.setStyle("-fx-text-fill: white; -fx-font-size: 20px; -fx-font-weight: bold;");
        dealerArea.getChildren().add(nameLabel);

        HBox cardsBox = new HBox(10);
        cardsBox.setStyle("-fx-alignment: center; -fx-padding: 10;");

        for (int i = 0; i < croupier.getMain().size(); i++) {
            Carte carte = croupier.getMain().get(i);
            String chemin = (i == 1 && !isDealerTurn)
                    ? Carte.getCheminDos()
                    : carte.getCheminImage();

            ImageView cardView = creerImageCarte(chemin);
            cardsBox.getChildren().add(cardView);

            String cardKey = "dealer_" + i;
            if (!cartesAnimees.contains(cardKey)) {
                cartesAnimees.add(cardKey);
                animerCarte(cardView);
            } else if (i == 1 && isDealerTurn && !carteCroupierRevelee) {
                carteCroupierRevelee = true;
                animerRetournement(cardView);
            }
        }

        dealerArea.getChildren().add(cardsBox);
    }

    private StackPane getGameStack() {
        Scene scene = playersContainer.getScene();
        Parent currentRoot = scene.getRoot();

        if (currentRoot instanceof StackPane && "gameStack".equals(currentRoot.getId())) {
            return (StackPane) currentRoot;
        } else {
            StackPane stack = new StackPane(currentRoot);
            stack.setId("gameStack");
            scene.setRoot(stack);
            return stack;
        }
    }

    private void buildPlayersUI() {
        playersContainer.getChildren().clear();

        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            boolean estTourDuJoueur = (i == currentPlayerIndex);

            VBox playerBox = new VBox(10);
            playerBox.setStyle("-fx-border-color: white; -fx-padding: 10; -fx-alignment: center; -fx-min-width: 160;");

            Label nameLabel = new Label(p.getNom());
            nameLabel.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 16px;");

            Label moneyLabel = new Label("Jetons : " + p.getPorteMonnaie());
            moneyLabel.setStyle("-fx-text-fill: gold; -fx-font-size: 14px;");

            playerBox.getChildren().addAll(nameLabel, moneyLabel);

            if (p.getMiseAssurance() > 0) {
                Label assuranceLabel = new Label("Assurance : " + p.getMiseAssurance());
                assuranceLabel.setStyle("-fx-text-fill: #FFB74D; -fx-font-size: 13px; -fx-font-weight: bold;");
                playerBox.getChildren().add(assuranceLabel);
            }

            if (p.aSplit()) {
                HBox splitHandsBox = new HBox(15);
                splitHandsBox.setStyle("-fx-alignment: top-center;");

                VBox boxMain1 = creerBoiteMain(p.getNom() + "_1", "Main 1", p.getMain(), p.calculerScore(), estTourDuJoueur && p.getMainActive() == 1);
                VBox boxMain2 = creerBoiteMain(p.getNom() + "_2", "Main 2", p.getMain2(), p.calculerScoreMain2(), estTourDuJoueur && p.getMainActive() == 2);

                splitHandsBox.getChildren().addAll(boxMain1, boxMain2);
                playerBox.getChildren().add(splitHandsBox);
            } else {
                VBox boxMain1 = creerBoiteMain(p.getNom() + "_1", null, p.getMain(), p.calculerScore(), false);
                playerBox.getChildren().add(boxMain1);
            }

            playersContainer.getChildren().add(playerBox);
        }
    }

    private VBox creerBoiteMain(String handKey, String titre, List<Carte> cartes, int score, boolean surligner) {
        VBox box = new VBox(5);
        String bordure = surligner ? "-fx-border-color: yellow; -fx-border-width: 2; -fx-padding: 6;" : "-fx-padding: 6;";
        box.setStyle("-fx-alignment: center; " + bordure);

        if (titre != null) {
            Label titreLabel = new Label(titre);
            titreLabel.setStyle("-fx-text-fill: #CE93D8; -fx-font-weight: bold; -fx-font-size: 13px;");
            box.getChildren().add(titreLabel);
        }

        Label scoreLabel = new Label("Score : " + score);
        scoreLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        box.getChildren().add(scoreLabel);

        HBox cardsRow = new HBox(8);
        cardsRow.setStyle("-fx-alignment: center;");

        for (int idx = 0; idx < cartes.size(); idx++) {
            Carte carte = cartes.get(idx);
            ImageView cardView = creerImageCarte(carte.getCheminImage());
            cardsRow.getChildren().add(cardView);

            String cardKey = handKey + "_" + idx;
            if (!cartesAnimees.contains(cardKey)) {
                cartesAnimees.add(cardKey);
                animerCarte(cardView);
            }
        }

        box.getChildren().add(cardsRow);
        return box;
    }

    private void updateActivePlayerUI() {
        boolean estMonTour = !isMultiplayer
                || (currentPlayerIndex < players.size()
                    && players.get(currentPlayerIndex).getNom().equals(localPlayerName));

        btnTirer.setDisable(!estMonTour || currentPlayerIndex >= players.size());
        btnRester.setDisable(!estMonTour || currentPlayerIndex >= players.size());

        if (estMonTour) {
            updateAssuranceButton();
            updateSplitButton();
        } else {
            btnAssurance.setDisable(true);
            btnSplit.setDisable(true);
        }

        for (int i = 0; i < playersContainer.getChildren().size(); i++) {
            VBox box = (VBox) playersContainer.getChildren().get(i);
            if (i == currentPlayerIndex) {
                box.setStyle("-fx-border-color: yellow; -fx-border-width: 3; -fx-padding: 10; -fx-alignment: center; -fx-min-width: 160;");
            } else {
                box.setStyle("-fx-border-color: white; -fx-border-width: 1; -fx-padding: 10; -fx-alignment: center; -fx-min-width: 160;");
            }
        }
    }

    private void afficherOverlayResultats(String texteResultats) {
        VBox overlay = new VBox(20);
        overlay.setStyle("-fx-background-color: rgba(0, 0, 0, 0.85); -fx-alignment: center; -fx-padding: 50;");

        Label titre = new Label("Résultats de la partie");
        titre.setStyle("-fx-text-fill: gold; -fx-font-size: 36px; -fx-font-weight: bold;");

        Label detail = new Label(texteResultats);
        detail.setStyle("-fx-text-fill: white; -fx-font-size: 20px; -fx-text-alignment: center;");

        overlay.getChildren().addAll(titre, detail);

        if (!isMultiplayer || server != null) {
            Button btnNouvelleManche = new Button("Nouvelle Manche");
            btnNouvelleManche.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-background-color: #4CAF50; -fx-text-fill: white; -fx-padding: 10 25; -fx-background-radius: 5;");
            btnNouvelleManche.setOnAction(e -> {
                fermerOverlayActif();
                preparerNouvelleManche();
            });
            overlay.getChildren().add(btnNouvelleManche);
        } else {
            Label attente = new Label("En attente de l'hôte pour la nouvelle manche...");
            attente.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 16px;");
            overlay.getChildren().add(attente);
        }

        activeOverlay = overlay;
        getGameStack().getChildren().add(overlay);
        if (btnRetourMenu != null) btnRetourMenu.toFront();
    }

    private void afficherFinDePartie() {
        VBox overlay = new VBox(20);
        overlay.setStyle("-fx-background-color: rgba(0, 0, 0, 0.9); -fx-alignment: center; -fx-padding: 50;");

        Label titre = new Label("Partie Terminée");
        titre.setStyle("-fx-text-fill: #f44336; -fx-font-size: 40px; -fx-font-weight: bold;");

        Label message = new Label("Tous les joueurs ont perdu leurs jetons !");
        message.setStyle("-fx-text-fill: white; -fx-font-size: 22px;");

        Button btnMenu = new Button("Retour au Menu");
        btnMenu.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-background-color: #2196F3; -fx-text-fill: white; -fx-padding: 10 25; -fx-background-radius: 5;");
        btnMenu.setOnAction(e -> {
            if (client != null) client.disconnect();
            if (server != null) server.stop();
            try {
                Parent menuRoot = FXMLLoader.load(getClass().getResource("layout.fxml"));
                playersContainer.getScene().setRoot(menuRoot);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });

        Button btnQuitter = new Button("Quitter le jeu");
        btnQuitter.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-background-color: #f44336; -fx-text-fill: white; -fx-padding: 10 25; -fx-background-radius: 5;");
        btnQuitter.setOnAction(e -> {
            if (client != null) client.disconnect();
            if (server != null) server.stop();
            Platform.exit();
            System.exit(0);
        });

        HBox boutons = new HBox(20, btnMenu, btnQuitter);
        boutons.setStyle("-fx-alignment: center;");

        overlay.getChildren().addAll(titre, message, boutons);
        activeOverlay = overlay;
        getGameStack().getChildren().add(overlay);
        if (btnRetourMenu != null) btnRetourMenu.toFront();
    }

    private void determinerGagnants() {
        System.out.println("--- Détermination des gagnants ---");

        try {
            int scoreCroupier = croupier.calculerScore();
            boolean croupierBlackjack = croupier.estBlackjack();
            StringBuilder resultats = new StringBuilder("Score final du Croupier : " + scoreCroupier + "\n\n");

            for (Player p : players) {
                int scoreJoueur = p.calculerScore();
                boolean joueurBlackjack = p.estBlackjack();
                String prefixeMain1 = p.aSplit() ? p.getNom() + " - Main 1" : p.getNom();
                resultats.append(prefixeMain1).append(" (Score: ").append(scoreJoueur).append(") - ");

                if (scoreJoueur > 21) {
                    resultats.append("A sauté ! (Perdu)\n");
                    p.perdreMise();
                } else if (joueurBlackjack && !croupierBlackjack) {
                    resultats.append("BLACKJACK ! Gagné (3:2)\n");
                    p.gagnerBlackjack();
                } else if (!joueurBlackjack && croupierBlackjack) {
                    resultats.append("Perdu (Le Croupier a un Blackjack).\n");
                    p.perdreMise();
                } else if (scoreCroupier > 21) {
                    resultats.append("Gagné ! (Le Croupier a sauté)\n");
                    p.gagnerMise();
                } else if (scoreJoueur > scoreCroupier) {
                    resultats.append("Gagné !\n");
                    p.gagnerMise();
                } else if (scoreJoueur == scoreCroupier) {
                    resultats.append("Égalité (Récupère sa mise)\n");
                    p.recupererMise();
                } else {
                    resultats.append("Perdu.\n");
                    p.perdreMise();
                }

                if (p.aSplit()) {
                    int score2 = p.calculerScoreMain2();
                    resultats.append("   ↳ Main 2 (Score: ").append(score2).append(") - ");

                    if (score2 > 21) {
                        resultats.append("A sauté ! (Perdu)\n");
                        p.perdreMiseMain2();
                    } else if (croupierBlackjack) {
                        resultats.append("Perdu (Le Croupier a un Blackjack).\n");
                        p.perdreMiseMain2();
                    } else if (scoreCroupier > 21 || score2 > scoreCroupier) {
                        resultats.append("Gagné !\n");
                        p.gagnerMiseMain2();
                    } else if (score2 == scoreCroupier) {
                        resultats.append("Égalité (Récupère sa mise)\n");
                        p.recupererMiseMain2();
                    } else {
                        resultats.append("Perdu.\n");
                        p.perdreMiseMain2();
                    }
                }

                if (p.getMiseAssurance() > 0) {
                    if (croupierBlackjack) {
                        resultats.append("   ✓ Assurance gagnée (+").append(p.getMiseAssurance() * 2).append(" jetons)\n");
                        p.gagnerAssurance();
                    } else {
                        resultats.append("   ✗ Assurance perdue\n");
                        p.perdreAssurance();
                    }
                }

                if (p.getPorteMonnaie() <= 0) {
                    resultats.append("   ⚠ ").append(p.getNom()).append(" n'a plus de jetons et est éliminé !\n");
                }
            }

            if (isMultiplayer && server != null) {
                NetworkMessage resMsg = new NetworkMessage(NetworkMessage.Type.ROUND_RESULTS);
                resMsg.players = new ArrayList<>(players);
                resMsg.croupier = croupier;
                resMsg.statusMessage = resultats.toString();
                server.broadcast(resMsg);
            } else {
                buildPlayersUI();
                afficherOverlayResultats(resultats.toString());
            }

        } catch (Exception e) {
            System.err.println("ERREUR FATALE lors de l'affichage des résultats :");
            e.printStackTrace();
        }
    }

    private void preparerNouvelleManche() {
        players.removeIf(p -> p.getPorteMonnaie() <= 0);

        if (players.isEmpty()) {
            if (isMultiplayer && server != null) {
                server.broadcast(new NetworkMessage(NetworkMessage.Type.GAME_OVER));
            } else {
                afficherFinDePartie();
            }
            return;
        }

        cartesAnimees.clear();
        carteCroupierRevelee = false;

        for (Player p : players) {
            p.viderMain();
        }
        croupier.viderMain();

        currentPlayerIndex = 0;

        if (isMultiplayer && server != null) {
            NetworkMessage newRoundMsg = new NetworkMessage(NetworkMessage.Type.NEW_ROUND);
            newRoundMsg.players = new ArrayList<>(players);
            newRoundMsg.croupier = croupier;
            server.broadcast(newRoundMsg);
        } else {
            btnTirer.setDisable(false);
            btnRester.setDisable(false);
            buildPlayersUI();
            buildDealerUI();
            Platform.runLater(this::demanderMises);
        }
    }

    private void jouerCroupier() {
        System.out.println("--- Tour du Croupier ---");
        tirerCarteCroupierAvecDelai();
    }

    private void tirerCarteCroupierAvecDelai() {
        if (croupier.calculerScore() < 17) {
            Carte nouvelleCarte = deck.tirerCarte();
            croupier.ajouterCarte(nouvelleCarte);
            System.out.println("Le Croupier tire : " + nouvelleCarte.toString());

            buildDealerUI();
            broadcastState();

            PauseTransition pause = new PauseTransition(Duration.seconds(1));
            pause.setOnFinished(event -> tirerCarteCroupierAvecDelai());
            pause.play();
        } else {
            System.out.println("Score final du Croupier : " + croupier.calculerScore());

            PauseTransition pauseFin = new PauseTransition(Duration.seconds(1.5));
            pauseFin.setOnFinished(event -> determinerGagnants());
            pauseFin.play();
        }
    }

    @FXML private void handleHit() {
        if (isMultiplayer) client.send(new NetworkMessage(NetworkMessage.Type.HIT, localPlayerName));
        else executerHit();
    }

    @FXML private void handleStand() {
        if (isMultiplayer) client.send(new NetworkMessage(NetworkMessage.Type.STAND, localPlayerName));
        else executerStand();
    }

    @FXML private void handleSplit() {
        if (isMultiplayer) client.send(new NetworkMessage(NetworkMessage.Type.SPLIT, localPlayerName));
        else executerSplit();
    }

    @FXML private void handleAssurance() {
        if (isMultiplayer) client.send(new NetworkMessage(NetworkMessage.Type.ASSURANCE, localPlayerName));
        else executerAssurance();
    }

    private void executerHit() {
        if (currentPlayerIndex >= players.size()) return;

        Player currentPlayer = players.get(currentPlayerIndex);
        currentPlayer.ajouterCarteActive(deck.tirerCarte());

        buildPlayersUI();
        updateActivePlayerUI();
        verifierScoreActuel();
        broadcastState();
    }

    private void executerSplit() {
        if (currentPlayerIndex >= players.size()) return;

        Player currentPlayer = players.get(currentPlayerIndex);
        if (currentPlayer.peutSplit()) {
            currentPlayer.effectuerSplit();
            currentPlayer.getMain().add(deck.tirerCarte());
            currentPlayer.getMain2().add(deck.tirerCarte());

            buildPlayersUI();
            updateActivePlayerUI();
            verifierScoreActuel();
        }
        broadcastState();
    }

    private void executerAssurance() {
        if (currentPlayerIndex >= players.size()) return;

        Player currentPlayer = players.get(currentPlayerIndex);
        if (currentPlayer.prendreAssurance()) {
            buildPlayersUI();
            updateActivePlayerUI();
        }
        broadcastState();
    }

    private void executerStand() {
        if (currentPlayerIndex >= players.size()) return;

        Player currentPlayer = players.get(currentPlayerIndex);

        if (currentPlayer.passerAMainSuivante()) {
            buildPlayersUI();
            updateActivePlayerUI();
            verifierScoreActuel();
            broadcastState();
            return;
        }

        currentPlayerIndex++;

        if (currentPlayerIndex >= players.size()) {
            btnTirer.setDisable(true);
            btnRester.setDisable(true);
            btnAssurance.setDisable(true);
            btnSplit.setDisable(true);
            buildDealerUI();
            broadcastState();
            jouerCroupier();
        } else {
            buildPlayersUI();
            updateActivePlayerUI();
            verifierScoreActuel();
            broadcastState();
        }
    }

    private void updateSplitButton() {
        if (currentPlayerIndex >= players.size()) {
            btnSplit.setDisable(true);
            return;
        }
        Player p = players.get(currentPlayerIndex);
        btnSplit.setDisable(!p.peutSplit());
    }

    private void updateAssuranceButton() {
        if (currentPlayerIndex >= players.size() || croupier.getMain().isEmpty()) {
            btnAssurance.setDisable(true);
            return;
        }

        Player p = players.get(currentPlayerIndex);
        boolean croupierMontreAs = croupier.getMain().get(0).isAs();
        boolean peutAssurer = croupierMontreAs
                && !p.aSplit()
                && p.getMain().size() == 2
                && p.getMiseAssurance() == 0
                && p.getMiseActuelle() >= 2
                && p.getPorteMonnaie() >= (p.getMiseActuelle() / 2);

        btnAssurance.setDisable(!peutAssurer);
    }

    private void verifierScoreActuel() {
        if (currentPlayerIndex >= players.size()) return;

        Player p = players.get(currentPlayerIndex);
        if (p.calculerScoreActuel() >= 21) {
            executerStand();
        }
    }
    
    @FXML private Button btnRetourMenu;

    @FXML
    private void handleRetourMenu() {
        if (client != null) client.disconnect();
        if (server != null) server.stop();
        try {
            Parent menuRoot = FXMLLoader.load(getClass().getResource("layout.fxml"));
            playersContainer.getScene().setRoot(menuRoot);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}