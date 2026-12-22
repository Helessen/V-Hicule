package cda.vehicules.controlleur;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;

/**
 * Cellule de tableau qui affiche un booléen "disponible" sous forme de pilule colorée
 * (vert = Disponible, bleu = En déplacement). Partagée par les tableaux véhicules et salariés.
 *
 * Utilisation : colonne.setCellFactory(col -> new CellulePilule<>());
 */
public class CellulePilule<S> extends TableCell<S, Boolean> {

    private final Label pilule = new Label();

    public CellulePilule() {
        pilule.getStyleClass().add("pilule");
        setAlignment(Pos.CENTER);
    }

    @Override
    protected void updateItem(Boolean dispo, boolean empty) {
        super.updateItem(dispo, empty);

        if (empty || dispo == null) {
            setGraphic(null);              // ligne vide : rien
            return;
        }

        pilule.getStyleClass().removeAll("pilule-dispo", "pilule-deplacement");   // cellule recyclée
        pilule.getStyleClass().add(dispo ? "pilule-dispo" : "pilule-deplacement");
        pilule.setText(dispo ? "Disponible" : "En déplacement");

        setText(null);
        setGraphic(pilule);
    }
}
