package com.totis.totisuperheroes.managment.tentacles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.totis.totisuperheroes.Constants;
import com.totis.totisuperheroes.layers3d.models.thirdperson.TexturedModel;
import com.totis.totisuperheroes.suitset.SuitSet;
import com.totis.totisuperheroes.utils.TotisEntityUtils;
import com.totis.totisuperheroes.utils.TotisMathUtils;
import com.totis.totisuperheroes.utils.TotisVectorUtils;
import com.totis.totisuperheroes.utils.render.TotisRenderUtils;
import dev.kosmx.playerAnim.core.util.Easing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@SuppressWarnings("all")
@Mod.EventBusSubscriber(modid = Constants.MOD_ID)
public class TentaclesRenderer {


    public static Vec3 lerp(Vec3 prev, Vec3 current, float t) {
        return new Vec3(prev.x + (current.x - prev.x) * (double)t, prev.y + (current.y - prev.y) * (double)t, prev.z + (current.z - prev.z) * (double)t);
    }
    private static double lerp(float progress, double start, double end) {
        return start + progress * (end - start);
    }

    //private static long animationStartTick = Minecraft.getInstance().level.getGameTime();

    @SubscribeEvent
    public static void renderEvent(RenderPlayerEvent.Post event) {
        renderTentacles(false, event.getEntity(), event.getPoseStack(), event.getMultiBufferSource(), event.getPartialTick(), event.getPackedLight());
    }



