package ar.edu.iessf.servife.gestion.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ar.edu.iessf.servife.common.logs.NivelDeLog;
import ar.edu.iessf.servife.common.paginacion.Pagina;
import ar.edu.iessf.servife.gestion.dto.LogTecnicoResponse;
import ar.edu.iessf.servife.gestion.service.ServicioDeLogs;

/** Módulo E — Logs técnicos del backend (D50). Solo lectura y solo el gestor; no se guardan en la base. */
@PreAuthorize("hasRole('GESTOR')")
@RestController
@RequestMapping("/admin/logs")
public class AdminLogsController {

    private final ServicioDeLogs servicio;

    public AdminLogsController(ServicioDeLogs servicio) {
        this.servicio = servicio;
    }

    /** E18 · GET /admin/logs · D50 · Advertencias y errores recientes, lo más nuevo primero, paginado. */
    @GetMapping
    public Pagina<LogTecnicoResponse> listar(
            @RequestParam(required = false) NivelDeLog nivel,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return servicio.listar(nivel, texto, page, size);
    }
}
