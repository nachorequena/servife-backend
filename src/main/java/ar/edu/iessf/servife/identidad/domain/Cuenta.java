package ar.edu.iessf.servife.identidad.domain;

import java.time.Instant;
import java.util.UUID;

import ar.edu.iessf.servife.common.seguridad.Rol;

/**
 * Lo que tienen en común las tres cuentas (Cliente, Prestador y Gestor): lo que necesitan el
 * login, el refresh y la recuperación de contraseña sin saber de qué tabla vienen.
 */
public interface Cuenta {

    /** PK interna: solo para los services del backend (p. ej. avisos); nunca en DTOs. */
    Long getId();

    UUID getUuid();

    Rol getRol();

    String getEmail();

    /** Hash BCrypt; nunca la contraseña en claro. */
    String getContrasenia();

    String getNombreApellido();

    EstadoCuenta getEstadoCuenta();

    boolean estaEliminado();

    /** Reemplaza el hash de la contraseña (el servicio ya lo calculó con el PasswordEncoder). */
    void cambiarContrasenia(String hash);

    /** Suspende o reactiva la cuenta (E4, porción 5). */
    void setEstadoCuenta(EstadoCuenta estadoCuenta);

    /** Cambia el email, normalizado; el servicio ya verificó que no lo use otra cuenta (E14, porción 5). */
    void cambiarEmail(String email);

    /** Si ya verificó su correo (D49). Los gestores no verifican: los crea otro gestor. */
    default boolean correoVerificado() {
        return true;
    }

    /** Marca el correo como verificado; no hace nada si ya lo estaba o si la cuenta no verifica. */
    default void marcarCorreoVerificado(Instant ahora) {
    }

    /** Baja lógica (E15, porción 5): la implementa EntidadBase. */
    void darDeBaja();
}
