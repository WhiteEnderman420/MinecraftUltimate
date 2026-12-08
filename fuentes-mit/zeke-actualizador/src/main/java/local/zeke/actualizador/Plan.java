package local.zeke.actualizador;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Compara lo instalado con el manifiesto. No modifica nada. */
public final class Plan {
   /** Mods que no podemos alojar (derechos reservados o AGPL sin código localizado): no se suben, y se conserva siempre lo que cada uno tenga instalado. */
   public static final Set<String> INTOCABLES = Set.of("mr_dungeons_andtaverns", "ic2energybridge", "forsaken_bosses", "ic2r", "gravitation_suite");

   public record Descarga(String nombre, String sha512, long tam, String url, String destino, String contenido) {
   }

   private record Instalado(Path ruta, String id) {
   }

   public final List<Descarga> descargas = new ArrayList<>();
   /** Rutas relativas a la carpeta del juego. */
   public final Set<String> quitar = new LinkedHashSet<>();
   public final List<String> resumen = new ArrayList<>();

   public boolean vacio() {
      return descargas.isEmpty() && quitar.isEmpty();
   }

   public long bytes() {
      return descargas.stream().mapToLong(Descarga::tam).sum();
   }

   public static Plan calcular(Path juego, Manifiesto m, String lado) throws IOException {
      Plan plan = new Plan();
      Set<String> intocables = new HashSet<>(INTOCABLES);
      intocables.addAll(m.ignorados);
      List<Instalado> instalados = new ArrayList<>();
      Path carpeta = juego.resolve("mods");

      if (Files.isDirectory(carpeta)) {
         try (Stream<Path> s = Files.list(carpeta)) {
            for (Path p : s.filter(x -> x.getFileName().toString().endsWith(".jar") && Files.isRegularFile(x)).sorted().toList()) {
               String id = idDe(p);
               if (!intocables.contains(id)) {
                  instalados.add(new Instalado(p, id));
               }
            }
         }
      }

      Set<String> delPack = new HashSet<>();

      for (Manifiesto.Mod mod : m.mods) {
         if (!Manifiesto.esDe(mod.lado(), lado) || intocables.contains(mod.id())) {
            continue;
         }

         delPack.add(mod.id());
         List<Instalado> suyos = instalados.stream().filter(i -> i.id.equals(mod.id()) || nombre(i.ruta).equals(mod.archivo())).toList();
         if (suyos.isEmpty() && mod.opcional()) {
            continue;
         }

         Instalado bueno = null;

         for (Instalado i : suyos) {
            if (Files.size(i.ruta) == mod.tam() && Huella.archivo(i.ruta).equals(mod.sha512())) {
               bueno = i;
               break;
            }
         }

         for (Instalado i : suyos) {
            if (i != bueno) {
               plan.quitar.add("mods/" + nombre(i.ruta));
            }
         }

         if (bueno == null) {
            plan.descargas.add(new Descarga(mod.archivo(), mod.sha512(), mod.tam(), mod.url(), "mods/" + mod.archivo(), null));
            plan.resumen.add((suyos.isEmpty() ? "+ " : "↑ ") + mod.archivo());
         } else if (suyos.size() > 1) {
            plan.resumen.add("- copia repetida de " + mod.id());
         }
      }

      for (Manifiesto.Retirado r : m.retirados) {
         if (Manifiesto.esDe(r.lado(), lado) && !delPack.contains(r.id())) {
            for (Instalado i : instalados) {
               if (i.id.equals(r.id()) && plan.quitar.add("mods/" + nombre(i.ruta))) {
                  plan.resumen.add("- " + nombre(i.ruta));
               }
            }
         }
      }

      if (lado.equals("servidor")) {
         for (Manifiesto.Datapack d : m.datapacks) {
            Path p = juego.resolve("datapacks").resolve(d.nombre());
            boolean hay = Files.isDirectory(p);
            if (!hay || !Huella.carpeta(p).equals(d.contenido())) {
               if (Files.exists(p)) {
                  plan.quitar.add("datapacks/" + d.nombre());
               }

               plan.descargas.add(new Descarga(d.nombre() + ".zip", d.sha512(), d.tam(), d.url(), "datapacks/" + d.nombre(), d.contenido()));
               plan.resumen.add((hay ? "↑ " : "+ ") + "datapack " + d.nombre());
            }
         }

         for (String n : m.datapacksRetirados) {
            boolean sigue = m.datapacks.stream().anyMatch(d -> d.nombre().equals(n));
            if (!sigue && Files.exists(juego.resolve("datapacks").resolve(n))) {
               plan.quitar.add("datapacks/" + n);
               plan.resumen.add("- datapack " + n);
            }
         }
      }

      return plan;
   }

   private static String nombre(Path p) {
      return p.getFileName().toString();
   }

   /** Bibliotecas sin modId: el nombre sin la versión (igual que publicar.py). */
   static String idDeNombre(String n) {
      String base = n.substring(0, n.length() - 4).replaceFirst("-v?\\d.*", "").toLowerCase(java.util.Locale.ROOT);
      return "jar." + base.replaceAll("[^a-z0-9_.-]", "_");
   }

   /** Primer modId del jar, o cadena vacía si no se puede leer (entonces solo cuenta el nombre del archivo). */
   static String idDe(Path jar) {
      try (ZipFile z = new ZipFile(jar.toFile())) {
         ZipEntry e = z.getEntry("META-INF/neoforge.mods.toml");
         if (e == null) {
            return idDeNombre(jar.getFileName().toString());
         }

         String texto = new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8);
         Config c = new TomlParser().parse(new StringReader(texto.startsWith("\uFEFF") ? texto.substring(1) : texto));
         List<UnmodifiableConfig> mods = c.get("mods");
         String id = mods.getFirst().get("modId");
         return id == null ? "" : id;
      } catch (IOException | RuntimeException e) {
         return "";
      }
   }
}
