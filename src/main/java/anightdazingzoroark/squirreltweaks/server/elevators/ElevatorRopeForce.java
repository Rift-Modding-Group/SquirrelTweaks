package anightdazingzoroark.squirreltweaks.server.elevators;

import anightdazingzoroark.squirreltweaks.server.ropes.RopeForce;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipForces;
import valkyrienwarfare.api.IShipForcesInducer;
import valkyrienwarfare.api.TransformType;

import java.util.function.BooleanSupplier;

public class ElevatorRopeForce implements IShipForcesInducer {
    public static final double TORSION_FREQUENCY = 2.5;
    public static final double TORSION_DAMPING_RATIO = 0.8;
    public static final double MAX_TORSION_ANGULAR_ACCEL = 12.0;
    public static final double LEVEL_FREQUENCY = 16.0;
    public static final double LEVEL_DAMPING_RATIO = 1.0;
    public static final double MAX_LEVEL_ANGULAR_ACCEL = 60.0;

    @Nullable
    public volatile State state;
    @NotNull
    public BooleanSupplier invalid = () -> false;
    public volatile boolean twistInitialized;
    public volatile double twistAngle;
    private double trackedTwist;
    private double lastMeasuredTwist;
    @Nullable
    private State pulleyState;
    @Nullable
    private State elevatorState;
    private double pulleyElapsed;
    private double elevatorElapsed;

    @NotNull
    public static Vec3d tension(
        @NotNull Vec3d delta, @NotNull Vec3d relativeVelocity,
        double length, double reelRate, double stiffness, double inverseMass, double timeStep
    ) {
        double distance = Math.sqrt(delta.x * delta.x + delta.y * delta.y + delta.z * delta.z);
        if (distance <= length || distance < 0.000001 || inverseMass <= 0) return Vec3d.ZERO;
        Vec3d direction = delta.scale(1 / distance);
        double damping = 2 * Math.sqrt(stiffness / inverseMass);
        double stretchRate = relativeVelocity.dotProduct(direction) - reelRate;
        double force = (stiffness * (distance - length) + damping * stretchRate)
            / (1 + damping * timeStep * inverseMass + stiffness * timeStep * timeStep * inverseMass);
        return direction.scale(Math.max(0, force));
    }

    public static double torsionTorque(double twistAngle, double angularRate, double inertia, double timeStep) {
        if (inertia <= 0 || timeStep <= 0) return 0;
        double stiffness = inertia * TORSION_FREQUENCY * TORSION_FREQUENCY;
        double damping = 2 * TORSION_DAMPING_RATIO * inertia * TORSION_FREQUENCY;
        double torque = -(stiffness * twistAngle + damping * angularRate)
            / (1 + (damping * timeStep + stiffness * timeStep * timeStep) / inertia);
        double maxTorque = inertia * MAX_TORSION_ANGULAR_ACCEL;
        return Math.clamp(torque, -maxTorque, maxTorque);
    }

