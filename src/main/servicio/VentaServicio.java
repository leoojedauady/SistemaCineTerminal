package servicio;

import modelo.Boleto;
import modelo.Compra;
import modelo.Disponibilidad;
import modelo.Funcion;
import modelo.Seleccion;
import persistencia.RepositorioCatalogo;
import persistencia.RepositorioCompras;
import validacion.SeleccionAsientos;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Cartelera y compra de boletos para clientes anónimos. */
public final class VentaServicio {
    private final RepositorioCatalogo catalogo;
    private final RepositorioCompras compras;
    private final Clock reloj;

    /**
     * Configura los puertos y el reloj local.
     * @param catalogo programación de funciones
     * @param compras almacenamiento de ventas
     * @param reloj fuente de fecha y hora
     */
    public VentaServicio(RepositorioCatalogo catalogo, RepositorioCompras compras, Clock reloj) {
        this.catalogo = catalogo;
        this.compras = compras;
        this.reloj = reloj;
    }

    /**
     * Obtiene la cartelera de hoy por orden de inicio.
     * @return funciones del día con su disponibilidad actual
     */
    public List<Disponibilidad> cartelera() {
        LocalDate hoy = LocalDate.now(reloj);
        return catalogo.vistas().stream()
+               .filter(v -> v.funcion().inicio().toLocalDate().equals(hoy))
+               .sorted(Comparator.comparing(v -> v.funcion().inicio()))
                .toList();
    }

    /**
     * Consulta nuevamente la ocupación de una función de hoy.
     * @param funcionId identificador de la función
     * @return proyección y lugares ocupados
     */
    public Disponibilidad mapa(long funcionId) {
        return disponibilidad(funcionDeHoy(funcionId));
        Disponibilidad vista = mapaGeneral(funcionId);
        exigirHoy(vista.funcion());
        return vista;
        
    }

    /**
     * Valida la selección actual y prepara el resumen.
     * @param funcionId identificador de la función del día
     * @param texto selección separada por comas
     * @return selección e importe calculable
     */
    public Seleccion seleccionar(long funcionId, String texto) {

       return seleccionar(mapa(funcionId), texto);
    }

    Seleccion seleccionar(Disponibilidad disponibilidad, String texto) {
        List<String> asientos = SeleccionAsientos.interpretar(texto, disponibilidad.funcion().sala());
        Set<String> ocupados = disponibilidad.ocupados();
        for (String asiento : asientos) {
            if (ocupados.contains(asiento)) {
                throw new IllegalArgumentException("El asiento " + asiento + " está ocupado. Elige otro lugar.");
            }
        }
        return new Seleccion(disponibilidad, asientos);
    }

    /**
     * Reconstruye los datos del boleto a partir de los registros.
     * Visible dentro del paquete para la consulta autenticada.
     * @param folio folio registrado
     * @return compra y función originales
     */
    Boleto leerBoleto(long folio) {
        return compras.boleto(folio).orElseThrow(() ->
                new IllegalArgumentException("No existe una compra con el folio indicado"));
    }

    /**
     * Obtiene el boleto como resultado de la compra del cliente.
     * El comprobante se vincula a una acción de confirmación, sin ofrecer búsqueda pública.
     * @param funcionId identificador de la función
     * @param texto selección confirmada
     * @return boleto reconstruido desde el almacenamiento
     */
    public Boleto confirmar(long funcionId, String texto) {
        Funcion funcion = mapa(funcionId).funcion();
        return confirmar(funcion, texto);
    }

    /**
     * Confirma la función y los lugares que se mostraron al cliente.
     * @param seleccion resumen mostrado
     * @return boleto de la compra registrada
     */
    public Boleto confirmar(Seleccion seleccion) {
        Funcion funcion = seleccion.disponibilidad().funcion();
        exigirHoy(funcion);
        return confirmar(funcion, String.join(",", seleccion.asientos()));
    }

    Boleto confirmar(Funcion funcion, String texto) {
        List<String> asientos = SeleccionAsientos.interpretar(texto, funcion.sala());
        long folio = compras.registrar(funcion, asientos, reloj);
        try {
            return leerBoleto(folio);
        } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException e) {
            throw new IllegalStateException("Compra registrada con folio " + folio
                    + ". El boleto no se pudo leer. Consulta el folio en taquilla.", e);
        }
    }

    private void exigirHoy(Funcion funcion) {
        if (!funcion.inicio().toLocalDate().equals(LocalDate.now(reloj))) {
            throw new IllegalArgumentException("La función no pertenece a la cartelera de hoy. Elige otra.");
        }
    }

    Disponibilidad mapaGeneral(long id) {
        return catalogo.vistas().stream().filter(v -> v.funcion().id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("La función no existe. Elige otra."));
    }

    java.time.LocalDateTime ahora() {
        return java.time.LocalDateTime.now(reloj);
    }

    Compra cancelar(long folio) {
        return compras.cancelar(folio);
    }
}
