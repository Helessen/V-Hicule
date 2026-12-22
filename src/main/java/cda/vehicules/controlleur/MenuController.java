package cda.vehicules.controlleur;


import cda.vehicules.Application;
import cda.vehicules.utils.DataFactory;
import javafx.beans.value.ChangeListener;
import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.transform.Scale;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;

public class MenuController {

    @FXML
    private BorderPane racine;

    @FXML
    private Pane fond;

    @FXML
    private Button boutonReservations;
    @FXML
    private Button boutonVehicules;
    @FXML
    private Button boutonExports;

    private static final String[] CLASSES_FOND = {
            "fond-garage",
            "fond-garage-vehicule",
            "fond-garage-salarie",
            "fond-garage-export"
    };

    private final DataFactory dataFactory = DataFactory.getInstance();

    /** Écran d'accueil (les 3 zones cliquables), mémorisé pour pouvoir y revenir. */
    private Node ecranAccueil;

    @FXML
    private void initialize() {
        ecranAccueil = racine.getCenter();
    }

    /** Taille "de référence" de l'interface : tout est dessiné pour 1280 x 720 puis mis à l'échelle. */
    private static final double LARGEUR = 1280;
    private static final double HAUTEUR = 720;

    public void menuScene(Window w) throws IOException {
        FXMLLoader loader = new FXMLLoader();
        loader.setLocation(Application.class.getResource("menu-view.fxml"));
        Region contenu = loader.load();

        // L'interface garde TOUJOURS sa taille de référence : les zones cliquables restent
        // donc exactement sur les portes de garage. C'est l'ensemble qui est agrandi ou
        // réduit d'un bloc (comme un zoom), en gardant les proportions.
        contenu.setMinSize(LARGEUR, HAUTEUR);
        contenu.setPrefSize(LARGEUR, HAUTEUR);
        contenu.setMaxSize(LARGEUR, HAUTEUR);

        Scale zoom = new Scale(1, 1, 0, 0);
        contenu.getTransforms().add(zoom);

        // Group : sa taille suit le contenu zoomé ; StackPane : le centre dans la fenêtre
        // (bandes sur les côtés si la fenêtre n'a pas les mêmes proportions)
        StackPane cadre = new StackPane(new Group(contenu));
        cadre.setStyle("-fx-background-color: #2b3240;");

        ChangeListener<Number> adapter = (obs, ancien, nouveau) -> {
            double facteur = Math.min(cadre.getWidth() / LARGEUR, cadre.getHeight() / HAUTEUR);
            if (facteur > 0) {
                zoom.setX(facteur);
                zoom.setY(facteur);
            }
        };
        cadre.widthProperty().addListener(adapter);
        cadre.heightProperty().addListener(adapter);

        // Taille de départ : 1280 x 720, ou moins si l'écran est plus petit
        Rectangle2D ecran = Screen.getPrimary().getVisualBounds();
        double depart = Math.min(1, Math.min(ecran.getWidth() * 0.95 / LARGEUR, ecran.getHeight() * 0.9 / HAUTEUR));

        Scene scene = new Scene(cadre, LARGEUR * depart, HAUTEUR * depart);
        // Nouvelle fenêtre plutôt que réutiliser celle du login : sous Windows, une fenêtre créée
        // non redimensionnable garde parfois le bouton "Agrandir" grisé même après setResizable(true).
        Stage stage = new Stage();
        stage.setResizable(true);
        stage.setTitle("V-Hicule");
        stage.setScene(scene);
        stage.sizeToScene();     // adapte la taille de la fenêtre à la nouvelle scène
        stage.setMinWidth(800);  // en dessous, le texte devient illisible
        stage.setMinHeight(480);
        stage.centerOnScreen();  // recalcule la position pour centrer la fenêtre
        stage.show();
        if (w != null) {
            w.hide();            // ferme la fenêtre d'authentification
        }
    }

    /** Bouton "Accueil" (et clic sur le logo) : revient à l'écran des 3 choix. */
    @FXML
    public void onAccueil() {
        deselectBouton(boutonReservations);
        deselectBouton(boutonVehicules);
        deselectBouton(boutonExports);
        resetFond();
        racine.setCenter(ecranAccueil);
    }

    @FXML
    public void onReservations() throws IOException {
        deselectBouton(boutonVehicules);
        deselectBouton(boutonExports);
        selectBouton(boutonReservations);
        afficherEcran("reservation-view.fxml");
    }

    @FXML
    public void onVehicules() throws IOException {
        deselectBouton(boutonReservations);
        deselectBouton(boutonExports);
        selectBouton(boutonVehicules);
        afficherEcran("vehicules-view.fxml");
    }

    @FXML
    public void onExports() throws IOException {
        deselectBouton(boutonReservations);
        deselectBouton(boutonVehicules);
        selectBouton(boutonExports);
        afficherEcran("exports-view.fxml");
    }

    private void afficherEcran(String fichier) throws IOException {
        racine.setCenter(FXMLLoader.load(Application.class.getResource(fichier)));
    }

    private void selectBouton(Button b) {
        b.getStyleClass().remove("bouton-menu");
        b.getStyleClass().add("bouton-menu-selected");
        b.setStyle("-fx-text-fill: white");
    }

    private void deselectBouton(Button b) {
        b.getStyleClass().remove("bouton-menu-selected");
        b.getStyleClass().add("bouton-menu");
        b.setStyle("-fx-text-fill: #3e4656");
    }

    @FXML
    private void onHoverVehicules() {
        updateFond(1);
    }

    @FXML
    private void onHoverSalarie() {
        updateFond(2);
    }

    @FXML
    private void onHoverExport() {
        updateFond(3);
    }

    @FXML
    private void resetFond() {
        updateFond(0);
    }

    private void updateFond(int num) {
        fond.getStyleClass().removeAll(CLASSES_FOND);

        switch (num) {
            case 1 -> fond.getStyleClass().add("fond-garage-vehicule");
            case 2 -> fond.getStyleClass().add("fond-garage-salarie");
            case 3 -> fond.getStyleClass().add("fond-garage-export");
            default -> fond.getStyleClass().add("fond-garage");
        }
    }


}
