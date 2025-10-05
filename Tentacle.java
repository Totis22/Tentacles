package com.totis.totisuperheroes.managment.tentacles;

import com.totis.totisuperheroes.Main;
import com.totis.totisuperheroes.network.ModMessages;
import com.totis.totisuperheroes.network.TentacleGrabEntity2S;
import com.totis.totisuperheroes.powers.tentacles.TentacleAbility;
import com.totis.totisuperheroes.suitset.SuitSet;
import com.totis.totisuperheroes.utils.SHUtils;
import com.totis.totisuperheroes.utils.TotisSoundUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

@SuppressWarnings("all")
public class Tentacle {

    public Vec3 offset;
    public Vec2 destOffset;
    public Vec3 dir;


    public double hookDistance;
    public LivingEntity hookedEntity = null;
    public boolean extending = false;
    public float extendTimer = 0.0F;
    public float prevExtendTimer = 0.0F;
    private Vec3 idleOffset;
    private int[] zones;
    public float climbRange;
    private float climbTolerance;
    public Vec3 anchorDir;


    protected long animationStartTick;
    protected final int animationDurationTicks = 20;
    public Vec3 prevAnchorPoint = null;
    public Vec3 anchorPoint = null;
    private int anchorCooldown;
    public int anchorX;
    public int anchorY;
    public int anchorZ;
    public Direction anchorSide = null;
    private boolean anchorSet;
    private double casterPrevX;
    private double casterPrevY;
    private double casterPrevZ;
    public float grabTimer;
    public float prevGrabTimer;
    public float strikeTimer;
    public float prevStrikeTimer;
    public float anchorTimer;
    public float prevAnchorTimer;

    public boolean isMoving = false;
    public int moveProgressReset = 0;
    private Random random = new Random();

    // Los 3 valores del constructor solo son para el renderizado, ignóralos
    public Tentacle(Vec3 bodyOffset, Vec2 destOffset, Vec3 dir) {
        this.idleOffset = new Vec3(0,0,0);
        this.anchorDir = new Vec3(0,0,0);
        this.prevAnchorPoint = null;
        this.anchorPoint = null;
        this.zones = new int[]{0,0,0};
        this.climbRange = 8.0F;
        this.climbTolerance = 9.5F;

        this.offset = bodyOffset;
        this.destOffset = destOffset;
        this.dir = dir;
    }


    private Player getCaster() {
        return Minecraft.getInstance().player;
    }

    public static Vec3 getYawOffset(LivingEntity entity, double xOffset, double yOffset, double zOffset, float partialTicks) {
        Vec3 offset = new Vec3(xOffset, yOffset, zOffset);
        offset = offset.yRot(-(entity.getYRot() - (entity.getYRot() - entity.yRotO) * partialTicks) * 3.1415927F / 180.0F);
        return partialTicks == 1.0F ? new Vec3(entity.getX() + offset.x, entity.getY() + getOffset(entity) + offset.y, entity.getZ() + offset.z) : entity.getPosition(partialTicks).add(offset.x, offset.y + getOffset(entity), offset.z);
    }
    public static double getOffset(LivingEntity entity) {
        return entity.getEyeHeight();
    }


    public boolean doneTakingOutTentacles = false;


    public void onDisabled() {
        doneTakingOutTentacles = false;
        this.moveProgressReset = 0;

        this.extendTimer = SHUtils.incr(this.extendTimer, 10.0F, false, true);

        if(this.extendTimer == 0.0F) {
            this.extending = false;
        }
    }

