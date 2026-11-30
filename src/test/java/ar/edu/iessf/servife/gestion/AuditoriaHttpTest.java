package ar.edu.iessf.servife.gestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.jayway.jsonpath.JsonPath;

/**
 * D47 de punta a punta con seguridad y PostgreSQL reales: ingresar y hacer acciones del gestor deja los
 * registros, E17 los devuelve con el actor, y solo el gestor los lee.
 */
@SpringBootTest(properties = "servife.jwt.secreto=secreto-de-prueba-de-al-menos-32-caracteres")
@Testcontainers(disabledWithoutDocker = true)
class AuditoriaHttpTest {

    private static final String CLAVE = "clave1234";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private WebApplicationContext contexto;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder encoder;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        jdbc.update("DELETE FROM audit_logs");
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM clientes");
        jdbc.update("DELETE FROM tipos_servicio WHERE nombre = 'Pintura'");
        jdbc.update("DELETE FROM gestores");
        cuenta("gestores", "Gina Gestora", "gina@mail.com");
    }

    private void cuenta(String tabla, String nombre, String email) {
        jdbc.update("INSERT INTO " + tabla + " (nombre_apellido, email, contrasenia) VALUES (?, ?, ?)",
            nombre, email, encoder.encode(CLAVE));
    }

    private String ingresar(String email) throws Exception {
        String cuerpo = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"contrasenia\":\"" + CLAVE + "\"}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(cuerpo, "$.accessToken");
    }

    @Test
    void lasAccionesDelGestorQuedanRegistradasConSuAutorYSinDatosPersonales() throws Exception {
        String gestor = ingresar("gina@mail.com");
        mvc.perform(post("/tipos-servicio").header(HttpHeaders.AUTHORIZATION, gestor)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Pintura\",\"icono\":\"brush\",\"requiereMatricula\":false}"))
            .andExpect(status().isCreated());
        mvc.perform(post("/admin/usuarios").header(HttpHeaders.AUTHORIZATION, gestor)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreApellido\":\"Otro Gestor\",\"email\":\"otro@mail.com\",\"contrasenia\":\"clave1234\"}"))
            .andExpect(status().isCreated());

        mvc.perform(get("/admin/auditoria").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElementos").value(3))
            .andExpect(jsonPath("$.contenido[0].accion").value("GESTOR_CREADO"))
            .andExpect(jsonPath("$.contenido[0].detalle").value("GESTOR"))
            .andExpect(jsonPath("$.contenido[0].actorNombre").value("Gina Gestora"))
            .andExpect(jsonPath("$.contenido[1].accion").value("SERVICIO_CREADO"))
            .andExpect(jsonPath("$.contenido[1].entidad").value("TIPO_SERVICIO"))
            .andExpect(jsonPath("$.contenido[1].detalle").value("Pintura"))
            .andExpect(jsonPath("$.contenido[2].accion").value("INGRESO"))
            .andExpect(jsonPath("$.contenido[2].actorRol").value("GESTOR"));
        mvc.perform(get("/admin/auditoria").param("accion", "INGRESO").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get("/admin/auditoria").param("hasta", "2000-01-01").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(jsonPath("$.totalElementos").value(0));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE detalle LIKE '%@%'", Long.class)).isZero();
    }

    @Test
    void unaAccionQueFallaNoSeRegistra() throws Exception {
        String gestor = ingresar("gina@mail.com");
        mvc.perform(post("/admin/usuarios").header(HttpHeaders.AUTHORIZATION, gestor)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreApellido\":\"Repetido\",\"email\":\"gina@mail.com\",\"contrasenia\":\"clave1234\"}"))
            .andExpect(status().isConflict());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"gina@mail.com\",\"contrasenia\":\"otra-clave1\"}"))
            .andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForList("SELECT accion FROM audit_logs", String.class)).containsExactly("INGRESO");
    }

    @Test
    void soloElGestorLeeYLosFiltrosSeValidan() throws Exception {
        cuenta("clientes", "Ana Pérez", "ana@mail.com");
        String cliente = ingresar("ana@mail.com");
        String gestor = ingresar("gina@mail.com");

        mvc.perform(get("/admin/auditoria")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/auditoria").header(HttpHeaders.AUTHORIZATION, cliente)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/auditoria").param("accion", "BORRAR_TODO").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/auditoria").param("desde", "2026-05-01").param("hasta", "2026-04-01")
                .header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores[0].campo").value("desde"));
        mvc.perform(get("/admin/auditoria").param("size", "51").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isBadRequest());

        assertThat(UUID.fromString(jdbc.queryForObject(
            "SELECT actor_uuid::text FROM audit_logs WHERE actor_rol = 'CLIENTE'", String.class))).isNotNull();
    }

    @Test
    void filtraPorRolYPorNombreDeQuienLaHizo() throws Exception {
        cuenta("clientes", "Ana Pérez", "ana@mail.com");
        ingresar("ana@mail.com");
        String gestor = ingresar("gina@mail.com");

        mvc.perform(get("/admin/auditoria").param("rol", "CLIENTE").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElementos").value(1))
            .andExpect(jsonPath("$.contenido[0].actorNombre").value("Ana Pérez"));
        mvc.perform(get("/admin/auditoria").param("texto", "  aNA pé ").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(jsonPath("$.totalElementos").value(1))
            .andExpect(jsonPath("$.contenido[0].actorRol").value("CLIENTE"));
        mvc.perform(get("/admin/auditoria").param("texto", "gina").param("rol", "CLIENTE")
                .header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(jsonPath("$.totalElementos").value(0));
        // Los comodines de LIKE se buscan literales: "%" no trae todo.
        mvc.perform(get("/admin/auditoria").param("texto", "%").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(jsonPath("$.totalElementos").value(0));

        mvc.perform(get("/admin/auditoria").param("texto", "x".repeat(121)).header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores[0].campo").value("texto"));
        mvc.perform(get("/admin/auditoria").param("rol", "ADMIN").header(HttpHeaders.AUTHORIZATION, gestor))
            .andExpect(status().isBadRequest());
    }
}
