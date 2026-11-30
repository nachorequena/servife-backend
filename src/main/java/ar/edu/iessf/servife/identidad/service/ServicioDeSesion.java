package ar.edu.iessf.servife.identidad.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ar.edu.iessf.servife.common.auditoria.AccionAuditada;
import ar.edu.iessf.servife.common.auditoria.AccionDeAuditoria;
import ar.edu.iessf.servife.common.error.ConflictoException;
import ar.edu.iessf.servife.common.error.NegocioException;
import ar.edu.iessf.servife.identidad.domain.Cuenta;
import ar.edu.iessf.servife.identidad.domain.EstadoCuenta;
import ar.edu.iessf.servife.identidad.domain.RefreshToken;
import ar.edu.iessf.servife.identidad.dto.LoginRequest;
import ar.edu.iessf.servife.identidad.dto.RefreshRequest;
import ar.edu.iessf.servife.identidad.dto.TokensResponse;

/** A2 (login) y A3 (refresh con rotación) · CU02. No registra contraseñas ni tokens en el log. */
@Service
public class ServicioDeSesion {

    /** BCrypt (cost 10) de una clave que nadie usa: el email inexistente igual paga el costo de matches. */
    private static final String HASH_FICTICIO = "$2a$10$3cEZLd0PNfYRbjbZ8tcDde5gk0V3nl5eRsbT3RG8LKW3.Vi6z3v6W";
    private static final int MAX_BYTES_CONTRASENIA = 72;

    private final Cuentas cuentas;
    private final ServicioDeTokens tokens;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventos;

    public ServicioDeSesion(Cuentas cuentas, ServicioDeTokens tokens, PasswordEncoder passwordEncoder,
            ApplicationEventPublisher eventos) {
        this.cuentas = cuentas;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.eventos = eventos;
    }

    /**
     * Mismo 401 si el email no existe (o está dado de baja) o la contraseña no coincide. La suspensión
     * solo se revela con la contraseña correcta. El prestador PENDIENTE o RECHAZADO sí entra.
     * Si el email tiene cuenta de cliente y de prestador (D43) y las dos coinciden, sin rol responde
     * 409 ELEGIR_ROL; con rol entra con esa. La suspensión se mira en la cuenta elegida.
     */
    public TokensResponse iniciar(LoginRequest pedido) {
        // BCrypt solo mira 72 bytes y puede fallar con más: ninguna contraseña válida los pasa.
        if (pedido.contrasenia().getBytes(StandardCharsets.UTF_8).length > MAX_BYTES_CONTRASENIA) {
            throw credencialesInvalidas();
        }
        List<Cuenta> candidatas = cuentas.buscarTodasPorEmail(pedido.email()).stream()
            .filter(c -> pedido.rol() == null || c.getRol() == pedido.rol())
            .toList();
        if (candidatas.isEmpty()) {
            passwordEncoder.matches(pedido.contrasenia(), HASH_FICTICIO);
            throw credencialesInvalidas();
        }
        // Se prueban todas, sin cortar en la primera: el tiempo no depende de cuál coincide.
        List<Cuenta> coinciden = new ArrayList<>();
        for (Cuenta candidata : candidatas) {
            if (passwordEncoder.matches(pedido.contrasenia(), candidata.getContrasenia())) {
                coinciden.add(candidata);
            }
        }
        if (coinciden.isEmpty()) {
            throw credencialesInvalidas();
        }
        if (coinciden.size() > 1) {
            throw new ConflictoException("ELEGIR_ROL",
                "Tenés una cuenta de cliente y una de prestador. Elegí con cuál ingresar.");
        }
        Cuenta cuenta = coinciden.get(0);
        verificarActiva(cuenta);
        // Después de la contraseña: quien no la sabe no se entera de que falta verificar (D49).
        if (!cuenta.correoVerificado()) {
            throw new NegocioException(HttpStatus.FORBIDDEN, "CORREO_SIN_VERIFICAR",
                "Todavía no verificaste tu correo.");
        }
        TokensResponse emitidos = tokens.emitir(cuenta.getUuid(), cuenta.getRol());
        // Todavía no hay JWT en el pedido: el actor va explícito. Renovar (A3) no cuenta como ingreso.
        eventos.publishEvent(new AccionAuditada(AccionDeAuditoria.INGRESO, cuenta.getUuid(), null, cuenta.getUuid(),
            cuenta.getRol()));
        return emitidos;
    }

    /** Rota el refresh: consume el viejo y emite un par nuevo. Cuenta inexistente o dada de baja: 401; suspendida: 403. */
    @Transactional
    public TokensResponse renovar(RefreshRequest pedido) {
        RefreshToken consumido = tokens.consumir(pedido.refreshToken());
        Cuenta cuenta = cuentas.buscarPorUuid(consumido.getUuidUsuario(), consumido.getRol())
            .orElseThrow(() -> new NegocioException(HttpStatus.UNAUTHORIZED, "REFRESH_INVALIDO",
                "Tu sesión venció. Ingresá de nuevo."));
        verificarActiva(cuenta);
        return tokens.emitir(cuenta.getUuid(), cuenta.getRol());
    }

    private static void verificarActiva(Cuenta cuenta) {
        if (cuenta.getEstadoCuenta() == EstadoCuenta.SUSPENDIDA) {
            throw new NegocioException(HttpStatus.FORBIDDEN, "CUENTA_SUSPENDIDA", "Tu cuenta está suspendida.");
        }
    }

    private static NegocioException credencialesInvalidas() {
        return new NegocioException(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS",
            "El correo o la contraseña no son correctos.");
    }
}
