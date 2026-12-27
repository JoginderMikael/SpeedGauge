package com.speedgauge.app.util;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class OverspeedManagerTest {

    private OverspeedManager overspeedManager;
    private boolean callbackTriggered = false;
    private boolean callbackOverspeedState = false;

    @Before
    public void setUp() {
        overspeedManager = new OverspeedManager(null);
        callbackTriggered = false;
        callbackOverspeedState = false;
        overspeedManager.setListener((isOverspeeding, currentSpeedMps, limitSpeedMps) -> {
            callbackTriggered = true;
            callbackOverspeedState = isOverspeeding;
        });
    }

    @Test
    public void testDisabledLimitByDefault() {
        assertFalse(overspeedManager.isLimitEnabled());
        assertFalse(overspeedManager.checkSpeed(100.0, false));
        assertFalse(overspeedManager.isOverspeeding());
        assertFalse(callbackTriggered);
    }

    @Test
    public void testOverspeedTriggerAndRecovery() {
        // Set limit to 20 m/s (~72 km/h)
        overspeedManager.setLimitSpeedMps(20.0);
        assertTrue(overspeedManager.isLimitEnabled());

        // Under limit
        boolean over1 = overspeedManager.checkSpeed(15.0, false);
        assertFalse(over1);
        assertFalse(overspeedManager.isOverspeeding());

        // Exceed limit
        boolean over2 = overspeedManager.checkSpeed(25.0, false);
        assertTrue(over2);
        assertTrue(overspeedManager.isOverspeeding());
        assertTrue(callbackTriggered);
        assertTrue(callbackOverspeedState);

        // Reset callback flag
        callbackTriggered = false;

        // Return below limit
        boolean over3 = overspeedManager.checkSpeed(18.0, false);
        assertFalse(over3);
        assertFalse(overspeedManager.isOverspeeding());
        assertTrue(callbackTriggered);
        assertFalse(callbackOverspeedState);
    }

    @Test
    public void testDisablingLimitClearsOverspeed() {
        overspeedManager.setLimitSpeedMps(20.0);
        overspeedManager.checkSpeed(30.0, false);
        assertTrue(overspeedManager.isOverspeeding());

        // Disabling limit
        overspeedManager.setLimitSpeedMps(0.0);
        assertFalse(overspeedManager.isLimitEnabled());
        assertFalse(overspeedManager.isOverspeeding());
    }
}
