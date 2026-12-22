package cda.vehicules.controlleur;

import cda.vehicules.Application;
import cda.vehicules.exception.RegleGestionException;
import cda.vehicules.modele.Flotte;
import cda.vehicules.modele.Salarie;
import cda.vehicules.modele.Vehicule;
import cda.vehicules.service.VehiculeService;
import cda.vehicules.utils.DataFactory;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class FlotteController {

    @FXML private TableView<Vehicule> table;
    //@FXML private TableColumn<Vehicule, Integer> colNumero;
    @FXML private TableColumn<Vehicule, String> colImmat;
    @FXML private TableColumn<Vehicule, String> colMarque;
    @FXML private TableColumn<Vehicule, String> colModele;
    @FXML private TableColumn<Vehicule, LocalDate> colDate;
    @FXML private TableColumn<Vehicule, Integer> colKm;

    //@FXML private TableColumn<Vehicule, String> colDispo;
    @FXML private TableColumn<Vehicule, Boolean> colDispo; // affichage pilule dispo ou non

    @FXML private TableColumn<Vehicule, Void> colActions;

    // Recherche de véhicule
    @FXML private TextField champRecherche;

    private final ObservableList<Vehicule> vehicules = FXCollections.observableArrayList();
    private final FilteredList<Vehicule> vehiculesFiltres = new FilteredList<>(vehicules , v -> true);
    // fin recherche

    private VehiculeService vehiculeService;
    private final DataFactory dataFactory = DataFactory.getInstance();

    // JAVAFX
    @FXML
    private void initialize() {

        vehiculeService = dataFactory.getVehiculeService();

        //colNumero.setCellValueFactory(new PropertyValueFactory<>("id"));
        colImmat.setCellValueFactory(new PropertyValueFactory<>("immatriculation"));
        colMarque.setCellValueFactory(new PropertyValueFactory<>("marque"));
        colModele.setCellValueFactory(new PropertyValueFactory<>("modele"));
        colKm.setCellValueFactory(new PropertyValueFactory<>("kilometrage"));

        colDate.setCellValueFactory(c ->
                new SimpleObjectProperty<>(c.getValue().getdateMiseCirculation())); // Attention gatdate (sans majuscule)

        // juste le boolean plutôt que la réponse "Disponible" (true) / "En déplacement" (false)
        colDispo.setCellValueFactory(c -> new SimpleBooleanProperty(c.getValue().isDispo()));

        colDispo.setCellFactory(col -> new CellulePilule<>());   // pilule partagée avec l'écran Réservations

        SortedList<Vehicule> vehiculesTries = new SortedList<>(vehiculesFiltres);
        vehiculesTries.comparatorProperty().bind(table.comparatorProperty()); // tri par colonne
        table.setItems(vehiculesTries);

// À chaque frappe : on change la règle de filtrage
        champRecherche.textProperty().addListener((obs, ancienTexte, nouveauTexte) ->
                vehiculesFiltres.setPredicate(v -> correspond(v, nouveauTexte)));

        chargerTableAsync();

        // bouton modifier et delete
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnModifier = new Button("⚙");
            private final Button btnSupprimer = new Button("🗑");
            private final HBox boite = new HBox(8, btnModifier, btnSupprimer);

            {
                boite.setAlignment(Pos.CENTER);
                btnModifier.getStyleClass().add("bouton-modifier");
                btnSupprimer.getStyleClass().add("bouton-supprimer");

                btnModifier.setOnAction(e -> {
                    try {
                        onModifier(getTableView().getItems().get(getIndex()));
                    } catch (IOException ex) {
                        new Alert(Alert.AlertType.ERROR,
                                "Impossible d'ouvrir le formulaire de modification : " + ex.getMessage()).showAndWait();
                    }
                });
                btnSupprimer.setOnAction(e -> onSupprimer(getTableView().getItems().get(getIndex())));
            }
            // pour ne pas afficher les boutons sur les éléments vides
            @Override
            protected void updateItem(Void item, boolean empty){
                super.updateItem(item, empty);
                setGraphic(empty ? null : boite);
            }
        });

    }

    private void chargerTableAsync() {
        Task<ObservableList<Vehicule>> task = new Task<>() {
            @Override
            protected ObservableList<Vehicule> call() {
                // Thread de fond : BDD uniquement, aucun accès aux composants
                List<Vehicule> liste = new ArrayList<>(vehiculeService.afficherFlotte());
                for (Vehicule v : liste) {
                    v.setDispo(!vehiculeService.estEnDeplacement(v));
                }
                return FXCollections.observableArrayList(liste);
            }
        };
        // Retour sur le thread JavaFX : on peut toucher au tableau
        task.setOnSucceeded(e -> {
            vehicules.setAll(task.getValue());
            table.setPlaceholder(new Label("Aucun véhicule trouvé."));
        });
        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            table.setPlaceholder(new Label("Erreur lors du chargement des données."));
        });

        vehicules.clear();
        table.setPlaceholder(new ProgressIndicator());

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    /** Le véhicule correspond si CHAQUE mot tapé se trouve dans son immat, sa marque ou son modèle. */
    private boolean correspond(Vehicule v, String texte) {
        if (texte == null || texte.isBlank()) {
            return true;                                   // champ vide : on affiche tout
        }
        String fiche = (v.getImmatriculation() + " " + v.getMarque() + " " + v.getModele())
                .toLowerCase().replace("-", "");
        for (String mot : texte.toLowerCase().replace("-", "").trim().split("\\s+")) {
            if (!fiche.contains(mot)) {
                return false;                              // un mot absent : éliminé
            }
        }
        return true;
    }

        @FXML
    private void onAjouter() throws IOException {
        FXMLLoader loader = new FXMLLoader(Application.class.getResource("ajoutVehicule-view.fxml"));

        Stage popup = new Stage();
        popup.setTitle("Ajouter un véhicule");
        popup.setScene(new Scene(loader.load()));
        popup.initOwner(table.getScene().getWindow());
        popup.initModality(Modality.WINDOW_MODAL);
        popup.setResizable(false);

        popup.showAndWait();

        // Mise à jour du tableau à la fermeture de la pop-up
        chargerTableAsync();
    }

    // FIN JAVAFX

    private void onModifier(Vehicule v) throws IOException{
        FXMLLoader loader = new FXMLLoader(Application.class.getResource("ajoutVehicule-view.fxml"));
        Parent root = loader.load();

        AjoutVehiculeController ctrl = loader.getController();
        ctrl.setVehiculeAModifier(v);

        Stage popup = new Stage();
        popup.setTitle("Modifier un véhicule");
        popup.setScene(new Scene(root));
        popup.initOwner(table.getScene().getWindow());
        popup.initModality(Modality.WINDOW_MODAL);
        popup.setResizable(false);

        popup.showAndWait();

        // Mise à jour du tableau à la fermeture de la pop-up
        chargerTableAsync();
        table.refresh();
    }

    private void onSupprimer(Vehicule v) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Retirer " + v.getImmatriculation() + " de la flotte ?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText(null);

        if(confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            try {
                vehiculeService.retirerVehicule(v.getImmatriculation());
                chargerTableAsync();

            } catch (RegleGestionException e) {
                new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
            }

        }
    }



    public String afficherFlotte() {
        StringBuilder flotte = new StringBuilder();
        List<Vehicule> liste = vehiculeService.afficherFlotte();

        flotte.append("FLOTTE — ").append(liste.size()).append(" véhicules\n");
        flotte.append("--------------------------------------------------------------\n");
        flotte.append("Immat. | Marque | Modèle | Mise circ. | Km | État\n");
        flotte.append("--------------------------------------------------------------\n");

        for (Vehicule v : liste) {
            String etat = vehiculeService.estEnDeplacement(v) ? "En déplacement" : "Disponible";
            flotte.append(v.getImmatriculation()).append(" | ")
                    .append(v.getMarque()).append(" | ")
                    .append(v.getModele()).append(" | ")
                    .append(v.getdateMiseCirculation()).append(" | ")
                    .append(v.getKilometrage()).append(" km | ")
                    .append(etat).append("\n");
        }

        flotte.append("--------------------------------------------------------------\n");
        return flotte.toString();
    }

    public String ajouterVehicule(String immatriculation, String marque, String modele, LocalDate dateMiseCirculation, int kilometrage) {
        try {
            Vehicule v = new Vehicule(immatriculation, marque, modele, dateMiseCirculation, kilometrage);
            vehiculeService.ajouterVehicule(v);
            return "Véhicule " + immatriculation.toUpperCase() + " ajouté. Enregistrement en base en cours…";
        } catch (RegleGestionException | IllegalArgumentException e) {
            return "Refusé : " + e.getMessage();
        }
    }

    public String retirerVehicule(String immatriculation) {
        try {
            vehiculeService.retirerVehicule(immatriculation);
            return "Véhicule " + immatriculation.toUpperCase() + " retiré de la flotte";
        } catch (RegleGestionException e) {
            return "Refusé : " + e.getMessage();
        }
    }

    public String rechercherVehicule(String immatriculation) {
        try {
            Vehicule v = vehiculeService.rechercherParImmatriculation(immatriculation);
            return v.getImmatriculation() + " " + v.getMarque() + " " + v.getModele()
                    + " (mis en circulation le " + v.getdateMiseCirculation().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ", " + v.getKilometrage() + " km)\n"
                    + "État : " + (vehiculeService.estEnDeplacement(v) ? "en déplacement" : "disponible");
        } catch (RegleGestionException e) {
            return "Refusé : " + e.getMessage();
        }
    }

    public String trier(int critere) {
        List<Vehicule> liste;
        String titre;

        switch (critere) {
            case 1 -> {
                liste = vehiculeService.trierParMarqueModele();
                titre = ("FLOTTE TRIÉE PAR MARQUE PUIS MODELE");
            }
            case 2 -> {
                liste = vehiculeService.trierParDate();
                titre = ("FLOTTE TRIÉE PAR DATE DE MISE EN CIRCULATION (plus ancien d'abord)");
            }
            case 3 -> {
                liste = vehiculeService.trierParKmDecroissant();
                titre = ("FLOTTE TRIÉE PAR KILOMÉTRAGE DÉCROISSANT");
            }
            default -> {
                return "Tri invalide";
            }

        }
        StringBuilder vehicule = new StringBuilder();
        vehicule.append(titre).append("\n");
        for (Vehicule v : liste) {
            vehicule.append(v.getImmatriculation()).append(" ").append(v.getMarque()).append(" ").append(v.getModele()).append(" ").append(v.getKilometrage()).append(" km").append("\n");
        }
        return vehicule.toString();
    }

}
