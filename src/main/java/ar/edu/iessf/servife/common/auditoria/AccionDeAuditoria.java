package ar.edu.iessf.servife.common.auditoria;

/** Acciones que quedan en el registro de actividad (D47), cada una sobre un tipo de entidad. */
public enum AccionDeAuditoria {
    INGRESO(Entidad.USUARIO),
    GESTOR_CREADO(Entidad.USUARIO),
    USUARIO_EDITADO(Entidad.USUARIO),
    USUARIO_SUSPENDIDO(Entidad.USUARIO),
    USUARIO_REACTIVADO(Entidad.USUARIO),
    USUARIO_DADO_DE_BAJA(Entidad.USUARIO),
    PRESTADOR_APROBADO(Entidad.USUARIO),
    PRESTADOR_RECHAZADO(Entidad.USUARIO),
    SERVICIO_CREADO(Entidad.TIPO_SERVICIO),
    SERVICIO_EDITADO(Entidad.TIPO_SERVICIO),
    SERVICIO_DADO_DE_BAJA(Entidad.TIPO_SERVICIO),
    SOLICITUD_CREADA(Entidad.SOLICITUD),
    SOLICITUD_ESTADO(Entidad.SOLICITUD);

    /** Sobre qué cayó la acción. */
    public enum Entidad {
        USUARIO, TIPO_SERVICIO, SOLICITUD
    }

    private final Entidad entidad;

    AccionDeAuditoria(Entidad entidad) {
        this.entidad = entidad;
    }

    public Entidad entidad() {
        return entidad;
    }
}
