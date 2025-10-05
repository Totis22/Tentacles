package com.totis.totisuperheroes.managment.tentacles;

import com.totis.totisuperheroes.Constants;
import com.totis.totisuperheroes.Main;
import com.totis.totisuperheroes.powers.tentacles.TentacleAbility;
import com.totis.totisuperheroes.suitset.SuitSet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@SuppressWarnings("all")
@Mod.EventBusSubscriber(modid = Constants.MOD_ID)
public class TentaclesEventHandler {

    /*
    FROM THE BACK VIEW:
    -top left tentacle
    -top right tentacle
    -bottom left tentacle
    -bottom right tentacle
     */
    // The destination im putting here is just to don't leave it null.
    public static final List<Tentacle> defaultTentacles = Arrays.asList(
            new Tentacle(new Vec3(2.0, -4.5, -2.0), new Vec2(0.65F,0.5F), new Vec3(13.0, 10.0, -10.0)),
            new Tentacle(new Vec3(-2.0, -4.5, -2.0), new Vec2(-0.65F,0.5F), new Vec3(-13.0, 10.0, -10.0)),
            new Tentacle(new Vec3(2.0, -7.5, -2.0), new Vec2(0.65F,-0.3F), new Vec3(13.0, -10.0, -10.0)),
            new Tentacle(new Vec3(-2.0, -7.5, -2.0), new Vec2(-0.65F,-0.3F), new Vec3(-13.0, -10.0, -10.0)));
    public static List<Tentacle> tentacles = Arrays.asList();


    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;

        if(event.phase == TickEvent.Phase.START) {
            for(SuitSet suit : SuitSet.getAllSuits().values()) {
                if (suit.hasArmorOn(suit, player)) {
                    tentacles = suit.getAbilityModelSettings() != null && suit.getAbilityModelSettings().tentacles != null
                            ? suit.getAbilityModelSettings().tentacles
                            : defaultTentacles;
                }
            }
            if(!TentacleAbility.working) {
                tentacles.forEach(t -> {
                    t.onDisabled();
                });
            }
            if(true) {
                if(Minecraft.getInstance().player != null) {
                    tentacles.forEach(t -> {
                        t.update();
                    });
                }
            }
        }
    }
}
