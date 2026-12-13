package com.termux.app;

import android.os.Bundle;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;

/**
 * The beside-launch decision and its options bundle. The launch itself needs a device —
 * Robolectric only because a {@link Bundle} is an Android type; no window is opened here.
 */
@RunWith(RobolectricTestRunner.class)
public class SplitLaunchTest {

    @Test
    public void decide_opensBesideWhenDeviceTargetAndIntentAgree() {
        assertEquals(SplitLaunch.Outcome.OPEN_BESIDE,
            SplitLaunch.decide(true, Boolean.TRUE, true));
    }

    @Test
    public void decide_opensBesideWhenTheTargetAnswerIsUnknown() {
        // Unknown is attempted rather than refused: the system server still has the last word.
        assertEquals(SplitLaunch.Outcome.OPEN_BESIDE,
            SplitLaunch.decide(true, null, true));
    }

    @Test
    public void decide_refusesOnALowRamOrOtherwiseSplitlessDevice() {
        assertEquals(SplitLaunch.Outcome.DEVICE_UNSUPPORTED,
            SplitLaunch.decide(false, Boolean.TRUE, true));
        assertEquals(SplitLaunch.Outcome.DEVICE_UNSUPPORTED,
            SplitLaunch.decide(false, null, true));
    }

    @Test
    public void decide_refusesAnUnresizeableTarget() {
        assertEquals(SplitLaunch.Outcome.TARGET_UNSUPPORTED,
            SplitLaunch.decide(true, Boolean.FALSE, true));
    }

    @Test
    public void decide_reportsAMissingIntentAboveEveryOtherRefusal() {
        assertEquals(SplitLaunch.Outcome.NO_LAUNCH_INTENT,
            SplitLaunch.decide(true, Boolean.TRUE, false));
        assertEquals(SplitLaunch.Outcome.NO_LAUNCH_INTENT,
            SplitLaunch.decide(false, Boolean.FALSE, false));
    }

    @Test
    public void besideOptions_carrySplitScreenPrimaryUnderTheFrameworkKey() {
        Bundle options = SplitLaunch.besideOptions();
        assertEquals(SplitLaunch.WINDOWING_MODE_SPLIT_SCREEN_PRIMARY,
            options.getInt(SplitLaunch.KEY_LAUNCH_WINDOWING_MODE));
        assertEquals(3, SplitLaunch.WINDOWING_MODE_SPLIT_SCREEN_PRIMARY);
        assertEquals(4, SplitLaunch.WINDOWING_MODE_SPLIT_SCREEN_SECONDARY);
    }

    @Test
    public void optionsBundle_carriesTheModeItWasGiven() {
        Bundle options = SplitLaunch.optionsBundle(SplitLaunch.WINDOWING_MODE_SPLIT_SCREEN_SECONDARY);
        assertEquals(SplitLaunch.WINDOWING_MODE_SPLIT_SCREEN_SECONDARY,
            options.getInt(SplitLaunch.KEY_LAUNCH_WINDOWING_MODE));
    }
}
