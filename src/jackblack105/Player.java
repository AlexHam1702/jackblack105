package jackblack105;

import java.util.ArrayList;
import java.util.List;
import java.io.Serializable;

public class Player implements Serializable {
	// ATTRIBUTS
    private static final long serialVersionUID = 1L;
    private String nom;
    private int porteMonnaie;
    private int miseActuelle;
    private ArrayList<Carte> main;

    // SPLIT
    private ArrayList<Carte> main2;
    private int miseMain2;
    private boolean aSplit;
    private int mainActive; // 1 = première main, 2 = deuxième main

    // ASSURANCE
    private int miseAssurance;

    // CONSTRUCTEUR
    public Player(String nom, int jetonsInitiaux) {
        this.nom = nom;
        this.porteMonnaie = jetonsInitiaux;
        this.miseActuelle = 0;
        this.main = new ArrayList<Carte>();
        this.main2 = new ArrayList<Carte>();
        this.miseMain2 = 0;
        this.aSplit = false;
        this.mainActive = 1;
        this.miseAssurance = 0;
    }

    // GESTION DES MISES
    public boolean miser(int montant) {
        if (montant <= 0 || montant > this.porteMonnaie) {
            return false;
        }
        this.porteMonnaie -= montant;
        this.miseActuelle = montant;
        return true;
    }

    public void gagnerMise() {
        this.porteMonnaie += (this.miseActuelle * 2);
        this.miseActuelle = 0;
    }

    public void recupererMise() {
        this.porteMonnaie += this.miseActuelle;
        this.miseActuelle = 0;
    }

    public void perdreMise() {
        this.miseActuelle = 0;
    }

    // MISES MAIN 2 (SPLIT)
    public void gagnerMiseMain2() {
        this.porteMonnaie += (this.miseMain2 * 2);
        this.miseMain2 = 0;
    }

    public void recupererMiseMain2() {
        this.porteMonnaie += this.miseMain2;
        this.miseMain2 = 0;
    }

    public void perdreMiseMain2() {
        this.miseMain2 = 0;
    }

    // GESTION DES MAINS
    public void ajouterCarte(Carte nouvelleCarte) {
        if (nouvelleCarte != null) {
            this.main.add(nouvelleCarte);
        }
    }

    public void ajouterCarteActive(Carte nouvelleCarte) {
        if (nouvelleCarte == null) return;
        if (this.mainActive == 1) {
            this.main.add(nouvelleCarte);
        } else {
            this.main2.add(nouvelleCarte);
        }
    }

    public void viderMain() {
        this.main.clear();
        this.main2.clear();
        this.miseMain2 = 0;
        this.aSplit = false;
        this.mainActive = 1;
        this.miseAssurance = 0;
    }

    public int calculerScore(List<Carte> cartes) {
        int score = 0;
        int nombreAs = 0;

        for (Carte carte : cartes) {
            score += carte.getValeur();
            if (carte.isAs()) {
                nombreAs++;
            }
        }

        // Convertit automatiquement les As de 11 à 1 si la main dépasse 21
        while (score > 21 && nombreAs > 0) {
            score -= 10;
            nombreAs--;
        }

        return score;
    }

    public int calculerScore() {
        return calculerScore(this.main);
    }

    public int calculerScoreMain2() {
        return calculerScore(this.main2);
    }

    public int calculerScoreActuel() {
        return (this.mainActive == 1) ? calculerScore() : calculerScoreMain2();
    }

    // GESTION DU SPLIT
    public boolean aSplit() {
        return this.aSplit;
    }

    public int getMainActive() {
        return this.mainActive;
    }

    public ArrayList<Carte> getMain2() {
        return this.main2;
    }

    public boolean peutSplit() {
        return !this.aSplit
                && this.main.size() == 2
                && this.main.get(0).getValeur() == this.main.get(1).getValeur()
                && this.porteMonnaie >= this.miseActuelle;
    }

    public void effectuerSplit() {
        this.porteMonnaie -= this.miseActuelle;
        this.miseMain2 = this.miseActuelle;
        this.aSplit = true;
        this.mainActive = 1;
        this.main2.add(this.main.remove(1));
    }

    // Passe à la main 2 si disponible, sinon renvoie false (tour terminé)
    public boolean passerAMainSuivante() {
        if (this.aSplit && this.mainActive == 1) {
            this.mainActive = 2;
            return true;
        }
        return false;
    }

    // BLACKJACK NATUREL
    public boolean estBlackjack() {
        return !this.aSplit && this.main.size() == 2 && this.calculerScore() == 21;
    }

    public void gagnerBlackjack() {
        this.porteMonnaie += (int) (this.miseActuelle * 2.5);
        this.miseActuelle = 0;
    }

    // ASSURANCE
    public boolean prendreAssurance() {
        int coutAssurance = this.miseActuelle / 2;
        if (this.miseAssurance > 0 || coutAssurance <= 0 || this.porteMonnaie < coutAssurance) {
            return false;
        }
        this.porteMonnaie -= coutAssurance;
        this.miseAssurance = coutAssurance;
        return true;
    }

    public void gagnerAssurance() {
        // Paie 2:1 -> mise initiale (1x) + gain (2x) = 3x
        this.porteMonnaie += (this.miseAssurance * 3);
        this.miseAssurance = 0;
    }

    public void perdreAssurance() {
        this.miseAssurance = 0;
    }

    public int getMiseAssurance() {
        return this.miseAssurance;
    }

    // GETTERS & AFFICHAGE
    public String getNom() {
        return this.nom;
    }

    public int getPorteMonnaie() {
        return this.porteMonnaie;
    }

    public int getMiseActuelle() {
        return this.miseActuelle;
    }

    public ArrayList<Carte> getMain() {
        return this.main;
    }

    @Override
    public String toString() {
        return "Joueur : " + this.nom +
               " | Jetons : " + this.porteMonnaie +
               " | Mise : " + this.miseActuelle +
               " | Main : " + this.main +
               " (Score : " + this.calculerScore() + ")";
    }
}