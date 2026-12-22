package cda.vehicules.DAO;

import cda.vehicules.exception.DAOException;
import cda.vehicules.modele.Reservation;
import cda.vehicules.modele.Reservations;
import cda.vehicules.modele.Salarie;
import cda.vehicules.modele.Vehicule;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class ReservationsDAO extends DAO implements IReservationsDAO<Salarie, Timestamp, Reservation> {

    private static final String TABLE = "Reservation";
    private static final String COL_ID = "id";
    private static final String COL_MAT = "matricule";
    private static final String COL_ID_VEHICULE = "id_vehicule";
    private static final String COL_DATE_DEPART = "date_depart";
    private static final String COL_DATE_RETOUR = "date_retour";
    private static final String COL_KM_DEPART = "km_depart";
    private static final String COL_KM_RETOUR = "km_retour";

    /**
     * Une seule requête pour charger salariés + réservations + véhicules
     * (avant : une requête par salarié puis une par véhicule).
     * LEFT JOIN : un salarié sans réservation apparaît quand même.
     */
    private static final String SELECT_CARNETS =
            "SELECT s.matricule AS s_matricule, s.nom AS s_nom, s.prenom AS s_prenom, "
            + "r.id AS r_id, r.date_depart, r.date_retour, r.km_depart, r.km_retour, "
            + "v.id AS v_id, v.immatriculation, v.marque, v.modele, v.date_mise_circulation, v.kilometrage, v.actif "
            + "FROM Salarie s "
            + "LEFT JOIN " + TABLE + " r ON r.matricule = s.matricule "
            + "LEFT JOIN Vehicule v ON v.id = r.id_vehicule ";

    public ReservationsDAO(DAOFactory factory) {
        super(factory);
    }

    @Override
    public Reservations<Salarie, Timestamp, Reservation> create(Reservations<Salarie, Timestamp, Reservation> r) {

        String query = "INSERT INTO " + TABLE + " ("
                + COL_MAT + ", " + COL_ID_VEHICULE + ", " + COL_DATE_DEPART + ", "
                + COL_DATE_RETOUR + ", " + COL_KM_DEPART + ", " + COL_KM_RETOUR
                + ") VALUES (?, ?, ?, ?, ?, ?)";

        Salarie s = r.getSalarie();

        for (Map.Entry<Timestamp, Reservation> e : r.getReservations().entrySet()) {
            Reservation res = e.getValue();
            try (PreparedStatement pst = getConnexion().prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                pst.setString(1, s.getMatricule());
                pst.setInt(2, res.getVehicule().getId());
                pst.setTimestamp(3, e.getKey());
                pst.setTimestamp(4, res.getDate_retour());
                setIntOuNull(pst, 5, res.getKm_depart());
                if (res.getDate_retour() == null) {
                    pst.setNull(6, Types.INTEGER);          // pas encore rendu
                } else {
                    pst.setInt(6, res.getKm_retour());
                }
                if (pst.executeUpdate() <= 0) {
                    throw new DAOException("Erreur lors de la création de la réservation.");
                }
                try (ResultSet cles = pst.getGeneratedKeys()) {
                    if (cles.next()) {
                        res.setId(cles.getInt(1));
                    }
                }
            } catch (SQLException ex) {
                throw new DAOException("Erreur SQL lors de la création de la réservation", ex);
            }
        }
        return r;
    }

    @Override
    public Reservations<Salarie, Timestamp, Reservation> read(String matricule) {
        String query = SELECT_CARNETS + "WHERE s.matricule = ? ORDER BY r.date_depart";

        try (PreparedStatement pst = getConnexion().prepareStatement(query)) {
            pst.setString(1, matricule);
            try (ResultSet rs = pst.executeQuery()) {
                List<Reservations<Salarie, Timestamp, Reservation>> carnets = lireCarnets(rs);
                if (carnets.isEmpty()) {
                    throw new DAOException("Le salarié de matricule " + matricule + " n'a pas été trouvé.");
                }
                return carnets.get(0);
            }
        } catch (SQLException e) {
            throw new DAOException("Erreur SQL lors de la lecture de reservation de " + matricule, e);
        }
    }

    @Override
    public List<Reservations<Salarie, Timestamp, Reservation>> readAll() {
        String query = SELECT_CARNETS + "ORDER BY s.matricule, r.date_depart";

        try (PreparedStatement pst = getConnexion().prepareStatement(query);
             ResultSet rs = pst.executeQuery()) {
            return lireCarnets(rs);
        } catch (SQLException e) {
            throw new DAOException("Erreur SQL lors de la lecture des réservations", e);
        }
    }

    /** Regroupe les lignes du SELECT par salarié. Un même véhicule n'est instancié qu'une fois. */
    private List<Reservations<Salarie, Timestamp, Reservation>> lireCarnets(ResultSet rs) throws SQLException {
        Map<String, Reservations<Salarie, Timestamp, Reservation>> carnets = new LinkedHashMap<>();
        Map<Integer, Vehicule> vehicules = new HashMap<>();

        while (rs.next()) {
            String matricule = rs.getString("s_matricule");
            Reservations<Salarie, Timestamp, Reservation> carnet = carnets.get(matricule);
            if (carnet == null) {
                Salarie s = new Salarie(rs.getString("s_nom"), rs.getString("s_prenom"), matricule);
                carnet = new Reservations<>(s);
                carnets.put(matricule, carnet);
            }

            int idResa = rs.getInt("r_id");
            if (rs.wasNull()) {
                continue;                                   // salarié sans réservation
            }

            int idVehicule = rs.getInt("v_id");
            Vehicule v = vehicules.get(idVehicule);
            if (v == null) {
                v = new Vehicule(idVehicule,
                        rs.getString("immatriculation"),
                        rs.getString("marque"),
                        rs.getString("modele"),
                        rs.getObject("date_mise_circulation", LocalDate.class),
                        rs.getInt("kilometrage"));
                v.setActif(rs.getBoolean("actif"));
                vehicules.put(idVehicule, v);
            }

            Timestamp depart = rs.getTimestamp(COL_DATE_DEPART);
            Integer kmDepart = rs.getInt(COL_KM_DEPART);
            if (rs.wasNull()) kmDepart = null;

            carnet.getReservations().put(depart, new Reservation(
                    idResa, v, depart,
                    rs.getTimestamp(COL_DATE_RETOUR),
                    kmDepart,
                    rs.getInt(COL_KM_RETOUR)));
        }
        return new ArrayList<>(carnets.values());
    }

    @Override
    public boolean update(Reservations<Salarie, Timestamp, Reservation> r) {
        // Mise à jour par id (avant : par date de départ, qui n'est pas une clé unique)
        String query = "UPDATE " + TABLE + " SET "
                + COL_MAT + " = ?, "
                + COL_ID_VEHICULE + " = ?, "
                + COL_DATE_RETOUR + " = ?, "
                + COL_KM_DEPART + " = ?, "
                + COL_KM_RETOUR + " = ? "
                + "WHERE " + COL_ID + " = ?";

        Salarie salarie = r.getSalarie();
        boolean ok = true;

        for (Reservation res : r.getReservations().values()) {
            try (PreparedStatement pst = getConnexion().prepareStatement(query)) {
                pst.setString(1, salarie.getMatricule());
                pst.setInt(2, res.getVehicule().getId());
                pst.setTimestamp(3, res.getDate_retour());
                setIntOuNull(pst, 4, res.getKm_depart());
                pst.setInt(5, res.getKm_retour());
                pst.setInt(6, res.getId());
                ok &= pst.executeUpdate() > 0;
            } catch (SQLException e) {
                throw new DAOException("Erreur SQL lors de la mise à jour des reservations de " + salarie.getMatricule(), e);
            }
        }
        return ok;
    }

    @Override
    public boolean delete(int id) {

        String query = "DELETE FROM " + TABLE + " WHERE " + COL_ID + "=?";

        try (PreparedStatement pst = getConnexion().prepareStatement(query)) {
            pst.setInt(1, id);
            return pst.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DAOException("Erreur SQL lors de la suppression de la reservation " + id, e);
        }
    }

    @Override
    public boolean estEnDeplacement(int idVehicule) {

        String query = "SELECT COUNT(*) FROM " + TABLE +
                " WHERE " + COL_ID_VEHICULE + "=? AND " + COL_DATE_RETOUR + " IS NULL";

        try (PreparedStatement pst = getConnexion().prepareStatement(query)) {
            pst.setInt(1, idVehicule);
            try (ResultSet rs = pst.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DAOException("Erreur SQL lors de la recherche déplacement de la reservation pour le vehicule " + idVehicule, e);
        }
    }

    @Override
    public Integer trouverVehiculeEnCours(String matricule) {

        String query = "SELECT " + COL_ID_VEHICULE + " FROM " + TABLE +
                " WHERE " + COL_MAT + "=? AND " + COL_DATE_RETOUR + " IS NULL";

        try (PreparedStatement pst = getConnexion().prepareStatement(query)) {
            pst.setString(1, matricule);
            try (ResultSet rs = pst.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(COL_ID_VEHICULE);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DAOException("Erreur SQL lors de la recherche déplacement de la reservation pour le salarié " + matricule, e);
        }
    }

    @Override
    public boolean cloturer(int idVehicule, Timestamp t, int km) {
        // Une seule requête : on clôture la réservation en cours de ce véhicule
        String query = "UPDATE " + TABLE + " SET " + COL_DATE_RETOUR + "=?, " + COL_KM_RETOUR + "=? WHERE "
                + COL_ID_VEHICULE + "=? AND " + COL_DATE_RETOUR + " IS NULL";

        try (PreparedStatement pst = getConnexion().prepareStatement(query)) {
            pst.setTimestamp(1, t);
            pst.setInt(2, km);
            pst.setInt(3, idVehicule);
            if (pst.executeUpdate() == 0) {
                throw new DAOException("Aucune réservation en cours pour le vehicule " + idVehicule);
            }
            return true;
        } catch (SQLException e) {
            throw new DAOException("Erreur SQL lors de la cloture de la reservation pour le vehicule " + idVehicule, e);
        }
    }

    private static void setIntOuNull(PreparedStatement pst, int index, Integer valeur) throws SQLException {
        if (valeur == null) {
            pst.setNull(index, Types.INTEGER);
        } else {
            pst.setInt(index, valeur);
        }
    }
}