    public void update() {
        boolean working = TentacleAbility.working;
        boolean climbing = TentacleAbility.climbing;
        Level level = Minecraft.getInstance().player.level();

        this.prevExtendTimer = this.extendTimer;
        this.prevAnchorPoint = this.anchorPoint;
        this.prevGrabTimer = this.grabTimer;
        this.prevStrikeTimer = this.strikeTimer;
        this.prevAnchorTimer = this.anchorTimer;

        Player caster = getCaster();
        if(caster != null) {
            if (this.anchorCooldown > 0 && --this.anchorCooldown == 0 && this.anchorSet) {
                this.anchorSet = false;
            }

            Vec3 v = getYawOffset(caster, this.idleOffset.x, this.idleOffset.y, this.idleOffset.z, 1.0F);

            if(anchorPointChanged()) {
                if (this.anchorTimer < 1.0F) {
                    this.anchorTimer += 0.1F;
                }
            } else if (this.anchorTimer > 0.0F) {
                this.anchorTimer -= 0.1F;
            }

            hookEntity();

            Vec3 src = this.getAnchorSource(caster);

            if(working && climbing) {
                this.tryAnchorTentacle(caster, src);
            } else {
                this.setAnchorPoint(null);
            }

            if (working && !doneTakingOutTentacles && this.extendTimer < 1.0F) {
                // Take out the tentacles once
                this.extendTimer = SHUtils.incr(this.extendTimer, 10.0F, true);
                this.extending = true;

                if (this.extendTimer >= 1.0F) {
                    this.extendTimer = 1.0F;
                    doneTakingOutTentacles = true;
                }
            }

            this.grabTimer = Mth.clamp(this.grabTimer, 0.0F, 1.0F);
            this.strikeTimer = Mth.clamp(this.strikeTimer, 0.0F, 1.0F);
            this.anchorTimer = Mth.clamp(this.anchorTimer, 0.0F, 1.0F);
            this.casterPrevX = caster.getX();
            this.casterPrevY = caster.getY();
            this.casterPrevZ = caster.getZ();
        }
    }

    public Vec3 getAnchorSource(Player caster) {
        float f;
        float f1;
        Vec3 src = centerOf(caster);
        f = this.climbTolerance * climbTolerance;
        f1 = 6.0F;
        src = new Vec3(
                src.x + (caster.getX() - this.casterPrevX) * (double)f1,
                src.y + (caster.getY() - this.casterPrevY) * (double)f1 / 2.0,
                src.z + (caster.getZ() - this.casterPrevZ) * (double)f1);
        return src;
    }

    public void tryAnchorTentacle(Player caster, Vec3 src) {
        float f = this.climbTolerance * climbTolerance;

        if ((this.anchorPoint == null) || (this.isAnchored() && Math.floor(this.anchorPoint.distanceToSqr(src)) > (double)f && Math.floor(this.anchorPoint.distanceToSqr(centerOf(caster))) > (double) f)) {
            Vec3 mop = this.findAnchorPoint(src, this.climbRange);
            if (mop != null) {
                this.setAnchorPoint(mop);
            } else {
                this.setAnchorPoint(null);
            }
        }

        if (this.anchorPoint != null && this.prevAnchorPoint != null && !this.anchorPoint.equals(this.prevAnchorPoint)) {
            this.isMoving = true;
            this.moveProgressReset = 0;
        }
    }

    private void hookEntity() {
        if(this.hookedEntity != null) {
            if(!this.hookedEntity.isAlive()) {
                this.hookedEntity = null;
            } else {
                ModMessages.sendToServer(new TentacleGrabEntity2S(hookedEntity.getId(), this.hookDistance));
            }
        }
    }

    public boolean anchorPointChanged() {
        return this.anchorPoint != null && this.prevAnchorPoint != null && !this.anchorPoint.equals(this.prevAnchorPoint);
    }

    public boolean isAvailable() {
        return this.anchorCooldown == 0;
    }
    private Vec3 centerOf(Entity caster) {
        return new Vec3(caster.getX(), caster.getBoundingBox().minY + (double) (caster.getBbHeight() / 2.0F), caster.getZ());
    }
    public static boolean equal(Vec3 vec3, Vec3 vec31) {
        if (vec3 == vec31) {
            return true;
        } else if (vec3 != null && vec31 != null) {
            return vec3.x == vec31.x && vec3.y == vec31.y && vec3.z == vec31.z;
        } else {
            return false;
        }
    }


    public boolean isAnchored() {
        return this.hookedEntity == null && this.anchorPoint != null;
    }

    public void setAnchorPoint(Vec3 vec3, Direction side) {
        if (side != this.anchorSide || !equal(vec3, this.anchorPoint)) {
            if (this.anchorPoint != null) {
                this.anchorCooldown = 3;
            }

            this.anchorPoint = vec3;
            this.anchorSide = side;
            this.anchorSet = vec3 != null;

            SoundEvent anchorSound = null, unanchorSound = null;
            for(SuitSet suit : SuitSet.getAllSuits().values()) {
                if (suit.hasArmorOn(suit, getCaster())) {
                    anchorSound = suit.getAbilityModelSettings().anchorUnanchorSounds != null
                            && suit.getAbilityModelSettings().anchorUnanchorSounds.getLeft() != null
                            ? suit.getAbilityModelSettings().anchorUnanchorSounds.getLeft()
                            : null;
                    unanchorSound = suit.getAbilityModelSettings().anchorUnanchorSounds != null
                            && suit.getAbilityModelSettings().anchorUnanchorSounds.getRight() != null
                            ? suit.getAbilityModelSettings().anchorUnanchorSounds.getRight()
                            : null;
                }
            }
            if(anchorSound != null && unanchorSound != null) {
                try {
                    if(true) { //anchorCooldown == 0
                        TotisSoundUtils.playSound(getCaster(), vec3 == null ? unanchorSound : anchorSound);
                    }
                } catch (Exception e) {}
            }
        }
    }

