-- NexFleet CAMTEL — V11 : fonctions de gestion de parc présentes chez les leaders du marché (Fleetio, fleetster, Samsara,
-- Webfleet) et absentes de NexFleet : réservation des véhicules de pool avec remise et retour des clés, sinistres et dommages,
-- contraventions imputées au conducteur, stock de pièces détachées, plans d'entretien préventif.
-- Règles portées par la base (défense en profondeur) : pas de double réservation, valideur ≠ demandeur, retour cohérent,
-- stock jamais négatif, sinistre clos seulement avec un coût final, historique non effaçable.

-- ================================================================ PERMISSIONS
INSERT INTO permission(code, label) VALUES
 ('booking:request','Réserver un véhicule de pool'),
 ('booking:approve','Valider les réservations et remettre les clés'),
 ('incident:declare','Déclarer un sinistre ou un dommage'),
 ('incident:manage','Instruire les sinistres (expertise, assurance, clôture)'),
 ('fine:manage','Enregistrer et suivre les contraventions'),
 ('stock:write','Gérer le stock de pièces détachées');

INSERT INTO role_permission(role_code, permission_code) VALUES
 ('FLEET_MANAGER','booking:request'),('FLEET_MANAGER','booking:approve'),
 ('FLEET_MANAGER','incident:declare'),('FLEET_MANAGER','incident:manage'),('FLEET_MANAGER','fine:manage'),
 ('DRIVER','booking:request'),('DRIVER','incident:declare'),
 ('MAINTENANCE','stock:write'),('MAINTENANCE','incident:declare');
-- CONTROLLER et AUDITOR lisent (vehicle:read / cost:read) sans écrire ; ADMIN reste sans pouvoir métier.

-- Pièces justificatives : photos de dommages, constat, procès-verbal de contravention.
ALTER TABLE stored_file DROP CONSTRAINT stored_file_purpose_check;
ALTER TABLE stored_file ADD CONSTRAINT stored_file_purpose_check
    CHECK (purpose IN ('CHAT','MAINTENANCE','FUEL_RECEIPT','VEHICLE_DOCUMENT','DRIVER_DOCUMENT','INSPECTION','INCIDENT','FINE'));

