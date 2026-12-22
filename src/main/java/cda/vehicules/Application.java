package cda.vehicules;

import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class Application extends javafx.application.Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(Application.class.getResource("auth-view.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 400, 375);
        stage.setTitle("Authentification");
        stage.setResizable(false);
        stage.setScene(scene);
        stage.show();
    }
}
