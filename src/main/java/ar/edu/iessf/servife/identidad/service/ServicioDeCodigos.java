package ar.edu.iessf.servife.identidad.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import ar.edu.iessf.servife.common.error.NegocioException;
import ar.edu.iessf.servife.identidad.domain.CodigoRecuperacion;
import ar.edu.iessf.servife.identidad.domain.PropositoDeCodigo;
import ar.edu.iessf.servife.identidad.repository.CodigoRecuperacionRepository;

/**
 * Códigos de 6 dígitos por correo, compartidos por la recuperación (A8, A9) y la verificación (A15, A16):
 * SecureRandom, guardados solo como SHA-256, vencen a los 15 minutos y toleran 5 intentos fallidos. Nunca
 * loguea el código.
 *
 * <p>No abre transacciones: corre en la del que llama, que para consumir tiene que usar
 * noRollbackFor = NegocioException.class, así el intento fallido queda guardado.
 */
@Service
public class ServicioDeCodigos {

    static final Duration VIGENCIA = Duration.ofMinutes(15);
    /** Tope de códigos por email y propósito en la última hora: corta la fuerza bruta pidiendo códigos sin parar. */
    static final int MAX_CODIGOS_POR_HORA = 5;
    private static final Duration VENTANA_DE_TOPE = Duration.ofHours(1);

    private final SecureRandom azar = new SecureRandom();
    private final CodigoRecuperacionRepository codigos;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioDeCodigos(CodigoRecuperacionRepository codigos, ApplicationEventPublisher eventos, Clock reloj) {
        this.codigos = codigos;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    /**
     * Invalida los códigos anteriores del email y propósito y manda uno nuevo. Si ya se pidieron
     * {@value #MAX_CODIGOS_POR_HORA} en la última hora, ignora el pedido en silencio.
     */
    public void emitir(String email, PropositoDeCodigo proposito) {
        Instant ahora = reloj.instant();
        if (codigos.countByEmailAndPropositoAndCreadoEnAfter(email, proposito, ahora.minus(VENTANA_DE_TOPE))
                >= MAX_CODIGOS_POR_HORA) {
            return;
        }
        codigos.invalidarPendientes(email, proposito, ahora);
        String codigo = "%06d".formatted(azar.nextInt(1_000_000));
        codigos.save(new CodigoRecuperacion(email, Hashes.sha256Hex(codigo), ahora, ahora.plus(VIGENCIA), proposito));
        eventos.publishEvent(new CodigoDeRecuperacionEmitido(email, codigo, VIGENCIA.toMinutes(), proposito));
    }

    /**
     * Compara con el último código sin usar. Uno incorrecto suma un intento (UPDATE atómico con tope); el
     * correcto se consume (también atómico). Si no sirve: 400 CODIGO_INVALIDO.
     */
    public void consumir(String email, PropositoDeCodigo proposito, String codigo) {
        Instant ahora = reloj.instant();
        CodigoRecuperacion guardado = codigos
            .findFirstByEmailAndPropositoAndUsadoEnIsNullOrderByIdDesc(email, proposito)
            .filter(c -> c.estaVigente(ahora))
            .orElseThrow(ServicioDeCodigos::codigoInvalido);
        if (!guardado.getCodigoHash().equals(Hashes.sha256Hex(codigo))) {
            codigos.sumarIntentoSiVigente(guardado.getId(), ahora);
            throw codigoInvalido();
        }
        if (codigos.usarSiVigente(guardado.getId(), ahora) == 0) {
            throw codigoInvalido();
        }
    }

    static NegocioException codigoInvalido() {
        return new NegocioException(HttpStatus.BAD_REQUEST, "CODIGO_INVALIDO",
            "El código no es válido o venció. Pedí uno nuevo.");
    }
}
