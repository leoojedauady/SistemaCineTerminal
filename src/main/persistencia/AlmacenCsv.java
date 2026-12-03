package persistencia;

import modelo.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

/** Coordina lecturas y escrituras de un CSV compartido entre procesos. */
public final class AlmacenCsv implements RepositorioCatalogo, RepositorioCompras,
        RepositorioTrabajadores, AutoCloseable {
    private static final Map<Path, ReentrantLock> TURNOS = new HashMap<>();
    private final Path ruta;
    private final Path auxiliar;
    private final ReentrantLock turno;
    private volatile boolean cerrado;
    private final ArchivoCsv.ControlEscritura control;

    /**
     * Resuelve la ubicación física del CSV y verifica su instantánea inicial.
     * @param ruta archivo CSV existente o directorio con cine.csv
     * @throws IOException si la instantánea no se puede abrir o validar
     */
    public AlmacenCsv(Path ruta) throws IOException {
        this(ruta, etapa -> {});
    }

    AlmacenCsv(Path ruta, ArchivoCsv.ControlEscritura control) throws IOException {
        this(ruta, false, control);
        try {
            leer(datos -> null);
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    private AlmacenCsv(Path ruta, boolean nuevo, ArchivoCsv.ControlEscritura control) throws IOException {
        this.control = control;
        if (Files.isDirectory(ruta)) ruta = ruta.resolve("cine.csv");
        ruta = ruta.toAbsolutePath().normalize();
        this.ruta = nuevo && !Files.exists(ruta)
                ? ruta.getParent().toRealPath().resolve(ruta.getFileName()) : ruta.toRealPath();
        auxiliar = this.ruta.resolveSibling(this.ruta.getFileName() + ".lock");
        synchronized (TURNOS) {
            turno = TURNOS.computeIfAbsent(auxiliar, clave -> new ReentrantLock(true));
        }
    }

    /**
     * Carga salas y una cuenta en un CSV nuevo sin reemplazar datos existentes.
     * @param ruta archivo CSV o directorio con cine.csv
     * @param trabajador credencial de la cuenta inicial
     * @param inicio hora de una función opcional para demostración
     * @throws IOException si no se puede inicializar el archivo
     */
    public static void inicializar(Path ruta, Trabajador trabajador, LocalDateTime inicio) throws IOException {
        iniciar(ruta, List.of(trabajador), List.of(new Sala(1, 4, 8)), inicio, false);
    }

    /**
     * Carga varias cuentas y distribuciones de salas en un CSV nuevo.
     * @param ruta archivo CSV de destino
     * @param trabajadores credenciales con hash y sal
     * @param salas salas configuradas
     * @throws IOException si falla la carga o existe un CSV en el destino
     */
    public static void inicializar(Path ruta, List<Trabajador> trabajadores, List<Sala> salas) throws IOException {
        iniciar(ruta, trabajadores, salas, null, false);
    }

    /**
     * Prepara los datos de ejemplo si ninguna terminal ha creado el CSV.
     * @param ruta archivo CSV de destino
     * @param trabajador credencial de la cuenta de ejemplo
     * @param inicio hora de la función de ejemplo
     * @throws IOException si falla la carga
     */
    public static void iniciarSiFalta(Path ruta, Trabajador trabajador, LocalDateTime inicio) throws IOException {
        iniciar(ruta, List.of(trabajador), List.of(new Sala(1, 4, 8)), inicio, true);
    }

    private static void iniciar(Path ruta, List<Trabajador> trabajadores, List<Sala> salas,
                                LocalDateTime inicio, boolean permitirExistente) throws IOException {
        try (AlmacenCsv almacen = new AlmacenCsv(ruta, true, etapa -> {})) {
            almacen.bajoBloqueo(false, () -> {
                if (Files.exists(almacen.ruta)) {
                    if (permitirExistente) return null;
                    throw new IOException("Ya existe el CSV. Usa otra ruta para inicializar.");
                }
                Instantanea datos = new Instantanea();
                for (Sala sala : salas) {
                    if (datos.salas.putIfAbsent(sala.numero(), sala) != null) {
                        throw new IllegalArgumentException("Hay números de sala repetidos. Revisa la configuración.");
                    }
                }
                for (Trabajador trabajador : trabajadores) {
                    if (datos.trabajadores.putIfAbsent(trabajador.usuario(), trabajador) != null) {
                        throw new IllegalArgumentException("Hay usuarios repetidos. Elige nombres distintos.");
                    }
                }
                if (inicio != null) {
                    Pelicula p = new Pelicula(1, "Viaje al cenote", 105, "A", true);
                    datos.peliculas.put(1L, p);
                    datos.funciones.put(1L, new Funcion(1, p, salas.getFirst(), inicio, inicio.plusMinutes(105),
                            new BigDecimal("70.00")));
                }
                ArchivoCsv.guardar(almacen.ruta, datos.serializar());
                return null;
            });
        }
    }

    /**
     * Carga datos de demostración en un directorio vacío.
     * @param carpeta directorio de prueba
     * @param inicio inicio de la función de ejemplo
     * @param trabajador credencial inicial
     * @throws IOException si falla la carga
     */
    public static void prepararDemo(Path carpeta, LocalDateTime inicio, Trabajador trabajador) throws IOException {
        inicializar(carpeta, trabajador, inicio);
    }

    /** Cierra esta instancia. Los bloqueos se liberan al terminar cada operación. */
    @Override
    public void close() {
        cerrado = true;
    }

    private <T> T leer(Function<Instantanea,T> operacion) {
        return ejecutar(true, operacion);
    }

    private <T> T escribir(Function<Instantanea,T> operacion) {
        return ejecutar(false, operacion);
    }

    private <T> T ejecutar(boolean compartido, Function<Instantanea,T> operacion) {
        try {
            return bajoBloqueo(compartido, () -> {
                Instantanea datos = Instantanea.leer(ruta);
                T resultado = operacion.apply(datos);
                if (!compartido) ArchivoCsv.guardar(ruta, datos.serializar(), control);
                return resultado;
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e.getMessage(), e);
        }
    }

    private <T> T bajoBloqueo(boolean compartido, Tarea<T> tarea) throws IOException {
        if (cerrado) throw new IllegalStateException("El almacén está cerrado. Reinicia el programa.");
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        try {
            // La JVM no admite bloqueos solapados, aunque ambos sean compartidos.
            if (!turno.tryLock(10, TimeUnit.SECONDS)) throw vencido();
            try (FileChannel canal = FileChannel.open(auxiliar, StandardOpenOption.CREATE,
                    StandardOpenOption.READ, StandardOpenOption.WRITE)) {
                while (System.nanoTime() < limite) {
                    try (FileLock bloqueo = canal.tryLock(0, 1, compartido)) {
                        if (bloqueo != null) {
                            if (compartido && !bloqueo.isShared()) {
                                throw new IOException("El directorio no admite lectura compartida. Revisa el montaje.");
                            }
                            if (!compartido) retirarTemporales();
                            return tarea.ejecutar();
                        }
                    }
                    long restante = limite - System.nanoTime();
                    if (restante > 0) TimeUnit.NANOSECONDS.sleep(Math.min(restante, 20_000_000));
                }
                throw vencido();
            } finally {
                turno.unlock();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpió la espera de los datos. Reintenta.", e);
        }
    }

    private void retirarTemporales() throws IOException {
        String prefijo = "." + ruta.getFileName() + "-";
        try (var archivos = Files.newDirectoryStream(ruta.getParent(), p ->
                p.getFileName().toString().startsWith(prefijo) && p.getFileName().toString().endsWith(".tmp"))) {
            for (Path archivo : archivos) Files.deleteIfExists(archivo);
        }
    }

    private static IOException vencido() {
        return new IOException("Se agotó el tiempo de espera del CSV. Reintenta.");
    }

    private static long siguiente(Set<Long> usados) {
        return Math.incrementExact(usados.stream().mapToLong(Long::longValue).max().orElse(0));
    }

    private static Funcion funcion(Instantanea datos, long id) {
        Funcion f = datos.funciones.get(id);
        if (f == null) throw new IllegalArgumentException("La función no existe. Elige otra.");
        return f;
    }
    
    @FunctionalInterface
    private interface Tarea<T> {
        T ejecutar() throws IOException;
    }

    /** {@inheritDoc} */
    @Override
    public List<Funcion> funciones() {
        return leer(d -> List.copyOf(d.funciones.values()));
    }

    /** {@inheritDoc} */
    @Override
    public List<Pelicula> peliculas() {
        return leer(d -> List.copyOf(d.peliculas.values()));
    }

    /** {@inheritDoc} */
    @Override
    public List<Sala> salas() {
        return leer(d -> List.copyOf(d.salas.values()));
    }

    /** {@inheritDoc} */
    @Override
    public List<Disponibilidad> vistas() {
        return leer(d -> d.funciones.values().stream().map(f -> new Disponibilidad(f, d.ocupados(f.id()))).toList());
    }

    /** {@inheritDoc} */
    @Override
    public Set<String> ocupados(long funcionId) {
        return leer(d -> Set.copyOf(d.ocupados(funcionId)));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Compra> buscar(long folio) {
        return leer(d -> Optional.ofNullable(d.compras.get(folio)));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Boleto> boleto(long folio) {
        return leer(d -> Optional.ofNullable(d.compras.get(folio)).map(c -> new Boleto(d.funciones.get(c.funcionId()), c)));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Trabajador> buscarTrabajador(String usuario) {
        return leer(d -> Optional.ofNullable(d.trabajadores.get(usuario)));
    }

    /** {@inheritDoc} */
    @Override
    public Pelicula agregarPelicula(String titulo, int duracion, String clasificacion) {
        return escribir(d -> {
            Pelicula p = new Pelicula(siguiente(d.peliculas.keySet()), titulo, duracion, clasificacion, true);
            d.peliculas.put(p.id(), p);
            return p;
        });
    }

    /** {@inheritDoc} */
    @Override
    public Pelicula baja(long id) {
        return escribir(d -> {
            Pelicula p = d.peliculas.get(id);
            if (p == null || !p.activa()) throw new IllegalArgumentException("Película inexistente o inactiva. Elige otra.");
            Pelicula baja = new Pelicula(id, p.titulo(), p.duracion(), p.clasificacion(), false);
            d.peliculas.put(id, baja);
            return baja;
        });
    }

    /** {@inheritDoc} */
    @Override
    public Funcion agregarFuncion(long idPelicula, int idSala, LocalDateTime inicio, BigDecimal precio) {
        return escribir(d -> {
            Pelicula p = d.peliculas.get(idPelicula);
            if (p == null || !p.activa()) throw new IllegalArgumentException("La película no está activa. Elige otra.");
            Sala sala = d.salas.get(idSala);
            if (sala == null) throw new IllegalArgumentException("La sala no existe. Elige otra.");
            LocalDateTime fin = inicio.plusMinutes(p.duracion());
            d.empalme(sala, inicio, fin).ifPresent(f -> {
                throw new IllegalArgumentException("Empalme con la función " + f.id() + ". Elige otro horario.");
            });
            Funcion f = new Funcion(siguiente(d.funciones.keySet()), p, sala, inicio, fin, precio);
            d.funciones.put(f.id(), f);
            return f;
        });
    }

    /** {@inheritDoc} */
    @Override
    public void eliminar(long id) {
        escribir(d -> {
            funcion(d, id);
            if (d.compras.values().stream().anyMatch(c -> c.funcionId() == id)) {
                throw new IllegalArgumentException("La función tiene historial de compras. Conserva su registro.");
            }
            d.funciones.remove(id);
            return null;
        });
    }

    /** {@inheritDoc} */
    @Override
    public long registrar(Funcion funcion, List<String> asientos, Clock reloj) {
        return escribir(d -> {
            Funcion actual = funcion(d, funcion.id());
            if (!actual.inicio().equals(funcion.inicio()) || actual.pelicula().id() != funcion.pelicula().id()
                    || !actual.sala().equals(funcion.sala()) || !actual.precio().equals(funcion.precio())) {
                throw new IllegalArgumentException("La función cambió. Consulta nuevamente el horario.");
            }
            LocalDateTime fecha = LocalDateTime.now(reloj);
            if (actual.inicio().isBefore(fecha)) {
                throw new IllegalStateException("La función ya comenzó. Elige otra función.");
            }
            if (asientos.isEmpty() || new HashSet<>(asientos).size() != asientos.size()) {
                throw new IllegalArgumentException("Selección vacía o repetida. Elige asientos distintos.");
            }
            Set<String> ocupados = d.ocupados(actual.id());
            for (String asiento : asientos) {
                if (!actual.sala().contiene(asiento)) {
                    throw new IllegalArgumentException("El asiento no existe. Revisa el mapa.");
                }
                if (ocupados.contains(asiento)) {
                    throw new IllegalArgumentException("El asiento " + asiento + " ya está vendido. Elige otros lugares.");
                }
            }
            long folio = siguiente(d.compras.keySet());
            d.compras.put(folio, new Compra(folio, actual.id(), fecha, asientos, actual.precio(), true));
            return folio;
        });
    }

    /** {@inheritDoc} */
    @Override
    public Compra cancelar(long folio) {
        return escribir(d -> {
            Compra c = d.compras.get(folio);
            if (c == null) throw new IllegalArgumentException("No existe una compra con el folio indicado");
            if (!c.vigente()) throw new IllegalArgumentException("La compra ya está cancelada. Verifica el folio.");
            Compra cancelada = new Compra(folio, c.funcionId(), c.fecha(), c.asientos(), c.precio(), false);
            d.compras.put(folio, cancelada);
            return cancelada;
        });
    }
}
