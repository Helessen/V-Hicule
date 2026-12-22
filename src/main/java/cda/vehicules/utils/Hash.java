package cda.vehicules.utils;

import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class Hash {

    /** Le hash est lu dans le classpath : fonctionne depuis IntelliJ ET depuis le .jar (avant : chemin src/main/resources). */
    private static final String FICHIER_HASH = "/passworHash.hash";

    public static boolean checkPassword(String pwd) throws IOException {
        String hash = lireRessource(FICHIER_HASH).trim();
        return BCrypt.checkpw(pwd, hash);
    }

    public static String lireRessource(String ressource) throws IOException {
        try (InputStream in = Hash.class.getResourceAsStream(ressource)) {
            if (in == null) {
                throw new IOException("Ressource introuvable : " + ressource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
