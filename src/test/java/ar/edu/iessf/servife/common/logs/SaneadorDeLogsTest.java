package ar.edu.iessf.servife.common.logs;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** D50 y 07-security §Logs: nada de tokens, contraseñas, códigos ni correos en lo que ve el gestor. */
class SaneadorDeLogsTest {

    @Test
    void tapaTokensJwtYBearer() {
        String jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJhYmMifQ.c2lnbmF0dXJh";
        assertThat(SaneadorDeLogs.sanear("token rechazado: " + jwt)).isEqualTo("token rechazado: [oculto]");
        assertThat(SaneadorDeLogs.sanear("Authorization: Bearer abc.def-123")).isEqualTo("Authorization: Bearer [oculto]");
    }

    @Test
    void tapaContraseniasYCodigosConClave() {
        assertThat(SaneadorDeLogs.sanear("contrasenia=clave1234, password: otra")).isEqualTo(
            "contrasenia=[oculto], password: [oculto]");
        assertThat(SaneadorDeLogs.sanear("codigo=AB12")).isEqualTo("codigo=[oculto]");
    }

    @Test
    void tapaCorreosYCodigosDeSeisDigitos() {
        assertThat(SaneadorDeLogs.sanear("No se pudo enviar a ana.perez@mail.com el 482913"))
            .isEqualTo("No se pudo enviar a [oculto] el [oculto]");
    }

    @Test
    void dejaIgualLoQueNoEsSensible() {
        String texto = "Error no manejado en /api/v1/solicitudes (línea 1234, 20261130)";
        assertThat(SaneadorDeLogs.sanear(texto)).isEqualTo(texto);
        assertThat(SaneadorDeLogs.sanear(null)).isNull();
    }
}
