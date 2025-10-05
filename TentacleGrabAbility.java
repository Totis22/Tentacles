package com.totis.totisuperheroes.powers.tentacles;

import com.totis.totisuperheroes.Constants;
import com.totis.totisuperheroes.Main;
import com.totis.totisuperheroes.managment.tentacles.Tentacle;
import com.totis.totisuperheroes.managment.tentacles.TentaclesEventHandler;
import com.totis.totisuperheroes.powers.helpers.ModuleToggle;
import com.totis.totisuperheroes.powers.helpers.overlay.IconInformation;
import com.totis.totisuperheroes.powers.props.ScrollableAbilityProperty;
import com.totis.totisuperheroes.suitset.SuitSet;
import com.totis.totisuperheroes.utils.DataVars;
import com.totis.totisuperheroes.utils.TotisEntityUtils;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Random;

@SuppressWarnings("all")
@Mod.EventBusSubscriber(modid = Constants.MOD_ID)
public class TentacleGrabAbility extends ModuleToggle implements ScrollableAbilityProperty {

    public static Tentacle selectedTentacle = null;
    public static boolean working = false;
    public static Entity hookedEntity = null;

    private double distance = 8;
    private static double MAX_HOOK_DISTANCE = 12;

    public TentacleGrabAbility() {
        super("Tentacles Grab", "Grab an entity using your tentacles.");
    }

    @Override
    public boolean canUse() {
        return mc != null && mc.player != null
                && DataVars.TENTACLES.getValue(mc.player)
                && Main.INSTANCE.powersManager.getModuleByClass(TentacleAbility.class) != null
                && Main.INSTANCE.powersManager.getModuleByClass(TentacleAbility.class).isEnabled();
    }

    @Override
    public IconInformation drawIcon() {
        IconInformation info = new IconInformation();
        info.setWIPIcon();
        return info;
    }

    public static Tentacle getRandomTentacle(List<Tentacle> tentacles) {
        Random random = new Random();
        return tentacles.get(random.nextInt(tentacles.size()));
    }


    @Override
    public void onToggled() {
        Player player = mc.player;
        Level level = player.level();

        if(TentaclesEventHandler.tentacles == null || TentaclesEventHandler.tentacles.isEmpty()) {
            this.setEnabled(true);
        } else {
            SoundEvent hookSound = null, unhookSound = null;
            for(SuitSet suit : SuitSet.getAllSuits().values()) {
                if (suit.hasArmorOn(suit, player)) {
                    hookSound = suit.getAbilityModelSettings().hookUnhookSounds != null
                            && suit.getAbilityModelSettings().hookUnhookSounds.getLeft() != null
                            ? suit.getAbilityModelSettings().hookUnhookSounds.getLeft()
                            : null;
                    unhookSound = suit.getAbilityModelSettings().hookUnhookSounds != null
                            && suit.getAbilityModelSettings().hookUnhookSounds.getRight() != null
                            ? suit.getAbilityModelSettings().hookUnhookSounds.getRight()
                            : null;
                }
            }

            List<Tentacle> tentacles = TentaclesEventHandler.tentacles;

            Tentacle tentacle = tentacles.get(0); //!working ? getRandomTentacle(tentacles) : selectedTentacle; //tentacles.get(0);
            selectedTentacle = tentacle;
            if (tentacle.hookedEntity == null) {
                Entity entity = TotisEntityUtils.raycastEntities(player, MAX_HOOK_DISTANCE, Entity.class);
                if (entity != null) {
                    //if(entity instanceof ItemEntity) {
                    if(false) {
                        //tentacle.hookedEntity = TotisEntityUtils.raycastEntities(player, MAX_HOOK_DISTANCE, ItemEntity.class);
                    } else if(entity instanceof LivingEntity) {
                        tentacle.hookedEntity = TotisEntityUtils.raycastEntities(player, MAX_HOOK_DISTANCE, LivingEntity.class);

                        SoundEvent finalHookSound = hookSound;
                        DataVars.HOOKED.setValue(tentacle.hookedEntity, true);
                        if(finalHookSound != null) {
                            player.playSound(finalHookSound);
                        }
                    }
                } else {
                    this.setEnabled(true);
                }
            } else {
                // Reset hook
                unhookEntity(player, tentacle, unhookSound);
                selectedTentacle = null;
            }
        }
    }

    public static void unhookEntity(Player caster, Tentacle tentacle, SoundEvent unhookSound) {
        SoundEvent finalUnhookSound = unhookSound;
        DataVars.HOOKED.setValue(tentacle.hookedEntity, false);
        if(finalUnhookSound != null) {
            caster.playSound(finalUnhookSound);
        }
        tentacle.hookedEntity = null;
    }

    @Override
    public void tick(Player player) {
        List<Tentacle> tentacles = TentaclesEventHandler.tentacles;

        if(selectedTentacle == null) return;

        Tentacle tentacle = selectedTentacle;
        if (tentacle.hookedEntity != null && tentacle.hookedEntity.isAlive()) {
            tentacle.hookDistance = distance;
        }
    }

    @Override
    public void onScrollWheelDown(double delta) {
        distance -= 0.4;
        distance = Mth.clamp(distance, 3.0, MAX_HOOK_DISTANCE);
    }
    @Override
    public void onScrollWheelUp(double delta) {
        distance += 0.4;
        distance = Mth.clamp(distance, 3.0, MAX_HOOK_DISTANCE);
    }
    @Override
    public boolean canScroll() {
        List<Tentacle> tentacles = TentaclesEventHandler.tentacles;

        if(!tentacles.isEmpty()) {
            if(selectedTentacle == null) {
                return false;
            } else {
                Tentacle tentacle = selectedTentacle;

                return tentacle.hookedEntity == null || !tentacle.hookedEntity.isAlive()
                        ? false
                        : this.isEnabled() && tentacle.hookedEntity != null;
            }
        } else {
            return false;
        }
    }
}
