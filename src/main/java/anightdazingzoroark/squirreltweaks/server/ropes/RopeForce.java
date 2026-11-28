package anightdazingzoroark.squirreltweaks.server.ropes;

import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipData;
import valkyrienwarfare.api.IShipForces;
import valkyrienwarfare.api.IShipForcesInducer;
import valkyrienwarfare.api.TransformType;

import java.util.List;

public class RopeForce implements IShipForcesInducer {
    @Nullable
    public volatile State state;
    @Nullable
    private State firstState;
    @Nullable
    private State secondState;
    private double firstElapsed;
    private double secondElapsed;

    @NotNull
    public static Vec3d pointVelocity(@NotNull IPhysicsEntity ship, @NotNull Vec3d position) {
        IShipData data = ship.getShipData();
        Vector3dc center = data.getCenterOfMass();
        Vec3d worldCenter = ship.transformVector(new Vec3d(center.x(), center.y(), center.z()), TransformType.SUBSPACE_TO_GLOBAL);
        Vector3dc linear = data.getLinearVelocity();
        Vector3dc angular = data.getAngularVelocity();
        return new Vec3d(linear.x(), linear.y(), linear.z())
            .add(new Vec3d(angular.x(), angular.y(), angular.z()).crossProduct(position.subtract(worldCenter)));
    }

    @NotNull
    public static Vec3d tension(
        @NotNull Vec3d delta, @NotNull Vec3d relativeVelocity, double length,
        double stiffness, double inverseMass, double timeStep, double maximumForce
    ) {
        double distance = delta.length();
        if (distance <= length || distance < 0.000001 || inverseMass <= 0) return Vec3d.ZERO;
        Vec3d direction = delta.scale(1 / distance);
        double damping = 2 * Math.sqrt(stiffness / inverseMass);
        double force = (stiffness * (distance - length) + damping * relativeVelocity.dotProduct(direction))
            / (1 + damping * timeStep * inverseMass + stiffness * timeStep * timeStep * inverseMass);
        return direction.scale(Math.clamp(force, 0, maximumForce));
    }

    @Override
    public void applyForces(@NotNull IShipForces forces) {
        State current = this.state;
        if (current == null) return;
        IPhysicsEntity ship = forces.getShip();
        Endpoint own;
        Endpoint other;
        double elapsed;
        if (ship == current.first.ship) {
            own = current.first;
            other = current.second;
            if (this.firstState != current) {
                this.firstState = current;
                this.firstElapsed = 0;
            }
            elapsed = this.firstElapsed;
            this.firstElapsed += forces.getTimeStepSeconds();
        }
        else if (ship == current.second.ship) {
            own = current.second;
            other = current.first;
            if (this.secondState != current) {
                this.secondState = current;
                this.secondElapsed = 0;
            }
            elapsed = this.secondElapsed;
            this.secondElapsed += forces.getTimeStepSeconds();
        }
        else return;
        if (own.ship == other.ship) return;

        Vec3d position = ship.transformVector(own.localPosition, TransformType.SUBSPACE_TO_GLOBAL);
        Vec3d target;
        Vec3d targetVelocity;
        if (other.ship != null) {
            target = other.ship.transformVector(other.localPosition, TransformType.SUBSPACE_TO_GLOBAL);
            targetVelocity = pointVelocity(other.ship, target);
        }
        else {
            target = other.position.add(other.velocity.scale(elapsed));
            targetVelocity = other.velocity;
        }
        Vec3d delta = target.subtract(position);
        Vec3d relativeVelocity = targetVelocity.subtract(pointVelocity(ship, position));
        if (!current.contacts.isEmpty()) {
            Vec3d near;
            Vec3d far;
            if (own == current.first) {
                near = current.contacts.getFirst();
                far = current.contacts.getLast();
            }
            else {
                near = current.contacts.getLast();
                far = current.contacts.getFirst();
            }
            double distance = position.distanceTo(near) + target.distanceTo(far);
            for (int point = 1; point < current.contacts.size(); point++) {
                distance += current.contacts.get(point - 1).distanceTo(current.contacts.get(point));
            }
            Vec3d direction = near.subtract(position).normalize();
            double speed = targetVelocity.dotProduct(target.subtract(far).normalize()) - pointVelocity(ship, position).dotProduct(direction);
            delta = direction.scale(distance);
            relativeVelocity = direction.scale(speed);
        }
        Vec3d force = tension(
            delta, relativeVelocity,
            current.length, current.stiffness, own.inverseMass + other.inverseMass,
            forces.getTimeStepSeconds(), current.maximumForce
        );
        forces.applyWorldForceAtShipPosition(force, own.localPosition);
        if (own.inverseMass > 0 && other.ship != null && other.inverseMass > 0 && force.y < 0 && current.gravityY < 0) {
            double weight = -current.gravityY / other.inverseMass;
            forces.applyWorldForceAtShipPosition(new Vec3d(0, Math.min(-force.y, weight), 0), own.localPosition);
        }
    }

    public record Endpoint(
        @Nullable IPhysicsEntity ship, @NotNull Vec3d localPosition,
        @NotNull Vec3d position, @NotNull Vec3d velocity, double inverseMass
    ) {}

    public record State(@NotNull Endpoint first, @NotNull Endpoint second, double length, double stiffness, double maximumForce, double gravityY, @NotNull List<Vec3d> contacts) {}
}
