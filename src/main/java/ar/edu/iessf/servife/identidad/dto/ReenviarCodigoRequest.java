package ar.edu.iessf.servife.identidad.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** A16 · pedido de otro código de verificación. */
public record ReenviarCodigoRequest(@NotBlank(message = "es obligatorio") @Email(message = "no es un correo válido") String email) {

    /** Recorta el email antes de validar, igual que en el login y el registro. */
    public ReenviarCodigoRequest {
        email = email == null ? null : email.strip();
    }
}
