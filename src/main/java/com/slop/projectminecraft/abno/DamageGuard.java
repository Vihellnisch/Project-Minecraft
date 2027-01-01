package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The last word on every damage number. /kill deals Float.MAX_VALUE, so any gear or effect that makes a hit stronger turns it
 * into infinity; the armour step then takes infinity from infinity, health becomes NaN, and NaN is never "dead": 0 hearts,
 * no dying, no healing. So damage stays finite, and whoever joins with such a health gets a real one.
 */
public final class DamageGuard {
    private DamageGuard() {}

    private static float finite(float damage, float original) {
        if (Float.isNaN(damage)) return Float.isFinite(original) ? original : Float.MAX_VALUE;
        return Math.min(damage, Float.MAX_VALUE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncoming(LivingIncomingDamageEvent e) {
        if (!Float.isFinite(e.getAmount())) e.setAmount(finite(e.getAmount(), e.getOriginalAmount()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre e) {
        if (!Float.isFinite(e.getNewDamage())) e.setNewDamage(finite(e.getNewDamage(), e.getOriginalDamage()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        var p = e.getEntity();
        if (!Float.isFinite(p.getAbsorptionAmount())) p.setAbsorptionAmount(0);
        if (Float.isFinite(p.getHealth())) return;
        p.setHealth(p.getMaxHealth());
        ProjectMinecraft.LOGGER.warn("{} joined with a health that is not a number: set to full", p.getScoreboardName());
    }
}
