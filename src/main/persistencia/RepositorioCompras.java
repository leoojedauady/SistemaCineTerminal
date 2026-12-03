package persistencia;

import modelo.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/** Operaciones de persistencia de compras. */
public interface RepositorioCompras {
    /**
     * Lee la ocupación vigente.
     * @param funcionId identificador de la función
     * @return datos resultantes de la operación
     */
    Set<String> ocupados(long funcionId);

    /**
     * Busca una compra por folio.
     * @param folio folio de la compra
     * @return datos resultantes de la operación
     */
    Optional<Compra> buscar(long folio);

    /**
     * Recupera compra y proyección de una misma instantánea.
     * @param folio folio de la compra
     * @return datos resultantes de la operación
     */
    Optional<Boleto> boleto(long folio);

    /**
     * Revalida la función y todos los asientos bajo exclusividad.
     * @param funcion función elegida
     * @param asientos lugares solicitados
     * @param reloj fuente de fecha y hora
     * @return datos resultantes de la operación
     */
    long registrar(Funcion funcion, List<String> asientos, Clock reloj);

    /**
     * Cancela la compra completa y libera sus lugares.
     * @param folio folio de la compra
     * @return datos resultantes de la operación
     */
    Compra cancelar(long folio);
}
