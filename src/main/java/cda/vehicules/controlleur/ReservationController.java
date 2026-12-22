package cda.vehicules.controlleur;

import cda.vehicules.exception.RegleGestionException;
import cda.vehicules.modele.*;
import cda.vehicules.service.ReservationService;
import cda.vehicules.utils.DataFactory;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;


public class ReservationController {

    // Tableau salariés
    @FXML private TableView<Salarie> tableSalaries;
    @FXML private TableColumn<Salarie, String> colMatricule;
    @FXML private TableColumn<Salarie, String> colNom;
    @FXML private TableColumn<Salarie, String> colPrenom;
    @FXML private TableColumn<Salarie, Boolean> colDispo;
    @FXML private TextField champRecherche;

    // Formulaire "Nouveau salarié" (ajoutSalarie-view.fxml, inclus sous la liste)
    @FXML private Node formSalarie;
    @FXML private AjoutSalarieController formSalarieController;   // injecté par fx:include (fx:id + "Controller")
    @FXML private Button boutonAjoutSalarie;

    // Tableau réservations
    @FXML private TableView<Reservation> tableReservations;
    @FXML private TableColumn<Reservation, String> colDateResa;
    @FXML private TableColumn<Reservation, String> colImmat;
    @FXML private TableColumn<Reservation, String> colMarque;
    @FXML private TableColumn<Reservation, String> colModele;
    @FXML private TableColumn<Reservation, String> colDateRetour;
    @FXML private TableColumn<Reservation, String> colKm;

    // Tableau véhicules dispos
    @FXML private TableView<Vehicule> tableVehicules;
    @FXML private TableColumn<Vehicule, String> colVImmat;
    @FXML private TableColumn<Vehicule, String> colVMarque;
    @FXML private TableColumn<Vehicule, String> colVModele;
    @FXML private TableColumn<Vehicule, Integer> colVKm;
    @FXML private TableColumn<Vehicule, Boolean> colVDispo;

    @FXML private Button boutonReservation;
    @FXML private Button boutonReserver;
    @FXML private Button boutonRendre;

    private final DataFactory dataFactory = DataFactory.getInstance();
    private ReservationService reservationService;
    private Flotte flotte;

    // Liste des salariés : source -> filtrée par la recherche -> triée par les colonnes (comme l'écran Flotte)
    private final ObservableList<Salarie> salaries = FXCollections.observableArrayList();
    private final FilteredList<Salarie> salariesFiltres = new FilteredList<>(salaries, s -> true);

