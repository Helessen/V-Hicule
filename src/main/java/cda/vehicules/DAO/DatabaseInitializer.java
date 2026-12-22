package cda.vehicules.DAO;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Prépare la base au premier lancement :
 * <ul>
 *     <li>base vide : crée les tables (sql/schema.sql) et insère les données de démonstration (sql/data.sql) ;</li>
 *     <li>base existante : ajoute les colonnes apparues depuis (actif, km_depart) si elles manquent.</li>
 * </ul>
 */
public final class DatabaseInitializer {

    private static final Logger log = LogManager.getLogger(DatabaseInitializer.class);

    private static final String SCRIPT_SCHEMA = "/sql/schema.sql";
    private static final String SCRIPT_DONNEES = "/sql/data.sql";

    private DatabaseInitializer() {
    }

    static void initialiser(Connection cnx) throws SQLException {
        if (!tableExiste(cnx, "Vehicule")) {
            log.info("Base vide : création des tables et insertion des données de démonstration");
            executerScript(cnx, SCRIPT_SCHEMA);
            executerScript(cnx, SCRIPT_DONNEES);
            return;
        }
        // Mise à niveau d'une base créée avec une ancienne version de l'application
        if (!colonneExiste(cnx, "Vehicule", "actif")) {
            log.info("Ajout de la colonne Vehicule.actif");
            executer(cnx, "ALTER TABLE Vehicule ADD COLUMN actif BOOLEAN NOT NULL DEFAULT TRUE");
        }
        if (!colonneExiste(cnx, "Reservation", "km_depart")) {
            log.info("Ajout de la colonne Reservation.km_depart");
            executer(cnx, "ALTER TABLE Reservation ADD COLUMN km_depart INT");
        }
    }

    /** Vrai si la table existe (comparaison sans tenir compte de la casse : H2 stocke les noms en majuscules). */
    private static boolean tableExiste(Connection cnx, String table) throws SQLException {
        try (ResultSet rs = cnx.getMetaData().getTables(null, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                if (table.equalsIgnoreCase(rs.getString("TABLE_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean colonneExiste(Connection cnx, String table, String colonne) throws SQLException {
        try (ResultSet rs = cnx.getMetaData().getColumns(null, null, "%", "%")) {
            while (rs.next()) {
                if (table.equalsIgnoreCase(rs.getString("TABLE_NAME"))
                        && colonne.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void executer(Connection cnx, String requete) throws SQLException {
        try (Statement st = cnx.createStatement()) {
            st.execute(requete);
        }
    }

    /** Exécute un script SQL du classpath, instruction par instruction (séparées par des ';'). */
    private static void executerScript(Connection cnx, String ressource) throws SQLException {
        String script;
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream(ressource)) {
            if (in == null) {
                throw new IllegalStateException("Script SQL introuvable : " + ressource);
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Lecture impossible de " + ressource, e);
        }

        // Retire les commentaires "-- ..." (jusqu'à la fin de la ligne)
        script = script.replaceAll("--[^\\r\\n]*", "");

        try (Statement st = cnx.createStatement()) {
            for (String instruction : script.split(";")) {
                if (!instruction.isBlank()) {
                    st.execute(instruction.trim());
                }
            }
        }
    }
}
