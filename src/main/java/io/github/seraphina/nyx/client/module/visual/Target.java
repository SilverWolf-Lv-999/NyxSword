package io.github.seraphina.nyx.client.module.visual;

import io.github.seraphina.nyx.client.manager.FriendManager;
import io.github.seraphina.nyx.client.module.Category;
import io.github.seraphina.nyx.client.module.Module;
import io.github.seraphina.nyx.client.module.ModuleInfo;
import io.github.seraphina.nyx.client.module.client.Friend;
import io.github.seraphina.nyx.client.value.ValueBuild;
import io.github.seraphina.nyx.client.value.impl.BoolValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

@ModuleInfo(name = "nyxclient.module.target.name", description = "nyxclient.module.target.description", category = Category.VISUAL)
public class Target extends Module {
    public static final Target INSTANCE = new Target();

    public final BoolValue player = ValueBuild.boolSetting("player", true, this);

    public final BoolValue monster = ValueBuild.boolSetting("monster", false, this);

    public final BoolValue animal = ValueBuild.boolSetting("animal", false, this);

    public final BoolValue villager = ValueBuild.boolSetting("villager", false, this);

    public final BoolValue dead = ValueBuild.boolSetting("dead", false, this);

    public static boolean isTarget(Entity entity) {
        return entity instanceof LivingEntity livingEntity && isTarget(livingEntity);
    }

    public static boolean isTarget(Entity entity, boolean includeFriends) {
        return entity instanceof LivingEntity livingEntity && isTarget(livingEntity, includeFriends);
    }

    public static boolean isTarget(LivingEntity entity) {
        return isTarget(entity, false);
    }

    public static boolean isTarget(LivingEntity entity, boolean includeFriends) {
        if (entity == null) return false;
        if (!includeFriends && Friend.INSTANCE.isEnabled() && FriendManager.isFriend(entity)) return false;
        if (entity.isDeadOrDying() && !INSTANCE.dead.getValue()) return false;
        if (entity instanceof Player && (INSTANCE.player.getValue())) return true;
        if (entity instanceof Monster && (INSTANCE.monster.getValue())) return true;
        if (entity instanceof Villager && (INSTANCE.villager.getValue())) return true;
        return entity instanceof Animal && INSTANCE.animal.getValue();
    }
}
