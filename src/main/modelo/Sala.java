package modelo;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Distribución de asientos existentes en una sala.
 * @param numero número de sala
 * @param filas última fila representada
 * @param columnas última columna representada
 * @param asientos lugares que se pueden vender
 */
public record Sala(int numero, int filas, int columnas, Set<String> asientos) {
    /**
     * Conserva una copia de los lugares configurados.
     * @param numero número de sala
     * @param filas última fila representada
     * @param columnas última columna representada
     * @param asientos lugares disponibles en la distribución
     */
    public Sala {
        asientos = Set.copyOf(asientos);
    }

    /**
     * Crea una sala rectangular.
     * @param numero número de sala
     * @param filas cantidad de filas
     * @param columnas cantidad de columnas
     */
    public Sala(int numero, int filas, int columnas) {
        this(numero, filas, columnas, rectangulo(filas, columnas));
    }

    /**
     * Comprueba que un identificador corresponde a un lugar de la sala.
     * @param asiento identificador en mayúsculas, por ejemplo B2
     * @return si el identificador existe
     */
    public boolean contiene(String asiento) {
        return asientos.contains(asiento);
    }

    private static Set<String> rectangulo(int filas, int columnas) {
        Set<String> lugares = new LinkedHashSet<>();
        for (char fila = 'A'; fila < 'A' + filas; fila++) {
            for (int columna = 1; columna <= columnas; columna++) lugares.add("" + fila + columna);
        }
        return lugares;
    }
}
