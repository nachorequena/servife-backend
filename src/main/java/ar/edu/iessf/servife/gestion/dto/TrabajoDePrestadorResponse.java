package ar.edu.iessf.servife.gestion.dto;

import java.util.List;
import java.util.UUID;

/**
 * E9c · Trabajo de un prestador en el período: sus solicitudes, cuántas quedaron realizadas y el desglose
 * por el tipo de servicio de cada solicitud.
 */
public record TrabajoDePrestadorResponse(UUID uuid, String nombre, long solicitudes, long realizados,
        List<ConteoPorServicio> porServicio) {
}
