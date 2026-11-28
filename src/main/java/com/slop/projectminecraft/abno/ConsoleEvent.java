package com.slop.projectminecraft.abno;

import net.minecraft.nbt.CompoundTag;

/**
 * Something an abnormality does outside its unit that its work console runs (The Dreaming Current's breach): ticked by the
 * console until it says it's over, stopped (and cleaned up) if the console unloads, saved so a reload can tidy up after it.
 * While one runs, works are refused and the unit isn't restocked.
 */
public interface ConsoleEvent {
    /** One server tick; false once it's over. */
    boolean tick();

    /** Ends it at once and puts things back (the console was broken, or the Backward Clock rewound it). */
    void stop();

    /** The console's chunk unloaded: drop what isn't saved (boss bars), touching no blocks or entities; the reload tidies up. */
    default void unloaded() {}

    /** What a reload needs to tidy up after it (handed to the profile's {@link AbnoProfile#resumeEvent}). */
    CompoundTag save();
}
