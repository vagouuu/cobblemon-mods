package com.vagouuu.cobblesafari.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** {@code cobblesafari:zone_entered} - the player walked into a Safari zone (optional {@code zone} id). */
public class ZoneEnteredTrigger extends SimpleCriterionTrigger<ZoneEnteredTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void fire(ServerPlayer player, String zone) {
        trigger(player, instance -> instance.zone.map(z -> z.equals(zone)).orElse(true));
    }

    public record Instance(Optional<ContextAwarePredicate> player, Optional<String> zone)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.optionalFieldOf("zone").forGetter(Instance::zone)
        ).apply(i, Instance::new));
    }
}
