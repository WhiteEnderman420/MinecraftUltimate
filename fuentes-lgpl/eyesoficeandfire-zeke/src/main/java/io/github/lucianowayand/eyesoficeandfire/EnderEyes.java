package io.github.lucianowayand.eyesoficeandfire;

import com.github.alexthe666.iceandfire.entity.DragonType;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class EnderEyes extends Item {
   private final DragonType type;

   public EnderEyes(Properties var1, DragonType var2) {
      super(var1);
      this.type = var2;
   }

   public InteractionResult use(Level var1, Player var2, InteractionHand var3) {
      if (var2.isSpectator()) {
         return InteractionResult.PASS;
      }

      if (var1 instanceof ServerLevel var4) {
         EntityDragonBase var5 = this.closest(var4, var2);
         if (var5 == null) {
            if (var2 instanceof ServerPlayer var10) {
               var10.sendSystemMessage(Component.translatable("chat.no_dragons_found"), true);
            }

            return InteractionResult.PASS;
         } else {
            ItemStack var6 = var2.getItemInHand(var3);
            EyeOfEnder var7 = new EyeOfEnder(var1, var2.getX(), var2.getY(0.5), var2.getZ());
            var7.setItem(var6.copyWithCount(1));
            Vec3 var8 = var5.getHeadPosition();
            var7.signalTo(var8);
            if (!var4.addFreshEntity(var7)) {
               return InteractionResult.FAIL;
            }

            if (!var2.isCreative()) {
               var6.shrink(1);
            }

            if (var2 instanceof ServerPlayer var9) {
               CriteriaTriggers.USED_ENDER_EYE.trigger(var9, BlockPos.containing(var8));
            }

            var4.playSound(
               null, var2.blockPosition(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.NEUTRAL, 0.5F, 0.4F / (var4.getRandom().nextFloat() * 0.4F + 0.8F)
            );
            var4.levelEvent(null, 1003, var2.blockPosition(), 0);
            var2.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS_SERVER;
         }
      } else {
         return InteractionResult.SUCCESS;
      }
   }

   private EntityDragonBase closest(ServerLevel var1, Player var2) {
      double var3 = var2.getX();
      double var5 = var2.getZ();
      AABB var7 = new AABB(var3 - 576.0, var1.getMinY(), var5 - 576.0, var3 + 576.0, var1.getMinY() + var1.getHeight(), var5 + 576.0);
      EntityDragonBase var8 = null;
      double var9 = Double.POSITIVE_INFINITY;

      for (EntityDragonBase var12 : var1.getEntitiesOfClass(EntityDragonBase.class, var7)) {
         double var13 = var12.distanceToSqr(var2);
         if (var12.isAlive()
            && !var12.isModelDead()
            && !var12.isTame()
            && var12.dragonType == this.type
            && var12.getDragonStage() >= 4
            && !(var13 >= var9)
            && SearchPolicy.eligible(var12.isAlive(), var12.isModelDead(), var12.isTame(), true, var12.getDragonStage(), underground(var1, var12))) {
            var9 = var13;
            var8 = var12;
         }
      }

      return var8;
   }

   private static boolean underground(ServerLevel var0, EntityDragonBase var1) {
      AABB var2 = var1.getBoundingBox();
      double[][] var3 = new double[][]{
         {var1.getX(), var1.getZ()}, {var2.minX, var2.minZ}, {var2.minX, var2.maxZ}, {var2.maxX, var2.minZ}, {var2.maxX, var2.maxZ}
      };

      for (double[] var7 : var3) {
         BlockPos var8 = BlockPos.containing(var7[0], var2.maxY, var7[1]);
         if (!var0.hasChunkAt(var8) || var0.canSeeSky(var8)) {
            return false;
         }

         int var9 = Math.min(
            var0.getHeight(Types.OCEAN_FLOOR, var8.getX(), var8.getZ()), var0.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, var8.getX(), var8.getZ())
         );
         if (var2.maxY + 1.0 >= var9) {
            return false;
         }
      }

      return true;
   }
}
