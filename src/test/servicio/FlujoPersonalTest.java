package servicio;

import modelo.Disponibilidad;
import modelo.Seleccion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AlmacenCsv;
import seguridad.Clave;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.*;

class FlujoPersonalTest {
    @TempDir Path carpeta;
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-03T14:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime HOY = LocalDateTime.now(RELOJ);
    private static final BigDecimal PRECIO = new BigDecimal("45.50");

    @Test
    void programaVendeCancelaYConservaElHistorial() throws Exception {
        AlmacenCsv.prepararDemo(carpeta, HOY.plusHours(1), Clave.crear("taquilla", "ClaveTemporal".toCharArray()));
        try (AlmacenCsv datos = new AlmacenCsv(carpeta)) {
            VentaServicio ventas = new VentaServicio(datos, datos, RELOJ);
            PersonalServicio personal = new PersonalServicio(datos, datos, ventas);
            LocalDateTime inicio = HOY.plusDays(1);
            List<Executable> restringidas = List.of(
                    () -> personal.confirmar(1, "A1"), () -> personal.consultar(1), () -> personal.cancelar(1),
                    () -> personal.registrarPelicula("Otra", 100, "A"), () -> personal.baja(1),
                    () -> personal.registrarFuncion(1, 1, inicio, PRECIO), () -> personal.funciones(inicio.toLocalDate()),
                    () -> personal.eliminar(1), () -> personal.disponibilidad(1));
            for (Executable operacion : restringidas) assertThrows(IllegalStateException.class, operacion);

            personal.entrar("taquilla", "ClaveTemporal".toCharArray());
            assertEquals(1, personal.peliculasActivas().size());
            assertEquals(1, personal.salas().size());
            var funcion = personal.registrarFuncion(1, 1, inicio, PRECIO);
            assertEquals(inicio.plusMinutes(105), funcion.fin());
            assertThrows(IllegalArgumentException.class, () -> personal.registrarFuncion(1, 1, inicio.plusMinutes(1), PRECIO));
            var consecutiva = personal.registrarFuncion(1, 1, funcion.fin(), PRECIO);
            assertEquals(2, personal.funciones(inicio.toLocalDate()).size());
            assertEquals(3, personal.funcionesEnVenta().size());
            assertThrows(IllegalArgumentException.class, () -> ventas.mapa(funcion.id()));
            Seleccion seleccion = personal.seleccionar(funcion.id(), "A1");
            long folio = personal.confirmar(seleccion).compra().folio();
            assertEquals(31, personal.disponibilidad(funcion.id()).libres());
            assertFalse(personal.cancelar(folio).vigente());
            assertEquals(32, personal.disponibilidad(funcion.id()).libres());
            assertThrows(IllegalArgumentException.class, () -> personal.eliminar(funcion.id()));
            personal.eliminar(consecutiva.id());
            assertFalse(personal.baja(1).activa());
            assertThrows(IllegalArgumentException.class, () -> personal.registrarFuncion(1, 1, consecutiva.inicio(), PRECIO));
            assertFalse(personal.consultar(folio).funcion().pelicula().activa());
            assertEquals("A2", ventas.confirmar(ventas.seleccionar(1, "A2")).compra().asientos().getFirst());
            assertEquals("A2", personal.confirmar(funcion.id(), "A2").compra().asientos().getFirst());
            personal.salir();
            for (Executable operacion : restringidas) assertThrows(IllegalStateException.class, operacion);
        }
    }
}
