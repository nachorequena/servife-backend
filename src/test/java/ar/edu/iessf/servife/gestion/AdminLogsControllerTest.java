package ar.edu.iessf.servife.gestion;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ar.edu.iessf.servife.common.error.EscritorDeErrores;
import ar.edu.iessf.servife.common.logs.NivelDeLog;
import ar.edu.iessf.servife.common.paginacion.Pagina;
import ar.edu.iessf.servife.common.seguridad.UsuarioActual;
import ar.edu.iessf.servife.config.CorsConfig;
import ar.edu.iessf.servife.config.JwtConfig;
import ar.edu.iessf.servife.config.SeguridadConfig;
import ar.edu.iessf.servife.gestion.controller.AdminLogsController;
import ar.edu.iessf.servife.gestion.dto.LogTecnicoResponse;
import ar.edu.iessf.servife.gestion.service.ServicioDeLogs;

/** E18 (D50): solo el gestor, parámetros y formato. Los filtros van en ServicioDeLogsTest. */
@WebMvcTest(controllers = AdminLogsController.class)
@Import({SeguridadConfig.class, JwtConfig.class, CorsConfig.class, EscritorDeErrores.class, UsuarioActual.class})
@TestPropertySource(properties = {
    "servife.jwt.secreto=secreto-de-prueba-de-al-menos-32-caracteres",
    "servife.jwt.duracion-access=15m",
    "servife.jwt.duracion-refresh=7d",
    "servife.cors.origenes-permitidos=http://localhost:8081"
})
class AdminLogsControllerTest {

    private static final String CONTEXTO = "/api/v1";
    private static final String RUTA = CONTEXTO + "/admin/logs";

    @Autowired private MockMvc mvc;
    @MockitoBean private ServicioDeLogs servicio;

    private static JwtRequestPostProcessor como(String rol) {
        return jwt().jwt(j -> j.subject(UUID.randomUUID().toString()).claim(JwtConfig.CLAIM_ROL, rol))
            .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    @Test
    void elGestorVeLosLogsConSusFiltros() throws Exception {
        LogTecnicoResponse error = new LogTecnicoResponse(7, Instant.parse("2026-11-30T12:00:00Z"), NivelDeLog.ERROR,
            "ManejadorGlobalDeErrores", "Error no manejado en /api/v1/solicitudes", "java.lang.IllegalStateException");
        when(servicio.listar(NivelDeLog.ERROR, "solicitudes", 0, 20)).thenReturn(new Pagina<>(List.of(error), 0, 20, 1, 1));

        mvc.perform(get(RUTA).contextPath(CONTEXTO).with(como("GESTOR"))
                .param("nivel", "ERROR").param("texto", "solicitudes").param("page", "0").param("size", "20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contenido[0].secuencia").value(7))
            .andExpect(jsonPath("$.contenido[0].nivel").value("ERROR"))
            .andExpect(jsonPath("$.contenido[0].instante").value("2026-11-30T12:00:00Z"))
            .andExpect(jsonPath("$.contenido[0].logger").value("ManejadorGlobalDeErrores"))
            .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void sinFiltrosPasaNulos() throws Exception {
        when(servicio.listar(null, null, null, null)).thenReturn(new Pagina<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get(RUTA).contextPath(CONTEXTO).with(como("GESTOR"))).andExpect(status().isOk());
        verify(servicio).listar(isNull(), isNull(), isNull(), isNull());
    }

    @Test
    void sinTokenEs401YOtroRolEs403() throws Exception {
        mvc.perform(get(RUTA).contextPath(CONTEXTO))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        for (String rol : List.of("CLIENTE", "PRESTADOR")) {
            mvc.perform(get(RUTA).contextPath(CONTEXTO).with(como(rol)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        }
        verifyNoInteractions(servicio);
    }

    @Test
    void unNivelQueNoExisteEs400() throws Exception {
        mvc.perform(get(RUTA).contextPath(CONTEXTO).with(como("GESTOR")).param("nivel", "INFO"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }
}
