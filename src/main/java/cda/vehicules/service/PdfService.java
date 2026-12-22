package cda.vehicules.service;

import cda.vehicules.DAO.IReservationsDAO;
import cda.vehicules.modele.Flotte;
import cda.vehicules.modele.Reservation;
import cda.vehicules.modele.Reservations;
import cda.vehicules.modele.Salarie;
import cda.vehicules.modele.Vehicule;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Text;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Génère le PDF "État de la flotte" : en-tête, chiffres clés, tableau de la flotte
 * et liste des véhicules en déplacement (avec le salarié et la date de départ).
 */
public class PdfService {

    private static final Logger log = LogManager.getLogger(PdfService.class);

    // Couleurs de l'application (voir style.css)
    private static final Color BLEU = new DeviceRgb(0x2e, 0x86, 0xde);
    private static final Color ARDOISE = new DeviceRgb(0x3e, 0x46, 0x56);
    private static final Color GRIS_CLAIR = new DeviceRgb(0xf3, 0xf5, 0xf8);
    private static final Color GRIS_TEXTE = new DeviceRgb(0x6b, 0x72, 0x80);
    private static final Color VERT = new DeviceRgb(0x1e, 0x84, 0x49);
    private static final Color VERT_FOND = new DeviceRgb(0xdf, 0xf5, 0xe6);
    private static final Color ORANGE = new DeviceRgb(0xc0, 0x5a, 0x00);
    private static final Color ORANGE_FOND = new DeviceRgb(0xff, 0xec, 0xd6);

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMAT_DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final Flotte flotte;
    private final IReservationsDAO<Salarie, Timestamp, Reservation> reservationsDAO;
    private final String nomFichier;

    public PdfService(IReservationsDAO<Salarie, Timestamp, Reservation> reservationsDAO, Flotte flotte, String nomFichier) {
        this.reservationsDAO = reservationsDAO;
        this.flotte = flotte;
        this.nomFichier = nomFichier;
    }

    /** Un véhicule en déplacement, avec le salarié qui l'a et la réservation en cours. */
    private static class Deplacement {
        final Salarie salarie;
        final Reservation reservation;

        Deplacement(Salarie salarie, Reservation reservation) {
            this.salarie = salarie;
            this.reservation = reservation;
        }
    }

    /** id véhicule -> déplacement en cours. */
    private Map<Integer, Deplacement> deplacementsEnCours() {
        Map<Integer, Deplacement> enCours = new HashMap<>();
        for (Reservations<Salarie, Timestamp, Reservation> carnet : reservationsDAO.readAll()) {
            for (Reservation r : carnet.getReservations().values()) {
                if (r.estEnCours()) {
                    enCours.put(r.getVehicule().getId(), new Deplacement(carnet.getSalarie(), r));
                }
            }
        }
        return enCours;
    }

    private List<Vehicule> vehiculesTries() {
        List<Vehicule> liste = new ArrayList<>(flotte.getVehicules());
        liste.sort(Comparator.comparing(Vehicule::getMarque).thenComparing(Vehicule::getModele));
        return liste;
    }

    /** Version texte, affichée dans l'aperçu de l'écran Export. */
    public String genEtatFlotte() {
        log.info("Création du contenu texte de l'état de la flotte");
        Map<Integer, Deplacement> enCours = deplacementsEnCours();
        List<Vehicule> vehicules = vehiculesTries();

        StringBuilder s = new StringBuilder();
        s.append("ÉTAT DE LA FLOTTE — ").append(LocalDateTime.now().format(FORMAT_DATE_HEURE)).append("\n");
        s.append(vehicules.size()).append(" véhicules, ")
                .append(vehicules.size() - enCours.size()).append(" disponibles, ")
                .append(enCours.size()).append(" en déplacement\n\n");
        for (Vehicule v : vehicules) {
            Deplacement d = enCours.get(v.getId());
            s.append(String.format("%-10s %-12s %-12s %10s km   ",
                    v.getImmatriculation(), v.getMarque(), v.getModele(), km(v.getKilometrage())));
            if (d == null) {
                s.append("disponible");
            } else {
                s.append("en déplacement (").append(d.salarie.getPrenom()).append(" ")
                        .append(d.salarie.getNom()).append(")");
            }
            s.append("\n");
        }
        return s.toString();
    }

