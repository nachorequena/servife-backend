package ar.edu.iessf.servife.gestion.service;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import ar.edu.iessf.servife.common.error.ValidacionException;
import ar.edu.iessf.servife.common.logs.EventoDeLog;
import ar.edu.iessf.servife.common.logs.MemoriaDeLogs;
import ar.edu.iessf.servife.common.logs.NivelDeLog;
import ar.edu.iessf.servife.common.paginacion.Pagina;
import ar.edu.iessf.servife.common.paginacion.Paginacion;
import ar.edu.iessf.servife.gestion.dto.LogTecnicoResponse;

/** Logs técnicos para el gestor (D50, E18): filtra y pagina lo que guarda MemoriaDeLogs. */
@Service
public class ServicioDeLogs {

    /** Igual que la búsqueda de usuarios (E3) y del registro de actividad (E17). */
    private static final int MAXIMO_TEXTO = 120;

    private final MemoriaDeLogs memoria;

    public ServicioDeLogs(MemoriaDeLogs memoria) {
        this.memoria = memoria;
    }

    /**
     * Lo más nuevo primero. nivel null trae WARN y ERROR; texto busca en el mensaje y en el logger, sin distinguir
     * mayúsculas. 400 si el texto es demasiado largo o la página no es válida.
     */
    public Pagina<LogTecnicoResponse> listar(NivelDeLog nivel, String texto, Integer page, Integer size) {
        String limpio = texto == null || texto.isBlank() ? null : texto.trim().toLowerCase(Locale.ROOT);
        if (limpio != null && limpio.length() > MAXIMO_TEXTO) {
            throw new ValidacionException("texto", "es demasiado largo");
        }
        Pageable pedido = Paginacion.pedir(page, size, Sort.unsorted());
        List<EventoDeLog> filtrados = memoria.recientes().stream()
            .filter(e -> nivel == null || e.nivel() == nivel)
            .filter(e -> limpio == null || contiene(e.mensaje(), limpio) || contiene(e.logger(), limpio))
            .toList();
        int desde = (int) Math.min(pedido.getOffset(), filtrados.size());
        int hasta = Math.min(desde + pedido.getPageSize(), filtrados.size());
        List<LogTecnicoResponse> contenido = filtrados.subList(desde, hasta).stream().map(LogTecnicoResponse::de).toList();
        return new Pagina<>(contenido, pedido.getPageNumber(), pedido.getPageSize(), filtrados.size(),
            (int) Math.ceilDiv(filtrados.size(), pedido.getPageSize()));
    }

    private static boolean contiene(String campo, String texto) {
        return campo != null && campo.toLowerCase(Locale.ROOT).contains(texto);
    }
}
