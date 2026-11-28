package anightdazingzoroark.squirreltweaks.server.ropes;

import net.minecraft.util.EnumFacing;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

//simulate rope segment physics
public class RopeSimulation {
    @Nullable
    public UUID link;
    public Vec3d[] positions = new Vec3d[0];
    public Vec3d[] previous = new Vec3d[0];
    public Vec3d[] sent = new Vec3d[0];
    public boolean touchingTerrain;
    public NBTTagCompound received = new NBTTagCompound();
    public long receivedTick;

    public void advance(
        @NotNull UUID link, @NotNull World world,
        @NotNull Vec3d start, @NotNull Vec3d end, double length, @NotNull Vec3d gravity
    ) {
        int segments = Math.max(4, (int) Math.ceil(length * 4));
        if (!link.equals(this.link) || this.positions.length != segments + 1) {
            Vec3d[] old = this.positions;
            boolean preserve = link.equals(this.link) && old.length > 1;
            this.positions = new Vec3d[segments + 1];
            for (int point = 0; point <= segments; point++) {
                double t = point / (double) segments;
                if (preserve) {
                    double index = t * (old.length - 1);
                    int before = Math.min((int) index, old.length - 2);
                    this.positions[point] = old[before].add(old[before + 1].subtract(old[before]).scale(index - before));
                }
                else this.positions[point] = start.add(end.subtract(start).scale(t));
            }
            this.previous = this.positions.clone();
            this.sent = new Vec3d[0];
            this.link = link;
        }

        Vec3d oldStart = this.positions[0];
        Vec3d oldEnd = this.positions[segments];
        Set<BlockPos> queried = new HashSet<>();
        Set<AxisAlignedBB> colliders = new LinkedHashSet<>();
        this.touchingTerrain = false;
        double segmentLength = Math.max(length, start.distanceTo(end)) / segments;
        for (int step = 1; step <= 4; step++) {
            Vec3d[] before = this.positions.clone();
            this.positions[0] = oldStart.add(start.subtract(oldStart).scale(step / 4D));
            this.positions[segments] = oldEnd.add(end.subtract(oldEnd).scale(step / 4D));
            for (int point = 1; point < segments; point++) {
                Vec3d position = this.positions[point];
                this.positions[point] = position.add(position.subtract(this.previous[point]).scale(0.99)).add(gravity.scale(0.0125 * 0.0125));
                this.previous[point] = position;
            }

            for (int point = 0; point < segments; point++) {
                Vec3d a = before[point];
                Vec3d b = this.positions[point + 1];
                int samples = Math.max(1, (int) Math.ceil(a.distanceTo(b) * 2));
                for (int sample = 0; sample <= samples; sample++) {
                    BlockPos pos = new BlockPos(a.add(b.subtract(a).scale(sample / (double) samples)));
                    if (!queried.add(pos) || !world.isBlockLoaded(pos)) continue;
                    for (AxisAlignedBB box : world.getCollisionBoxes(null, new AxisAlignedBB(pos).grow(0.25))) {
                        AxisAlignedBB expanded = box.grow(0.14);
                        if (!expanded.contains(start) && !expanded.contains(end)) colliders.add(expanded);
                    }
                }
            }

            for (int iteration = 0; iteration < 12; iteration++) {
                for (int point = 0; point < segments; point++) {
                    int index = iteration % 2 == 0 ? point : segments - point - 1;
                    Vec3d a = this.positions[index];
                    Vec3d b = this.positions[index + 1];
                    Vec3d delta = b.subtract(a);
                    double distance = delta.length();
                    if (distance <= segmentLength || distance < 0.000001) continue;
                    double firstWeight = index == 0 ? 0 : 1;
                    double secondWeight = index + 1 == segments ? 0 : 1;
                    Vec3d correction = delta.scale((distance - segmentLength) / (distance * (firstWeight + secondWeight)));
                    this.positions[index] = a.add(correction.scale(firstWeight));
                    this.positions[index + 1] = b.subtract(correction.scale(secondWeight));
                }
                if (colliders.isEmpty()) continue;
                for (int point = 1; point < segments; point++) {
                    Vec3d position = this.positions[point];
                    Vec3d corrected = this.collide(before[point], position, colliders);
                    if (corrected.squareDistanceTo(position) > 0.0000000001) this.touchingTerrain = true;
                    this.positions[point] = corrected;
                }
                for (int point = 0; point < segments; point++) {
                    Vec3d a = this.positions[point];
                    Vec3d b = this.positions[point + 1];
                    int samples = Math.max(2, (int) Math.ceil(a.distanceTo(b) * 8));
                    for (int sample = 1; sample < samples; sample++) {
                        double t = sample / (double) samples;
                        a = this.positions[point];
                        b = this.positions[point + 1];
                        Vec3d position = a.add(b.subtract(a).scale(t));
                        Vec3d oldPosition = before[point].add(before[point + 1].subtract(before[point]).scale(t));
                        Vec3d corrected = this.collide(oldPosition, position, colliders);
                        Vec3d correction = corrected.subtract(position);
                        if (correction.lengthSquared() < 0.0000000001) continue;
                        this.touchingTerrain = true;
                        double firstWeight = point == 0 ? 0 : 1 - t;
                        double secondWeight = point + 1 == segments ? 0 : t;
                        double weight = firstWeight * firstWeight + secondWeight * secondWeight;
                        this.positions[point] = this.positions[point].add(correction.scale(firstWeight / weight));
                        this.positions[point + 1] = this.positions[point + 1].add(correction.scale(secondWeight / weight));
                    }
                }
            }
        }
        this.previous[0] = start;
        this.previous[segments] = end;
    }

    @NotNull
    private Vec3d collide(@NotNull Vec3d from, @NotNull Vec3d position, @NotNull Set<AxisAlignedBB> colliders) {
        for (AxisAlignedBB box : colliders) {
            RayTraceResult hit = box.calculateIntercept(from, position);
            if (!box.contains(from) && hit != null) {
                Vec3d normal = new Vec3d(hit.sideHit.getDirectionVec());
                Vec3d remaining = position.subtract(hit.hitVec);
                position = hit.hitVec.add(normal.scale(0.00001)).add(remaining.subtract(normal.scale(Math.min(0, remaining.dotProduct(normal)))));
            }
            if (!box.contains(position)) continue;
            EnumFacing face = EnumFacing.UP;
            double nearest = box.maxY - position.y;
            for (EnumFacing candidate : EnumFacing.values()) {
                double distance = switch (candidate) {
                    case UP -> box.maxY - position.y;
                    case DOWN -> position.y - box.minY;
                    case NORTH -> position.z - box.minZ;
                    case SOUTH -> box.maxZ - position.z;
                    case WEST -> position.x - box.minX;
                    case EAST -> box.maxX - position.x;
                };
                if (distance < nearest) {
                    nearest = distance;
                    face = candidate;
                }
            }
            position = position.add(new Vec3d(face.getDirectionVec()).scale(nearest + 0.00001));
        }
        return position;
    }
}
