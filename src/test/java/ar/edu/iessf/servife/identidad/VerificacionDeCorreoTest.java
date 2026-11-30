package ar.edu.iessf.servife.identidad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ar.edu.iessf.servife.common.correo.EnviadorDeCorreos;

/** D49 por HTTP contra PostgreSQL real: registro, código por correo, A15, A16 y qué pasa sin verificar. */
@SpringBootTest(properties = "servife.jwt.secreto=secreto-de-prueba-de-al-menos-32-caracteres")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class VerificacionDeCorreoTest {

    private static final String API = "/api/v1";
    private static final String CLAVE = "Clave1234";
    private static final String VERIFICAR = "Verificá tu correo en ServiFe";
    private static final String RECUPERAR = "Tu código de ServiFe";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @MockitoBean private EnviadorDeCorreos correos;

    private static String correoNuevo() {
        return "ver-" + UUID.randomUUID().toString().substring(0, 8) + "@mail.com";
    }

    private JsonNode enviar(String ruta, int estado, Object cuerpo) throws Exception {
        String texto = mvc.perform(post(API + ruta).contextPath(API).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(cuerpo)))
            .andExpect(status().is(estado)).andReturn().getResponse().getContentAsString();
        return texto.isEmpty() ? null : json.readTree(texto);
    }

    private JsonNode registrarCliente(String email) throws Exception {
        return enviar("/auth/registro", 201,
            Map.of("rol", "CLIENTE", "nombreApellido", "Ana Pérez", "email", email, "contrasenia", CLAVE));
    }

    private JsonNode ingresar(String email, String contrasenia, int estado) throws Exception {
        return enviar("/auth/login", estado, Map.of("email", email, "contrasenia", contrasenia));
    }

    /** El código del último de los {@code cuantos} correos con ese asunto; el envío es asíncrono. */
    private String codigo(String email, String asunto, int cuantos) {
        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(correos, timeout(5000).times(cuantos)).enviar(eq(email), eq(asunto), texto.capture());
        List<String> textos = texto.getAllValues();
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(textos.get(textos.size() - 1));
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private static String otro(String codigo) {
        return codigo.equals("000000") ? "111111" : "000000";
    }

    @Test
    void sinVerificarNoIngresaYConElCodigoSi() throws Exception {
        String email = correoNuevo();
        assertThat(registrarCliente(email).get("correoVerificado").asBoolean()).isFalse();
        String codigo = codigo(email, VERIFICAR, 1);

        assertThat(ingresar(email, CLAVE, 403).get("codigo").asText()).isEqualTo("CORREO_SIN_VERIFICAR");
        // Con la contraseña mal no se revela que falta verificar.
        assertThat(ingresar(email, "otra-clave1", 401).get("codigo").asText()).isEqualTo("CREDENCIALES_INVALIDAS");

        assertThat(enviar("/auth/verificar", 400, Map.of("email", email, "codigo", otro(codigo))).get("codigo").asText())
            .isEqualTo("CODIGO_INVALIDO");
        enviar("/auth/verificar", 204, Map.of("email", email, "codigo", codigo));
        enviar("/auth/verificar", 400, Map.of("email", email, "codigo", codigo));

        String access = ingresar(email, CLAVE, 200).get("accessToken").asText();
        mvc.perform(get(API + "/auth/me").contextPath(API).header("Authorization", "Bearer " + access))
            .andExpect(status().isOk());
    }

    @Test
    void cincoIntentosFallidosAnulanElCodigoYReenviarMandaOtro() throws Exception {
        String email = correoNuevo();
        registrarCliente(email);
        String primero = codigo(email, VERIFICAR, 1);
        for (int i = 0; i < 5; i++) {
            enviar("/auth/verificar", 400, Map.of("email", email, "codigo", otro(primero)));
        }
        enviar("/auth/verificar", 400, Map.of("email", email, "codigo", primero));

        enviar("/auth/verificar/reenviar", 204, Map.of("email", email));
        enviar("/auth/verificar", 204, Map.of("email", email, "codigo", codigo(email, VERIFICAR, 2)));
        ingresar(email, CLAVE, 200);

        // Ya verificado: reenviar responde igual pero no manda nada.
        enviar("/auth/verificar/reenviar", 204, Map.of("email", email));
        verify(correos, after(500).times(2)).enviar(eq(email), any(), any());
    }

    @Test
    void reenviarAUnCorreoSinCuentaResponde204SinMandarNada() throws Exception {
        String email = correoNuevo();
        enviar("/auth/verificar/reenviar", 204, Map.of("email", email));
        verify(correos, after(500).never()).enviar(eq(email), any(), any());
    }

    @Test
    void elCodigoDeRecuperacionNoVerificaPeroRecuperarLaContraseniaSi() throws Exception {
        String email = correoNuevo();
        registrarCliente(email);
        codigo(email, VERIFICAR, 1);

        enviar("/auth/recuperar", 204, Map.of("email", email));
        String deRecuperacion = codigo(email, RECUPERAR, 1);
        enviar("/auth/verificar", 400, Map.of("email", email, "codigo", deRecuperacion));
        ingresar(email, CLAVE, 403);

        enviar("/auth/recuperar/confirmar", 204,
            Map.of("email", email, "codigo", deRecuperacion, "contraseniaNueva", "Nueva12345"));
        ingresar(email, "Nueva12345", 200);
    }

    @Test
    void laSegundaCuentaDelMismoCorreoHeredaLaVerificacion() throws Exception {
        String email = correoNuevo();
        registrarCliente(email);
        enviar("/auth/verificar", 204, Map.of("email", email, "codigo", codigo(email, VERIFICAR, 1)));
        String idTipo = json.readTree(mvc.perform(get(API + "/tipos-servicio").contextPath(API))
            .andReturn().getResponse().getContentAsString()).get(0).get("uuid").asText();

        JsonNode prestador = enviar("/auth/registro", 201, Map.of("rol", "PRESTADOR", "nombreApellido", "Ana Pérez",
            "email", email, "contrasenia", CLAVE, "idTipoServicio", idTipo));

        assertThat(prestador.get("correoVerificado").asBoolean()).isTrue();
        enviar("/auth/login", 200, Map.of("email", email, "contrasenia", CLAVE, "rol", "PRESTADOR"));
        verify(correos, after(500).times(1)).enviar(eq(email), any(), any());
    }
}
