package ar.edu.iessf.servife.gestion.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ar.edu.iessf.servife.common.auditoria.AccionAuditada;
import ar.edu.iessf.servife.common.auditoria.AccionDeAuditoria;
import ar.edu.iessf.servife.common.error.ValidacionException;
import ar.edu.iessf.servife.common.paginacion.Pagina;
import ar.edu.iessf.servife.common.paginacion.Paginacion;
import ar.edu.iessf.servife.common.seguridad.Rol;
import ar.edu.iessf.servife.common.seguridad.UsuarioActual;
import ar.edu.iessf.servife.gestion.dto.RegistroDeAuditoriaResponse;
import ar.edu.iessf.servife.gestion.repository.AuditoriaRepository;

/** Registro de actividad (D47): guarda cada AccionAuditada y la lista para el gestor (E17). */
@Service
public class ServicioDeAuditoria {

    private final AuditoriaRepository auditoria;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    public ServicioDeAuditoria(AuditoriaRepository auditoria, UsuarioActual usuarioActual, Clock reloj) {
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
        this.reloj = reloj;
    }

    /**
     * Sincrónico a propósito: corre en la transacción de la acción, así no queda una acción sin registro ni un
     * registro de algo que se deshizo.
     */
    @EventListener
    public void registrar(AccionAuditada evento) {
        UUID actor = evento.actorUuid();
        Rol rol = evento.actorRol();
        if (actor == null && haySesion()) {
            actor = usuarioActual.uuid();
            rol = usuarioActual.rol();
        }
        auditoria.insertar(reloj.instant(), actor, rol, evento.accion(), evento.entidadUuid(), evento.detalle());
    }

    /** E17. Filtros opcionales; desde posterior a hasta: 400. */
    @Transactional(readOnly = true)
    public Pagina<RegistroDeAuditoriaResponse> listar(AccionDeAuditoria accion, LocalDate desde, LocalDate hasta,
            Integer page, Integer size) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ValidacionException("desde", "no puede ser posterior a hasta");
        }
        Pageable pedido = Paginacion.pedir(page, size, Sort.unsorted());
        long total = auditoria.contar(accion, desde, hasta);
        return new Pagina<>(auditoria.listar(accion, desde, hasta, pedido.getPageSize(), pedido.getOffset()),
            pedido.getPageNumber(), pedido.getPageSize(), total, (int) Math.ceilDiv(total, pedido.getPageSize()));
    }

    private static boolean haySesion() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion != null && autenticacion.getPrincipal() instanceof Jwt;
    }
}
