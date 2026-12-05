package foodrescue.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** Jam yang dapat dimajukan untuk keperluan simulasi dan pengujian. */
public class AdjustableClock extends Clock {
    private final Clock base;
    private Duration offset = Duration.ZERO;

    public AdjustableClock(Clock base) {
        this.base = base;
    }

    public void advance(Duration d) {
        offset = offset.plus(d);
    }

    @Override
    public ZoneId getZone() { return base.getZone(); }

    @Override
    public Clock withZone(ZoneId zone) {
        AdjustableClock c = new AdjustableClock(base.withZone(zone));
        c.offset = offset;
        return c;
    }

    @Override
    public Instant instant() { return base.instant().plus(offset); }
}