-- ================================================================ RÉSERVATIONS DE POOL (motor pool)
CREATE TABLE vehicle_booking (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reference        text NOT NULL UNIQUE,
    vehicle_id       uuid NOT NULL REFERENCES vehicle(id),
    org_unit_id      uuid NOT NULL REFERENCES organisation_unit(id),
    requested_by     uuid NOT NULL REFERENCES app_user(id),
    driver_id        uuid REFERENCES driver(id),
    period           tstzrange NOT NULL,
    purpose          text NOT NULL CHECK (length(btrim(purpose)) >= 3),
    destination      text,
    passengers       smallint CHECK (passengers BETWEEN 0 AND 60),
    status           text NOT NULL DEFAULT 'DEMANDEE'
                     CHECK (status IN ('DEMANDEE','APPROUVEE','REFUSEE','ANNULEE','REMISE','RETOURNEE')),
    decided_by       uuid REFERENCES app_user(id),
    decided_at       timestamptz,
    decision_note    text,
    handed_over_at   timestamptz,
    handed_over_by   uuid REFERENCES app_user(id),
    odometer_out_km  numeric(10,1) CHECK (odometer_out_km >= 0),
    fuel_out_pct     smallint CHECK (fuel_out_pct BETWEEN 0 AND 100),
    returned_at      timestamptz,
    odometer_in_km   numeric(10,1) CHECK (odometer_in_km >= 0),
    fuel_in_pct      smallint CHECK (fuel_in_pct BETWEEN 0 AND 100),
    return_note      text,
    damage_reported  boolean NOT NULL DEFAULT false,
    is_demo          boolean NOT NULL DEFAULT false,
    version          bigint NOT NULL DEFAULT 0,
    created_at       timestamptz NOT NULL DEFAULT now(),
    CHECK (NOT isempty(period) AND upper(period) > lower(period)),
    CHECK (upper(period) - lower(period) <= interval '31 days'),
    -- valideur ≠ demandeur (séparation des tâches, comme pour les bons carburant)
    CHECK (decided_by IS NULL OR decided_by <> requested_by),
    CHECK (status NOT IN ('APPROUVEE','REFUSEE','REMISE','RETOURNEE') OR decided_by IS NOT NULL),
    CHECK (status <> 'REFUSEE' OR length(btrim(coalesce(decision_note, ''))) >= 5),
    CHECK (status NOT IN ('REMISE','RETOURNEE') OR (handed_over_at IS NOT NULL AND odometer_out_km IS NOT NULL)),
    CHECK (status <> 'RETOURNEE' OR (returned_at IS NOT NULL AND odometer_in_km IS NOT NULL AND odometer_in_km >= odometer_out_km
                                     AND returned_at >= handed_over_at)),
    -- un même véhicule ne peut pas être engagé deux fois sur la même période
    CONSTRAINT ex_booking_overlap EXCLUDE USING gist (vehicle_id WITH =, period WITH &&)
        WHERE (status IN ('APPROUVEE','REMISE'))
);
CREATE INDEX ix_booking_org_period ON vehicle_booking USING gist (org_unit_id, period);
CREATE INDEX ix_booking_requester ON vehicle_booking(requested_by, created_at DESC);
CREATE TRIGGER trg_booking_demo BEFORE INSERT OR UPDATE ON vehicle_booking
    FOR EACH ROW EXECUTE FUNCTION nf_assert_demo_allowed();
CREATE TRIGGER trg_booking_no_delete BEFORE DELETE ON vehicle_booking
    FOR EACH ROW EXECUTE FUNCTION nf_forbid_modification();

-- ================================================================ SINISTRES ET DOMMAGES
CREATE TABLE vehicle_incident (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reference          text NOT NULL UNIQUE,
    vehicle_id         uuid NOT NULL REFERENCES vehicle(id),
    org_unit_id        uuid NOT NULL REFERENCES organisation_unit(id),
    driver_id          uuid REFERENCES driver(id),
    mission_id         uuid REFERENCES mission(id),
    booking_id         uuid REFERENCES vehicle_booking(id),
    kind               text NOT NULL CHECK (kind IN ('ACCIDENT','DOMMAGE','BRIS_DE_GLACE','VOL','VANDALISME','AUTRE')),
    severity           text NOT NULL CHECK (severity IN ('MINEUR','MOYEN','GRAVE')),
    occurred_at        timestamptz NOT NULL,
    place              text,
    description        text NOT NULL CHECK (length(btrim(description)) >= 10),
    injuries           boolean NOT NULL DEFAULT false,
    third_party        boolean NOT NULL DEFAULT false,
    third_party_info   text,
    police_report_ref  text,
    vehicle_drivable   boolean NOT NULL DEFAULT true,
    status             text NOT NULL DEFAULT 'DECLARE'
                       CHECK (status IN ('DECLARE','EN_EXPERTISE','EN_REPARATION','CLOS','CLASSE_SANS_SUITE')),
    insurer_claim_ref  text,
    estimated_cost_xaf numeric(14,0) CHECK (estimated_cost_xaf >= 0),
    final_cost_xaf     numeric(14,0) CHECK (final_cost_xaf >= 0),
    insurer_paid_xaf   numeric(14,0) CHECK (insurer_paid_xaf >= 0),
    responsibility     text CHECK (responsibility IN ('NON_DETERMINEE','CAMTEL','TIERS','PARTAGEE')),
    maintenance_order_id uuid REFERENCES maintenance_order(id),
    photo_file_ids     uuid[] NOT NULL DEFAULT '{}',
    declared_by        uuid NOT NULL REFERENCES app_user(id),
    closed_by          uuid REFERENCES app_user(id),
    closed_at          timestamptz,
    closing_note       text,
    is_demo            boolean NOT NULL DEFAULT false,
    version            bigint NOT NULL DEFAULT 0,
    created_at         timestamptz NOT NULL DEFAULT now(),
    CHECK (cardinality(photo_file_ids) <= 10),
    CHECK (occurred_at <= created_at + interval '1 hour'),
    CHECK (NOT third_party OR length(btrim(coalesce(third_party_info, ''))) >= 3),
    CHECK (status <> 'CLOS' OR (final_cost_xaf IS NOT NULL AND closed_by IS NOT NULL AND closed_at IS NOT NULL)),
    CHECK (status <> 'CLASSE_SANS_SUITE' OR (length(btrim(coalesce(closing_note, ''))) >= 5 AND closed_by IS NOT NULL)),
    CHECK (insurer_paid_xaf IS NULL OR final_cost_xaf IS NULL OR insurer_paid_xaf <= final_cost_xaf)
);
CREATE INDEX ix_incident_vehicle ON vehicle_incident(vehicle_id, occurred_at DESC);
CREATE INDEX ix_incident_org_status ON vehicle_incident(org_unit_id, status);
CREATE TRIGGER trg_incident_demo BEFORE INSERT OR UPDATE ON vehicle_incident
    FOR EACH ROW EXECUTE FUNCTION nf_assert_demo_allowed();
