package ar.edu.iessf.servife.common.auditoria;

import java.util.UUID;

import ar.edu.iessf.servife.common.seguridad.Rol;

/**
 * Evento que publica un servicio cuando una acción termina bien; gestion lo guarda en audit_logs dentro de la
 * misma transacción (D47). actorUuid y actorRol van en null salvo cuando todavía no hay JWT (el ingreso):
 * ahí quien guarda los toma de la sesión actual. detalle nunca lleva datos personales ni secretos (07-security.md).
 */
public record AccionAuditada(AccionDeAuditoria accion, UUID entidadUuid, String detalle, UUID actorUuid, Rol actorRol) {

    /** Una acción de quien está autenticado en el pedido. */
    public static AccionAuditada de(AccionDeAuditoria accion, UUID entidadUuid, String detalle) {
        return new AccionAuditada(accion, entidadUuid, detalle, null, null);
    }
}
