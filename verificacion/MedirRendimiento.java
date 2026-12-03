import modelo.*;
import persistencia.AlmacenCsv;
import seguridad.Clave;
import servicio.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** Medición local de las operaciones de servicio. Ejecutar con el JAR en el classpath. */
class MedirRendimiento {
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 3, 8, 0);
    private static final Clock RELOJ = Clock.fixed(AHORA.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private static final BigDecimal PRECIO = new BigDecimal("70.00");
    private static final List<String> DIEZ = List.of("A1","A2","A3","A4","A5","A6","A7","A8","A9","A10");
    private static final String CLAVE = "SoloCargaMedicion";

    private record Terminal(AlmacenCsv almacen, VentaServicio venta, PersonalServicio personal) {}

    public static void main(String[] args) throws Exception {
        Path archivo = Path.of(args[0]).toAbsolutePath();
        crearCarga(archivo);
        List<Terminal> terminales = new ArrayList<>();
        try (var ejecutor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                AlmacenCsv almacen = new AlmacenCsv(archivo);
                VentaServicio venta = new VentaServicio(almacen, almacen, RELOJ);
                PersonalServicio personal = new PersonalServicio(almacen, almacen, venta);
                personal.entrar("carga", CLAVE.toCharArray());
                terminales.add(new Terminal(almacen, venta, personal));
            }
            System.out.println("CSV inicial: 10 salas de 80, 20 películas, 40 funciones, 100 asientos vendidos.");
            medirConsultas(terminales, ejecutor);
            terminales.getFirst().personal.eliminar(40);
            medirEscrituras(terminales, ejecutor);
        } finally {
            for (Terminal terminal : terminales) terminal.almacen.close();
        }
    }

    private static void medirConsultas(List<Terminal> terminales, ExecutorService ejecutor) throws Exception {
        List<List<Future<Long>>> mediciones = List.of(new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>());
        for (int i = 0; i < 50; i++) {
            Terminal t = terminales.get(i % 4);
            mediciones.get(0).add(ejecutor.submit(() -> tiempo(t.venta::cartelera)));
            mediciones.get(1).add(ejecutor.submit(() -> tiempo(() -> t.venta.mapa(1))));
            mediciones.get(2).add(ejecutor.submit(() -> tiempo(() -> t.personal.consultar(1))));
            mediciones.get(3).add(ejecutor.submit(() -> tiempo(() -> t.personal.funciones(AHORA.toLocalDate()))));
        }
        String[] nombres = {"Cartelera", "Mapa", "Folio", "Funciones por fecha"};
        for (int i = 0; i < nombres.length; i++) {
            List<Long> tiempos = new ArrayList<>();
            for (Future<Long> valor : mediciones.get(i)) tiempos.add(valor.get());
            informar(nombres[i], tiempos, 2_000);
        }
    }

    private static void medirEscrituras(List<Terminal> terminales, ExecutorService ejecutor) throws Exception {
        List<Long> compras = new ArrayList<>(), cancelaciones = new ArrayList<>(), funciones = new ArrayList<>();
        long siguiente = System.nanoTime();
        for (int i = 0; i < 50; i++) {
            Terminal t = terminales.get(i % 4);
            esperar(siguiente);
            long inicio = System.nanoTime();
            var boleto = ejecutor.submit(() -> t.personal.confirmar(1, String.join(",", DIEZ))).get();
            compras.add(System.nanoTime() - inicio);
            siguiente += 200_000_000L;

            esperar(siguiente);
            inicio = System.nanoTime();
            ejecutor.submit(() -> t.personal.cancelar(boleto.compra().folio())).get();
            cancelaciones.add(System.nanoTime() - inicio);
            siguiente += 200_000_000L;

            esperar(siguiente);
            inicio = System.nanoTime();
            var funcion = ejecutor.submit(() ->
                    t.personal.registrarFuncion(1, 10, AHORA.plusDays(4), PRECIO)).get();
            funciones.add(System.nanoTime() - inicio);
            siguiente += 200_000_000L;

            // Mantiene 39 a 40 funciones; se incluye este envío en la carga de cinco por segundo.
            esperar(siguiente);
            ejecutor.submit(() -> t.personal.eliminar(funcion.id())).get();
            siguiente += 200_000_000L;
        }
        informar("Compra de diez asientos", compras, 3_000);
        informar("Cancelación", cancelaciones, 3_000);
        informar("Alta de función", funciones, 3_000);
        System.out.printf(Locale.ROOT, "Ventana de 200 envíos (incluye 50 bajas): %.3f s%n",
                (System.nanoTime() - siguiente + 40_000_000_000L) / 1e9);
    }

    private static void esperar(long objetivo) throws InterruptedException {
        long pendiente = objetivo - System.nanoTime();
        if (pendiente > 0) TimeUnit.NANOSECONDS.sleep(pendiente);
    }

    private static long tiempo(Runnable operacion) {
        long inicio = System.nanoTime();
        operacion.run();
        return System.nanoTime() - inicio;
    }

    private static void informar(String nombre, List<Long> tiempos, long limite) {
        tiempos.sort(Long::compareTo);
        int indice = (int) Math.ceil(.95 * tiempos.size()) - 1;
        long cumple = tiempos.stream().filter(t -> t <= limite * 1_000_000).count();
        System.out.printf(Locale.ROOT, "%s: %d/%d, p95 %.3f ms, máximo %.3f ms%n",
                nombre, cumple, tiempos.size(), tiempos.get(indice) / 1e6, tiempos.getLast() / 1e6);
        if (cumple < Math.ceil(.95 * tiempos.size())) throw new AssertionError(nombre);
    }

    private static void crearCarga(Path archivo) throws Exception {
        List<String> filas = new ArrayList<>();
        var cuenta = Clave.crear("carga", CLAVE.toCharArray());
        filas.add("trabajador,carga," + cuenta.hash() + "," + cuenta.sal());
        for (int i = 1; i <= 20; i++) filas.add("pelicula," + i + ",Película " + i + ",90,A,activa");
        for (int sala = 1; sala <= 10; sala++) {
            filas.add("sala," + sala);
            for (char f = 'A'; f <= 'D'; f++) {
                for (int c = 1; c <= 20; c++) filas.add("asiento," + sala + "," + f + "," + c);
            }
        }
        for (int id = 1; id <= 40; id++) {
            LocalDateTime inicio = AHORA.plusHours(1 + 2 * ((id - 1) / 10));
            filas.add("funcion," + id + "," + ((id - 1) % 20 + 1) + "," + ((id - 1) % 10 + 1)
                    + "," + inicio + "," + inicio.plusMinutes(90) + ",70.00");
        }
        for (int i = 0; i < 100; i++) {
            int folio = i + 1;
            filas.add("compra," + folio + "," + (2 + i / 50) + "," + AHORA + ",vigente,70.00");
            char fila = (char) ('A' + i % 50 / 20);
            filas.add("asiento_vendido," + folio + "," + fila + "," + (i % 50 % 20 + 1) + ",70.00");
        }
        Files.write(archivo, filas, StandardOpenOption.CREATE_NEW);
    }
}
