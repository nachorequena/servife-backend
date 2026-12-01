package ar.edu.iessf.servife.common.logs;

import java.time.Instant;

/**
 * Un log técnico guardado en memoria (D50), ya saneado. secuencia crece con cada evento y sirve de clave: los
 * logs no tienen uuid porque no se guardan en la base. detalle es el stack trace recortado, o null.
 */
public record EventoDeLog(long secuencia, Instant instante, NivelDeLog nivel, String logger, String mensaje,
        String detalle) {
}
