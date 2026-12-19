package com.vagouuu.cobblesafari.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * {@code cobblesafari:safari_capture} - a Pokémon was caught inside the Safari.
 * All conditions are optional: {@code species} (Cobblemon id, e.g. "scyther"),
 * {@code zone} (zone id from zones.json), {@code rare}, {@code shiny}.
 * FTB Quests reads these through its built-in advancement task.
 */
public class SafariCaptureTrigger extends SimpleCriterionTrigger<SafariCaptureTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void fire(ServerPlayer player, String species, String zone, boolean rare, boolean shiny) {
        trigger(player, instance -> instance.matches(species, zone, rare, shiny));
    }

    public record Instance(Optional<ContextAwarePredicate> player, Optional<String> species, Optional<String> zone,
                           Optional<Boolean> rare, Optional<Boolean> shiny) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.optionalFieldOf("species").forGetter(Instance::species),
                Codec.STRING.optionalFieldOf("zone").forGetter(Instance::zone),
                Codec.BOOL.optionalFieldOf("rare").forGetter(Instance::rare),
                Codec.BOOL.optionalFieldOf("shiny").forGetter(Instance::shiny)
        ).apply(i, Instance::new));

        boolean matches(String species, String zone, boolean rare, boolean shiny) {
            return this.species.map(s -> s.equalsIgnoreCase(species)).orElse(true)
                    && this.zone.map(z -> z.equals(zone)).orElse(true)
                    && this.rare.map(r -> r == rare).orElse(true)
                    && this.shiny.map(s -> s == shiny).orElse(true);
        }
    }
}
