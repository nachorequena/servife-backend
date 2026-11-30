package ar.edu.iessf.servife.common.correo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** D48: application.yml deja el SMTP listo para Mailpit por defecto y para un servidor real por variables. */
class ConfiguracionDeCorreoTest {

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
        .withInitializer(new ConfigDataApplicationContextInitializer())
        .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class));

    @Test
    void sinVariablesNoAutenticaNiExigeStarttls() {
        contexto.run(c -> {
            JavaMailSenderImpl envio = c.getBean(JavaMailSenderImpl.class);
            assertThat(envio.getJavaMailProperties())
                .containsEntry("mail.smtp.auth", "false")
                .containsEntry("mail.smtp.starttls.enable", "false")
                .containsEntry("mail.smtp.starttls.required", "false");
        });
    }

    @Test
    void conVariablesUsaElServidorRealConAutenticacionYStarttlsObligatorio() {
        contexto.withPropertyValues("MAIL_HOST=smtp.ejemplo.com", "MAIL_PORT=587", "MAIL_USUARIO=app@ejemplo.com",
                "MAIL_CONTRASENIA=clave-de-aplicacion", "MAIL_SMTP_AUTH=true", "MAIL_SMTP_STARTTLS=true")
            .run(c -> {
                JavaMailSenderImpl envio = c.getBean(JavaMailSenderImpl.class);
                assertThat(envio.getHost()).isEqualTo("smtp.ejemplo.com");
                assertThat(envio.getPort()).isEqualTo(587);
                assertThat(envio.getUsername()).isEqualTo("app@ejemplo.com");
                assertThat(envio.getJavaMailProperties())
                    .containsEntry("mail.smtp.auth", "true")
                    .containsEntry("mail.smtp.starttls.enable", "true")
                    .containsEntry("mail.smtp.starttls.required", "true");
            });
    }
}