    private final StringProperty kmSaisi = new SimpleStringProperty("");

    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // JAVAFX
    @FXML
    private void initialize() {
        reservationService = dataFactory.getReservationService();
        flotte = dataFactory.getFlotte();

        //----- Initialisation des tables ----- //

        // Liste des salariés (à gauche)
        colMatricule.setCellValueFactory(new PropertyValueFactory<>("matricule"));
        colNom.setCellValueFactory(new PropertyValueFactory<>("nom"));
        colPrenom.setCellValueFactory(new PropertyValueFactory<>("prenom"));
        colDispo.setCellValueFactory(c -> new SimpleBooleanProperty(c.getValue().isDispo()));
        colDispo.setCellFactory(col -> new CellulePilule<>());     // même pilule que l'écran Flotte

        SortedList<Salarie> salariesTries = new SortedList<>(salariesFiltres);
        salariesTries.comparatorProperty().bind(tableSalaries.comparatorProperty());
        tableSalaries.setItems(salariesTries);
        champRecherche.textProperty().addListener((obs, ancien, texte) ->
                salariesFiltres.setPredicate(s -> correspond(s, texte)));

        // Formulaire d'ajout : caché au départ
        afficherFormulaire(false);
        formSalarieController.setSurFermeture(() -> afficherFormulaire(false));
        formSalarieController.setSurCreation(this::salarieCree);

        // Liste des réservations d'UN salarié (à droite)
        colDateResa.setCellValueFactory(c -> new SimpleStringProperty(
                FORMAT_DATE.format(c.getValue().getDate_depart().toLocalDateTime())));

        // un véhicule retiré de la flotte reste visible dans l'historique
        colImmat.setCellValueFactory(c -> {
            Vehicule v = c.getValue().getVehicule();
            return new SimpleStringProperty(v.getImmatriculation() + (v.isActif() ? "" : " (retiré)"));
        });

        colMarque.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getVehicule().getMarque()));

        colModele.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getVehicule().getModele()));

        colDateRetour.setCellValueFactory(c -> {
            Reservation r = c.getValue();

            return new SimpleStringProperty(r.getDate_retour() == null
                    ? "En cours"
                    : FORMAT_DATE.format(r.getDate_retour().toLocalDateTime()));
        });

        // km_retour en base = compteur au retour ; la colonne affiche la distance parcourue
        colKm.setCellValueFactory(c -> {
            Reservation r = c.getValue();
            if (r.estEnCours()) return new SimpleStringProperty("");
            Integer parcourus = r.getKmParcourus();
            return new SimpleStringProperty(parcourus != null
                    ? parcourus + " km"
                    : "compteur " + r.getKm_retour() + " km");   // ancienne réservation sans km de départ
        });

        tableReservations.setPlaceholder(new Label("Aucune réservation"));

        // Liste des véhicules dispos
        colVImmat.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getImmatriculation()));
        colVMarque.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMarque()));
        colVModele.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getModele()));
        colVKm.setCellValueFactory(new PropertyValueFactory<>("kilometrage"));
        colVDispo.setCellValueFactory(c -> new SimpleBooleanProperty(true));   // la liste ne contient que des dispos
        colVDispo.setCellFactory(col -> new CellulePilule<>());
        tableVehicules.setPlaceholder(new Label("Aucun véhicule disponible"));
        tableVehicules.setVisible(false);
        tableVehicules.setManaged(false);

        // ----- Listeners ----- //

        // Clic sur un salarié : on quitte le choix du véhicule, on affiche ses réservations
        // et on active "Effectuer réservation" s'il n'a pas de véhicule en cours
        tableSalaries.getSelectionModel().selectedItemProperty().addListener(
                (obs, ancien, nouveau) -> {
                    afficherVehicules(false);   // on quitte le mode création
                    kmSaisi.set("");
                    if (nouveau != null) {
                        boutonReservation.setDisable(!nouveau.isDispo());
                        afficherReservations(nouveau);
                    } else {
                        boutonReservation.setDisable(true);
                        tableReservations.getItems().clear();
                    }
                    majBoutonRendre();
                }
        );

        // Active le bouton réserver si un véhicule est sélectionné
        tableVehicules.getSelectionModel().selectedItemProperty().addListener(
                (obs, ancien, nouveau) -> boutonReserver.setDisable(nouveau == null)
        );

        // la saisie change -> on réévalue le bouton
        kmSaisi.addListener((obs, ancien, nouveau) -> majBoutonRendre());

        // la réservation sélectionnée change -> on réévalue le bouton
        tableReservations.getSelectionModel().selectedItemProperty()
                .addListener((obs, ancien, nouveau) -> majBoutonRendre());

        // ----- Cell factory de la colonne km ----- //

        colKm.setCellFactory(col -> new TableCell<>() {
            private final TextField champKm = new TextField();

            {
                champKm.setPromptText("compteur retour");
                champKm.setTooltip(new Tooltip("Saisir le kilométrage affiché au compteur : la distance est calculée automatiquement"));

                // chiffres uniquement, 7 maximum
                champKm.setTextFormatter(new TextFormatter<String>(change ->
                        change.getControlNewText().matches("\\d{0,7}") ? change : null));

                // la saisie alimente la propriété du contrôleur
                champKm.textProperty().addListener((obs, ancien, nouveau) -> {
                    if (isVisibleDansCellule()) kmSaisi.set(nouveau);
                });

                // cliquer dans le champ sélectionne la ligne (sinon le bouton ne verrait pas la réservation)
                champKm.focusedProperty().addListener((obs, avant, maintenant) -> {
                    if (maintenant && getTableView() != null) {
                        getTableView().getSelectionModel().select(getIndex());
                    }
                });

                // Entrée = clic sur Rendre, si le bouton est actif
                champKm.setOnAction(e -> {
                    if (!boutonRendre.isDisable()) onRendre();
                });
            }

            private boolean isVisibleDansCellule() {
                return getGraphic() == champKm;
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                Reservation r = empty || getTableRow() == null ? null : getTableRow().getItem();

                if (r == null) {
                    setText(null);
                    setGraphic(null);
                } else if (r.getDate_retour() == null) {
                    setText(null);
                    setGraphic(champKm);
                    Integer depart = r.getKm_depart() != null ? r.getKm_depart() : r.getVehicule().getKilometrage();
                    champKm.setPromptText("≥ " + depart + " km");   // rappel du compteur au départ
                    champKm.setText(kmSaisi.get()); // cellule recyclée : on restaure la saisie courante
                } else {
                    setGraphic(null);
                    setText(item);
                }
            }
        });
        colKm.setSortable(false);

        // ----- Désactive les boutons quand il faut ----- //

        afficherVehicules(false);
        boutonReservation.setDisable(true);
        boutonReserver.setDisable(true);
        majBoutonRendre();

        // ----- Chargement des données async ----- //

        chargerTableAsync();

    }

    private void chargerTableAsync() {
        Task<ObservableList<Salarie>> task = new Task<>() {
            @Override
            protected ObservableList<Salarie> call() {
                // Thread de fond : BDD uniquement, aucun accès aux composants
                List<Salarie> liste = new ArrayList<>(reservationService.tousLesSalaries());
                for (Salarie s : liste) {
                    s.setDispo(reservationService.estDisponible(s));
                }
                return FXCollections.observableArrayList(liste);
            }
        };
        task.setOnSucceeded(e -> {
            salaries.setAll(task.getValue());
            tableSalaries.setPlaceholder(new Label("Aucun salarié trouvé."));
        });
        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            tableSalaries.setPlaceholder(new Label("Erreur lors du chargement des données."));
        });
        salaries.clear();
        tableSalaries.setPlaceholder(new ProgressIndicator());
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    /** Les carnets sont déjà en mémoire dans le service : pas besoin de thread ici. */
    private void afficherReservations(Salarie s) {
        Reservations<Salarie, Timestamp, Reservation> carnet = reservationService.trouverCarnet(s.getMatricule());
        List<Reservation> liste = carnet == null
                ? new ArrayList<>()
                : new ArrayList<>(carnet.getReservations().values());
        Collections.reverse(liste);   // la plus récente en haut
        tableReservations.setItems(FXCollections.observableArrayList(liste));
    }

    @FXML
    private void onNouvelleReservation() {
        // Liste recalculée à chaque fois (avant : calculée une seule fois à l'ouverture de l'écran,
        // un véhicule rendu n'y revenait pas et un véhicule réservé y restait)
        Task<List<Vehicule>> task = new Task<>() {
            @Override
            protected List<Vehicule> call() {
                return reservationService.vehiculesDisponibles();
            }
        };
        task.setOnSucceeded(e -> {
            tableVehicules.setItems(FXCollections.observableArrayList(task.getValue()));
            boutonReserver.setDisable(true);
            afficherVehicules(true);
        });
        task.setOnFailed(e -> erreur("Impossible de charger les véhicules disponibles", task.getException()));
        lancer(task);
    }

    @FXML
    private void onReserver() {
        Salarie salarie = tableSalaries.getSelectionModel().getSelectedItem();
        Vehicule vehicule = tableVehicules.getSelectionModel().getSelectedItem();
        if (salarie == null || vehicule == null) return;

        boutonReserver.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                reservationService.enregistrerDepart(salarie.getMatricule(), vehicule.getImmatriculation());
                return null;
            }
        };
        // On ne met l'interface à jour QUE si la réservation a réussi
        task.setOnSucceeded(e -> {
            salarie.setDispo(false);
            afficherVehicules(false);
            boutonReservation.setDisable(true);
            tableSalaries.refresh();
            afficherReservations(salarie);
        });
        task.setOnFailed(e -> {
            boutonReserver.setDisable(false);
            erreur("Réservation refusée", task.getException());
        });
        lancer(task);
    }

    @FXML
    private void onRendre() {
        Salarie salarie = tableSalaries.getSelectionModel().getSelectedItem();
        Reservation reservation = tableReservations.getSelectionModel().getSelectedItem();
        if (reservation == null || salarie == null || kmSaisi.get().isBlank()) return;
        String immat = reservation.getVehicule().getImmatriculation();
        int compteurRetour = Integer.parseInt(kmSaisi.get());   // nouveau compteur saisi par l'utilisateur

        boutonRendre.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                // le service vérifie que le compteur n'est pas inférieur au compteur actuel
                // et calcule la distance parcourue
                reservationService.enregistrerRetour(immat, compteurRetour);
                return null;
            }
        };

        task.setOnSucceeded(e -> {
            salarie.setDispo(true);                                   // seulement si le retour a réussi
            kmSaisi.set("");
            tableSalaries.refresh();                                  // colonne disponible / en déplacement
            boutonReservation.setDisable(false);                      // "nouvelle réservation"
            afficherReservations(salarie);                            // la ligne affiche maintenant les km
            majBoutonRendre();
        });
        task.setOnFailed(e -> {
            majBoutonRendre();
            erreur("Retour refusé", task.getException());
        });
        lancer(task);
    }

    // ----- Ajout d'un salarié ----- //

    @FXML
    private void onAjouterSalarie() {
        afficherFormulaire(true);
        formSalarieController.ouvrir();
    }

    private void afficherFormulaire(boolean afficher) {
        formSalarie.setVisible(afficher);
        formSalarie.setManaged(afficher);
        boutonAjoutSalarie.setDisable(afficher);
    }

    /** Appelé par le formulaire une fois le salarié enregistré : on l'ajoute au tableau et on le sélectionne. */
    private void salarieCree(Salarie s) {
        afficherFormulaire(false);
        champRecherche.clear();                  // sinon le filtre pourrait le cacher
        salaries.add(s);
        tableSalaries.getSelectionModel().select(s);
        tableSalaries.scrollTo(s);
    }

    /** Le salarié correspond si CHAQUE mot tapé se trouve dans son matricule, son nom ou son prénom. */
    private boolean correspond(Salarie s, String texte) {
        if (texte == null || texte.isBlank()) {
            return true;
        }
        String fiche = (s.getMatricule() + " " + s.getNom() + " " + s.getPrenom()).toLowerCase();
        for (String mot : texte.toLowerCase().trim().split("\\s+")) {
            if (!fiche.contains(mot)) {
                return false;
            }
        }
        return true;
    }

    private void lancer(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void erreur(String titre, Throwable ex) {
        Alert alert = new Alert(Alert.AlertType.ERROR, ex == null ? titre : ex.getMessage());
        alert.setHeaderText(titre);
        alert.showAndWait();
    }

    private void majBoutonRendre() {
        Reservation r = tableReservations.getSelectionModel().getSelectedItem();
        boolean enCours = r != null && r.getDate_retour() == null;
        boolean kmRempli = !kmSaisi.get().isBlank();
        boutonRendre.setDisable(!(enCours && kmRempli));
    }

    private void afficherVehicules(boolean afficher) {
        tableVehicules.setVisible(afficher);
        tableVehicules.setManaged(afficher);
        tableReservations.setVisible(!afficher);
        tableReservations.setManaged(!afficher);
    }


    // FIN JAVAFX

    public String creerSalarie(String nom, String prenom, String matricule) {
        try {
            Salarie s = new Salarie(nom, prenom, matricule);   // ordre du constructeur : nom, prénom, matricule
            reservationService.creerSalarie(s);
            return "Salarié " + matricule + " — " + prenom + " " + nom + " créé.";
        } catch (RegleGestionException | IllegalArgumentException e) {
            return "Refusé : " + e.getMessage();
        }
    }

    public String enregistrerDepart(String matricule, String immatriulation) {
        try {
            reservationService.enregistrerDepart(matricule, immatriulation);
            return "Depart enregistré : " + immatriulation + " " + matricule;
        } catch (RegleGestionException e) {
            return "Départ refusé : " + e.getMessage();
        }
    }


    public String enregistrerRetour(String immatriculation, int kmRetour) {
        try {
            int kmParcourus = reservationService.enregistrerRetour(immatriculation, kmRetour);
            return "Retour enregistré : " + immatriculation + ", " + kmParcourus
                    + " km parcourus. Nouveau kilométrage : " + kmRetour + " km.";
        } catch (RegleGestionException e) {
            return "Retour refusé : " + e.getMessage();
        }
    }

    public String vehiculeEnDepalcement() {
        StringBuilder vehicule = new StringBuilder();
        List<Vehicule> liste = reservationService.vehiculeEnDeplacement();
        vehicule.append("VÉHICULES EN DÉPLACEMENT — ").append(liste.size()).append("\n");
        for (Vehicule v : liste) {
            vehicule.append(v.getImmatriculation()).append(" ").append(v.getMarque()).append(" ").append(v.getModele()).append("\n");
        }
        return vehicule.toString();
    }

    public String historique(String matricule) {
        try {
            StringBuilder historique = new StringBuilder();
            Map<Timestamp, Reservation> resa = reservationService.historique(matricule);
            historique.append("HISTORIQUE — ").append(matricule)
                    .append(" — ").append(resa.size()).append(" réservation(s)\n");
            for (Map.Entry<Timestamp, Reservation> entree : resa.entrySet()) {
                Reservation r = entree.getValue();
                String retour = (r.getDate_retour() == null) ? "en cours" : String.valueOf(r.getDate_retour());
                historique.append(entree.getKey()).append(" → ").append(retour)
                        .append(" ").append(r.getVehicule().getImmatriculation()).append("\n");
            }
            return historique.toString();
        } catch (RegleGestionException e) {
            return ("Refusé : " + e.getMessage());
        }

    }

}
