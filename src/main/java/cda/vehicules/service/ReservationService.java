package cda.vehicules.service;

import cda.vehicules.DAO.IReservationsDAO;
import cda.vehicules.DAO.ISalarieDAO;
import cda.vehicules.DAO.IVehiculeDAO;
import cda.vehicules.exception.DAOException;
import cda.vehicules.exception.RegleGestionException;
import cda.vehicules.modele.*;


import java.sql.Timestamp;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ReservationService {

    private static final Logger log = LogManager.getLogger(ReservationService.class);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private List<Reservations<Salarie, Timestamp, Reservation>> lesReservations = new ArrayList<>();

    private final ISalarieDAO salarieDAO;
    private final IReservationsDAO<Salarie, Timestamp, Reservation> reservationsDAO;
    private final IVehiculeDAO vehiculeDAO;
    private final Flotte flotte;

    public ReservationService(ISalarieDAO salarieDAO, IReservationsDAO<Salarie, Timestamp, Reservation> reservationsDAO, IVehiculeDAO vehiculeDAO, Flotte flotte) {
        this.salarieDAO = salarieDAO;
        this.reservationsDAO = reservationsDAO;
        this.vehiculeDAO = vehiculeDAO;
        this.flotte = flotte;
        lesReservations.addAll(reservationsDAO.readAll());

    }

    /** Renvoie le carnet de réservations du salarié qui a ce matricule, ou null s'il n'existe pas. */
    public synchronized Reservations<Salarie, Timestamp, Reservation> trouverCarnet(String matricule) {
        for (Reservations<Salarie, Timestamp, Reservation> r : lesReservations) {
            if(r.getSalarie().getMatricule().equals(matricule)) {
                return r;
            }
        }
        return null;
    }

    /** Renvoie la liste de tous les salaries */
    public List<Salarie> tousLesSalaries() {
        return salarieDAO.readAll();
    }

    /** Renvoie vrai si le salarié n'a AUCUNE réservation en cours (il peut donc réserver). */
    public boolean estDisponible(Salarie s) {
        return reservationsDAO.trouverVehiculeEnCours(s.getMatricule()) == null;
    }

    /** Véhicules de la flotte (actifs) qui ne sont pas en déplacement, recalculé à chaque appel. */
    public List<Vehicule> vehiculesDisponibles() {
        List<Vehicule> dispo = new ArrayList<>();
        for (Vehicule v : new ArrayList<>(flotte.getVehicules())) {
            boolean libre = !reservationsDAO.estEnDeplacement(v.getId());
            v.setDispo(libre);
            if (libre) {
                dispo.add(v);
            }
        }
        return dispo;
    }

    /** Retourne le véhicule correspondant à l'immatriculation ou null */
    private Vehicule lireVehicule(String immatriculation) {
        try {
            return vehiculeDAO.read(immatriculation);
        } catch (DAOException e) {
            return null;
        }
    }

    /** Crée un salarié, vérifie que son matricule n'existe pas déjà, lui crée un carnet vide en mémoire */
    public synchronized void creerSalarie(Salarie s) {
        if (s == null) {
            log.warn("Ajout refusé : aucun salarié fourni");
            throw new RegleGestionException("Aucun salarié fourni !");
        }
        if (s.getNom() == null || s.getNom().isBlank() || s.getPrenom() == null || s.getPrenom().isBlank()) {
            log.warn("Ajout refusé : nom ou prénom vide");
            throw new RegleGestionException("Le nom et le prénom sont obligatoires");
        }
        if (trouverCarnet(s.getMatricule()) != null) {
            log.warn("Ajout refusé : le matricule {} existe déjà", s.getMatricule());
            throw new RegleGestionException("Le matricule " + s.getMatricule() + " existe déjà");
        }

        // Écriture en base tout de suite (appelé depuis une Task côté JavaFX) : si elle échoue,
        // l'utilisateur est prévenu au lieu de voir un salarié qui disparaîtra au prochain lancement.
        try {
            salarieDAO.create(s);
        } catch (DAOException e) {
            log.error("Échec de l'enregistrement de {}", s.getMatricule(), e);
            throw new RegleGestionException("impossible d'enregistrer le salarié en base");
        }
        s.setDispo(true);                       // un nouveau salarié n'a pas de véhicule
        lesReservations.add(new Reservations<>(s));
        log.info("Salarié enregistré : {}", s.getMatricule());
    }

    /**
     * Enregistre le départ d'un véhicule avec un salarié.
     * L'écriture en base est faite tout de suite (et non plus en arrière-plan) : les contrôles
     * "véhicule déjà en déplacement" / "salarié déjà en déplacement" lisent la base, donc une
     * écriture différée permettait de réserver deux fois le même véhicule.
     * À appeler depuis un thread de fond (Task) côté JavaFX.
     */
    public synchronized void enregistrerDepart(String matricule, String immatriculation) {
        Reservations<Salarie, Timestamp, Reservation> resa = trouverCarnet(matricule);

        if (resa == null) {
            log.warn("Départ refusé : le matricule {} n'existe pas", matricule);
            throw new RegleGestionException ("Le matricule " + matricule + " n'existe pas");
        }

        Vehicule v = lireVehicule(immatriculation);

        if (v == null) {
            log.warn("Départ refusé : véhicule inconnu");
            throw new RegleGestionException("véhicule inconnu");
        }
        if (!v.isActif()) {
            log.warn("Départ refusé : le véhicule {} a été retiré de la flotte", immatriculation);
            throw new RegleGestionException("ce véhicule a été retiré de la flotte");
        }
        if (reservationsDAO.estEnDeplacement(v.getId())) {
            log.warn("Départ refusé : véhicule en déplacement");
            throw new RegleGestionException("ce véhicule est en déplacement");
        }

        Integer idEnCours = reservationsDAO.trouverVehiculeEnCours(matricule);
        if(idEnCours != null) {
            log.warn("Départ refusé : {} a déjà un véhicule en déplacement", matricule);
            throw new RegleGestionException("Ce salarié a déjà un véhicule en déplacement");
        }

        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        Reservation nouvelle = new Reservation(0, v, maintenant, null, v.getKilometrage(), 0);

        Reservations<Salarie, Timestamp, Reservation> aInserer = new Reservations<>(resa.getSalarie());
        aInserer.getReservations().put(maintenant, nouvelle);

        try {
            reservationsDAO.create(aInserer);
        } catch (DAOException e) {
            log.error("Échec de l'enregistrement du départ de {}", immatriculation, e);
            throw new RegleGestionException("impossible d'enregistrer la réservation en base");
        }

        // La base est à jour : on met à jour la mémoire
        resa.getReservations().put(maintenant, nouvelle);
        marquerDispo(v.getId(), false);
        log.info("Départ enregistré : {} avec {}", immatriculation, matricule);
    }

    /** Met à jour l'indicateur "dispo" du véhicule correspondant dans la flotte. */
    private void marquerDispo(int idVehicule, boolean dispo) {
        for (Vehicule fv : flotte.getVehicules()) {
            if (fv.getId() == idVehicule) {
                fv.setDispo(dispo);
            }
        }
    }

    /**
     * Enregistre le retour à partir de la distance parcourue : le nouveau compteur est calculé
     * avec le kilométrage actuel du véhicule en base (et non une copie éventuellement périmée).
     */
    public int rendre(String immatriculation, int kmParcourus) {
        if (kmParcourus < 0) {
            throw new RegleGestionException("le nombre de kilomètres parcourus ne peut pas être négatif");
        }
        Vehicule v = lireVehicule(immatriculation);
        if (v == null) {
            log.warn("Retour refusé : véhicule inconnu");
            throw new RegleGestionException("véhicule inconnu");
        }
        enregistrerRetour(immatriculation, v.getKilometrage() + kmParcourus);
        return kmParcourus;
    }

    /** Enregistre le retour d'un véhicule (kmRetour = compteur au retour) */
    public synchronized int enregistrerRetour(String immatriculation, int kmRetour) {
        Vehicule v = lireVehicule(immatriculation);

        if (v == null) {
            log.warn("Retour refusé : véhicule inconnu");
            throw new RegleGestionException("véhicule inconnu");
        }
        if (!reservationsDAO.estEnDeplacement(v.getId())) {
            log.warn("Retour refusé : véhicule pas en déplacement");
            throw new RegleGestionException("ce véhicule n'est pas en déplacement");
        }
        if (kmRetour < v.getKilometrage()) {
            log.warn("Retour refusé pour {} : kilométrage inférieur au compteur ({} km)", immatriculation, v.getKilometrage());
            throw new RegleGestionException("kilométrage inférieur au compteur actuel " + v.getKilometrage());
        }

        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        reservationsDAO.cloturer(v.getId(), maintenant, kmRetour);
        int kmParcourus = kmRetour - v.getKilometrage();
        v.setKilometrage(kmRetour);
        vehiculeDAO.update(v);

        for (Vehicule fv : flotte.getVehicules()) {
            if (fv.getId() == v.getId()) {
                fv.setKilometrage(kmRetour);
                fv.setDispo(true);
            }
        }

        /** Met à jour la mémoire : cloturer() n'a modifié que la base. */
        for (Reservations<Salarie, Timestamp, Reservation> carnet : lesReservations) {
            for (Map.Entry<Timestamp, Reservation> e : carnet.getReservations().entrySet()) {
                Reservation res = e.getValue();
                if (res.getDate_retour() == null && res.getVehicule().getId() == v.getId()) {
                    res.setDate_retour(maintenant);
                    res.setKm_retour(kmRetour);
                    res.getVehicule().setKilometrage(kmRetour);
                }
            }
        }

        log.info("Retour de {} à {} km", immatriculation, kmRetour);

        return kmParcourus;
    }

    /** historique des réservations d'un salarié  */
    public Map<Timestamp, Reservation> historique(String matricule) {
        Reservations<Salarie, Timestamp, Reservation> resa = trouverCarnet(matricule);
        if (resa == null) {
            log.warn("Historique refusé : le matricule {} n'existe pas", matricule);
            throw new RegleGestionException("Cet historique n'est pas disponible, le matricule " + matricule + " n'existe pas !");
        }
        log.info("Historique {} consulté", matricule);
        Map<Timestamp, Reservation> trie = new TreeMap<>(Comparator.reverseOrder());
        trie.putAll(resa.getReservations());
        return trie;
    }

    /** liste des véhicules actuellement en déplacement. */
    public List<Vehicule> vehiculeEnDeplacement() {
        List<Vehicule> enDeplacement = new ArrayList<>();

        for (Vehicule v : vehiculeDAO.readAll()) {
            if (reservationsDAO.estEnDeplacement(v.getId())) {
                enDeplacement.add(v);
            }
        }
        log.info("Consultation des véhicules en déplacement : {}", enDeplacement.size());
        return enDeplacement;
    }

    public void fermer() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(2000, TimeUnit.MILLISECONDS)) {
            executor.shutdownNow();
        }
    }

}
