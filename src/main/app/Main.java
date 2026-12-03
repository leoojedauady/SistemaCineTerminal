package app;

import consola.MenuCine;
import modelo.Sala;
import modelo.Trabajador;
import persistencia.AlmacenCsv;
import seguridad.Clave;
import servicio.PersonalServicio;
import servicio.VentaServicio;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Punto de entrada, carga inicial y conexión de los módulos. */
public final class Main {
    private Main() {}

    /**
     * Ejecuta el cine o carga un CSV nuevo.
     * @param args ruta opcional de configuración y modo opcional --inicializar
     */
    public static void main(String[] args) {
        int estado = iniciar(args);
        if (estado != 0) System.exit(estado);
    }

    private static int iniciar(String[] args) {
        PrintWriter salida = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        PrintWriter errores = new PrintWriter(System.err, true, StandardCharsets.UTF_8);
        try (Scanner entrada = new Scanner(System.in, StandardCharsets.UTF_8)) {
            if (args.length > 2) throw new IllegalArgumentException("Indica configuración y, si aplica, modo de carga.");
            Path config = Path.of(args.length == 0 ? "cine.properties" : args[0]).toAbsolutePath();
            Properties propiedades = new Properties();
            try (Reader lector = Files.newBufferedReader(config, StandardCharsets.UTF_8)) {
                propiedades.load(lector);
            } catch (IOException e) {
                throw new IOException("No se puede leer la configuración. Revisa la ruta indicada.", e);
            }
            String archivo = propiedades.getProperty("csv", "").strip();
            if (archivo.isEmpty()) throw new IllegalArgumentException("Falta la ruta csv en la configuración.");
            ZoneId zona;
            try {
                zona = ZoneId.of(propiedades.getProperty("zona", "").strip());
            } catch (DateTimeException e) {
                throw new IllegalArgumentException("Zona inválida en la configuración. Usa una zona IANA.", e);
            }
            Path ruta = config.getParent().resolve(archivo);
            if (Files.isDirectory(ruta)) throw new IllegalArgumentException("La ruta csv debe indicar un archivo.");
            Clock reloj = Clock.system(zona);
            if (args.length == 2) {
                cargar(ruta, args[1], salida, entrada);
                return 0;
            }
            if (Files.notExists(ruta)) {
                LocalDateTime inicio = LocalDate.now(reloj).atTime(23, 59, 59, 999_999_999);
                AlmacenCsv.iniciarSiFalta(ruta, credencial("taquilla", "CineDemo2026".toCharArray()), inicio);
            }
            try (AlmacenCsv almacen = new AlmacenCsv(ruta)) {
                VentaServicio ventas = new VentaServicio(almacen, almacen, reloj);
                PersonalServicio personal = new PersonalServicio(almacen, almacen, ventas);
                new MenuCine(entrada, salida, System.console(), ventas, personal).ejecutar();
            }
            return 0;
        } catch (NoSuchFileException e) {
            errores.println("No se puede abrir la ruta del CSV. Revisa que su carpeta exista.");
        } catch (IOException | IllegalArgumentException e) {
            errores.println("No se pudo abrir el cine. " + e.getMessage());
        }
        return 1;
    }

    private static void cargar(Path ruta, String modo, PrintWriter salida, Scanner entrada)
            throws IOException {
        Console consola = System.console();
        if (!modo.equals("--inicializar")) {
            throw new IllegalArgumentException("Usa --inicializar para una carga personalizada.");
        }
        List<Trabajador> cuentas = new ArrayList<>();
        salida.println("Usuario inicial:");
        String usuario = leer(consola, entrada);
        while (usuario != null && !usuario.isBlank()) {
            salida.println("Contraseña (mínimo 8 caracteres):");
            char[] clave;
            if (consola == null) {
                String texto = leer(null, entrada);
                clave = texto == null ? null : texto.toCharArray();
            } else {
                clave = consola.readPassword();
            }
            cuentas.add(credencial(usuario, clave));
            salida.println("Otro usuario (Enter para terminar):");
            usuario = leer(consola, entrada);
        }
        if (cuentas.isEmpty()) throw new IllegalArgumentException("Indica al menos una cuenta inicial.");
        salida.println("Salas (número,filas,columnas; separa salas con punto y coma).");
        salida.println("Enter usa una sala de 4 filas y 8 columnas:");
        AlmacenCsv.inicializar(ruta, cuentas, salas(leer(consola, entrada)));
        salida.println("CSV inicial creado.");
    }

    private static String leer(Console consola, Scanner entrada) {
        if (consola != null) return consola.readLine();
        return entrada.hasNextLine() ? entrada.nextLine() : null;
    }

    private static Trabajador credencial(String usuario, char[] clave) {
        try {
            if (usuario.isBlank() || usuario.length() > 100 || usuario.codePoints().anyMatch(Character::isISOControl)
                    || clave == null || clave.length < 8) {
                throw new IllegalArgumentException("Indica un usuario válido y una contraseña de al menos 8 caracteres.");
            }
            return Clave.crear(usuario.strip(), clave);
        } finally {
            if (clave != null) Arrays.fill(clave, '\0');
        }
    }

    private static List<Sala> salas(String texto) {
        if (texto == null || texto.isBlank()) return List.of(new Sala(1, 4, 8));
        List<Sala> salas = new ArrayList<>();
        for (String parte : texto.split(";", -1)) {
            String[] campos = parte.strip().split(",", -1);
            if (campos.length != 3 || Arrays.stream(campos).anyMatch(c -> !c.strip().matches("[0-9]{1,6}"))) {
                throw new IllegalArgumentException("Escribe las salas como número,filas,columnas.");
            }
            int numero = Integer.parseInt(campos[0].strip());
            int filas = Integer.parseInt(campos[1].strip());
            int columnas = Integer.parseInt(campos[2].strip());
            if (numero < 1 || filas < 1 || filas > 26 || columnas < 1 || columnas > 20) {
                throw new IllegalArgumentException("Usa números positivos, hasta 26 filas y 20 columnas.");
            }
            salas.add(new Sala(numero, filas, columnas));
        }
        return salas;
    }
}

