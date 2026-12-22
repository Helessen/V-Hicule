package cda.vehicules.controlleur;

import cda.vehicules.exception.RegleGestionException;
import cda.vehicules.modele.Vehicule;
import cda.vehicules.service.VehiculeService;
import cda.vehicules.utils.DataFactory;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class AjoutVehiculeController {

    @FXML private TextField immatriculation;
    @FXML private TextField marque;
    @FXML private TextField modele;
    @FXML private TextField kilometrage;
    @FXML private DatePicker date_mec;
    @FXML private Label message;
    @FXML private VBox racine;
    @FXML private Label titre;
    @FXML private Button valider;
    private Vehicule vehiculeAModifier;   // null = mode ajout

    private final VehiculeService vehiculeService = DataFactory.getInstance().getVehiculeService();

    @FXML
    private void onValider(){
        try{
            Vehicule v = new Vehicule(
                    immatriculation.getText(),
                    marque.getText().trim(),
                    modele.getText().trim(),
                    date_mec.getValue(),
                    Integer.parseInt(kilometrage.getText().trim())
            );

            if (!sontTousRemplis(v)){
                message.setText("Tous les champs doivent être remplis");
            } else {
                if (vehiculeAModifier == null) {
                    vehiculeService.ajouterVehicule(v);
                } else {
                    // Le service retrouve le véhicule par son immatriculation actuelle (et donc son id en base)
                    vehiculeService.modifierVehicule(vehiculeAModifier.getImmatriculation(), v);
                }
                fermer();
            }


        } catch (NumberFormatException e){
            message.setText("Le kilométrage doit être une nombre.");
        } catch (IllegalArgumentException | RegleGestionException e) {
            message.setText(e.getMessage());
        }
    }

    @FXML
    private void onAnnuler(){
        fermer();
    }

    private void fermer() {
        ((Stage) message.getScene().getWindow()).close();
    }

    public boolean sontTousRemplis (Vehicule v){
        if (v == null){
            return false;
        }
        return v.getImmatriculation() != null && !v.getImmatriculation().isBlank()
                && v.getMarque() != null & !v.getMarque().isBlank()
                && v.getModele() != null && !v.getModele().isBlank()
                && v.getKilometrage() >= 0
                && v.getdateMiseCirculation() != null;
    }

    public void setVehiculeAModifier(Vehicule v){
        this.vehiculeAModifier = v;
        titre.setText("Modifier le véhicule");
        racine.getStyleClass().setAll("fond-modif-vehicule");
        valider.setText("Enregistrer");
        valider.getStyleClass().setAll("button", "bouton-valider-modif");

        immatriculation.setText(v.getImmatriculation());
        marque.setText(v.getMarque());
        modele.setText(v.getModele());
        kilometrage.setText(String.valueOf(v.getKilometrage()));
        date_mec.setValue(v.getdateMiseCirculation());
    }

}