    public static void renderTentacles(boolean firstPerson, Player player, PoseStack stack, MultiBufferSource buffer, float partialTicks, int light) {
        if(TentaclesEventHandler.tentacles == null) return;
        if(TentaclesEventHandler.tentacles.isEmpty()) return;

        List<Tentacle> tentacles = TentaclesEventHandler.tentacles;

        boolean render = false;

        int segments = 16;
        float segmentLength = 1.8F;
        EntityModel clawModel = null;
        EntityModel openedClawModel = null;
        EntityModel tentacleModel = null;

        ResourceLocation tentacleTexture = new ResourceLocation(Constants.MOD_ID, "textures/entity/doctor_octopus_arm.png");
        ResourceLocation clawTexture = new ResourceLocation(Constants.MOD_ID, "textures/entity/doctor_octopus_claw.png");

        for (Tentacle tentacle : tentacles) {
            render = tentacle.extending;
        }

        if(!render) return;

        for(SuitSet suit : SuitSet.getAllSuits().values()) {
            if(suit.hasArmorOn(suit, player)) {
                segments = suit.getAbilityModelSettings().segments;
                segmentLength = suit.getAbilityModelSettings().segmentLength;

                tentacleModel = suit.getAbilityModelSettings().tentaclesModel != null && suit.getAbilityModelSettings().tentaclesModel.getLeft() != null
                        ? (EntityModel) suit.getAbilityModelSettings().tentaclesModel.getLeft()
                        : null;
                clawModel = suit.getAbilityModelSettings().tentaclesModel != null && suit.getAbilityModelSettings().tentaclesModel.getMiddle() != null
                        ? (EntityModel) suit.getAbilityModelSettings().tentaclesModel.getMiddle()
                        : null;
                openedClawModel = suit.getAbilityModelSettings().tentaclesModel != null && suit.getAbilityModelSettings().tentaclesModel.getRight() != null
                        ? (EntityModel) suit.getAbilityModelSettings().tentaclesModel.getRight()
                        : null;
            }
        }
        tentacleTexture = tentacleModel != null ? ((TexturedModel) tentacleModel).getModelTexture() : null;
        clawTexture = clawModel != null ? ((TexturedModel) clawModel).getModelTexture() : null;

        Player clientPlayer = Minecraft.getInstance().player;

        float yaw = (float) TotisMathUtils.interpolate(player.yBodyRot, player.yBodyRotO);

        stack.pushPose();

        for (int i = 0; i < tentacles.size(); i++) {
            Tentacle tentacle = tentacles.get(i);

            float PLAYER_SCALE = 1.0F;
            float scale = PLAYER_SCALE / 16.0F;

            float takingIn_OutTimer = TotisMathUtils.curve(TotisMathUtils.interpolate(tentacle.extendTimer, tentacle.prevExtendTimer));

            float forwardDistance = 0.5F;
            float crouchingDistance = 0.1F;
            float anchorTimer = 0.0F;


            // Position relative to the player
            // (the event translates the rendering to the player's position,
            // so i can't give this a world position, basically, (0,0,0) is the player's pos
            // in this context.
            Vec3 p = tentacle.offset;
            float y = !firstPerson ? 0.5F : 0;
            Vec3 startPos = new Vec3(p.x * scale, p.y * scale + y, p.z * scale); //Vec3.ZERO;
            if(player.isCrouching()) {
                startPos = startPos
                        .add(-Math.sin(Math.toRadians(yaw)) * -crouchingDistance, 0, Math.cos(Math.toRadians(yaw)) * -crouchingDistance);
            }

            boolean isDstIdle = false;
            boolean isClawOpened = false;

            Vec2 e = tentacle.destOffset;
            Vec3 idleDestPosition = TotisEntityUtils.getPosition(player)
                    .add(-Math.sin(Math.toRadians(yaw)) * forwardDistance, e.y, Math.cos(Math.toRadians(yaw)) * forwardDistance)
                    .add(Math.cos(Math.toRadians(yaw)) * e.x, 0, Math.sin(Math.toRadians(yaw)) * e.x)
                    .add(0, Mth.clamp(player.fallDistance, 0.0F, 1.5F), 0);
            Vec3 dst = idleDestPosition;
            Vec3 direction = tentacle.dir;

            Entity hookedEntity = tentacle.hookedEntity;
            if(hookedEntity != null && hookedEntity.isAlive()) {
                // Grabbing entity normal
                //dst = new Vec3(0.0, 0.0, (double)(-(Math.min(hookedEntity.getBbWidth(), hookedEntity.getBbHeight()) + tentacleWidth) / 2.0F));

                // Grabbing entity upside down
                dst = new Vec3(0, 0, hookedEntity.getBbWidth() / 4);

                dst = dst.xRot(-((float)Math.toRadians((double)player.getXRot())));
                dst = dst.yRot(-((float)Math.toRadians((double)player.getYRot())));
                dst = TotisVectorUtils.add(dst, TotisEntityUtils.getPosition(hookedEntity, partialTicks));
                isDstIdle = false;
                isClawOpened = true;
            } else {
                int ticksElapsed = 0;
                int duration = 30;
                if (tentacle.anchorPoint != null) {
                    dst = tentacle.anchorPoint;
                    try {
                        if (tentacle.anchorSide != null) {
                            double adjustmentX = 0.7;
                            double adjustmentY = 0.8; //0.8
                            double adjustmentZ = 0.7;
                            //dst = dst.add(0.5, 0.5, 0.5);
                            switch (tentacle.anchorSide) {
                                case UP:
                                    dst = dst.add(0, -0.15, 0); // Subir en Y
                                    break;
                                case DOWN:
                                    // -0.4 (a bit above of the block)
                                    dst = dst.add(0, -1.55, 0); // Bajar en Y
                                    break;
                                case NORTH:
                                    dst = dst.add(0, 0, -adjustmentZ); // Mover en Z hacia el norte
                                    break;
                                case SOUTH:
                                    dst = dst.add(0, 0, adjustmentZ); // Mover en Z hacia el sur
                                    break;
                                case WEST:
                                    dst = dst.add(-adjustmentX, 0, 0); // Mover en X hacia el oeste
                                    break;
                                case EAST:
                                    dst = dst.add(adjustmentX, 0, 0); // Mover en X hacia el este
                                    break;
                            }
                        }
                    } catch(Exception ex) {}
                    isDstIdle = false;
                    isClawOpened = true;
                } else {
                    dst = idleDestPosition;
                    isDstIdle = true;
                    isClawOpened = false;
                }
            }

            // We subtract the "playerPos" from "dest" because the final destination needs to be close to 0,
            // so doing this returns the destination position relative to the player's rendering
            dst = dst.subtract(isDstIdle ? TotisEntityUtils.getPosition(player) : TotisEntityUtils.getPosition(player, partialTicks));

            startPos = startPos.yRot(-((float) Math.toRadians((double) yaw)));

            double dist = startPos.distanceTo(dst);
            Vec3 mid = new Vec3(direction.x * (double) scale, direction.y * (double) scale, direction.z * (double) scale);
            mid = TotisMathUtils.multiply(mid, Math.max(Math.log(dist * 2.5), 1.5));
            mid = mid.yRot(-((float) Math.toRadians((double) yaw)));
            mid = TotisVectorUtils.add(startPos, mid);

            if (!tentacle.doneTakingOutTentacles && tentacle.extendTimer < 1.0F) {
                // Taking tentacles out
                if (takingIn_OutTimer < 1.0F) {
                    dst = TotisMathUtils.bez(startPos, mid, dst, takingIn_OutTimer);
                    mid = TotisMathUtils.interpolate(mid, startPos, (double) Math.min(takingIn_OutTimer * 1.25F, 1.0F));
                }
            } else {
                // Taking tentacles in
                if (takingIn_OutTimer > 0.0F) {
                    dst = TotisMathUtils.bez(startPos, mid, dst, takingIn_OutTimer);
                    mid = TotisMathUtils.interpolate(mid, startPos, (double) Math.min(takingIn_OutTimer * 1.25F, 1.0F));
                }
            }

            if(tentacleModel != null) {
                renderCurvedTentacle(tentacleModel, tentacleTexture, player, stack, buffer, light, startPos, dst, mid, segmentLength, segments);
            }

            Vec3 v0 = mid;
            Vec3 v1 = dst;

            stack.pushPose();
            stack.translate(dst.x, dst.y + 0.9, dst.z);

            if(hookedEntity != null && hookedEntity.isAlive()) {
                stack.mulPose(Axis.YP.rotationDegrees(0));
                stack.mulPose(Axis.XN.rotationDegrees(0));
            } else if(isDstIdle) {
                TotisRenderUtils.faceVec(stack, v0, v1);
                stack.mulPose(Axis.XN.rotationDegrees(90));
            } else {
                if (tentacle.anchorSide != null) {
                    switch (tentacle.anchorSide) {
                        case UP:
                            stack.mulPose(Axis.YP.rotationDegrees(0));
                            stack.mulPose(Axis.XN.rotationDegrees(0));
                            break;
                        case DOWN:
                            stack.mulPose(Axis.YP.rotationDegrees(0));
                            stack.mulPose(Axis.XN.rotationDegrees(180));
                            break;
                        case NORTH:
                            stack.mulPose(Axis.YP.rotationDegrees(0));
                            stack.mulPose(Axis.XN.rotationDegrees(90));
                            break;
                        case SOUTH:
                            stack.mulPose(Axis.YP.rotationDegrees(180));
                            stack.mulPose(Axis.XN.rotationDegrees(90));
                            break;
                        case WEST:
                            stack.mulPose(Axis.YP.rotationDegrees(90));
                            stack.mulPose(Axis.XN.rotationDegrees(90));
                            break;
                        case EAST:
                            stack.mulPose(Axis.YP.rotationDegrees(270));
                            stack.mulPose(Axis.XN.rotationDegrees(90));
                            break;
                    }
                }
            }

            if(clawModel != null) {
                renderClaw(openedClawModel != null ? (isClawOpened ? openedClawModel : clawModel) : clawModel, clawTexture, stack, buffer, light);
            }

            stack.popPose();
        }
        stack.popPose();
    }



