package ar.edu.iessf.servife.identidad.service;

import java.time.Clock;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ar.edu.iessf.servife.common.error.NegocioException;
import ar.edu.iessf.servife.identidad.domain.Cuenta;
import ar.edu.iessf.servife.identidad.domain.PropositoDeCodigo;
import ar.edu.iessf.servife.identidad.dto.ConfirmarRecuperacionRequest;
import ar.edu.iessf.servife.identidad.dto.RecuperarRequest;

/**
 * A8 y A9 · CU02. El código lo emite y consume ServicioDeCodigos. Cambiar la contraseña con él también verifica
 * el correo (D49): prueba que la casilla es de quien la pide. Nunca loguea el código ni la contraseña.
 */
@Service
public class ServicioDeRecuperacion {

    private final Cuentas cuentas;
    private final ServicioDeCodigos codigos;
    private final PasswordEncoder passwordEncoder;
    private final ServicioDeTokens tokens;
    private final Clock reloj;

    public ServicioDeRecuperacion(Cuentas cuentas, ServicioDeCodigos codigos, PasswordEncoder passwordEncoder,
        ServicioDeTokens tokens, Clock reloj) {
        this.cuentas = cuentas;
        this.codigos = codigos;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.reloj = reloj;
    }

    /**
     * A8. Si el email tiene cuenta, invalida los códigos anteriores y envía uno nuevo. Con un email
     * inexistente o dado de baja no guarda ni envía nada: el llamador siempre responde 204.
     */
    @Transactional
    public void solicitar(RecuperarRequest pedido) {
        String email = Cuentas.normalizar(pedido.email());
        if (!cuentas.buscarTodasPorEmail(email).isEmpty()) {
            codigos.emitir(email, PropositoDeCodigo.RECUPERAR);
        }
    }

    /**
     * A9. Con el código correcto cambia la contraseña y revoca todos los refresh. noRollbackFor: el intento
     * fallido tiene que quedar guardado aunque el pedido termine en 400.
     */
    @Transactional(noRollbackFor = NegocioException.class)
    public void confirmar(ConfirmarRecuperacionRequest pedido) {
        Contrasenias.validarLargo("contraseniaNueva", pedido.contraseniaNueva());
        String email = Cuentas.normalizar(pedido.email());
        codigos.consumir(email, PropositoDeCodigo.RECUPERAR, pedido.codigo());
        List<Cuenta> vinculadas = cuentas.buscarTodasPorEmail(email);
        if (vinculadas.isEmpty()) {
            throw ServicioDeCodigos.codigoInvalido();
        }
        // Una persona, una contraseña: va a la cuenta de cliente y a la de prestador del email (D43).
        String hash = passwordEncoder.encode(pedido.contraseniaNueva());
        for (Cuenta cuenta : vinculadas) {
            cuenta.cambiarContrasenia(hash);
            cuenta.marcarCorreoVerificado(reloj.instant());
            tokens.revocarTodos(cuenta.getUuid());
        }
    }
}
