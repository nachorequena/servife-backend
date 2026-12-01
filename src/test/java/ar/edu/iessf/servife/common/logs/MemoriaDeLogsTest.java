package ar.edu.iessf.servife.common.logs;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** D50: engancha a Logback, guarda solo WARN y ERROR, saneados, con tope de CAPACIDAD. */
class MemoriaDeLogsTest {

    private static final Logger LOG = LoggerFactory.getLogger("ar.edu.iessf.servife.prueba.ClaseDePrueba");

    private MemoriaDeLogs memoria;

    @BeforeEach
    void enganchar() {
        memoria = new MemoriaDeLogs();
        memoria.enganchar();
    }

    @AfterEach
    void desenganchar() {
        memoria.desenganchar();
    }

    @Test
    void guardaAdvertenciasYErroresPeroNoInfo() {
        LOG.info("arrancó");
        LOG.warn("no se pudo borrar un archivo");
        LOG.error("falló el envío", new IllegalStateException("smtp caído"));

        assertThat(memoria.recientes()).hasSize(2);
        EventoDeLog ultimo = memoria.recientes().getFirst();
        assertThat(ultimo.nivel()).isEqualTo(NivelDeLog.ERROR);
        assertThat(ultimo.logger()).isEqualTo("ClaseDePrueba");
        assertThat(ultimo.mensaje()).isEqualTo("falló el envío");
        assertThat(ultimo.detalle()).contains("IllegalStateException: smtp caído");
        assertThat(ultimo.secuencia()).isGreaterThan(memoria.recientes().get(1).secuencia());
    }

    @Test
    void saneaAntesDeGuardar() {
        LOG.warn("no llegó el código {} a {}", "482913", "ana@mail.com");

        assertThat(memoria.recientes().getFirst().mensaje()).isEqualTo("no llegó el código [oculto] a [oculto]");
    }

    @Test
    void cuandoSeLlenaDescartaLoMasViejo() {
        for (int i = 0; i < MemoriaDeLogs.CAPACIDAD + 5; i++) {
            LOG.warn("aviso {}", i);
        }

        assertThat(memoria.recientes()).hasSize(MemoriaDeLogs.CAPACIDAD);
        assertThat(memoria.recientes().getFirst().mensaje()).isEqualTo("aviso " + (MemoriaDeLogs.CAPACIDAD + 4));
        assertThat(memoria.recientes().getLast().mensaje()).isEqualTo("aviso 5");
    }

    @Test
    void recortaLosMensajesLargos() {
        LOG.warn("x".repeat(MemoriaDeLogs.MAXIMO_MENSAJE + 10));

        assertThat(memoria.recientes().getFirst().mensaje()).hasSize(MemoriaDeLogs.MAXIMO_MENSAJE + 1).endsWith("…");
    }
}
