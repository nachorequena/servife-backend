package ar.edu.iessf.servife.common.logs;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Tapa en un texto de log lo que nunca puede ver nadie (07-security, §Logs): tokens, contraseñas, códigos de 6
 * dígitos y correos. Se aplica antes de guardar el evento en memoria, así nada sin tapar queda a mano.
 */
public final class SaneadorDeLogs {

    static final String OCULTO = "[oculto]";

    private record Regla(Pattern patron, String reemplazo) {
    }

    /** En orden: primero los tokens enteros, después lo que podría quedar suelto. */
    private static final List<Regla> REGLAS = List.of(
        new Regla(Pattern.compile("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]*"), OCULTO),
        new Regla(Pattern.compile("(?i)\\bbearer\\s+[A-Za-z0-9._~+/=-]+"), "Bearer " + OCULTO),
        new Regla(Pattern.compile("(?i)\\b(contrase(?:n|ñ)ia|password|clave|secreto?|token|codigo|código)(\\s*[=:]\\s*)[^\\s,;&}\"']+"),
            "$1$2" + OCULTO),
        new Regla(Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), OCULTO),
        new Regla(Pattern.compile("(?<!\\d)\\d{6}(?!\\d)"), OCULTO));

    private SaneadorDeLogs() {
    }

    /** null queda null. */
    public static String sanear(String texto) {
        if (texto == null) {
            return null;
        }
        String resultado = texto;
        for (Regla regla : REGLAS) {
            resultado = regla.patron().matcher(resultado).replaceAll(regla.reemplazo());
        }
        return resultado;
    }
}
