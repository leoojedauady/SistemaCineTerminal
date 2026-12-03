package persistencia;

import modelo.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/** Operaciones de persistencia de trabajadores. */
public interface RepositorioTrabajadores {
    /**
     * Busca la credencial de una cuenta.
     * @param usuario nombre de la cuenta
     * @return datos resultantes de la operación
     */
    Optional<Trabajador> buscarTrabajador(String usuario);
}
