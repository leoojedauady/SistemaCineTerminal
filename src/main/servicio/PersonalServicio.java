package servicio;

import modelo.*;
import java.util.List;
import java.util.Comparator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import persistencia.RepositorioCatalogo;
import persistencia.RepositorioTrabajadores;
import seguridad.Clave;

import java.util.Arrays;

/** Sesión de trabajador y operaciones autorizadas de taquilla. */
public final class PersonalServicio {
    private static final String CREDENCIAL_INVALIDA = "Usuario o contraseña incorrectos";
    private final RepositorioTrabajadores trabajadores;
    private final RepositorioCatalogo catalogo;
    private final VentaServicio ventas;
    private final Trabajador credencialFicticia;
    private String usuarioActivo;

    /**
     * Crea un servicio para una sesión de consola.
     * @param trabajadores fuente de cuentas
     * @param catalogo almacenamiento de películas
     * @param ventas fuente de datos del boleto
     */
    public PersonalServicio(RepositorioTrabajadores trabajadores, RepositorioCatalogo catalogo, VentaServicio ventas) {
        this.trabajadores = trabajadores;
        this.catalogo = catalogo;
        this.ventas = ventas;
        credencialFicticia = Clave.crear("", new char[]{'x'});
    }

    /**
     * Valida las credenciales y abre la sesión. Limpia el arreglo de contraseña recibido.
     * @param usuario nombre de acceso
     * @param contrasena contraseña temporal
     */
    public void entrar(String usuario, char[] contrasena) {
        usuarioActivo = null;
        try {
            if (usuario.isBlank() || contrasena.length == 0) {
                throw new IllegalArgumentException(CREDENCIAL_INVALIDA);
            }
            Trabajador trabajador = trabajadores.buscarTrabajador(usuario).orElse(credencialFicticia);
            if (!Clave.verificar(contrasena, trabajador) || trabajador == credencialFicticia) {
                throw new IllegalArgumentException(CREDENCIAL_INVALIDA);
            }
            usuarioActivo = trabajador.usuario();
        } finally {
            Arrays.fill(contrasena, '\0');
        }
    }

    /** Cierra la sesión actual. */
    public void salir() {
        usuarioActivo = null;
    }

    /**
     * Consulta una compra histórica con autorización.
     * @param folio folio numérico
     * @return datos de la compra y de la función
     */
    public Boleto consultar(long folio) {
        exigirSesion();
        return ventas.leerBoleto(folio);
    }

    /**
     * Valida y registra una película activa con autorización.
     * @param titulo título
     * @param duracion minutos de 1 a 600
     * @param clasificacion clasificación de audiencia
     * @return película creada
     */
    public Pelicula registrarPelicula(String titulo, int duracion, String clasificacion) {
        exigirSesion();
        if (duracion < 1 || duracion > 600) {
            throw new IllegalArgumentException("La duración debe ser de 1 a 600 minutos.");
        }
        if (!textoValido(titulo) || !textoValido(clasificacion)) {
            throw new IllegalArgumentException("Escribe título y clasificación, de 1 a 100 caracteres por campo.");
        }
        return catalogo.agregarPelicula(titulo.strip(), duracion, clasificacion.strip());
    }

    /**
     * Lista funciones cuyo inicio todavía no pasó.
     * @return resultado de la operación
     */
    public List<Funcion> funcionesEnVenta() {
        exigirSesion();
        return catalogo.funciones().stream().filter(f -> !f.inicio().isBefore(ventas.ahora()))
                .sorted(Comparator.comparing(Funcion::inicio)).toList();
    }

    /**
     * Consulta la ocupación de una función de cualquier fecha.
     * @param id identificador del registro
     * @return resultado de la operación
     */
    public Disponibilidad disponibilidad(long id) {
        exigirSesion();
        return ventas.mapaGeneral(id);
    }

    /**
     * Prepara una selección de taquilla.
     * @param id identificador del registro
     * @param texto asientos separados por comas
     * @return resultado de la operación
     */
    public Seleccion seleccionar(long id, String texto) {
        exigirSesion();
        return ventas.seleccionar(ventas.mapaGeneral(id), texto);
    }

    /**
     * Vende boletos en taquilla.
     * @param id identificador del registro
     * @param texto asientos separados por comas
     * @return resultado de la operación
     */
    public Boleto confirmar(long id, String texto) {
        exigirSesion();
        return ventas.confirmar(ventas.mapaGeneral(id).funcion(), texto);
    }

    /**
     * Cancela una compra completa.
     * @param folio folio de la compra
     * @return resultado de la operación
     */
    public Compra cancelar(long folio) {
        exigirSesion();
        return ventas.cancelar(folio);
    }

    /**
     * Da de baja una película.
     * @param id identificador del registro
     * @return resultado de la operación
     */
    public Pelicula baja(long id) {
        exigirSesion();
        return catalogo.baja(id);
    }

    /**
     * Lista las películas disponibles para programar.
     * @return resultado de la operación
     */
    public List<Pelicula> peliculasActivas() {
        exigirSesion();
        return catalogo.peliculas().stream().filter(Pelicula::activa).toList();
    }

    /**
     * Lista las salas disponibles.
     * @return resultado de la operación
     */
    public List<Sala> salas() {
        exigirSesion();
        return catalogo.salas();
    }

    /**
     * Programa una función.
     * @param id identificador del registro
     * @param sala número de sala
     * @param inicio fecha y hora de inicio
     * @param precio precio por asiento con dos decimales
     * @return resultado de la operación
     */
    public Funcion registrarFuncion(long id, int sala, LocalDateTime inicio, BigDecimal precio) {
        exigirSesion();
        if (precio.signum() <= 0 || precio.scale() != 2 || precio.precision() > 12) {
            throw new IllegalArgumentException("Indica un precio positivo de hasta 10 enteros y dos decimales.");
        }
        return catalogo.agregarFuncion(id, sala, inicio, precio);
    }

    /**
     * Consulta las funciones del día indicado.
     * @param fecha fecha consultada
     * @return resultado de la operación
     */
    public List<Disponibilidad> funciones(LocalDate fecha) {
        exigirSesion();
        return catalogo.vistas().stream().filter(v -> v.funcion().inicio().toLocalDate().equals(fecha))
                .sorted(Comparator.comparingInt((Disponibilidad v) -> v.funcion().sala().numero())
                        .thenComparing(v -> v.funcion().inicio())).toList();
    }

    /**
     * Elimina una función que no ha tenido compras.
     * @param id identificador del registro
     */
    public void eliminar(long id) {
        exigirSesion();
        catalogo.eliminar(id);
    }

    /**
     * Confirma la selección que se mostró en el resumen de taquilla.
     * @param seleccion resumen mostrado
     * @return boleto registrado
     */
    public Boleto confirmar(Seleccion seleccion) {
        exigirSesion();
        return ventas.confirmar(seleccion.disponibilidad().funcion(), String.join(",", seleccion.asientos()));
    }

    private void exigirSesion() {
        if (usuarioActivo == null) {
            throw new IllegalStateException("Inicia sesión como trabajador para continuar.");
        }
    }

    private static boolean textoValido(String texto) {
        return !texto.isBlank() && texto.strip().length() <= 100
                && texto.codePoints().noneMatch(Character::isISOControl);
    }
}
