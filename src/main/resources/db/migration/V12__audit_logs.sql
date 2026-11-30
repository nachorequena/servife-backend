-- V12__audit_logs.sql · D47: registro de actividad. Solo se inserta (sin actualizado_en ni eliminado_en) y sin
-- FK: el actor puede estar en cualquiera de las tres tablas de cuentas y el registro sobrevive a su baja.
CREATE TABLE audit_logs (
    id_audit_log BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    uuid         UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    creado_en    TIMESTAMPTZ  NOT NULL,
    actor_uuid   UUID,
    actor_rol    VARCHAR(20),
    accion       VARCHAR(40)  NOT NULL,
    entidad      VARCHAR(30)  NOT NULL,
    entidad_uuid UUID         NOT NULL,
    detalle      VARCHAR(255)
);

CREATE INDEX ix_audit_logs_creado_en ON audit_logs (creado_en DESC, id_audit_log DESC);