    public void setAnchorPoint(Vec3 mop) {
        Vec3 vec3 = null;
        Vec3 playerPos = this.getCaster().position();
        Direction side = null;
        if(mop != null) {
            vec3 = mop;
            BlockPos blockPos = new BlockPos(Mth.floor(mop.x), Mth.floor(mop.y), Mth.floor(mop.z));
            side = convert(playerPos, blockPos);
            this.anchorX = (int) mop.x;
            this.anchorY = (int) mop.y;
            this.anchorZ = (int) mop.z;
            this.animationStartTick = Minecraft.getInstance().level.getGameTime();
        } else {
            this.anchorX = this.anchorY = this.anchorZ = 0;
        }
        this.setAnchorPoint(vec3, side);
    }

    private Direction convert(Vec3 playerPos, BlockPos blockPos) {
        Vec3 blockVec = new Vec3(blockPos.getX(), blockPos.getY(), blockPos.getZ());

        Vec3 diff = playerPos.subtract(blockVec);

        double absDx = Math.abs(diff.x);
        double absDy = Math.abs(diff.y);
        double absDz = Math.abs(diff.z);

        if (absDx > absDy && absDx > absDz) {
            return diff.x > 0 ? Direction.EAST : Direction.WEST;
        } else if (absDz > absDy) {
            return diff.z > 0 ? Direction.SOUTH : Direction.NORTH;
        } else {
            return diff.y > 0 ? Direction.UP : Direction.DOWN;
        }
    }

    public Vec3 findAnchorPoint(Vec3 src, float radius) {
        // Fixed tentacles changing anchor point quickly
        List<Vec3> list = collect(src, radius);
        if (!list.isEmpty()) {
            Vec3 p = new Vec3(
                    (double) ((float) this.zones[0] * radius),
                    (double) ((float) this.zones[1] * radius),
                    (double) ((float) this.zones[2] * radius)
            );
            p = p.yRot(-getCaster().getYRot() * 3.1415927F / 180.0F);
            p = new Vec3(p.x + src.x, p.y + src.y, p.z + src.z);
            Vec3 finalP = p;

            list.removeIf(pos -> getCaster().level().getBlockState(new BlockPos(Mth.floor(pos.x), Mth.floor(pos.y), Mth.floor(pos.z))).isAir());

            list.sort(Comparator.comparingDouble(t -> {
                return t.distanceTo(finalP);
            }));

            if(list.size() <= 0) {
                return null;
            } else {
                Vec3 newAnchorPoint = list.get(Mth.floor((float) this.random.nextInt(list.size()) * this.random.nextFloat() * this.random.nextFloat() * this.random.nextFloat()));
                return newAnchorPoint;
            }
        } else {
            return null;
        }
    }

    public List<Vec3> collect(Vec3 src, float radius) {
        Level level = Minecraft.getInstance().player.level();
        List<Vec3> list = new ArrayList<>();
        int x = Mth.floor(src.x);
        int y = Mth.floor(src.y);
        int z = Mth.floor(src.z);
        int r = Mth.floor((double) radius);

        for(int i = -r; i <= r; ++i) {
            for(int j = -r; j <= r; ++j) {
                for(int k = -r; k <= r; ++k) {
                    if (!level.getBlockState(new BlockPos(x + i, y + j, z + k)).isAir()) {
                        Vec3 mop = level.clip(new ClipContext(new Vec3(src.x,src.y,src.z), new Vec3((double)(x + i) + 0.5, (double)(y + j) + 0.5, (double)(z + k) + 0.5), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, null)).getLocation();
                        if (mop != null) {
                            list.add(mop);
                        }
                    }
                }
            }
        }
        return list;
    }
}