    @NotNull
    public static Vec3d levelingTorque(
        @NotNull Vec3d elevatorUp, @NotNull Vector3dc angularVelocity, double inertia, double timeStep
    ) {
        if (inertia <= 0 || timeStep <= 0) return Vec3d.ZERO;
        double upLength = Math.sqrt(
            elevatorUp.x * elevatorUp.x + elevatorUp.y * elevatorUp.y + elevatorUp.z * elevatorUp.z
        );
        if (upLength < 0.000001) return Vec3d.ZERO;

        double ux = elevatorUp.x / upLength;
        double uy = elevatorUp.y / upLength;
        double uz = elevatorUp.z / upLength;
        double sinTilt = Math.hypot(ux, uz);
        double errorX;
        double errorZ;
        if (sinTilt >= 0.000001) {
            double scale = Math.atan2(sinTilt, uy) / sinTilt;
            errorX = -uz * scale;
            errorZ = ux * scale;
        }
        else if (uy < 0) {
            errorX = Math.PI;
            errorZ = 0;
        }
        else {
            errorX = 0;
            errorZ = 0;
        }

        double stiffness = inertia * LEVEL_FREQUENCY * LEVEL_FREQUENCY;
        double damping = 2 * LEVEL_DAMPING_RATIO * inertia * LEVEL_FREQUENCY;
        double denominator = 1 + (damping * timeStep + stiffness * timeStep * timeStep) / inertia;
        double torqueX = (stiffness * errorX - damping * angularVelocity.x()) / denominator;
        double torqueZ = (stiffness * errorZ - damping * angularVelocity.z()) / denominator;
        double torqueMagnitude = Math.hypot(torqueX, torqueZ);
        if (torqueMagnitude < 0.000001) return Vec3d.ZERO;
        double maxTorque = inertia * MAX_LEVEL_ANGULAR_ACCEL;
        if (torqueMagnitude > maxTorque) {
            double clampScale = maxTorque / torqueMagnitude;
            torqueX *= clampScale;
            torqueZ *= clampScale;
        }
        return new Vec3d(torqueX, 0, torqueZ);
    }

