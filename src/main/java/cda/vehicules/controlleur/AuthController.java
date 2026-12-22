package cda.vehicules.controlleur;

import cda.vehicules.utils.DataFactory;
import cda.vehicules.utils.Hash;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.io.IOException;

public class AuthController {

    @FXML
    private TextField login;
    @FXML
    private PasswordField password;
    @FXML
    private Label results;

    private final String LOGIN = "admin";

    private final DataFactory dataFactory = DataFactory.getInstance();

    @FXML
    protected void onConfirm() {
        String log = login.getText();
        String pwd = password.getText();

        try {
            if (!log.equals(LOGIN) || !Hash.checkPassword(pwd)) {
                results.setText("Incorrect login or password.");
                return;
            }
        } catch (IOException e) {
            System.err.println(e.getMessage());
            results.setText("Error");
            return;
        }

        // Launch home page
        MenuController menuController = new MenuController();
        try {
            menuController.menuScene(login.getScene().getWindow());
        } catch (IOException e) {
            System.out.println(e.getMessage());
            results.setText("Failed to load home page.");
        }
    }

    @FXML
    protected void onClear() {
        login.clear();
        password.clear();
        results.setText("");
    }

    @FXML
    protected void onCancel() {
        Platform.exit();
    }

}
