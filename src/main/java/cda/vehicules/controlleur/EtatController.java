package cda.vehicules.controlleur;

import cda.vehicules.exception.MailException;
import cda.vehicules.service.ExportService;
import cda.vehicules.service.MailService;
import cda.vehicules.service.PdfService;
import cda.vehicules.utils.ChiffrementAES;
import cda.vehicules.utils.DataFactory;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;

public class EtatController {

    private final DataFactory dataFactory = DataFactory.getInstance();
    private final ExportService exportService = dataFactory.getExportService();
    private final PdfService pdfService = dataFactory.getPdfService();
    private final MailService mailService = dataFactory.getMailService();

    @FXML private Label messageExport;
    @FXML private TextArea apercu;

    private String sujet = "Etat de la flotte";
    private String message = "Ci-joint l'état de la flotte de véhicules.";

    /*
    public EtatController(ExportService exportService, PdfService pdfService, MailService mailService) {
        this.exportService = exportService;
        this.pdfService = pdfService;
        this.mailService = mailService;
    }*/

    @FXML
    private void onEtatFlotte() {
        // 1) le PDF : s'il échoue, on s'arrête là
        try {
            pdfService.exportPDF();
            apercu.setText(pdfService.genEtatFlotte());
        } catch (IOException e) {
            afficherMessage("Erreur lors de la génération du PDF : " + e.getMessage(), true);
            return;
        }
        // 2) le mail : un échec (pas de réseau, clé API...) ne doit pas faire croire que le PDF a échoué
        try {
            mailService.envoyerMail(sujet, message);
            afficherMessage("PDF généré (" + dataFactory.getFichierPdf() + ") et envoyé par mail.", false);
        } catch (MailException e) {
            afficherMessage("PDF généré (" + dataFactory.getFichierPdf() + "), mais l'envoi du mail a échoué.", true);
        }
    }

    @FXML
    private void onExportSalarieReservation() {
        try {
            exporter();
            apercu.setText(lireFichierExport()); // affiche le texte en apperçu (avant qu'il soit un pdf)
            afficherMessage("Export chiffré créé (salaries.enc, reservations.enc).", false);
        } catch (IOException | GeneralSecurityException e) {
            afficherMessage("Erreur d'export : " + e.getMessage(), true);
        }
    }

    @FXML
    private void onLireFichierExporte() {
        try {
            apercu.setText(lireFichierExport()); // affiche le texte en apperçu (avant qu'il soit un pdf)
            afficherMessage("Fichiers déchiffrés.", false);
        } catch (NoSuchFileException e) {
            afficherMessage("Aucun export trouvé : lancez d'abord l'export.", true);
        } catch (IOException | GeneralSecurityException e) {
            afficherMessage("Erreur de lecture : " + e.getMessage(), true);
        }

    }

    private void afficherMessage(String texte, boolean erreur) {
        messageExport.setText(texte);
        messageExport.getStyleClass().remove("message-erreur");
        if (erreur) messageExport.getStyleClass().add("message-erreur");
    }

    public void genPdfMail() throws IOException, MailException {
        pdfService.exportPDF();
        mailService.envoyerMail(sujet, message);
    }

    public void exporter() throws GeneralSecurityException, IOException {
        exportService.exportSalaries("salaries.enc");
        exportService.exportReservations("reservations.enc");
    }

    public String lireFichierExport() throws IOException, GeneralSecurityException {
        String salaries = ChiffrementAES.dechiffrer(
                ChiffrementAES.chargerCle(exportService.getKeyFile()),
                exportService.getRepertoireExport().resolve("salaries.enc")
                );
        String reservations = ChiffrementAES.dechiffrer(
                ChiffrementAES.chargerCle(exportService.getKeyFile()),
                exportService.getRepertoireExport().resolve("reservations.enc")
        );
        return salaries + "\n" + reservations;
    }
}
