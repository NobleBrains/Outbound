package net.noblebrains.outbound;

import net.noblebrains.outbound.config.OutboundConfig;
import net.noblebrains.outbound.netherite.NetheriteNoBreakHelper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetheriteNoBreakTest {

    @Test
    void brokenThresholdMatchesElytraStyleOneDurabilityRemaining() {
        int maxDamage = 2031;
        assertFalse(NetheriteNoBreakHelper.isBrokenAtThreshold(2029, maxDamage));
        assertTrue(NetheriteNoBreakHelper.isBrokenAtThreshold(2030, maxDamage));
        assertTrue(NetheriteNoBreakHelper.isBrokenAtThreshold(2031, maxDamage));
    }

    @Test
    void netheriteNoBreakEnabledByDefault() {
        assertTrue(OutboundConfig.get().enableNetheriteNoBreak);
    }
}
