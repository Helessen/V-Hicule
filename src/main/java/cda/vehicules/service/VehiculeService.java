package cda.vehicules.service;

import cda.vehicules.DAO.IReservationsDAO;
import cda.vehicules.DAO.IVehiculeDAO;
import cda.vehicules.exception.DAOException;
import cda.vehicules.exception.RegleGestionException;
import cda.vehicules.modele.Flotte;
import cda.vehicules.modele.Vehicule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class VehiculeService {

    private static final Logger log = LogManager.getLogger(VehiculeService.class);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private static final Comparator<Vehicule> PAR_MARQUE_MODELE =
            Comparator.comparing(Vehicule::getMarque).thenComparing(Vehicule::getModele);
    private static final Comparator<Vehicule> PAR_DATE =
            Comparator.comparing(Vehicule::getdateMiseCirculation);
    private static final Comparator<Vehicule> PAR_KM_DECROISSANT =
            Comparator.comparingInt(Vehicule::getKilometrage).reversed();

    private final IVehiculeDAO vehiculeDAO;
    private final IReservationsDAO reservationsDAO;
    private final Flotte flotte;

    public VehiculeService(IVehiculeDAO vehiculeDAO, IReservationsDAO reservationsDAO, Flotte flotte) {
        this.vehiculeDAO = vehiculeDAO;
        this.reservationsDAO = reservationsDAO;
        this.flotte = flotte;
        try {
            flotte.setVehicules(vehiculeDAO.readAll());
            log.info("Flotte chargée : {} véhicules", flotte.getVehicules().size());
        } catch (DAOException e) {
            log.error("Échec du chargement de la flotte", e);
            throw e;
        }
    }

    public void ajouterVehicule(Vehicule v) {
        if (v == null) {
            log.warn("Ajout refusé : aucun véhicule fourni");
            throw new RegleGestionException("aucun véhicule fourni");
        }
        for (Vehicule existant : flotte.getVehicules()) {
            if (existant.getImmatriculation().equalsIgnoreCase(v.getImmatriculation())) {
                log.warn("Ajout refusé : l'immatriculation {} existe déjà", v.getImmatriculation());
                throw new RegleGestionException("l'immatriculation " + v.getImmatriculation() + " existe déjà");
            }
        }

        // Le véhicule a pu être retiré de la flotte auparavant : dans ce cas on le réactive
        // (l'immatriculation est unique en base et son historique de réservations est conservé).
        Vehicule ancien = lireEnBase(v.getImmatriculation());

        v.setActif(true);
        v.setDispo(true);      // un véhicule qui arrive dans la flotte est disponible
        flotte.ajouter(v);

        if (ancien != null) {
            v.setId(ancien.getId());
            log.info("Véhicule réintégré dans la flotte : {}", v.getImmatriculation());
            executor.submit(() -> {
                try {
                    vehiculeDAO.update(v);
                    log.info("Véhicule réactivé en base : {}", v.getImmatriculation());
                } catch (DAOException e) {
                    log.error("Échec de la réactivation de {}", v.getImmatriculation(), e);
                }
            });
            return;
        }

        log.info("Véhicule ajouté à la flotte : {}", v.getImmatriculation());
        executor.submit(() -> {
            try {
                vehiculeDAO.create(v);
                log.info("Véhicule enregistré en base : {}", v.getImmatriculation());
            } catch (DAOException e) {
                log.error("Échec de l'enregistrement de {}", v.getImmatriculation(), e);
            }
        });
    }

    /** Véhicule (actif ou retiré) portant cette immatriculation en base, ou null. */
    private Vehicule lireEnBase(String immat) {
        try {
            return vehiculeDAO.read(immat);
        } catch (DAOException e) {
            return null;
        }
    }

    public Vehicule rechercherParImmatriculation(String immat) {
        for (Vehicule v : flotte.getVehicules()) {
            if (v.getImmatriculation().equalsIgnoreCase(immat)) {
                log.info("Recherche de {} : véhicule trouvé", immat);
                return v;
            }
        }
        log.warn("Recherche de {} : véhicule inconnu", immat);
        throw new RegleGestionException("véhicule inconnu : " + immat);
    }

    public List<Vehicule> afficherFlotte() {
        log.info("Affichage de la flotte : {} véhicules", flotte.getVehicules().size());
        return flotte.getVehicules();
    }

    public boolean estEnDeplacement(Vehicule v) {
        return reservationsDAO.estEnDeplacement(v.getId());
    }

    /**
     * Modifie un véhicule de la flotte.
     *
     * @param immatActuelle      immatriculation du véhicule avant modification
     * @param nouvellesValeurs   véhicule portant les nouvelles valeurs (saisies dans le formulaire)
     */
    public void modifierVehicule(String immatActuelle, Vehicule nouvellesValeurs) {
        if (nouvellesValeurs == null) {
            log.warn("Modification refusée : aucun véhicule fourni");
            throw new RegleGestionException("aucun véhicule fourni");
        }

        Vehicule existant = rechercherParImmatriculation(immatActuelle);

        // La nouvelle immatriculation ne doit pas appartenir à un AUTRE véhicule
        for (Vehicule autre : flotte.getVehicules()) {
            if (autre != existant
                    && autre.getImmatriculation().equalsIgnoreCase(nouvellesValeurs.getImmatriculation())) {
                log.warn("Modification refusée : l'immatriculation {} existe déjà", nouvellesValeurs.getImmatriculation());
                throw new RegleGestionException("l'immatriculation " + nouvellesValeurs.getImmatriculation() + " existe déjà");
            }
        }

        // L'immatriculation peut aussi appartenir à un véhicule retiré de la flotte (unique en base)
        if (!existant.getImmatriculation().equalsIgnoreCase(nouvellesValeurs.getImmatriculation())) {
            Vehicule enBase = lireEnBase(nouvellesValeurs.getImmatriculation());
            if (enBase != null && enBase.getId() != existant.getId()) {
                log.warn("Modification refusée : l'immatriculation {} appartient à un véhicule retiré", nouvellesValeurs.getImmatriculation());
                throw new RegleGestionException("l'immatriculation " + nouvellesValeurs.getImmatriculation()
                        + " appartient à un véhicule retiré de la flotte");
            }
        }

        // Mise à jour de l'objet déjà présent dans la flotte : le tableau et les autres
        // références (réservations…) voient directement les nouvelles valeurs.
        existant.setImmatriculation(nouvellesValeurs.getImmatriculation());
        existant.setMarque(nouvellesValeurs.getMarque());
        existant.setModele(nouvellesValeurs.getModele());
        existant.setdateMiseCirculation(nouvellesValeurs.getdateMiseCirculation());
        existant.setKilometrage(nouvellesValeurs.getKilometrage());
        log.info("Véhicule modifié dans la flotte : {} -> {}", immatActuelle, existant.getImmatriculation());

        // On passe "existant" (et non nouvellesValeurs) : c'est lui qui porte l'id en base,
        // même s'il vient d'être ajouté et que son INSERT est encore dans la file de l'executor.
        executor.submit(() -> {
            try {
                if (vehiculeDAO.update(existant)) {
                    log.info("Véhicule mis à jour en base : {}", existant.getImmatriculation());
                } else {
                    log.warn("Aucune ligne mise à jour en base pour {}", existant.getImmatriculation());
                }
            } catch (DAOException e) {
                log.error("Échec de la mise à jour de {}", existant.getImmatriculation(), e);
            }
        });
    }

    public void retirerVehicule(String immat) {
        Vehicule v = rechercherParImmatriculation(immat);

        if (reservationsDAO.estEnDeplacement(v.getId())) {
            log.warn("Retrait refusé : le véhicule {} est en déplacement", v.getImmatriculation());
            throw new RegleGestionException("le véhicule " + v.getImmatriculation()
                    + " est en déplacement. Enregistrez son retour d'abord.");
        }

        // Retrait "logique" : le véhicule reste en base (actif = false) pour que les
        // réservations passées puissent toujours l'afficher.
        flotte.getVehicules().remove(v);
        v.setActif(false);
        log.info("Véhicule retiré de la flotte : {}", v.getImmatriculation());

        executor.submit(() -> {
            try {
                vehiculeDAO.desactiver(v.getId());
                log.info("Véhicule désactivé en base : {}", v.getImmatriculation());
            } catch (DAOException e) {
                log.error("Échec du retrait de {}", v.getImmatriculation(), e);
            }
        });
    }

    public List<Vehicule> trierParMarqueModele() {
        List<Vehicule> copie = new ArrayList<>(flotte.getVehicules());
        copie.sort(PAR_MARQUE_MODELE);
        log.info("Tri de la flotte par marque et modèle");
        return copie;
    }

    public List<Vehicule> trierParDate() {
        List<Vehicule> copie = new ArrayList<>(flotte.getVehicules());
        copie.sort(PAR_DATE);
        log.info("Tri de la flotte par date de mise en circulation");
        return copie;
    }

    public List<Vehicule> trierParKmDecroissant() {
        List<Vehicule> copie = new ArrayList<>(flotte.getVehicules());
        copie.sort(PAR_KM_DECROISSANT);
        log.info("Tri de la flotte par kilométrage décroissant");
        return copie;
    }

    public void fermer() throws InterruptedException {
        log.info("Arrêt du service véhicules");
        executor.shutdown();
        if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
            log.warn("Arrêt forcé : des écritures en base n'étaient pas terminées");
            executor.shutdownNow();
        }
    }
}
