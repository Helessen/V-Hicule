package cda.vehicules.modele;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class Vehicule {

    private static final String FORMAT_IMMAT = "[A-Z]{2}-\\d{3}-[A-Z]{2}";
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");


    private int id;
    private String immatriculation;
    private String marque;
    private String modele;
    private LocalDate dateMiseCirculation;
    private int kilometrage;
    private boolean dispo;
    /** false = véhicule retiré de la flotte (conservé en base pour l'historique des réservations). */
    private boolean actif = true;

    public Vehicule(int id, String immatriculation, String marque, String modele, LocalDate dateMiseCirculation, int kilometrage) {
        this.id = id;
        setImmatriculation(immatriculation);
        this.marque = marque;
        this.modele = modele;
        this.dateMiseCirculation = dateMiseCirculation;
        setKilometrage(kilometrage);
        this.dispo = false;
    }

    public Vehicule(String immatriculation, String marque, String modele, LocalDate dateMiseCirculation, int kilometrage) {
        setImmatriculation(immatriculation);
        this.marque = marque;
        this.modele = modele;
        this.dateMiseCirculation = dateMiseCirculation;
        setKilometrage(kilometrage);
        this.dispo = false;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getImmatriculation() {
        return immatriculation;
    }

    public void setImmatriculation(String immatriculation) {
        if (immatriculation == null) {
            throw new IllegalArgumentException("l'immatriculation est obligatoire");
        }
        String immat = immatriculation.trim().toUpperCase();
        if(!immat.matches(FORMAT_IMMAT)) {
            throw new IllegalArgumentException("Immatriculation invalide : " + immatriculation + " (ex:  AA-123-AA).");
        }
        this.immatriculation = immat;
    }

    public String getMarque() {
        return marque;
    }

    public void setMarque(String marque) {
        this.marque = marque;
    }

    public String getModele() {
        return modele;
    }

    public void setModele(String modele) {
        this.modele = modele;
    }

    public LocalDate getdateMiseCirculation() {
        return dateMiseCirculation;
    }

    public void setdateMiseCirculation(LocalDate dateMiseCirculation) {
        this.dateMiseCirculation = dateMiseCirculation;
    }

    public int getKilometrage() {
        return kilometrage;
    }

    public void setKilometrage(int kilometrage) {
        if (kilometrage < 0) {
            throw new IllegalArgumentException("Le kilométrage doit être positif.");
        }
        this.kilometrage = kilometrage;
    }

    public boolean isDispo() {
        return dispo;
    }

    public void setDispo(boolean dispo) {
        this.dispo = dispo;
    }

    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    @Override
    public String toString() {
        return String.format("[%03d]  %s | %s %s | mise en circulation le %s | %d km",
                id, immatriculation, marque, modele,
                FORMAT_DATE.format(dateMiseCirculation), kilometrage);
    }
}

