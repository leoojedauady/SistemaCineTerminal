package persistencia;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import seguridad.Clave;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AtomicidadTest {
    @TempDir Path carpeta;
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-03T14:00:00Z"), ZoneOffset.UTC);

    @Test
    void diezFallosDeCompraYDiezDeCancelacionConservanElCsv() throws IOException {
        Path ruta = carpeta.resolve("cine.csv");
        AlmacenCsv.inicializar(ruta, Clave.crear("taquilla", "ClaveTemporal".toCharArray()),
                LocalDateTime.now(RELOJ).plusHours(1));
        List<String> lugares = List.of("A1", "A2", "A3");
        try (AlmacenCsv normal = new AlmacenCsv(ruta)) {
            var funcion = normal.funciones().getFirst();
            for (int i = 0; i < 10; i++) {
                boolean antesDelMovimiento = i % 2 == 0;
                try (AlmacenCsv conFallo = new AlmacenCsv(ruta, etapa -> {
                    if (etapa == antesDelMovimiento) throw new IOException("Fallo de prueba antes de publicar");
                })) {
                    byte[] antes = Files.readAllBytes(ruta);
                    assertThrows(UncheckedIOException.class, () -> conFallo.registrar(funcion, lugares, RELOJ));
                    assertArrayEquals(antes, Files.readAllBytes(ruta));
                    try (AlmacenCsv reiniciado = new AlmacenCsv(ruta)) {
                        assertTrue(reiniciado.ocupados(funcion.id()).isEmpty());
                    }
                    long folio = normal.registrar(funcion, lugares, RELOJ);
                    assertEquals(Set.copyOf(lugares), normal.ocupados(funcion.id()));
                    antes = Files.readAllBytes(ruta);
                    assertThrows(UncheckedIOException.class, () -> conFallo.cancelar(folio));
                    assertArrayEquals(antes, Files.readAllBytes(ruta));
                    try (AlmacenCsv reiniciado = new AlmacenCsv(ruta)) {
                        assertEquals(Set.copyOf(lugares), reiniciado.ocupados(funcion.id()));
                    }
                    normal.cancelar(folio);
                    assertTrue(normal.ocupados(funcion.id()).isEmpty());
                }
            }
        }
    }

    @Test
    void esperaAcotadaConBloqueoExternoYArchivoIntacto() throws Exception {
        Path ruta = carpeta.resolve("cine.csv");
        AlmacenCsv.inicializar(ruta, Clave.crear("taquilla", "ClaveTemporal".toCharArray()), null);
        Path lista = carpeta.resolve("listo");
        Path ejecutable = Path.of(System.getProperty("java.home"), "bin", "java");
        Process proceso = new ProcessBuilder(ejecutable.toString(), "-cp",
                Path.of("target", "test-classes").toAbsolutePath().toString(),
                "persistencia.BloqueoExterno", ruta + ".lock", lista.toString()).start();
        try {
            long limite = System.nanoTime() + 5_000_000_000L;
            while (!Files.exists(lista) && proceso.isAlive() && System.nanoTime() < limite) Thread.sleep(20);
            assertTrue(Files.exists(lista), "El proceso auxiliar debe tomar el bloqueo.");
            byte[] antes = Files.readAllBytes(ruta);
            long inicio = System.nanoTime();
            IOException error = assertThrows(IOException.class, () -> new AlmacenCsv(ruta));
            double segundos = (System.nanoTime() - inicio) / 1e9;
            System.out.printf(java.util.Locale.ROOT, "Espera observada del bloqueo: %.4f s%n", segundos);
            assertTrue(error.getMessage().contains("agotó"));
            // La medición exterior incluye el retorno al llamador y la resolución de la ruta.
            assertTrue(segundos >= 9.5 && segundos < 10.5, "Espera exterior: " + segundos);
            assertArrayEquals(antes, Files.readAllBytes(ruta));
        } finally {
            proceso.destroyForcibly().waitFor();
        }
    }
}
