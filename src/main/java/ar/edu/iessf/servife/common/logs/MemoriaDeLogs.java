package ar.edu.iessf.servife.common.logs;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * Logs técnicos en memoria (D50): se engancha a Logback como una salida más (la consola sigue igual) y guarda los
 * últimos {@value #CAPACIDAD} eventos WARN o ERROR, saneados. No van a la base: se pierden al reiniciar la API.
 * Los lee el gestor por E18.
 */
@Component
public class MemoriaDeLogs {

    static final int CAPACIDAD = 1000;
    static final int MAXIMO_MENSAJE = 2000;
    static final int MAXIMO_DETALLE = 4000;
    private static final String NOMBRE_DEL_APPENDER = "memoria-de-logs";

    private final Deque<EventoDeLog> eventos = new ArrayDeque<>(CAPACIDAD);
    private long ultimaSecuencia;
    private AppenderBase<ILoggingEvent> appender;

    @PostConstruct
    void enganchar() {
        appender = new AppenderBase<>() {
            @Override
            protected void append(ILoggingEvent evento) {
                registrar(evento);
            }
        };
        appender.setName(NOMBRE_DEL_APPENDER);
        appender.setContext(contexto());
        appender.start();
        raiz().addAppender(appender);
    }

    @PreDestroy
    void desenganchar() {
        if (appender != null) {
            raiz().detachAppender(appender);
            appender.stop();
        }
    }

    /** Guarda el evento si es WARN o ERROR. Cuando se llena, descarta el más viejo. */
    void registrar(ILoggingEvent evento) {
        NivelDeLog nivel = nivelDe(evento.getLevel());
        if (nivel == null) {
            return;
        }
        String mensaje = recortar(SaneadorDeLogs.sanear(evento.getFormattedMessage()), MAXIMO_MENSAJE);
        String detalle = recortar(SaneadorDeLogs.sanear(pila(evento.getThrowableProxy())), MAXIMO_DETALLE);
        String logger = nombreCorto(evento.getLoggerName());
        Instant instante = Instant.ofEpochMilli(evento.getTimeStamp());
        synchronized (eventos) {
            if (eventos.size() == CAPACIDAD) {
                eventos.removeFirst();
            }
            eventos.addLast(new EventoDeLog(++ultimaSecuencia, instante, nivel, logger, mensaje, detalle));
        }
    }

    /** Copia de lo guardado, lo más nuevo primero. */
    public List<EventoDeLog> recientes() {
        synchronized (eventos) {
            List<EventoDeLog> copia = new ArrayList<>(eventos);
            return copia.reversed();
        }
    }

    private static NivelDeLog nivelDe(Level nivel) {
        if (nivel.isGreaterOrEqual(Level.ERROR)) {
            return NivelDeLog.ERROR;
        }
        return nivel.isGreaterOrEqual(Level.WARN) ? NivelDeLog.WARN : null;
    }

    private static String pila(IThrowableProxy excepcion) {
        return excepcion == null ? null : ThrowableProxyUtil.asString(excepcion);
    }

    private static String nombreCorto(String logger) {
        return logger == null ? null : logger.substring(logger.lastIndexOf('.') + 1);
    }

    private static String recortar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo) + "…";
    }

    private static LoggerContext contexto() {
        return (LoggerContext) LoggerFactory.getILoggerFactory();
    }

    private static Logger raiz() {
        return contexto().getLogger(Logger.ROOT_LOGGER_NAME);
    }
}
