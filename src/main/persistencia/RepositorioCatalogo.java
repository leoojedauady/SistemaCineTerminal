package persistencia;

import modelo.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/** Operaciones de persistencia de catalogo. */
public interface RepositorioCatalogo {
    /**
     * Lee las funciones registradas.
     * @return datos resultantes de la operación
     */
    List<Funcion> funciones();

    /**
     * Lee las películas activas e inactivas.
     * @return datos resultantes de la operación
     */
    List<Pelicula> peliculas();

    /**
     * Lee las salas configuradas.
     * @return datos resultantes de la operación
     */
    List<Sala> salas();

    /**
     * Lee programación y ocupación de la misma instantánea.
     * @return datos resultantes de la operación
     */
    List<Disponibilidad> vistas();

    /**
     * Registra una película activa.
     * @param titulo título de la película
     * @param duracion duración en minutos
     * @param clasificacion clasificación de audiencia
     * @return datos resultantes de la operación
     */
    Pelicula agregarPelicula(String titulo, int duracion, String clasificacion);

    /**
     * Desactiva una película preservando su historial.
     * @param id identificador del registro
     * @return datos resultantes de la operación
     */
    Pelicula baja(long id);

    /**
     * Programa una proyección en un intervalo libre.
     * @param idPelicula identificador de la película
     * @param idSala número de sala
     * @param inicio fecha y hora de inicio
     * @param precio precio por asiento
     * @return datos resultantes de la operación
     */
    Funcion agregarFuncion(long idPelicula, int idSala, LocalDateTime inicio, BigDecimal precio);

    /**
     * Elimina una función que carece de historial de compras.
     * @param id identificador del registro
     */
    void eliminar(long id);
}
