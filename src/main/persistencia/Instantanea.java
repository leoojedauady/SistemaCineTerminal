package persistencia;

import modelo.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

/** Estado completo leído durante una sola operación de persistencia. */
final class Instantanea {
    final Map<Long, Pelicula> peliculas = new LinkedHashMap<>();
    final Map<Integer, Sala> salas = new LinkedHashMap<>();
    final Map<Long, Funcion> funciones = new LinkedHashMap<>();
    final Map<Long, Compra> compras = new LinkedHashMap<>();
    final Map<String, Trabajador> trabajadores = new LinkedHashMap<>();

    static Instantanea leer(Path ruta) throws IOException {
        Instantanea datos = new Instantanea();
        Map<String, List<List<String>>> tipos = new HashMap<>();
        Map<String, Integer> campos = Map.of("pelicula", 6, "sala", 2, "asiento", 4,
                "funcion", 7, "compra", 6, "asiento_vendido", 5, "trabajador", 4);
        try {
            for (List<String> fila : ArchivoCsv.leer(ruta)) {
                String tipo = fila.getFirst();
                exigir(fila.size() == campos.getOrDefault(tipo, 0));
                tipos.computeIfAbsent(tipo, clave -> new ArrayList<>()).add(fila);
            }
            datos.cargar(tipos);
            exigir(!datos.salas.isEmpty() && !datos.trabajadores.isEmpty());
            return datos;
        } catch (RuntimeException e) {
            throw new IOException("CSV inválido. Revisa la estructura y las referencias sin sobrescribirlo.", e);
        }
    }

    private void cargar(Map<String, List<List<String>>> tipos) {
        Map<Integer, Set<String>> lugares = new LinkedHashMap<>();
        for (var r : filas(tipos, "sala")) nuevo(lugares, entero(r, 1), new HashSet<>());
        for (var r : filas(tipos, "asiento")) {
            Set<String> sala = referencia(lugares, entero(r, 1));
            exigir(r.get(2).matches("[A-Z]") && entero(r, 3) <= 20);
            exigir(sala.add(r.get(2) + entero(r, 3)));
        }
        lugares.forEach((numero, asientos) -> {
            int filas = 0;
            int columnas = 0;
            for (String asiento : asientos) {
                filas = Math.max(filas, asiento.charAt(0) - 'A' + 1);
                columnas = Math.max(columnas, Integer.parseInt(asiento.substring(1)));
            }
            exigir(filas > 0);
            salas.put(numero, new Sala(numero, filas, columnas, asientos));
        });
        for (var r : filas(tipos, "pelicula")) {
            long id = numero(r, 1);
            int duracion = entero(r, 3);
            exigir(duracion <= 600 && texto(r.get(2)) && texto(r.get(4)));
            nuevo(peliculas, id, new Pelicula(id, r.get(2), duracion, r.get(4),
                    estado(r.get(5), "activa", "inactiva")));
        }
        for (var r : filas(tipos, "funcion")) {
            long id = numero(r, 1);
            Pelicula pelicula = referencia(peliculas, numero(r, 2));
            Sala sala = referencia(salas, entero(r, 3));
            LocalDateTime inicio = fecha(r, 4);
            LocalDateTime fin = fecha(r, 5);
            exigir(fin.equals(inicio.plusMinutes(pelicula.duracion())));
            exigir(empalme(sala, inicio, fin).isEmpty());
            nuevo(funciones, id, new Funcion(id, pelicula, sala, inicio, fin, importe(r, 6)));
        }
        Map<Long, List<List<String>>> detalles = new HashMap<>();
        for (var r : filas(tipos, "asiento_vendido")) {
            detalles.computeIfAbsent(numero(r, 1), clave -> new ArrayList<>()).add(r);
        }
        Map<Long, Set<String>> ocupacion = new HashMap<>();
        for (var r : filas(tipos, "compra")) {
            long folio = numero(r, 1);
            Funcion funcion = referencia(funciones, numero(r, 2));
            boolean vigente = estado(r.get(4), "vigente", "cancelada");
            var detalle = detalles.remove(folio);
            exigir(detalle != null && !detalle.isEmpty());
            Set<String> asientos = new LinkedHashSet<>();
            for (var d : detalle) {
                String asiento = d.get(2) + entero(d, 3);
                exigir(d.get(2).matches("[A-Z]") && funcion.sala().contiene(asiento) && asientos.add(asiento));
                exigir(importe(d, 4).equals(funcion.precio()));
                if (vigente) exigir(ocupacion.computeIfAbsent(funcion.id(), k -> new HashSet<>()).add(asiento));
            }
            LocalDateTime fecha = fecha(r, 3);
            exigir(!fecha.isAfter(funcion.inicio()));
            Compra compra = new Compra(folio, funcion.id(), fecha, List.copyOf(asientos), funcion.precio(), vigente);
            exigir(compra.total().equals(importe(r, 5)));
            nuevo(compras, folio, compra);
        }
        exigir(detalles.isEmpty());
        Set<String> sales = new HashSet<>();
        for (var r : filas(tipos, "trabajador")) {
            exigir(texto(r.get(1)));
            byte[] sal = Base64.getDecoder().decode(r.get(3));
            exigir(sal.length >= 16 && sales.add(Base64.getEncoder().encodeToString(sal)));
            exigir(Base64.getDecoder().decode(r.get(2)).length == 32);
            nuevo(trabajadores, r.get(1), new Trabajador(r.get(1), r.get(3), r.get(2)));
        }
    }

