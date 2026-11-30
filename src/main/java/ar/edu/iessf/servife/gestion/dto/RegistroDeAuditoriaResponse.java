package ar.edu.iessf.servife.gestion.dto;

import java.time.Instant;
import java.util.UUID;

import ar.edu.iessf.servife.common.auditoria.AccionDeAuditoria;
import ar.edu.iessf.servife.common.seguridad.Rol;

/** E17 · Un registro de actividad. actorUuid, actorRol y actorNombre son null si no hubo usuario identificado. */
public record RegistroDeAuditoriaResponse(UUID uuid, Instant creadoEn, AccionDeAuditoria accion,
        AccionDeAuditoria.Entidad entidad, UUID entidadUuid, String detalle, UUID actorUuid, Rol actorRol,
        String actorNombre) {
}
