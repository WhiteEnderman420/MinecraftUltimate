package local.zeke.actualizador;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

public final class Huella {
   private Huella() {
   }

   private static MessageDigest sha() {
      try {
         return MessageDigest.getInstance("SHA-512");
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   public static String archivo(Path p) throws IOException {
      MessageDigest d = sha();

      try (InputStream in = Files.newInputStream(p)) {
         byte[] b = new byte[1 << 16];

         for (int n; (n = in.read(b)) > 0; ) {
            d.update(b, 0, n);
         }
      }

      return HexFormat.of().formatHex(d.digest());
   }

   /** SHA-512 de las líneas «ruta TAB sha512», ordenadas. publicar.py calcula lo mismo. */
   public static String carpeta(Path raiz) throws IOException {
      List<String> rutas;

      try (Stream<Path> s = Files.walk(raiz)) {
         rutas = s.filter(Files::isRegularFile).map(p -> raiz.relativize(p).toString().replace('\\', '/')).sorted().toList();
      }

      MessageDigest d = sha();

      for (String r : rutas) {
         d.update((r + "\t" + archivo(raiz.resolve(r)) + "\n").getBytes(StandardCharsets.UTF_8));
      }

      return HexFormat.of().formatHex(d.digest());
   }
}
