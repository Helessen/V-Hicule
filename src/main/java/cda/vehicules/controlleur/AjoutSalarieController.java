package cda.vehicules.controlleur;

import cda.vehicules.exception.RegleGestionException;
import cda.vehicules.modele.Salarie;
import cda.vehicules.service.ReservationService;
import cda.vehicules.utils.DataFactory;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Formulaire d'ajout d'un salarié, affiché sous la liste des salariés.
 * L'écran Réservations lui donne deux actions : quoi faire quand un salarié est créé,
 * et quoi faire quand on ferme le formulaire.
 */
public class AjoutSalarieController {

    @FXML private VBox racine;
    @FXML private TextField matricule;
    @FXML private TextField nom;
    @FXML private TextField prenom;
    @FXML private Label message;
    @FXML private Button valider;

    private final ReservationService reservationService = DataFactory.getInstance().getReservationService();

    private Consumer<Salarie> surCreation = s -> { };
    private Runnable surFermeture = () -> { };

    @FXML
    private void initialize() {
        // Matricule : chiffres uniquement, 6 maximum
        matricule.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d{0,6}") ? change : null));
        // On efface le message d'erreur dès que l'utilisateur corrige
        matricule.textProperty().addListener((o, a, n) -> message.setText(""));
        nom.textProperty().addListener((o, a, n) -> message.setText(""));
        prenom.textProperty().addListener((o, a, n) -> message.setText(""));
    }

    public void setSurCreation(Consumer<Salarie> surCreation) {
        this.surCreation = surCreation;
    }

    public void setSurFermeture(Runnable surFermeture) {
        this.surFermeture = surFermeture;
    }

    /** Vide le formulaire et place le curseur dans le premier champ. */
    public void ouvrir() {
        matricule.clear();
        nom.clear();
        prenom.clear();
        message.setText("");
        valider.setDisable(false);
        matricule.requestFocus();
    }

    @FXML
    private void onValider() {
        Salarie s;
        try {
            if (nom.getText().isBlank() || prenom.getText().isBlank()) {
                message.setText("Le nom et le prénom sont obligatoires.");
                return;
            }
            // Le constructeur vérifie le format du matricule (6 chiffres)
            s = new Salarie(nom.getText().trim(), prenom.getText().trim(), matricule.getText());
        } catch (IllegalArgumentException e) {
            message.setText("Le matricule doit contenir 6 chiffres.");
            return;
        }

        valider.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                reservationService.creerSalarie(s);   // écriture en base : hors du thread JavaFX
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            valider.setDisable(false);
            surCreation.accept(s);
        });
        task.setOnFailed(e -> {
            valider.setDisable(false);
            Throwable ex = task.getException();
            message.setText(ex instanceof RegleGestionException ? ex.getMessage() : "Erreur : " + ex.getMessage());
        });
        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void onAnnuler() {
        surFermeture.run();
    }
}
