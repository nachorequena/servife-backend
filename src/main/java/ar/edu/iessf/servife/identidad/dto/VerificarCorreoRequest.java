package ar.edu.iessf.servife.identidad.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** A15 · el correo y el código de 6 dígitos que se le mandó. */
public record VerificarCorreoRequest(
    @NotBlank(message = "es obligatorio") @Email(message = "no es un correo válido") String email,
    @NotBlank(message = "es obligatorio") @Pattern(regexp = "\\d{6}", message = "son 6 dígitos") String codigo) {

    /** Recorta el email antes de validar, igual que en el login y el registro. */
    public VerificarCorreoRequest {
        email = email == null ? null : email.strip();
    }
}
