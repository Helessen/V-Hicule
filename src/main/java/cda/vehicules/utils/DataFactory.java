package cda.vehicules.utils;

import cda.vehicules.DAO.*;
import cda.vehicules.modele.*;
import cda.vehicules.service.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class DataFactory {

    private static DataFactory instance;

    DAOFactory factory = DAOFactory.getInstance();

    // CHIFFREMENT AES //
    // La clé est générée dans data/aes.key au premier lancement (data/ n'est pas versionné)
    private Path keyFile = preparerCle(Path.of("data", "aes.key"));
    private Path repertoireExports = Path.of("exports");

    // PDF //
    private String fichierPdf = "exports/etatFlotte.pdf";

    // DAO //
    private IVehiculeDAO vehiculeDAO = new VehiculeDAO(factory);
    private ISalarieDAO salarieDAO = new SalarieDAO(factory);
    private IReservationsDAO<Salarie, Timestamp, Reservation> reservationsDAO = new ReservationsDAO(factory);

    // MODELES //
    private Flotte flotte = new Flotte();

    // SERVICES //
    private VehiculeService vehiculeService = new VehiculeService(vehiculeDAO, reservationsDAO, flotte);
    private ReservationService reservationService = new ReservationService(salarieDAO, reservationsDAO, vehiculeDAO, flotte);
    private ExportService exportService = new ExportService(salarieDAO, reservationsDAO, repertoireExports, keyFile);
    private PdfService pdfService = new PdfService(reservationsDAO, flotte, fichierPdf);
    private MailService mailService = new MailService();


    private static Path preparerCle(Path cible) {
        try {
            if (Files.notExists(cible)) {
                Files.createDirectories(cible.getParent());
                ChiffrementAES.sauvegarderCle(ChiffrementAES.genererCle(), cible);
            }
            return cible;
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de préparer la clé AES " + cible, e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Impossible de générer la clé AES", e);
        }
    }

    private DataFactory() {
        try {
            Files.createDirectories(repertoireExports);   // exports/ est ignoré par git : on le crée
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de créer le dossier " + repertoireExports, e);
        }
        flotte.setVehicules(vehiculeDAO.readAll());
        for (Vehicule v : flotte.getVehicules())
                v.setDispo(!reservationsDAO.estEnDeplacement(v.getId()));
    }

    public static synchronized DataFactory getInstance() {
        if (instance == null) {
            instance = new DataFactory();
        }
        return instance;
    }

    public Path getKeyFile() {
        return keyFile;
    }

    public void setKeyFile(Path keyFile) {
        this.keyFile = keyFile;
    }

    public Path getRepertoireExports() {
        return repertoireExports;
    }

    public void setRepertoireExports(Path repertoireExports) {
        this.repertoireExports = repertoireExports;
    }

    public String getFichierPdf() {
        return fichierPdf;
    }

    public void setFichierPdf(String fichierPdf) {
        this.fichierPdf = fichierPdf;
    }

    public IVehiculeDAO getVehiculeDAO() {
        return vehiculeDAO;
    }

    public ISalarieDAO getSalarieDAO() {
        return salarieDAO;
    }

    public IReservationsDAO<Salarie, Timestamp, Reservation> getReservationsDAO() {
        return reservationsDAO;
    }

    public Flotte getFlotte() {
        return flotte;
    }

    public VehiculeService getVehiculeService() {
        return vehiculeService;
    }

    public ReservationService getReservationService() {
        return reservationService;
    }

    public ExportService getExportService() {
        return exportService;
    }

    public PdfService getPdfService() {
        return pdfService;
    }

    public MailService getMailService() {
        return mailService;
    }


}
