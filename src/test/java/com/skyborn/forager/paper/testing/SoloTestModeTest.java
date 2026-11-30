package com.skyborn.forager.paper.testing;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SoloTestModeTest {
    @Test void defaultMultiplayerCountsArePreserved() {
        for (int n : new int[]{2,3,6,8}) assertEquals(n, SoloTestMode.requiredPlayers(false,n));
    }
    @Test void soloModeUsesOneExplorerAtEveryPlayerGate() {
        for (int n : new int[]{2,3,6,8}) assertEquals(1, SoloTestMode.requiredPlayers(true,n));
    }
    @Test void normalModeRejectsDuplicateDepositors() {
        assertTrue(SoloTestMode.canDeposit(false,false,false));
        assertFalse(SoloTestMode.canDeposit(false,true,false));
    }
    @Test void soloModeAllowsOnePlayerAcrossDifferentBeacons() {
        assertTrue(SoloTestMode.canDeposit(true,true,false));
    }
    @Test void filledBeaconNeverAcceptsAnotherSigil() {
        for (boolean solo : new boolean[]{false,true})
            for (boolean repeat : new boolean[]{false,true})
                assertFalse(SoloTestMode.canDeposit(solo,repeat,true));
    }
}
