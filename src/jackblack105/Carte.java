package jackblack105;
import java.io.Serializable;

public class Carte implements Serializable {
	private static final long serialVersionUID = 1L;
    private String couleur;
    private String nom;
    private int valeur;

    public Carte(String couleur, String nom, int valeur) {
        this.couleur = couleur;
        this.nom = nom;
        this.valeur = valeur;
    }

    public int getValeur() {
        return this.valeur;
    }

    public String getCouleur() {
        return this.couleur;
    }

    public String getNom() {
        return this.nom;
    }

    public boolean isAs() {
        return "ace".equals(this.nom);
    }

    public String getCheminImage() {
        return "./png cards/card fronts/" + this.couleur + "/" + this.nom + " of " + this.couleur + ".png";
    }

    public static String getCheminDos() {
        return "./png cards/card backs/card back blue.png";
    }

    @Override
    public String toString() {
        return this.nom + " of " + this.couleur;
    }
}