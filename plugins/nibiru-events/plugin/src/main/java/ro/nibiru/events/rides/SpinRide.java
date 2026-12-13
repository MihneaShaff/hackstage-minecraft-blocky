package ro.nibiru.events.rides;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;

/** A cycle ride that turns around its anchor: it spins up, holds its speed and slows down to a stop. */
abstract class SpinRide extends CycleRide {
    final double omega, ramp, run;
    /** How far the models had turned when the last run ended. The next run starts there. */
    private double turned;

    SpinRide(RidesService service, String id, ConfigurationSection cfg, Location anchor, double speed, double ramp) {
        super(service, id, cfg, anchor);
        omega = cfg.getDouble("speed", speed);
        this.ramp = cfg.getDouble("ramp", ramp);
        run = cfg.getDouble("run", 45);
    }

    @Override double runSeconds() { return run; }

    /** Angle turned (rad), growing from east towards south. */
    double spin(double t) {
        return turned + RideMath.spinAngle(t, run, ramp, omega);
    }

    double speed(double t) {
        return RideMath.spinSpeed(t, run, ramp, omega);
    }

    @Override
    double runOut(double t) {
        double next = RideMath.spinDownFrom(t, run, ramp);
        turned += RideMath.spinAngle(t, run, ramp, omega) - RideMath.spinAngle(next, run, ramp, omega);
        return next;
    }

    @Override
    void finish() {
        // The blocks of the old look don't turn, so there every run starts at their seats again.
        turned = scene == null ? 0 : spin(run) % (2 * Math.PI);
        super.finish();
    }

    @Override
    void undress() {
        super.undress();
        turned = 0;
    }
}
