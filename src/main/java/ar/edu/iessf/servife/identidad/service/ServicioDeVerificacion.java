package ar.edu.iessf.servife.identidad.service;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ar.edu.iessf.servife.common.error.NegocioException;
import ar.edu.iessf.servife.identidad.domain.Cuenta;
import ar.edu.iessf.servife.identidad.domain.PropositoDeCodigo;
import ar.edu.iessf.servife.identidad.dto.ReenviarCodigoRequest;
import ar.edu.iessf.servife.identidad.dto.VerificarCorreoRequest;

/**
 * Verificación del correo al crear la cuenta · CU01 · A15 y A16 (D49). La verificación es del correo: vale para
 * la cuenta de cliente y la de prestador que lo compartan (D43).
 */
@Service
public class ServicioDeVerificacion {

    private final Cuentas cuentas;
    private final ServicioDeCodigos codigos;
    private final Clock reloj;

    public ServicioDeVerificacion(Cuentas cuentas, ServicioDeCodigos codigos, Clock reloj) {
        this.cuentas = cuentas;
        this.codigos = codigos;
        this.reloj = reloj;
    }

    /** Manda el código a un correo recién registrado. Corre en la transacción del registro. */
    @Transactional
    public void enviarCodigo(String email) {
        codigos.emitir(email, PropositoDeCodigo.VERIFICAR);
    }

    /** A15. Con el código correcto verifica las cuentas del correo; si no, 400 CODIGO_INVALIDO. */
    @Transactional(noRollbackFor = NegocioException.class)
    public void confirmar(VerificarCorreoRequest pedido) {
        String email = Cuentas.normalizar(pedido.email());
        codigos.consumir(email, PropositoDeCodigo.VERIFICAR, pedido.codigo());
        List<Cuenta> vinculadas = cuentas.buscarTodasPorEmail(email);
        if (vinculadas.isEmpty()) {
            throw ServicioDeCodigos.codigoInvalido();
        }
        vinculadas.forEach(c -> c.marcarCorreoVerificado(reloj.instant()));
    }

    /**
     * A16. Solo manda si el correo tiene una cuenta pendiente; el llamador siempre responde 204, así no se
     * revela qué cuentas existen.
     */
    @Transactional
    public void reenviar(ReenviarCodigoRequest pedido) {
        String email = Cuentas.normalizar(pedido.email());
        if (cuentas.buscarTodasPorEmail(email).stream().anyMatch(c -> !c.correoVerificado())) {
            codigos.emitir(email, PropositoDeCodigo.VERIFICAR);
        }
    }
}
