package ar.edu.iessf.servife.gestion.dto;

import java.time.Instant;

import ar.edu.iessf.servife.common.logs.EventoDeLog;
import ar.edu.iessf.servife.common.logs.NivelDeLog;

/** E18 · Un log técnico (D50), ya saneado. secuencia es la clave; detalle es el stack trace recortado, o null. */
public record LogTecnicoResponse(long secuencia, Instant instante, NivelDeLog nivel, String logger, String mensaje,
        String detalle) {

    public static LogTecnicoResponse de(EventoDeLog e) {
        return new LogTecnicoResponse(e.secuencia(), e.instante(), e.nivel(), e.logger(), e.mensaje(), e.detalle());
    }
}