CREATE TRIGGER trg_incident_no_delete BEFORE DELETE ON vehicle_incident
    FOR EACH ROW EXECUTE FUNCTION nf_forbid_modification();

-- ================================================================ CONTRAVENTIONS
CREATE TABLE traffic_fine (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id       uuid NOT NULL REFERENCES vehicle(id),
    org_unit_id      uuid NOT NULL REFERENCES organisation_unit(id),
    driver_id        uuid REFERENCES driver(id),
    -- comment le conducteur a été retrouvé : mission en cours, réservation, affectation, ou saisi par le gestionnaire
    driver_source    text NOT NULL CHECK (driver_source IN ('MISSION','RESERVATION','AFFECTATION','SAISIE','INCONNU')),
    offence_at       timestamptz NOT NULL,
    place            text,
    offence          text NOT NULL CHECK (length(btrim(offence)) >= 3),
    notice_number    text,
    amount_xaf       numeric(12,0) NOT NULL CHECK (amount_xaf > 0),
    due_on           date,
    status           text NOT NULL DEFAULT 'A_PAYER' CHECK (status IN ('A_PAYER','PAYEE','CONTESTEE','ANNULEE')),
    paid_on          date,
    charged_to_driver boolean NOT NULL DEFAULT false,
    note             text,
    file_id          uuid REFERENCES stored_file(id),
    recorded_by      uuid NOT NULL REFERENCES app_user(id),
    is_demo          boolean NOT NULL DEFAULT false,
    version          bigint NOT NULL DEFAULT 0,
    created_at       timestamptz NOT NULL DEFAULT now(),
    CHECK ((status = 'PAYEE') = (paid_on IS NOT NULL)),
    CHECK (driver_source = 'INCONNU' OR driver_id IS NOT NULL),
    CHECK (NOT charged_to_driver OR driver_id IS NOT NULL)
);
CREATE UNIQUE INDEX ux_fine_notice ON traffic_fine(notice_number) WHERE notice_number IS NOT NULL;
CREATE INDEX ix_fine_org_status ON traffic_fine(org_unit_id, status, offence_at DESC);
CREATE TRIGGER trg_fine_demo BEFORE INSERT OR UPDATE ON traffic_fine
    FOR EACH ROW EXECUTE FUNCTION nf_assert_demo_allowed();