    List<String> serializar() {
        List<String> filas = new ArrayList<>();
        for (Pelicula p : peliculas.values()) {
            filas.add(ArchivoCsv.fila("pelicula", p.id(), p.titulo(), p.duracion(), p.clasificacion(),
                    p.activa() ? "activa" : "inactiva"));
        }
        for (Sala s : salas.values()) {
            filas.add(ArchivoCsv.fila("sala", s.numero()));
            for (char fila = 'A'; fila < 'A' + s.filas(); fila++) {
                for (int columna = 1; columna <= s.columnas(); columna++) {
                    if (s.contiene("" + fila + columna)) {
                        filas.add(ArchivoCsv.fila("asiento", s.numero(), fila, columna));
                    }
                }
            }
        }
        for (Funcion f : funciones.values()) {
            filas.add(ArchivoCsv.fila("funcion", f.id(), f.pelicula().id(), f.sala().numero(),
                    f.inicio(), f.fin(), f.precio().toPlainString()));
        }
        for (Compra c : compras.values()) {
            filas.add(ArchivoCsv.fila("compra", c.folio(), c.funcionId(), c.fecha(),
                    c.vigente() ? "vigente" : "cancelada", c.total().toPlainString()));
            for (String a : c.asientos()) {
                filas.add(ArchivoCsv.fila("asiento_vendido", c.folio(), a.charAt(0), a.substring(1),
                        c.precio().toPlainString()));
            }
        }
        for (Trabajador t : trabajadores.values()) {
            filas.add(ArchivoCsv.fila("trabajador", t.usuario(), t.hash(), t.sal()));
        }
        return filas;
    }

    Optional<Funcion> empalme(Sala sala, LocalDateTime inicio, LocalDateTime fin) {
        return funciones.values().stream().filter(f -> f.sala().equals(sala)
                && inicio.isBefore(f.fin()) && f.inicio().isBefore(fin)).findFirst();
    }

    Set<String> ocupados(long funcion) {
        Set<String> ocupados = new HashSet<>();
        for (Compra c : compras.values()) {
            if (c.funcionId() == funcion && c.vigente()) ocupados.addAll(c.asientos());
        }
        return ocupados;
    }

    private static boolean texto(String valor) {
        return !valor.isBlank() && valor.length() <= 100;
    }

    private static List<List<String>> filas(Map<String, List<List<String>>> tipos, String tipo) {
        return tipos.getOrDefault(tipo, List.of());
    }

    private static long numero(List<String> fila, int i) {
        long valor = Long.parseLong(fila.get(i));
        exigir(valor > 0);
        return valor;
    }

    private static int entero(List<String> fila, int i) {
        return Math.toIntExact(numero(fila, i));
    }

    private static LocalDateTime fecha(List<String> fila, int i) {
        return LocalDateTime.parse(fila.get(i));
    }

    private static BigDecimal importe(List<String> fila, int i) {
        String valor = fila.get(i);
        exigir(valor.matches("[0-9]+\\.[0-9]{2}"));
        BigDecimal importe = new BigDecimal(valor);
        exigir(importe.signum() > 0);
        return importe;
    }

    private static boolean estado(String valor, String activo, String inactivo) {
        exigir(valor.equals(activo) || valor.equals(inactivo));
        return valor.equals(activo);
    }

    private static <K, V> V referencia(Map<K, V> mapa, K clave) {
        V resultado = mapa.get(clave);
        exigir(resultado != null);
        return resultado;
    }

    private static <K, V> void nuevo(Map<K, V> mapa, K clave, V valor) {
        exigir(mapa.putIfAbsent(clave, valor) == null);
    }

    private static void exigir(boolean correcto) {
        if (!correcto) throw new IllegalArgumentException("Dato CSV inválido.");
    }
}
