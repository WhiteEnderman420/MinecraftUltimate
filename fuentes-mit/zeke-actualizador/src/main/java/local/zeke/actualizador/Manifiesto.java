package local.zeke.actualizador;

import com.google.gson.Gson;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Lista publicada en GitHub con lo que debe haber instalado. Se valida entera antes de usarla. */
public final class Manifiesto {
   /** lado: ambos, cliente o servidor. */
   public record Mod(String id, String archivo, String lado, boolean opcional, String sha512, long tam, String url) {
   }

   /** contenido: huella de la carpeta (ver Huella.carpeta). */
   public record Datapack(String nombre, String contenido, String sha512, long tam, String url) {
   }

   public record Retirado(String id, String lado) {
   }

   public int formato;
   public String version;
   public String neoforge;
   public String novedades;
   public List<Mod> mods;
   public List<Datapack> datapacks;
   public List<Retirado> retirados;
   public List<String> datapacksRetirados;
   public List<String> ignorados;

   public static Manifiesto leer(String json) {
      Manifiesto m = new Gson().fromJson(json, Manifiesto.class);
      if (m == null || m.formato != 1) {
         throw new IllegalArgumentException("formato de manifiesto desconocido; hace falta un actualizador más nuevo");
      }

      if (m.version == null || m.neoforge == null || m.mods == null || m.mods.isEmpty()) {
         throw new IllegalArgumentException("manifiesto incompleto");
      }

      m.novedades = m.novedades == null ? "" : m.novedades;
      m.datapacks = m.datapacks == null ? List.of() : m.datapacks;
      m.retirados = m.retirados == null ? List.of() : m.retirados;
      m.datapacksRetirados = m.datapacksRetirados == null ? List.of() : m.datapacksRetirados;
      m.ignorados = m.ignorados == null ? List.of() : m.ignorados;
      Set<String> vistos = new HashSet<>();

      for (Mod x : m.mods) {
         exigir(x.id != null && x.id.matches("[a-z0-9_.-]+"), "id", x.id);
         exigir(x.archivo != null && x.archivo.matches("[^/\\\\:*?\"<>|\\p{Cntrl}]+\\.jar") && !x.archivo.startsWith("."), "archivo", x.archivo);
         exigir(ladoValido(x.lado), "lado", x.lado);
         descarga(x.sha512, x.tam, x.url);

         for (String lado : List.of("cliente", "servidor")) {
            if (esDe(x.lado, lado)) {
               exigir(vistos.add(lado + ":" + x.id) && vistos.add(lado + "/" + x.archivo.toLowerCase()), "mod repetido", x.id);
            }
         }
      }

      for (Datapack d : m.datapacks) {
         exigir(nombreValido(d.nombre) && vistos.add("dp:" + d.nombre), "datapack", d.nombre);
         exigir(d.contenido != null && d.contenido.matches("[0-9a-f]{128}"), "contenido", d.nombre);
         descarga(d.sha512, d.tam, d.url);
      }

      m.datapacksRetirados.forEach(n -> exigir(nombreValido(n), "datapack", n));
      m.retirados.forEach(r -> exigir(r.id != null && ladoValido(r.lado), "retirado", r.id));
      return m;
   }

   public static boolean esDe(String lado, String cual) {
      return lado.equals("ambos") || lado.equals(cual);
   }

   private static boolean ladoValido(String lado) {
      return lado != null && Set.of("ambos", "cliente", "servidor").contains(lado);
   }

   private static boolean nombreValido(String n) {
      return n != null && n.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]*");
   }

   private static void descarga(String sha, long tam, String url) {
      exigir(sha != null && sha.matches("[0-9a-f]{128}"), "sha512", url);
      exigir(tam > 0 && tam < 1L << 31, "tamaño", url);
      comprobarUrl(url);
   }

   /** Solo se descarga de GitHub y Modrinth, por HTTPS. */
   public static URI comprobarUrl(String url) {
      URI u = URI.create(String.valueOf(url));
      boolean prueba = Boolean.getBoolean("zeke.actualizador.prueba") && "127.0.0.1".equals(u.getHost());
      exigir(
         prueba || "https".equals(u.getScheme()) && u.getUserInfo() == null && ("github.com".equals(u.getHost()) || "cdn.modrinth.com".equals(u.getHost())),
         "dirección",
         url
      );
      return u;
   }

   private static void exigir(boolean bien, String que, String valor) {
      if (!bien) {
         throw new IllegalArgumentException("manifiesto no válido (" + que + "): " + valor);
      }
   }
}