    private static void renderCurvedTentacle(EntityModel armModel, ResourceLocation texture, Player anchor, PoseStack stack, MultiBufferSource buffer, int light, Vec3 start, Vec3 end, Vec3 control, float segLength, int segments) {
        segLength /= 16.0F;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(texture));

        stack.pushPose();
        stack.translate(0, anchor.getBbHeight() / 2, 0);

        int SEGMENTS = segments;
        Vec3[] vecs = new Vec3[SEGMENTS + 1];
        vecs[0] = start;
        int i;

        for(i = 1; i <= SEGMENTS; ++i) {
            float f = (float)i / (float)SEGMENTS;
            vecs[i] = TotisMathUtils.bez(start, control, end, f);
        }

        for (i = 1; i < vecs.length; i++) {
            Vec3 v0 = vecs[i - 1];
            Vec3 v1 = vecs[i];

            stack.pushPose();
            stack.translate(v0.x, v0.y, v0.z);

            TotisRenderUtils.faceVec(stack, v0, v1);
            stack.mulPose(Axis.XN.rotationDegrees(90F));

            float segDist = (float) v0.distanceTo(v1);
            float f = 0.0F;

            armModel.renderToBuffer(stack, consumer, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);

            // Fills the remaining holes
            while((f += segLength) <= segDist) {
                stack.translate(0.0F, -Math.min(segLength, segDist - f), 0.0F);
                armModel.renderToBuffer(stack, consumer, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }

            stack.popPose();
        }
        stack.popPose();
    }
    private static void renderClaw(EntityModel claw, ResourceLocation texture, PoseStack stack, MultiBufferSource buffer, int light) {
        stack.pushPose();

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(texture));
        claw.renderToBuffer(stack, consumer, light, OverlayTexture.NO_OVERLAY, 1,1,1,1);

        stack.popPose();
    }
}
