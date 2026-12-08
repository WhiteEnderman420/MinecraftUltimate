package local.zeke.actualizador;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Cambia los archivos con el juego cerrado (Windows no deja tocar los jars en uso). Solo usa la
 * biblioteca estándar: se lanza como programa aparte con una copia del jar. Si algo falla, lo deja como estaba.
 */
public final class Aplicador {
   static final String CARPETA = ".zeke-actualizador";

   private record Hecho(Path de, Path a) {
   }

   private Aplicador() {
   }

   /** Argumentos: carpeta del juego, PID al que esperar y «aviso» si hay que enseñar una ventana al acabar. */
   public static void main(String[] args) throws Exception {
      Path juego = Path.of(args[0]);
      ProcessHandle proceso = ProcessHandle.of(Long.parseLong(args[1])).orElse(null);
      String mensaje;

      try {
         if (proceso != null) {
            proceso.onExit().get(10, TimeUnit.MINUTES);
         }

         aplicar(juego, 60);
         mensaje = "Pack actualizado. Ya puedes volver a abrir el juego.";
      } catch (Exception e) {
         mensaje = "No se ha podido actualizar y todo sigue como estaba.\n" + e;
      }

      if (Files.isDirectory(juego.resolve(CARPETA))) {
         Files.writeString(juego.resolve(CARPETA).resolve("resultado.txt"), mensaje);
      }

      if (args.length > 2 && args[2].equals("aviso")) {
         try {
            javax.swing.JOptionPane.showMessageDialog(null, mensaje, "Servidor ZEKE", javax.swing.JOptionPane.INFORMATION_MESSAGE);
         } catch (Throwable sinPantalla) {
            System.out.println(mensaje);
         }
      }

      System.exit(0);
   }

   /** Ejecuta plan.txt: «Q ruta» quita (a la copia de seguridad) y «P origen TAB destino» pone. */
   public static void aplicar(Path juego, int segundosReintento) throws IOException, InterruptedException {
      Path base = juego.resolve(CARPETA);
      Path plan = base.resolve("plan.txt");
      List<String> lineas = Files.readAllLines(plan);
      Path copia = base.resolve("copia");
      Deque<Hecho> hechos = new ArrayDeque<>();

      for (String l : lineas) {
         if (l.startsWith("P ") && !Files.exists(dentro(juego, l.substring(2).split("\t")[0]))) {
            throw new IOException("falta una descarga: " + l);
         }
      }

      borrar(copia);

      try {
         for (String l : lineas) {
            String[] partes = l.substring(2).split("\t");
            Path de = dentro(juego, partes[0]);
            Path a = l.startsWith("Q ") ? copia.resolve(partes[0]) : dentro(juego, partes[1]);
            if (l.startsWith("Q ") && !Files.exists(de)) {
               continue;
            }

            if (l.startsWith("P ") && Files.exists(a)) {
               throw new IOException("ya existe " + a);
            }

            mover(de, a, segundosReintento);
            hechos.push(new Hecho(de, a));
         }
      } catch (IOException | RuntimeException e) {
         for (Hecho h : hechos) {
            try {
               mover(h.a, h.de, 10);
            } catch (IOException x) {
               e.addSuppressed(x);
            }
         }

         throw e;
      }

      Files.delete(plan);
      borrar(base.resolve("descarga"));
   }

   private static Path dentro(Path juego, String ruta) throws IOException {
      Path raiz = juego.toAbsolutePath().normalize();
      Path p = raiz.resolve(ruta).normalize();
      if (!p.startsWith(raiz) || p.equals(raiz)) {
         throw new IOException("ruta no permitida: " + ruta);
      }

      return p;
   }

   private static void mover(Path de, Path a, int segundos) throws IOException, InterruptedException {
      Files.createDirectories(a.getParent());
      long fin = System.nanoTime() + TimeUnit.SECONDS.toNanos(segundos);

      while (true) {
         try {
            Files.move(de, a, StandardCopyOption.ATOMIC_MOVE);
            return;
         } catch (IOException e) {
            if (System.nanoTime() > fin) {
               throw e;
            }

            Thread.sleep(500L);
         }
      }
   }

   static void borrar(Path p) throws IOException {
      if (Files.exists(p)) {
         List<Path> todo;

         try (Stream<Path> s = Files.walk(p)) {
            todo = s.sorted((x, y) -> y.compareTo(x)).toList();
         }

         for (Path x : todo) {
            Files.delete(x);
         }
      }
   }
}
