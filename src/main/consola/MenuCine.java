package consola;

import modelo.Boleto;
import modelo.Compra;
import modelo.Disponibilidad;
import modelo.Funcion;
import modelo.Pelicula;
import modelo.Sala;
import modelo.Seleccion;
import servicio.PersonalServicio;
import servicio.VentaServicio;

import java.io.Console;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.*;
import java.util.List;
import java.util.Scanner;

/**
 * Menús en español. Las consultas y escrituras se realizan mediante los
 * servicios.
 */
public final class MenuCine {
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final Scanner entrada;
    private final PrintWriter salida;
    private final Console terminal;
    private final VentaServicio ventas;
    private final PersonalServicio personal;

    /**
     * Conecta la consola con los servicios.
     * 
     * @param entrada  lector para las entradas de menú
     * @param salida   salida de texto
     * @param terminal consola que permite ocultar la contraseña, si está disponible
     * @param ventas   servicio de clientes
     * @param personal servicio de trabajadores
     */
    public MenuCine(Scanner entrada, PrintWriter salida, Console terminal,
            VentaServicio ventas, PersonalServicio personal) {
        this.entrada = entrada;
        this.salida = salida;
        this.terminal = terminal;
        this.ventas = ventas;
        this.personal = personal;
    }

    /** Ejecuta el menú principal hasta que se elige salir o finaliza la entrada. */
    public void ejecutar() {
        while (true) {
            separar("CINE | EQUIPO 5");
            salida.println("1. Soy cliente");
            salida.println("2. Soy trabajador");
            salida.println("0. Salir");
            String opcion = leer("Opción: ");
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            intentar(() -> {
                switch (opcion) {
                    case "1" -> cliente();
                    case "2" -> trabajador();
                    default -> salida.println("Opción inválida. Elige 0, 1 o 2.");
                }
            });
        }
    }

    private void cliente() {
        while (true) {
            separar("MENÚ DE CLIENTE");
            salida.println("1. Ver cartelera y comprar");
            salida.println("0. Regresar");
            String opcion = leer("Opción: ");
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            if (opcion.equals("1")) {
                intentar(this::cartelera);
            } else {
                salida.println("Opción inválida. Elige 0 o 1.");
            }
        }
    }

    private void cartelera() {
        separar("CARTELERA DEL DÍA");
        List<Disponibilidad> cartelera = ventas.cartelera();
        if (cartelera.isEmpty()) {
            salida.println("No hay funciones programadas para hoy");
            return;
        }

        for (int indice = 0; indice < cartelera.size(); indice++) {
            Disponibilidad vista = cartelera.get(indice);
            Funcion funcion = vista.funcion();
            Pelicula pelicula = funcion.pelicula();
            linea((indice + 1) + ". " + pelicula.titulo());
            linea("   " + pelicula.duracion() + " min | Clas. " + pelicula.clasificacion());
            salida.printf("   Sala %d | %s | %d disponibles%n", funcion.sala().numero(),
                    HORA.format(funcion.inicio()), vista.libres());
        }
        while (true) {
            String opcion = leer("Función (0 para regresar): ");
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            int numero;
            try {
                numero = Integer.parseInt(opcion);
            } catch (NumberFormatException e) {
                salida.println("Escribe un número de la cartelera.");
                continue;
            }
            if (numero < 1 || numero > cartelera.size()) {
                salida.println("La función no existe. Elige un número de la cartelera.");
                continue;
            }
            flujoCompra(cartelera.get(numero - 1).funcion().id(), false);
            return;
        }
    }

