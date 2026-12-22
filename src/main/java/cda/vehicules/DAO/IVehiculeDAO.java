package cda.vehicules.DAO;

import cda.vehicules.modele.Vehicule;

import java.util.List;

public interface IVehiculeDAO {
    Vehicule create(Vehicule v);
    /** Lit un véhicule par son id, même s'il a été retiré de la flotte (utile pour l'historique). */
    Vehicule read(int id);
    /** Lit un véhicule par son immatriculation, même s'il a été retiré de la flotte. */
    Vehicule read(String immat);
    /** Renvoie uniquement les véhicules encore dans la flotte (actif = true). */
    List<Vehicule> readAll();
    boolean update(Vehicule v);
    /** Retire le véhicule de la flotte (actif = false) sans le supprimer, pour ne pas casser les réservations. */
    boolean desactiver(int id);
}