CREATE TRIGGER trg_fine_no_delete BEFORE DELETE ON traffic_fine
    FOR EACH ROW EXECUTE FUNCTION nf_forbid_modification();

-- ================================================================ PIÈCES DÉTACHÉES ET STOCK
CREATE TABLE part (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    org_unit_id    uuid NOT NULL REFERENCES organisation_unit(id),
    reference      text NOT NULL,
    reference_normalized text GENERATED ALWAYS AS (upper(regexp_replace(reference, '[^A-Za-z0-9]', '', 'g'))) STORED,
    label          text NOT NULL CHECK (length(btrim(label)) >= 2),
    category       text NOT NULL CHECK (category IN ('FILTRE','HUILE','FREINAGE','PNEUMATIQUE','BATTERIE','ECLAIRAGE',
                                                     'SUSPENSION','MOTEUR','CARROSSERIE','AUTRE')),
    unit           text NOT NULL DEFAULT 'pièce' CHECK (unit IN ('pièce','litre','kit','jeu','mètre')),
    min_quantity   numeric(10,2) NOT NULL DEFAULT 0 CHECK (min_quantity >= 0),
    location       text,
    supplier_id    uuid REFERENCES supplier(id),
    last_unit_cost_xaf numeric(12,0) CHECK (last_unit_cost_xaf >= 0),
    archived_at    timestamptz,
    is_demo        boolean NOT NULL DEFAULT false,
    created_at     timestamptz NOT NULL DEFAULT now(),
    CHECK (length(reference_normalized) >= 2)
);
CREATE UNIQUE INDEX ux_part_reference ON part(org_unit_id, reference_normalized);
CREATE TRIGGER trg_part_demo BEFORE INSERT OR UPDATE ON part
    FOR EACH ROW EXECUTE FUNCTION nf_assert_demo_allowed();
CREATE TRIGGER trg_part_no_delete BEFORE DELETE ON part
    FOR EACH ROW EXECUTE FUNCTION nf_forbid_modification();

-- Mouvements : le stock est leur somme ; un mouvement ne s'efface pas (une erreur se corrige par un AJUSTEMENT motivé).
CREATE TABLE part_movement (
    id                   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    part_id              uuid NOT NULL REFERENCES part(id),
    kind                 text NOT NULL CHECK (kind IN ('ENTREE','SORTIE','AJUSTEMENT')),
    quantity             numeric(10,2) NOT NULL CHECK (quantity <> 0),
    unit_cost_xaf        numeric(12,0) CHECK (unit_cost_xaf >= 0),
    maintenance_order_id uuid REFERENCES maintenance_order(id),
    vehicle_id           uuid REFERENCES vehicle(id),
    note                 text,
    author_id            uuid NOT NULL REFERENCES app_user(id),
    is_demo              boolean NOT NULL DEFAULT false,
    created_at           timestamptz NOT NULL DEFAULT now(),
    CHECK (kind <> 'ENTREE' OR (quantity > 0 AND unit_cost_xaf IS NOT NULL)),
    CHECK (kind <> 'SORTIE' OR quantity < 0),
    CHECK (kind <> 'AJUSTEMENT' OR length(btrim(coalesce(note, ''))) >= 5)
);
CREATE INDEX ix_part_movement_part ON part_movement(part_id, created_at DESC);
CREATE INDEX ix_part_movement_order ON part_movement(maintenance_order_id) WHERE maintenance_order_id IS NOT NULL;
CREATE TRIGGER trg_part_movement_immutable BEFORE UPDATE OR DELETE ON part_movement
    FOR EACH ROW EXECUTE FUNCTION nf_forbid_modification();