    /**
     * Muestra el mapa, valida la selección y solicita permiso antes de registrar la
     * compra.
     */
    private void flujoCompra(long funcionId, boolean taquilla) {
        while (true) {
            mapa(taquilla ? personal.disponibilidad(funcionId) : ventas.mapa(funcionId), List.of());
            String asientos = leer("Asientos separados por comas (0 para regresar): ");
            if (asientos == null || asientos.equals("0")) {
                return;
            }

            Seleccion seleccion;
            try {
                seleccion = taquilla ? personal.seleccionar(funcionId, asientos)
                        : ventas.seleccionar(funcionId, asientos);
            } catch (IllegalArgumentException e) {
                salida.println(e.getMessage());
                continue;
            }
            mapa(seleccion.disponibilidad(), seleccion.asientos());
            Funcion funcion = seleccion.disponibilidad().funcion();
            separar("RESUMEN DE COMPRA");
            datosFuncion(funcion);
            linea("Asientos: " + String.join(", ", seleccion.asientos()));
            salida.println("Precio por asiento: " + pesos(funcion.precio()));
            salida.println("Importe total: " + pesos(seleccion.total()));
            if (!confirmacion("¿Confirmar compra?")) {
                salida.println("No se registró ninguna compra.");
                return;
            }
            try {
                imprimirBoleto(taquilla ? personal.confirmar(seleccion) : ventas.confirmar(seleccion), false);
                return;
            } catch (IllegalArgumentException e) {
                salida.println(e.getMessage());
            }
        }
    }

    /**
     * Abre el menú autenticado y cierra la sesión incluso si termina la entrada.
     */
    private void trabajador() {
        String usuario = leer("Usuario (0 para regresar): ");
        if (usuario == null || usuario.equals("0")) {
            return;
        }
        char[] contrasena;
        if (terminal == null) {
            salida.println("Contraseña: ");
            salida.flush();
            if (!entrada.hasNextLine()) {
                return;
            }
            contrasena = entrada.nextLine().toCharArray();
        } else {
            contrasena = terminal.readPassword("Contraseña: ");
        }
        if (contrasena == null) {
            return;
        }
        personal.entrar(usuario, contrasena);
        try {
            menuTrabajador();
        } finally {
            personal.salir();
        }
    }

    private void menuTrabajador() {
        while (true) {
            separar("MENÚ DE TRABAJADOR");
            salida.println("1. Vender boletos");
            salida.println("2. Consultar compra por folio");
            salida.println("3. Cancelar compra");
            salida.println("4. Registrar película");
            salida.println("5. Dar de baja película");
            salida.println("6. Registrar función");
            salida.println("7. Consultar funciones por fecha");
            salida.println("8. Eliminar función");
            salida.println("9. Consultar disponibilidad de asientos");
            salida.println("0. Cerrar sesión");
            String opcion = leer("Opción: ");
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            intentar(() -> {
                switch (opcion) {
                    case "1" -> vender();
                    case "2" -> consultar();
                    case "3" -> cancelar();
                    case "4" -> registrarPelicula();
                    case "5" -> baja();
                    case "6" -> programar();
                    case "7" -> consultarFunciones();
                    case "8" -> eliminar();
                    case "9" -> disponibilidad();
                    default -> salida.println("Opción inválida. Elige un número del 0 al 9.");
                }
            });
        }
    }

    private void vender() {
        var funciones = personal.funcionesEnVenta();
        if (funciones.isEmpty()) {
            salida.println("No hay funciones disponibles para venta.");
            return;
        }
        for (Funcion f : funciones) {
            linea(f.id() + ". " + f.pelicula().titulo());
            salida.printf("   Sala %d | %s%n", f.sala().numero(), FECHA_HORA.format(f.inicio()));
        }
        while (true) {
            long id = identificador("Función");
            if (id == 0)
                return;
            if (funciones.stream().anyMatch(f -> f.id() == id)) {
                flujoCompra(id, true);
                return;
            }
            salida.println("La función no está en la lista. Elige un identificador válido.");
        }
    }

    private void cancelar() {
        long folio = identificador("Folio");
        if (folio == 0)
            return;
        Boleto boleto = personal.consultar(folio);
        imprimirBoleto(boleto, true);
        if (confirmacion("¿Cancelar toda la compra?")) {
            Compra c = personal.cancelar(folio);
            linea("Folio " + c.folio() + " cancelado. Asientos liberados: " + String.join(", ", c.asientos()));
        }
    }

