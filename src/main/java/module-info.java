module cda.vehicules.demo {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires com.h2database;
    requires com.fasterxml.jackson.databind;
    requires org.apache.logging.log4j;
    requires jbcrypt;
    requires sib.api.v3.sdk;
    requires io;
    requires kernel;
    requires layout;


    opens cda.vehicules.modele to javafx.base;
    opens cda.vehicules to javafx.fxml;
    exports cda.vehicules;
    exports cda.vehicules.controlleur;
    opens cda.vehicules.controlleur to javafx.fxml;
}