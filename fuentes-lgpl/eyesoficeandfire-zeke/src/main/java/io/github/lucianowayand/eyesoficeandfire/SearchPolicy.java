package io.github.lucianowayand.eyesoficeandfire;

public final class SearchPolicy {
   public static final int RANGE = 576;

   public static boolean eligible(boolean var0, boolean var1, boolean var2, boolean var3, int var4, boolean var5) {
      return var0 && !var1 && !var2 && var3 && (var4 == 4 || var4 == 5) && var5;
   }
}
