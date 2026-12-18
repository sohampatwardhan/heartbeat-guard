package programmingtheiot.gda.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class Lab12FreshnessOfflineTest
{
    @Test public void rejectedObservationDoesNotRefreshTimerOrOtherDevice()
    {
        EnergyHealthMonitor m = new EnergyHealthMonitor(100);
        assertTrue(m.accept("alpha", "boot-a", 1, 0).accepted);
        assertTrue(m.accept("beta", "boot-b", 1, 50).accepted);
        assertFalse(m.accept("alpha", "boot-a", 1, 99).accepted);
        assertEquals(java.util.Set.of("alpha"), m.expire(100).keySet());
        assertTrue(m.expire(101).isEmpty());
        assertEquals(java.util.Set.of("beta"), m.expire(150).keySet());
    }

    @Test public void gapsAndStaleSessionRecoveryAreScoped()
    {
        EnergyHealthMonitor m = new EnergyHealthMonitor(100);
        m.accept("alpha", "boot-a", 1, 0);
        EnergyHealthMonitor.Observation gap = m.accept("alpha", "boot-a", 5, 10);
        assertEquals(EnergyHealthMonitor.Health.ALERT, gap.health);
        assertEquals(3, gap.missed);
        assertFalse(m.accept("alpha", "boot-b", 1, 109).accepted);
        assertFalse(m.accept("alpha", "boot-b", 2, 110).accepted);
        assertEquals(EnergyHealthMonitor.Health.OK, m.accept("alpha", "boot-b", 1, 110).health);
        assertEquals(0, m.accept("alpha", "boot-b", 2, 111).missed);
    }
}
