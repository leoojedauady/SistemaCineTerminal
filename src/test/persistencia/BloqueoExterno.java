package persistencia;

import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Simula una terminal que conserva el bloqueo hasta que termina el proceso. */
final class BloqueoExterno {
    public static void main(String[] args) throws Exception {
        try (var canal = FileChannel.open(Path.of(args[0]), StandardOpenOption.WRITE);
             var bloqueo = canal.lock(0, 1, false)) {
            Files.createFile(Path.of(args[1]));
            Thread.sleep(20_000);
        }
    }
}
