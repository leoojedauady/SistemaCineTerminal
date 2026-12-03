package persistencia;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Codifica filas CSV y publica una instantánea completa. */
final class ArchivoCsv {
    private ArchivoCsv() {}

    @FunctionalInterface
    interface ControlEscritura {
        void comprobar(boolean antesDePublicar) throws IOException;
    }

    static List<List<String>> leer(Path ruta) throws IOException {
        String texto = Files.readString(ruta, StandardCharsets.UTF_8);
        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        int i = 0;
        while (i < texto.length()) {
            StringBuilder campo = new StringBuilder();
            if (texto.charAt(i) == '"') {
                i++;
                boolean cerrado = false;
                while (i < texto.length()) {
                    char letra = texto.charAt(i++);
                    if (letra == '"') {
                        if (i == texto.length() || texto.charAt(i) != '"') {
                            cerrado = true;
                            break;
                        }
                        i++;
                    }
                    campo.append(letra);
                }
                if (!cerrado) throw new IOException("Campo CSV sin comilla de cierre.");
            } else {
                while (i < texto.length() && ",\r\n".indexOf(texto.charAt(i)) < 0) {
                    if (texto.charAt(i) == '"') throw new IOException("Comilla CSV fuera de lugar.");
                    campo.append(texto.charAt(i++));
                }
            }
            fila.add(campo.toString());
            if (i < texto.length() && texto.charAt(i) == ',') {
                i++;
                if (i == texto.length()) fila.add("");
                else continue;
            }
            if (i < texto.length() && texto.charAt(i) == '\r') i++;
            if (i < texto.length() && texto.charAt(i++) != '\n') {
                throw new IOException("Separador CSV inválido.");
            }
            filas.add(fila);
            fila = new ArrayList<>();
        }
        return filas;
    }

    static String fila(Object... valores) {
        StringJoiner campos = new StringJoiner(",");
        for (Object valor : valores) {
            String texto = valor.toString();
            campos.add("\"" + texto.replace("\"", "\"\"") + "\"");
        }
        return campos.toString();
    }

    static void guardar(Path ruta, List<String> filas) throws IOException {
        guardar(ruta, filas, etapa -> {});
    }

    static void guardar(Path ruta, List<String> filas, ControlEscritura control) throws IOException {
        Path temporal = Files.createTempFile(ruta.getParent(), "." + ruta.getFileName() + "-", ".tmp");
        try {
            try (var salida = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
                for (int i = 0; i < filas.size(); i++) {
                    salida.write(filas.get(i));
                    salida.newLine();
                    if (i == 0) control.comprobar(false);
                }
            }
            Instantanea.leer(temporal);
            try (FileChannel canal = FileChannel.open(temporal, StandardOpenOption.WRITE)) {
                canal.force(true);
            }
            control.comprobar(true);
            try {
                Files.move(temporal, ruta, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                throw new IOException("El directorio no permite reemplazo atómico. Revisa el montaje.", e);
            } catch (IOException e) {
                // Una respuesta ambigua se verifica mientras seguimos bajo el mismo bloqueo.
                if (!Files.exists(ruta) || !Files.readString(ruta, StandardCharsets.UTF_8)
                        .equals(String.join(System.lineSeparator(), filas) + System.lineSeparator())) throw e;
            }
        } finally {
            try {
                Files.deleteIfExists(temporal);
            } catch (IOException pendiente) {
                // Se retirará al adquirir nuevamente exclusividad.
            }
        }
    }
}
