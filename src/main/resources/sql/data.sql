-- Données de démonstration, insérées uniquement à la création de la base.

INSERT INTO Salarie (matricule, nom, prenom) VALUES
('100001', 'Martin',   'Julie'),
('100002', 'Bernard',  'Thomas'),
('100003', 'Dubois',   'Camille'),
('100004', 'Lefebvre', 'Hugo'),
('100005', 'Moreau',   'Léa'),
('100006', 'Laurent',  'Nicolas'),
('100007', 'Garnier',  'Emma'),
('100008', 'Rousseau', 'Lucas');

INSERT INTO Vehicule (immatriculation, marque, modele, date_mise_circulation, kilometrage, actif) VALUES
('AB-123-CD', 'Renault',   'Clio',     DATE '2020-03-15', 48230,  TRUE),
('EF-456-GH', 'Peugeot',   '208',      DATE '2021-06-01', 31500,  TRUE),
('IJ-789-KL', 'Citroën',   'C3',       DATE '2019-09-20', 67120,  TRUE),
('MN-012-OP', 'Dacia',     'Sandero',  DATE '2022-01-10', 18940,  TRUE),
('QR-345-ST', 'Toyota',    'Yaris',    DATE '2023-04-05', 9870,   TRUE),
('UV-678-WX', 'Renault',   'Kangoo',   DATE '2018-11-30', 102450, TRUE),
('YZ-901-AB', 'Volkswagen','Polo',     DATE '2020-07-22', 55300,  TRUE),
('CD-234-EF', 'Peugeot',   'Partner',  DATE '2017-02-14', 134800, FALSE);

-- Réservations terminées
INSERT INTO Reservation (matricule, id_vehicule, date_depart, date_retour, km_depart, km_retour) VALUES
('100001', 1, TIMESTAMP '2026-11-03 08:30:00', TIMESTAMP '2026-11-03 17:45:00', 47910, 48050),
('100002', 2, TIMESTAMP '2026-11-05 09:00:00', TIMESTAMP '2026-11-06 18:10:00', 31120, 31500),
('100003', 8, TIMESTAMP '2026-11-12 07:45:00', TIMESTAMP '2026-11-12 16:20:00', 134560, 134800),
('100001', 3, TIMESTAMP '2026-11-20 08:15:00', TIMESTAMP '2026-11-21 12:00:00', 66800, 67120),
('100004', 1, TIMESTAMP '2026-12-01 10:00:00', TIMESTAMP '2026-12-01 15:30:00', 48050, 48230);

-- Réservations en cours (pas encore rendues)
INSERT INTO Reservation (matricule, id_vehicule, date_depart, date_retour, km_depart, km_retour) VALUES
('100005', 4, TIMESTAMP '2026-12-14 08:00:00', NULL, 18940, NULL),
('100006', 6, TIMESTAMP '2026-12-15 09:30:00', NULL, 102450, NULL);