    @Override
    public void applyForces(@NotNull IShipForces forces) {
        State current = this.state;
        if (current == null || this.invalid.getAsBoolean()) return;
        IPhysicsEntity ship = forces.getShip();
        RopeForce.Endpoint own;
        RopeForce.Endpoint other;
        double elapsed;
        if (ship == current.elevator.ship()) {
            own = current.elevator;
            other = current.pulley;
            if (this.elevatorState != current) {
                this.elevatorState = current;
                this.elevatorElapsed = 0;
            }
            elapsed = this.elevatorElapsed;
            this.elevatorElapsed += forces.getTimeStepSeconds();
        }
        else if (ship == current.pulley.ship()) {
            own = current.pulley;
            other = current.elevator;
            if (this.pulleyState != current) {
                this.pulleyState = current;
                this.pulleyElapsed = 0;
            }
            elapsed = this.pulleyElapsed;
            this.pulleyElapsed += forces.getTimeStepSeconds();
        }
        else return;
        if (own.ship() == other.ship()) return;

        Vec3d position = ship.transformVector(own.localPosition(), TransformType.SUBSPACE_TO_GLOBAL);
        Vec3d target;
        Vec3d targetVelocity;
        if (other.ship() != null) {
            target = other.ship().transformVector(other.localPosition(), TransformType.SUBSPACE_TO_GLOBAL);
            targetVelocity = RopeForce.pointVelocity(other.ship(), target);
        }
        else {
            target = other.position();
            targetVelocity = other.velocity();
        }

        double currentLength = Math.max(current.minLength, current.length + current.reelRate * Math.min(elapsed, 0.05));
        Vec3d delta = target.subtract(position);
        Vec3d relativeVelocity = targetVelocity.subtract(RopeForce.pointVelocity(ship, position));
        Vec3d force = tension(
            delta, relativeVelocity,
            currentLength, current.reelRate, current.stiffness,
            own.inverseMass() + other.inverseMass(), forces.getTimeStepSeconds()
        );
        forces.applyWorldForceAtShipPosition(force, own.localPosition());
        if (own == current.pulley && own.inverseMass() > 0 && other.ship() != null
            && other.inverseMass() > 0 && force.y < 0 && current.gravityY < 0
        ) {
            double weight = -current.gravityY / other.inverseMass();
            forces.applyWorldForceAtShipPosition(new Vec3d(0, Math.min(-force.y, weight), 0), own.localPosition());
        }

        if (own == current.elevator && current.levelInertia > 0) {
            Vec3d elevatorUp = ship.rotateVector(new Vec3d(0, 1, 0), TransformType.SUBSPACE_TO_GLOBAL);
            Vec3d levelTorque = levelingTorque(
                elevatorUp, ship.getShipData().getAngularVelocity(),
                current.levelInertia, forces.getTimeStepSeconds()
            );
            if (levelTorque.x != 0 || levelTorque.z != 0) {
                forces.applyWorldTorque(levelTorque);
            }
        }

        IPhysicsEntity elevatorShip = current.elevator.ship();
        if (elevatorShip != null && current.yawInertia > 0) {
            Vec3d axisDelta;
            if (own == current.elevator) {
                axisDelta = delta;
            }
            else {
                axisDelta = delta.scale(-1);
            }
            double axisLength = Math.sqrt(axisDelta.x * axisDelta.x + axisDelta.y * axisDelta.y + axisDelta.z * axisDelta.z);
            if (axisLength >= 0.000001) {
                Vec3d axis = axisDelta.scale(1 / axisLength);
                Vec3d pulleyForward;
                if (current.pulley.ship() != null) {
                    pulleyForward = current.pulley.ship().rotateVector(new Vec3d(0, 0, 1), TransformType.SUBSPACE_TO_GLOBAL);
                }
                else {
                    pulleyForward = new Vec3d(0, 0, 1);
                }
                Vec3d elevatorForward = elevatorShip.rotateVector(current.restForward, TransformType.SUBSPACE_TO_GLOBAL);
                Vec3d refA = pulleyForward.subtract(axis.scale(pulleyForward.dotProduct(axis)));
                Vec3d refB = elevatorForward.subtract(axis.scale(elevatorForward.dotProduct(axis)));
                double lenA = Math.sqrt(refA.x * refA.x + refA.y * refA.y + refA.z * refA.z);
                double lenB = Math.sqrt(refB.x * refB.x + refB.y * refB.y + refB.z * refB.z);
                if (lenA >= 0.01 && lenB >= 0.01) {
                    refA = refA.scale(1 / lenA);
                    refB = refB.scale(1 / lenB);
                    double measuredTwist = Math.atan2(refA.crossProduct(refB).dotProduct(axis), refA.dotProduct(refB));
                    double twist;
                    if (own == current.elevator) {
                        if (!this.twistInitialized) {
                            this.trackedTwist = measuredTwist;
                            this.twistAngle = measuredTwist;
                            this.lastMeasuredTwist = measuredTwist;
                            this.twistInitialized = true;
                        }
                        else {
                            double stepDelta = measuredTwist - this.lastMeasuredTwist;
                            if (stepDelta > Math.PI) stepDelta -= Math.PI * 2;
                            else if (stepDelta < -Math.PI) stepDelta += Math.PI * 2;
                            this.trackedTwist += stepDelta;
                            this.twistAngle = this.trackedTwist;
                            this.lastMeasuredTwist = measuredTwist;
                        }
                        twist = this.trackedTwist;
                    }
                    else if (this.twistInitialized) {
                        twist = this.twistAngle;
                    }
                    else {
                        twist = measuredTwist;
                    }

                    Vector3dc elevatorAng = elevatorShip.getShipData().getAngularVelocity();
                    double elevatorRate = elevatorAng.x() * axis.x + elevatorAng.y() * axis.y + elevatorAng.z() * axis.z;
                    double pulleyRate = 0;
                    if (current.pulley.ship() != null) {
                        Vector3dc pulleyAng = current.pulley.ship().getShipData().getAngularVelocity();
                        pulleyRate = pulleyAng.x() * axis.x + pulleyAng.y() * axis.y + pulleyAng.z() * axis.z;
                    }
                    double torqueScalar = torsionTorque(twist, elevatorRate - pulleyRate, current.yawInertia, forces.getTimeStepSeconds());
                    if (own == current.pulley) {
                        torqueScalar = -torqueScalar;
                    }
                    if (Math.abs(torqueScalar) >= 0.000001) {
                        forces.applyWorldTorque(axis.scale(torqueScalar));
                    }
                }
            }
        }
    }

    public record State(
        @NotNull RopeForce.Endpoint pulley, @NotNull RopeForce.Endpoint elevator,
        double length, double minLength, double reelRate, double stiffness, double gravityY,
        @NotNull Vec3d restForward, double yawInertia, double levelInertia
    ) {}
}