-- Le stock d'une pièce ne devient jamais négatif (verrou de ligne : deux sorties simultanées ne passent pas toutes les deux).
CREATE FUNCTION nf_guard_part_stock() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE s numeric;
BEGIN
    PERFORM 1 FROM part WHERE id = NEW.part_id FOR UPDATE;
    SELECT coalesce(sum(quantity), 0) INTO s FROM part_movement WHERE part_id = NEW.part_id;
    IF s + NEW.quantity < 0 THEN
        RAISE EXCEPTION 'STOCK_INSUFFISANT: stock % , mouvement %', s, NEW.quantity USING ERRCODE = 'check_violation';
    END IF;
    IF NEW.kind = 'ENTREE' THEN
        UPDATE part SET last_unit_cost_xaf = NEW.unit_cost_xaf WHERE id = NEW.part_id;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_part_stock BEFORE INSERT ON part_movement
    FOR EACH ROW EXECUTE FUNCTION nf_guard_part_stock();

-- ================================================================ PLANS D'ENTRETIEN PRÉVENTIF
-- Programme par véhicule (« tous les 10 000 km ou 12 mois ») ; l'échéance est calculée, jamais saisie.
CREATE TABLE service_plan (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id      uuid NOT NULL REFERENCES vehicle(id),
    task            text NOT NULL CHECK (length(btrim(task)) >= 3),
    category_code   text REFERENCES maintenance_category(code),
    every_km        integer CHECK (every_km BETWEEN 100 AND 500000),
    every_months    smallint CHECK (every_months BETWEEN 1 AND 120),
    last_done_on    date,
    last_done_km    numeric(10,1) CHECK (last_done_km >= 0),
    active          boolean NOT NULL DEFAULT true,
    created_by      uuid NOT NULL REFERENCES app_user(id),
    is_demo         boolean NOT NULL DEFAULT false,
    version         bigint NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    CHECK (every_km IS NOT NULL OR every_months IS NOT NULL)
);
CREATE UNIQUE INDEX ux_service_plan_task ON service_plan(vehicle_id, lower(btrim(task))) WHERE active;
CREATE TRIGGER trg_service_plan_demo BEFORE INSERT OR UPDATE ON service_plan
    FOR EACH ROW EXECUTE FUNCTION nf_assert_demo_allowed();

-- ================================================================ ACQUISITION (coût de possession, renouvellement)
ALTER TABLE vehicle
    ADD COLUMN acquired_on        date,
    ADD COLUMN acquisition_cost_xaf numeric(14,0) CHECK (acquisition_cost_xaf >= 0);

-- ================================================================ COÛT COMPLET PAR VÉHICULE (TCO)
-- Dépenses de v_cost_entry + reste à charge des sinistres sans ordre d'intervention (sinon déjà compté dans l'atelier)
-- + contraventions payées non imputées au conducteur + pièces sorties hors intervention (valorisées au dernier prix).
CREATE VIEW v_tco_entry AS
SELECT e.org_unit_id, e.vehicle_id, e.occurred_on, e.kind, e.amount_xaf FROM v_cost_entry e WHERE e.vehicle_id IS NOT NULL
UNION ALL
SELECT i.org_unit_id, i.vehicle_id, (i.closed_at AT TIME ZONE 'Africa/Douala')::date, 'SINISTRE',
       i.final_cost_xaf - coalesce(i.insurer_paid_xaf, 0)
  FROM vehicle_incident i WHERE i.status = 'CLOS' AND i.maintenance_order_id IS NULL
UNION ALL
SELECT f.org_unit_id, f.vehicle_id, f.paid_on, 'AMENDE', f.amount_xaf
  FROM traffic_fine f WHERE f.status = 'PAYEE' AND NOT f.charged_to_driver
UNION ALL
SELECT p.org_unit_id, m.vehicle_id, (m.created_at AT TIME ZONE 'Africa/Douala')::date, 'PIECES',
       -m.quantity * coalesce(p.last_unit_cost_xaf, 0)
  FROM part_movement m JOIN part p ON p.id = m.part_id
 WHERE m.kind = 'SORTIE' AND m.maintenance_order_id IS NULL AND m.vehicle_id IS NOT NULL;
