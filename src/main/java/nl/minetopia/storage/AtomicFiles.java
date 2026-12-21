package nl.minetopia.storage;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public final class AtomicFiles {
   private AtomicFiles() {
   }

   public static void write(Path destination, String data) throws IOException {
      Files.createDirectories(destination.getParent());
      Path temp = Files.createTempFile(destination.getParent(), destination.getFileName().toString(), ".tmp");

      try {
         try (FileChannel file = FileChannel.open(temp, StandardOpenOption.WRITE)) {
            ByteBuffer buffer = StandardCharsets.UTF_8.encode(data);

            while (buffer.hasRemaining()) {
               file.write(buffer);
            }

            file.force(true);
         }

         Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } finally {
         Files.deleteIfExists(temp);
      }
   }
}
