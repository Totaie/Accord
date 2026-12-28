package dev.accords.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Every tick, Villager News looks up 41 sensors per villager in a map whose key is the sensor's whole definition, and
 * working out that key's hash reads the whole filter text again: half of what the mod costs the server. The range and
 * the event name already tell all of its sensors apart, and equal sensors still get equal hashes.
 */
@Pseudo
@Mixin(targets = "com.javafied.villagernews.behavior.BehaviorDefinitions$Subsensor", remap = false)
public abstract class VillagerNewsSensorKeyMixin {

    @Shadow
    @Final
    private double horizontal;
    @Shadow
    @Final
    private String event;

    /**
     * @author Accords
     * @reason see above
     */
    @Overwrite
    public int hashCode() {
        return 31 * event.hashCode() + Double.hashCode(horizontal);
    }
}