    public void exportPDF() throws IOException {
        log.info("Génération du PDF de l'état de la flotte : {}", nomFichier);
        Path chemin = Path.of(nomFichier);
        if (chemin.getParent() != null) {
            Files.createDirectories(chemin.getParent());   // le dossier exports/ n'existe pas forcément
        }

        Map<Integer, Deplacement> enCours = deplacementsEnCours();
        List<Vehicule> vehicules = vehiculesTries();
        int nbDeplacement = 0;
        for (Vehicule v : vehicules) {
            if (enCours.containsKey(v.getId())) nbDeplacement++;
        }

        PdfFont normal = PdfFontFactory.createFont(StandardFonts.HELVETICA);
        PdfFont gras = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);

        PdfDocument pdf = new PdfDocument(new PdfWriter(nomFichier));
        pdf.getDocumentInfo().setTitle("État de la flotte");
        pdf.getDocumentInfo().setAuthor("V-Hicule");

        // immediateFlush = false : permet d'écrire "Page x / y" une fois toutes les pages connues
        try (Document doc = new Document(pdf, PageSize.A4, false)) {
            doc.setMargins(36, 36, 50, 36);
            doc.setFont(normal).setFontSize(10).setFontColor(ARDOISE);

            doc.add(entete(gras, normal));
            doc.add(chiffresCles(gras, vehicules.size(), vehicules.size() - nbDeplacement, nbDeplacement));

            doc.add(titreSection("Flotte", gras));
            doc.add(tableauFlotte(vehicules, enCours, gras));

            doc.add(titreSection("Véhicules en déplacement", gras));
            if (enCours.isEmpty()) {
                doc.add(new Paragraph("Aucun véhicule en déplacement.").setFontColor(GRIS_TEXTE));
            } else {
                doc.add(tableauDeplacements(vehicules, enCours, gras));
            }

            piedDePage(doc, pdf, normal);
        }
    }

    // ---------------------------------------------------------------- blocs du document

    private Table entete(PdfFont gras, PdfFont normal) {
        Table t = new Table(UnitValue.createPercentArray(new float[]{1, 5}))
                .useAllAvailableWidth()
                .setBackgroundColor(BLEU)
                .setMarginBottom(16);

        Cell logo = new Cell().setBorder(Border.NO_BORDER).setPadding(12).setVerticalAlignment(VerticalAlignment.MIDDLE);
        URL urlLogo = PdfService.class.getResource("/images/voiture_pixel.png");
        if (urlLogo != null) {
            logo.add(new Image(ImageDataFactory.create(urlLogo)).setWidth(60));
        }
        t.addCell(logo);

        Cell titre = new Cell().setBorder(Border.NO_BORDER).setPadding(12).setVerticalAlignment(VerticalAlignment.MIDDLE);
        titre.add(new Paragraph("État de la flotte").setFont(gras).setFontSize(22).setFontColor(ColorConstants.WHITE));
        titre.add(new Paragraph("V-Hicule · édité le " + LocalDateTime.now().format(FORMAT_DATE_HEURE))
                .setFont(normal).setFontSize(10).setFontColor(ColorConstants.WHITE));
        t.addCell(titre);
        return t;
    }

    private Table chiffresCles(PdfFont gras, int total, int dispo, int deplacement) {
        Table t = new Table(UnitValue.createPercentArray(new float[]{1, 1, 1}))
                .useAllAvailableWidth()
                .setMarginBottom(8);
        t.addCell(carte("Véhicules dans la flotte", total, ARDOISE, GRIS_CLAIR, gras));
        t.addCell(carte("Disponibles", dispo, VERT, VERT_FOND, gras));
        t.addCell(carte("En déplacement", deplacement, ORANGE, ORANGE_FOND, gras));
        return t;
    }

    private Cell carte(String libelle, int valeur, Color couleur, Color fond, PdfFont gras) {
        return new Cell()
                .setBorder(Border.NO_BORDER)
                .setBorderLeft(new SolidBorder(couleur, 4))
                .setBackgroundColor(fond)
                .setPadding(10)
                .add(new Paragraph(String.valueOf(valeur)).setFont(gras).setFontSize(20).setFontColor(couleur))
                .add(new Paragraph(libelle).setFontSize(9).setFontColor(GRIS_TEXTE));
    }

    private Paragraph titreSection(String titre, PdfFont gras) {
        return new Paragraph(titre)
                .setFont(gras).setFontSize(13).setFontColor(BLEU)
                .setMarginTop(14).setMarginBottom(6)
                .setBorderBottom(new SolidBorder(BLEU, 1));
    }

    private Table tableauFlotte(List<Vehicule> vehicules, Map<Integer, Deplacement> enCours, PdfFont gras) {
        Table t = new Table(UnitValue.createPercentArray(new float[]{15, 16, 16, 15, 16, 22}))
                .useAllAvailableWidth();
        for (String entete : new String[]{"Immatriculation", "Marque", "Modèle", "Mise en circ.", "Kilométrage", "État"}) {
            t.addHeaderCell(celluleEntete(entete, gras));
        }

        int ligne = 0;
        for (Vehicule v : vehicules) {
            Color fond = (ligne++ % 2 == 0) ? ColorConstants.WHITE : GRIS_CLAIR;
            boolean deplace = enCours.containsKey(v.getId());

            t.addCell(cellule(v.getImmatriculation(), fond).setFont(gras));
            t.addCell(cellule(v.getMarque(), fond));
            t.addCell(cellule(v.getModele(), fond));
            t.addCell(cellule(v.getdateMiseCirculation().format(FORMAT_DATE), fond));
            t.addCell(cellule(km(v.getKilometrage()) + " km", fond).setTextAlignment(TextAlignment.RIGHT));

            // "Pilule" colorée comme dans l'application
            Paragraph etat = new Paragraph(new Text(deplace ? "En déplacement" : "Disponible").setFont(gras))
                    .setFontSize(8.5f)
                    .setFontColor(deplace ? ORANGE : VERT)
                    .setBackgroundColor(deplace ? ORANGE_FOND : VERT_FOND)
                    .setPaddings(2, 8, 2, 8)
                    .setBorderRadius(new com.itextpdf.layout.properties.BorderRadius(8))
                    .setMargin(0);
            t.addCell(cellule("", fond).add(etat).setTextAlignment(TextAlignment.CENTER));
        }
        return t;
    }

    private Table tableauDeplacements(List<Vehicule> vehicules, Map<Integer, Deplacement> enCours, PdfFont gras) {
        Table t = new Table(UnitValue.createPercentArray(new float[]{16, 26, 28, 30}))
                .useAllAvailableWidth();
        for (String entete : new String[]{"Immatriculation", "Véhicule", "Salarié", "Parti le"}) {
            t.addHeaderCell(celluleEntete(entete, gras));
        }
        int ligne = 0;
        for (Vehicule v : vehicules) {
            Deplacement d = enCours.get(v.getId());
            if (d == null) continue;
            Color fond = (ligne++ % 2 == 0) ? ColorConstants.WHITE : GRIS_CLAIR;
            t.addCell(cellule(v.getImmatriculation(), fond).setFont(gras));
            t.addCell(cellule(v.getMarque() + " " + v.getModele(), fond));
            t.addCell(cellule(d.salarie.getPrenom() + " " + d.salarie.getNom()
                    + " (" + d.salarie.getMatricule() + ")", fond));
            t.addCell(cellule(d.reservation.getDate_depart().toLocalDateTime().format(FORMAT_DATE_HEURE), fond));
        }
        return t;
    }

    private void piedDePage(Document doc, PdfDocument pdf, PdfFont normal) {
        int nbPages = pdf.getNumberOfPages();
        for (int i = 1; i <= nbPages; i++) {
            Rectangle page = pdf.getPage(i).getPageSize();
            float y = 25;
            doc.showTextAligned(new Paragraph("V-Hicule — document généré automatiquement")
                            .setFont(normal).setFontSize(8).setFontColor(GRIS_TEXTE),
                    doc.getLeftMargin(), y, i, TextAlignment.LEFT, VerticalAlignment.BOTTOM, 0);
            doc.showTextAligned(new Paragraph("Page " + i + " / " + nbPages)
                            .setFont(normal).setFontSize(8).setFontColor(GRIS_TEXTE),
                    page.getWidth() - doc.getRightMargin(), y, i, TextAlignment.RIGHT, VerticalAlignment.BOTTOM, 0);
        }
    }

    // ---------------------------------------------------------------- utilitaires

    private Cell celluleEntete(String texte, PdfFont gras) {
        return new Cell()
                .add(new Paragraph(texte).setFont(gras).setFontSize(9).setFontColor(ColorConstants.WHITE))
                .setBackgroundColor(ARDOISE)
                .setBorder(Border.NO_BORDER)
                .setPaddings(6, 6, 6, 6);
    }

    private Cell cellule(String texte, Color fond) {
        Cell c = new Cell()
                .setBackgroundColor(fond)
                .setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(new DeviceRgb(0xe2, 0xe6, 0xec), 0.5f))
                .setPaddings(5, 6, 5, 6)
                .setVerticalAlignment(VerticalAlignment.MIDDLE);
        if (!texte.isEmpty()) {
            c.add(new Paragraph(texte));
        }
        return c;
    }

    /** 48230 -> "48 230" (espace normal : la police Helvetica n'a pas l'espace fine insécable). */
    private static String km(int valeur) {
        return String.format("%,d", valeur).replace(',', ' ').replace(' ', ' ').replace(' ', ' ');
    }
}
