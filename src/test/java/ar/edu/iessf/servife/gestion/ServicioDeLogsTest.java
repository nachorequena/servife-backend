package ar.edu.iessf.servife.gestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ar.edu.iessf.servife.common.error.ValidacionException;
import ar.edu.iessf.servife.common.logs.EventoDeLog;
import ar.edu.iessf.servife.common.logs.MemoriaDeLogs;
import ar.edu.iessf.servife.common.logs.NivelDeLog;
import ar.edu.iessf.servife.common.paginacion.Pagina;
import ar.edu.iessf.servife.gestion.dto.LogTecnicoResponse;
import ar.edu.iessf.servife.gestion.service.ServicioDeLogs;

/** E18 (D50): filtros de nivel y texto, y paginación sobre lo que guarda MemoriaDeLogs. */
class ServicioDeLogsTest {

    private static EventoDeLog evento(long secuencia, NivelDeLog nivel, String logger, String mensaje) {
        return new EventoDeLog(secuencia, Instant.parse("2026-11-30T12:00:00Z").plusSeconds(secuencia), nivel, logger,
            mensaje, null);
    }

    private final MemoriaDeLogs memoria = mock(MemoriaDeLogs.class);
    private final ServicioDeLogs servicio = new ServicioDeLogs(memoria);

    @BeforeEach
    void preparar() {
        // MemoriaDeLogs ya los devuelve de lo más nuevo a lo más viejo.
        when(memoria.recientes()).thenReturn(List.of(
            evento(3, NivelDeLog.ERROR, "ManejadorGlobalDeErrores", "Error no manejado en /api/v1/solicitudes"),
            evento(2, NivelDeLog.WARN, "ServicioDeArchivos", "No se pudo borrar un archivo huérfano"),
            evento(1, NivelDeLog.WARN, "EnvioDeCodigoDeRecuperacion", "Falló el envío del correo")));
    }

    @Test
    void sinFiltrosDevuelveTodoEnElMismoOrden() {
        Pagina<LogTecnicoResponse> pagina = servicio.listar(null, null, null, null);

        assertThat(pagina.contenido()).extracting(LogTecnicoResponse::secuencia).containsExactly(3L, 2L, 1L);
        assertThat(pagina.totalElementos()).isEqualTo(3);
        assertThat(pagina.tamanio()).isEqualTo(20);
    }

    @Test
    void filtraPorNivelYPorTextoEnMensajeOLogger() {
        assertThat(servicio.listar(NivelDeLog.ERROR, null, null, null).contenido())
            .extracting(LogTecnicoResponse::secuencia).containsExactly(3L);
        assertThat(servicio.listar(null, "  ARCHIVO ", null, null).contenido())
            .extracting(LogTecnicoResponse::secuencia).containsExactly(2L);
        assertThat(servicio.listar(NivelDeLog.WARN, "recuperacion", null, null).contenido())
            .extracting(LogTecnicoResponse::secuencia).containsExactly(1L);
        assertThat(servicio.listar(NivelDeLog.ERROR, "archivo", null, null).totalElementos()).isZero();
    }

    @Test
    void pagina() {
        Pagina<LogTecnicoResponse> segunda = servicio.listar(null, null, 1, 2);

        assertThat(segunda.contenido()).extracting(LogTecnicoResponse::secuencia).containsExactly(1L);
        assertThat(segunda.totalPaginas()).isEqualTo(2);
        assertThat(servicio.listar(null, null, 5, 2).contenido()).isEmpty();
    }

    @Test
    void textoDemasiadoLargoYPaginaInvalidaSon400() {
        assertThatThrownBy(() -> servicio.listar(null, "x".repeat(121), null, null))
            .isInstanceOf(ValidacionException.class);
        assertThatThrownBy(() -> servicio.listar(null, null, null, 51)).isInstanceOf(ValidacionException.class);
    }
}
