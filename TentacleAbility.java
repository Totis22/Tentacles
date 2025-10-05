package com.totis.totisuperheroes.powers.tentacles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.totis.totisuperheroes.Constants;
import com.totis.totisuperheroes.Main;
import com.totis.totisuperheroes.managment.tentacles.Tentacle;
import com.totis.totisuperheroes.managment.tentacles.TentaclesEventHandler;
import com.totis.totisuperheroes.managment.tentacles.TentaclesRenderer;
import com.totis.totisuperheroes.powers.helpers.ModuleToggle;
import com.totis.totisuperheroes.powers.helpers.overlay.IconInformation;
import com.totis.totisuperheroes.powers.props.SuitsetApplicableAbility;
import com.totis.totisuperheroes.suitset.SuitSet;
import com.totis.totisuperheroes.utils.DataVars;
import com.totis.totisuperheroes.utils.TotisSoundUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.function.Predicate;

@SuppressWarnings("all")
@Mod.EventBusSubscriber(modid = Constants.MOD_ID)
public class TentacleAbility extends ModuleToggle implements SuitsetApplicableAbility {

    public static boolean working = false;
    public static boolean climbing = false;
    private static boolean wasClimbing = false;
    private static boolean wasEnoughAnchored = false;
    private static int reattachCooldown = 0;

    private boolean couldMayFly = false;
    private float prevFlySpeed = 0F;

    public TentacleAbility() {
        super("Toggle Tentacles", "Takes out tentacles from the player");
    }

    @Override
    public boolean canUse() {
        return mc != null && mc.player != null && DataVars.TENTACLES.getValue(mc.player);
    }

    @Override
    public IconInformation drawIcon() {
        IconInformation info = new IconInformation();
        info.setWIPIcon();
        return info;
    }

    float y = 0.0F;
    float x = 0;
    @Override
    public void onToggled() {
        Player player = mc.player;
        Level level = player.level();

        working = !working;

        SoundEvent takeOut = null, takeIn = null;
        for(SuitSet suit : SuitSet.getAllSuits().values()) {
            if (suit.hasArmorOn(suit, player)) {
                takeOut = suit.getAbilityModelSettings().takeOutInSounds != null
                        && suit.getAbilityModelSettings().takeOutInSounds.getLeft() != null
                        ? suit.getAbilityModelSettings().takeOutInSounds.getLeft()
                        : null;
                takeIn = suit.getAbilityModelSettings().takeOutInSounds != null
                        && suit.getAbilityModelSettings().takeOutInSounds.getRight() != null
                        ? suit.getAbilityModelSettings().takeOutInSounds.getRight()
                        : null;
            }
        }
        if(takeOut != null && takeIn != null) {
            if(working) {
                TotisSoundUtils.playSound(player, takeOut);
            } else {
                TotisSoundUtils.playSound(player, takeIn);
            }
        }

        if(!working) {
            player.getAbilities().setFlyingSpeed(this.prevFlySpeed);
            player.getAbilities().mayfly =
                    player.isCreative() || player.isSpectator()
                            ? true
                            : false;
            player.getAbilities().flying = false;
            this.prevFlySpeed = 0F;
            this.couldMayFly = false;
            climbing = false;
            wasClimbing = false;
            wasEnoughAnchored = false;
            reattachCooldown = 0;
            if(TentaclesEventHandler.tentacles != null && !TentaclesEventHandler.tentacles.isEmpty()) {
                SoundEvent unhookSound = null;
                for(SuitSet suit : SuitSet.getAllSuits().values()) {
                    if (suit.hasArmorOn(suit, player)) {
                        unhookSound = suit.getAbilityModelSettings().hookUnhookSounds != null
                                && suit.getAbilityModelSettings().hookUnhookSounds.getRight() != null
                                ? suit.getAbilityModelSettings().hookUnhookSounds.getRight()
                                : null;
                    }
                }

                List<Tentacle> tentacles = TentaclesEventHandler.tentacles;

                if(TentacleGrabAbility.selectedTentacle == null) return;

                Tentacle tentacle = TentacleGrabAbility.selectedTentacle;
                if(tentacle.hookedEntity != null) {
                    TentacleGrabAbility.unhookEntity(player, tentacle, unhookSound);
                    if(Main.INSTANCE.powersManager.getModuleByClass(TentacleGrabAbility.class) != null) {
                        Main.INSTANCE.powersManager.getModuleByClass(TentacleGrabAbility.class).setEnabled(false);
                    }
                }
            }
        } else {
            this.couldMayFly = player.getAbilities().mayfly;
            this.prevFlySpeed = player.getAbilities().getFlyingSpeed();
            player.getAbilities().mayfly = true;
        }
    }

    @Override
    public void tick(Player player) {
        if(working) {
            if(TentaclesEventHandler.tentacles == null || TentaclesEventHandler.tentacles.isEmpty()) return;

            player.getAbilities().mayfly = true;

            List<Tentacle> tentacles = TentaclesEventHandler.tentacles;
            boolean lift = player.getAbilities().flying;
            boolean enoughAnchored = count(player, tentacles, Tentacle::isAnchored) >= tentacles.size() - 1;
            boolean isFalling = !player.onGround() && player.getDeltaMovement().y < 0;

            climbing = lift;

            // Auto-reattach------------------------------
            /*if(isFalling && !climbing && !enoughAnchored) {
                // Attempt to reattach tentacles
                for (Tentacle tentacle : tentacles) {
                    if (!tentacle.isAnchored()) {
                        tentacle.tryAnchorTentacle(player, tentacle.getAnchorSource(player));
                    }
                }

                // Check if we've reattached enough tentacles
                if (count(player, tentacles, Tentacle::isAnchored) >= tentacles.size() - 1) {
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                }
            }*/
            // Auto-reattach----------------------------------

            if ((climbing && !wasClimbing) || (enoughAnchored && !wasEnoughAnchored)) {
                // Player just started climbing, enable flying
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                reattachCooldown = 0;
            } else if ((!climbing && wasClimbing) || (!enoughAnchored && wasEnoughAnchored)) {
                // Player just stopped climbing, disable flying
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                reattachCooldown = 10;
            }

            ////////////////

            wasClimbing = climbing;
            wasEnoughAnchored = enoughAnchored;
        }
    }


    public static int count(Player entity, List<Tentacle> list, Predicate<Tentacle> p) {
        return list.stream().mapToInt(t -> {
            return t instanceof Tentacle && p.test((Tentacle)t) ? 1 : 0;
        }).sum();
    }

    // This is called at "LevelRenderer.renderLevel()"
    @Override
    public void firstPersonRender(AbstractClientPlayer player, float yaw, float tickDelta, Camera camera, PoseStack stack, MultiBufferSource buffer, int light) {
        stack.pushPose();
        stack.translate(0, -1.6, 0);
        TentaclesRenderer.renderTentacles(true, player, stack, buffer, tickDelta, light);
        stack.popPose();
    }

    @Override
    public void apply(Player player) {
        DataVars.TENTACLES.setValue(player, true);
    }
    @Override
    public void remove(Player player) {
        setEnabled(false);
        DataVars.TENTACLES.setValue(player, false);
    }
    @Override
    public boolean isApplied(Player player) {
        return DataVars.TENTACLES.getValue(player);
    }
    @Override
    public String getUniqueId() {
        return "tentacles";
    }
}
