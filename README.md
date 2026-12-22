# V-Hicule

Application JavaFX de gestion d'une flotte de véhicules : salariés, réservations, export PDF et export chiffré (AES-GCM).

## Lancer le projet

Avec un JDK 17 ou plus récent et Maven :

    mvn clean javafx:run

La base H2 et ses données de démonstration, ainsi que la clé AES, sont créées dans `data/` au premier lancement.

Connexion de démonstration : identifiant `admin`, mot de passe `demo`.

## Envoi de mail (facultatif)

Copier `src/main/resources/configMail.properties.example` sous le nom `configMail.properties` dans le même dossier, puis y mettre une clé API Brevo. Sans ce fichier, l'application fonctionne mais n'envoie pas de mail.

## Auteurs

Projet de formation CDA réalisé en binôme par [Helessen](https://github.com/Helessen) et [Simon](https://github.com/Shnaba).
