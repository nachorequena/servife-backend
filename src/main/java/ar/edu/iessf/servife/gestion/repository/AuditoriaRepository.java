package ar.edu.iessf.servife.gestion.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ar.edu.iessf.servife.common.auditoria.AccionDeAuditoria;
import ar.edu.iessf.servife.common.seguridad.Rol;
import ar.edu.iessf.servife.gestion.dto.RegistroDeAuditoriaResponse;

/**
 * audit_logs (D47): solo inserta y lee. El nombre del actor se resuelve al leer contra la tabla de su rol,
 * así no se duplican datos personales y se ve también el de una cuenta dada de baja.
 */
@Repository
public class AuditoriaRepository {

    private static final String FECHA = "(a.creado_en AT TIME ZONE 'America/Argentina/Buenos_Aires')::date";

    /** Une cada registro con la tabla del rol de su actor, para leer el nombre (y poder buscar por él). */
    private static final String DESDE = " FROM audit_logs a"
        + " LEFT JOIN gestores g ON a.actor_rol = 'GESTOR' AND g.uuid = a.actor_uuid"
        + " LEFT JOIN clientes c ON a.actor_rol = 'CLIENTE' AND c.uuid = a.actor_uuid"
        + " LEFT JOIN prestadores p ON a.actor_rol = 'PRESTADOR' AND p.uuid = a.actor_uuid";

    private static final String NOMBRE = "COALESCE(g.nombre_apellido, c.nombre_apellido, p.nombre_apellido)";

    /** Parámetros: los de {@link Filtro#parametros()}. null = sin ese filtro. */
    private static final String FILTRO = " WHERE (CAST(? AS VARCHAR) IS NULL OR a.accion = ?)"
        + " AND (CAST(? AS VARCHAR) IS NULL OR a.actor_rol = ?)"
        + " AND (CAST(? AS VARCHAR) IS NULL OR " + NOMBRE + " ILIKE ?)"
        + " AND (CAST(? AS DATE) IS NULL OR " + FECHA + " >= ?)"
        + " AND (CAST(? AS DATE) IS NULL OR " + FECHA + " <= ?)";

    /**
     * Filtros de E17, todos opcionales. texto busca en el nombre del actor, sin distinguir mayúsculas; llega ya
     * recortado y validado.
     */
    public record Filtro(AccionDeAuditoria accion, Rol rol, String texto, LocalDate desde, LocalDate hasta) {

        private Object[] parametros() {
            String nombreDeAccion = accion == null ? null : accion.name();
            String nombreDeRol = rol == null ? null : rol.name();
            String patron = texto == null ? null
                : "%" + texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            return new Object[] {nombreDeAccion, nombreDeAccion, nombreDeRol, nombreDeRol, patron, patron,
                desde, desde, hasta, hasta};
        }
    }

    private final JdbcTemplate jdbc;

    public AuditoriaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertar(Instant cuando, UUID actorUuid, Rol actorRol, AccionDeAuditoria accion, UUID entidadUuid,
            String detalle) {
        jdbc.update("INSERT INTO audit_logs (creado_en, actor_uuid, actor_rol, accion, entidad, entidad_uuid, detalle)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)", Timestamp.from(cuando), actorUuid, actorRol == null ? null : actorRol.name(),
            accion.name(), accion.entidad().name(), entidadUuid, detalle);
    }

    public long contar(Filtro filtro) {
        Long total = jdbc.queryForObject("SELECT count(*)" + DESDE + FILTRO, Long.class, filtro.parametros());
        return total == null ? 0 : total;
    }

    /** Lo más nuevo primero. */
    public List<RegistroDeAuditoriaResponse> listar(Filtro filtro, int limite, long salto) {
        Object[] delFiltro = filtro.parametros();
        Object[] parametros = Arrays.copyOf(delFiltro, delFiltro.length + 2);
        parametros[parametros.length - 2] = limite;
        parametros[parametros.length - 1] = salto;
        return jdbc.query("SELECT a.uuid, a.creado_en, a.accion, a.entidad_uuid, a.detalle, a.actor_uuid, a.actor_rol, "
            + NOMBRE + " AS actor_nombre" + DESDE + FILTRO + " ORDER BY a.creado_en DESC, a.id_audit_log DESC LIMIT ? OFFSET ?",
            (rs, i) -> {
                AccionDeAuditoria leida = AccionDeAuditoria.valueOf(rs.getString("accion"));
                String rol = rs.getString("actor_rol");
                return new RegistroDeAuditoriaResponse(rs.getObject("uuid", UUID.class),
                    rs.getTimestamp("creado_en").toInstant(), leida, leida.entidad(),
                    rs.getObject("entidad_uuid", UUID.class), rs.getString("detalle"),
                    rs.getObject("actor_uuid", UUID.class), rol == null ? null : Rol.valueOf(rol),
                    rs.getString("actor_nombre"));
            },
            parametros);
    }
}
