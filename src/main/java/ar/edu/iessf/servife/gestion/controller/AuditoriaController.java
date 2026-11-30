package ar.edu.iessf.servife.gestion.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ar.edu.iessf.servife.common.auditoria.AccionDeAuditoria;
import ar.edu.iessf.servife.common.paginacion.Pagina;
import ar.edu.iessf.servife.common.seguridad.Rol;
import ar.edu.iessf.servife.gestion.dto.RegistroDeAuditoriaResponse;
import ar.edu.iessf.servife.gestion.service.ServicioDeAuditoria;

/** Módulo E — Registro de actividad (D47). Solo lectura: nadie edita ni borra registros. */
@PreAuthorize("hasRole('GESTOR')")
@RestController
@RequestMapping("/admin/auditoria")
public class AuditoriaController {

    private final ServicioDeAuditoria servicio;

    public AuditoriaController(ServicioDeAuditoria servicio) {
        this.servicio = servicio;
    }

    /**
     * E17 · GET /admin/auditoria · CU12 · Acciones registradas, lo más nuevo primero, paginado. Filtra por acción,
     * por rol y nombre de quien la hizo (D50) y por fechas.
     */
    @GetMapping
    public Pagina<RegistroDeAuditoriaResponse> listar(
            @RequestParam(required = false) AccionDeAuditoria accion,
            @RequestParam(required = false) Rol rol,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return servicio.listar(accion, rol, texto, desde, hasta, page, size);
    }
}
