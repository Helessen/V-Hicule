-- Schéma de la base V-Hicule (H2).
-- Exécuté automatiquement par DatabaseInitializer quand la base est vide.

CREATE TABLE IF NOT EXISTS Salarie (
    matricule  VARCHAR(6)  NOT NULL PRIMARY KEY,
    nom        VARCHAR(50) NOT NULL,
    prenom     VARCHAR(50) NOT NULL
);

CREATE TABLE IF NOT EXISTS Vehicule (
    id                     INT AUTO_INCREMENT PRIMARY KEY,
    immatriculation        VARCHAR(9)  NOT NULL UNIQUE,
    marque                 VARCHAR(50) NOT NULL,
    modele                 VARCHAR(50) NOT NULL,
    date_mise_circulation  DATE        NOT NULL,
    kilometrage            INT         NOT NULL DEFAULT 0,
    -- FALSE = véhicule retiré de la flotte (on ne le supprime jamais pour garder l'historique des réservations)
    actif                  BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS Reservation (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    matricule    VARCHAR(6) NOT NULL,
    id_vehicule  INT        NOT NULL,
    date_depart  TIMESTAMP  NOT NULL,
    date_retour  TIMESTAMP,              -- NULL tant que le véhicule n'est pas rendu
    km_depart    INT,                    -- compteur au départ
    km_retour    INT,                    -- compteur au retour
    CONSTRAINT fk_resa_salarie  FOREIGN KEY (matricule)   REFERENCES Salarie(matricule),
    CONSTRAINT fk_resa_vehicule FOREIGN KEY (id_vehicule) REFERENCES Vehicule(id)
);
