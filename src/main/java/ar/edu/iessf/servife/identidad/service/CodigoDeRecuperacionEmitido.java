package ar.edu.iessf.servife.identidad.service;

import ar.edu.iessf.servife.identidad.domain.PropositoDeCodigo;

/** Evento: se guardó un código (de recuperación o de verificación) y hay que enviarlo por correo (después del commit). */
public record CodigoDeRecuperacionEmitido(String email, String codigo, long vigenciaEnMinutos,
        PropositoDeCodigo proposito) {

    public CodigoDeRecuperacionEmitido(String email, String codigo, long vigenciaEnMinutos) {
        this(email, codigo, vigenciaEnMinutos, PropositoDeCodigo.RECUPERAR);
    }

    /** El código no debe aparecer en logs ni en trazas. */
    @Override
    public String toString() {
        return "CodigoDeRecuperacionEmitido[email=" + email + "]";
    }
}