    private void baja() {
        mostrarPeliculas();
        long id = identificador("Película");
        if (id != 0 && confirmacion("¿Dar de baja la película?")) {
            salida.println("Película " + personal.baja(id).id() + " inactiva.");
        }
    }

    private void mostrarPeliculas() {
        for (Pelicula p : personal.peliculasActivas())
            linea(p.id() + ". " + p.titulo());
    }

    private void programar() {
        mostrarPeliculas();
        long pelicula = identificador("Película");
        if (pelicula == 0)
            return;
        for (Sala sala : personal.salas())
            salida.println("Sala " + sala.numero());
        long sala = identificador("Sala");
        if (sala == 0)
            return;
        if (sala > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Sala fuera de rango. Elige otra.");
        LocalDate fecha = pedirFecha();
        if (fecha == null)
            return;
        String hora = leer("Hora (HH:mm, 0 para regresar): ");
        if (hora == null || hora.equals("0"))
            return;
        String precio = leer("Precio (ej. 70.00, 0 para regresar): ");
        if (precio == null || precio.equals("0"))
            return;
        if (!hora.matches("[0-9]{2}:[0-9]{2}")) {
            throw new IllegalArgumentException("Hora inválida. Usa HH:mm.");
        }
        if (!precio.matches("[0-9]{1,10}\\.[0-9]{2}")) {
            throw new IllegalArgumentException("Precio inválido. Usa punto y dos decimales.");
        }
        Funcion f = personal.registrarFuncion(pelicula, (int) sala,
                LocalDateTime.of(fecha, LocalTime.parse(hora)), new BigDecimal(precio));
        salida.println("Función " + f.id() + " registrada. Término: " + FECHA_HORA.format(f.fin()));
    }

    private LocalDate pedirFecha() {
        String texto = leer("Fecha (dd/mm/aaaa, 0 para regresar): ");
        if (texto == null || texto.equals("0"))
            return null;
        return LocalDate.parse(texto, FECHA);
    }

    private void consultarFunciones() {
        LocalDate fecha = pedirFecha();
        if (fecha == null)
            return;
        List<Disponibilidad> funciones = personal.funciones(fecha);
        if (funciones.isEmpty())
            salida.println("No hay funciones registradas para esa fecha");
        for (Disponibilidad v : funciones) {
            Funcion f = v.funcion();
            linea(f.id() + ". " + f.pelicula().titulo());
            linea("   Sala " + f.sala().numero() + " | " + FECHA_HORA.format(f.inicio())
                    + " a " + FECHA_HORA.format(f.fin()));
            salida.println("   Precio: " + pesos(f.precio()) + " | Boletos vendidos: " + v.ocupados().size());
        }
    }

    private void eliminar() {
        long id = identificador("Función");
        if (id != 0 && confirmacion("¿Eliminar la función?")) {
            personal.eliminar(id);
            salida.println("Función " + id + " eliminada.");
        }
    }

    private void disponibilidad() {
        long id = identificador("Función");
        if (id == 0)
            return;
        Disponibilidad v = personal.disponibilidad(id);
        mapa(v, List.of());
        salida.printf("Total: %d | Ocupados: %d | Disponibles: %d%n",
                v.libres() + v.ocupados().size(), v.ocupados().size(), v.libres());
    }

    private long identificador(String nombre) {
        String texto = leer(nombre + " (0 para regresar): ");
        if (texto == null || texto.equals("0"))
            return 0;
        long id = Long.parseLong(texto);
        if (id < 1)
            throw new IllegalArgumentException("Identificador inválido. Escribe un entero positivo.");
        return id;
    }

    private void consultar() {
        String folio = leer("Folio (0 para regresar): ");
        if (folio != null && !folio.equals("0")) {
            imprimirBoleto(personal.consultar(Long.parseLong(folio)), true);
        }
    }

    private void registrarPelicula() {
        String titulo = leer("Título (0 para regresar): ");
        if (titulo == null || titulo.equals("0")) {
            return;
        }
        String duracion = leer("Duración en minutos: ");
        if (duracion == null) {
            return;
        }
        int minutos = Integer.parseInt(duracion);
        String clasificacion = leer("Clasificación: ");
        if (clasificacion == null) {
            return;
        }
        Pelicula pelicula = personal.registrarPelicula(titulo, minutos, clasificacion);
        salida.println("Película activa registrada con ID " + pelicula.id() + ".");
    }

    private void mapa(Disponibilidad vista, List<String> seleccion) {
        Funcion funcion = vista.funcion();
        Sala sala = funcion.sala();
        separar("MAPA DE ASIENTOS");
        datosFuncion(funcion);
        salida.println(pesos(funcion.precio()) + " por asiento");
        salida.println("PANTALLA");
        salida.print("  ");
        for (int columna = 1; columna <= sala.columnas(); columna++) {
            salida.printf("%2d ", columna);
        }
        salida.println();
        for (char fila = 'A'; fila < 'A' + sala.filas(); fila++) {
            salida.print(fila + " ");
            for (int columna = 1; columna <= sala.columnas(); columna++) {
                String asiento = String.valueOf(fila) + columna;
                String marca = !sala.contiene(asiento) ? "   "
                        : vista.ocupados().contains(asiento) ? "[X]"
                                : seleccion.contains(asiento) ? "[*]" : "[ ]";
                salida.print(marca);
            }
            salida.println();
        }
        salida.println("[ ] Libre  [X] Ocupado  [*] Seleccionado");
    }

    private void imprimirBoleto(Boleto boleto, boolean historico) {
        Compra compra = boleto.compra();
        separar(historico ? "CONSULTA DE COMPRA" : "BOLETO");
        salida.println("Folio: " + compra.folio());
        if (historico) {
            salida.println("Fecha de compra: " + FECHA_HORA.format(compra.fecha()));
            salida.println("Estado: " + (compra.vigente() ? "Vigente" : "Cancelada"));
        }
        datosFuncion(boleto.funcion());
        for (String asiento : compra.asientos()) {
            salida.printf("Asiento %-4s ..................... %s%n", asiento, pesos(compra.precio()));
        }
        salida.println("IMPORTE TOTAL: " + pesos(compra.total()));
    }

    private void datosFuncion(Funcion funcion) {
        linea("Película: " + funcion.pelicula().titulo());
        salida.println("Sala: " + funcion.sala().numero());
        salida.println("Fecha y hora: " + FECHA_HORA.format(funcion.inicio()));
    }

    private boolean confirmacion(String pregunta) {
        while (true) {
            String respuesta = leer(pregunta + " (S/N): ");
            if (respuesta == null || respuesta.equalsIgnoreCase("N")) {
                return false;
            }
            if (respuesta.equalsIgnoreCase("S")) {
                return true;
            }
            salida.println("Escribe S para confirmar o N para regresar.");
        }
    }

    private void intentar(Runnable accion) {
        try {
            accion.run();
        } catch (DateTimeException e) {
            salida.println("Fecha u hora inválida. Usa dd/mm/aaaa y HH:mm.");
        } catch (NumberFormatException e) {
            salida.println("Número inválido. Escribe un entero dentro del rango.");
        } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException e) {
            linea(e.getMessage());
        }
    }

    private void linea(String texto) {
        if (texto == null || texto.isBlank())
            texto = "Error de operación. Revisa los datos y reintenta.";
        for (String parte : texto.split("\\R", -1)) {
            for (int i = 0; i < parte.length(); i += 80) {
                salida.println(parte.substring(i, Math.min(i + 80, parte.length())));
            }
        }
    }

    private String leer(String mensaje) {
        salida.println(mensaje);
        salida.flush();
        if (terminal != null) {
            String linea = terminal.readLine();
            return linea == null ? null : linea.strip();
        }
        return entrada.hasNextLine() ? entrada.nextLine().strip() : null;
    }

    private void separar(String titulo) {
        salida.println();
        salida.println("=== " + titulo + " ===");
    }

    private static String pesos(BigDecimal importe) {
        return "$" + importe.toPlainString();
    }
}
