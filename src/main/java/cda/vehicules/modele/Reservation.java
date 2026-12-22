package cda.vehicules.modele;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;

public class Reservation {

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private int id;
    private Vehicule vehicule;
    private Timestamp date_depart;
    private Timestamp date_retour;
    /** Compteur du véhicule au départ (null pour les anciennes réservations). */
    private Integer km_depart;
    /** Compteur du véhicule au retour (0 tant que le véhicule n'est pas rendu). */
    private int km_retour;

    public Reservation(Vehicule vehicule, Timestamp date_depart, Timestamp date_retour, int km_retour) {
        this(0, vehicule, date_depart, date_retour, null, km_retour);
    }

    public Reservation(int id, Vehicule vehicule, Timestamp date_depart, Timestamp date_retour,
                       Integer km_depart, int km_retour) {
        this.id = id;
        this.vehicule = vehicule;
        this.date_depart = date_depart;
        this.date_retour = date_retour;
        this.km_depart = km_depart;
        this.km_retour = km_retour;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Vehicule getVehicule() {
        return vehicule;
    }

    public void setVehicule(Vehicule vehicule) {
        this.vehicule = vehicule;
    }

    public Timestamp getDate_depart() {
        return date_depart;
    }

    public void setDate_depart(Timestamp date_depart) {
        this.date_depart = date_depart;
    }

    public Timestamp getDate_retour() {
        return date_retour;
    }

    public void setDate_retour(Timestamp date_retour) {
        this.date_retour = date_retour;
    }

    public Integer getKm_depart() {
        return km_depart;
    }

    public void setKm_depart(Integer km_depart) {
        this.km_depart = km_depart;
    }

    public int getKm_retour() {
        return km_retour;
    }

    public void setKm_retour(int km_retour) {
        this.km_retour = km_retour;
    }

    public boolean estEnCours() {
        return date_retour == null;
    }

    /** Distance parcourue, ou null si la réservation est en cours ou si le compteur de départ est inconnu. */
    public Integer getKmParcourus() {
        if (estEnCours() || km_depart == null) {
            return null;
        }
        return km_retour - km_depart;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(vehicule.getImmatriculation())
                .append(" | véhicule réservé le ")
                .append(FORMAT_DATE.format(date_depart.toLocalDateTime()));

        if (date_retour != null) {
            sb.append(", rendu le ")
                    .append(FORMAT_DATE.format(date_retour.toLocalDateTime()));
            Integer parcourus = getKmParcourus();
            if (parcourus != null) {
                sb.append(" | ").append(parcourus).append(" km parcourus");
            } else {
                sb.append(" | compteur au retour : ").append(km_retour).append(" km");
            }
        }
        return sb.toString();
    }
}
