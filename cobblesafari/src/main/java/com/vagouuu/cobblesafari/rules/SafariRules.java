package com.vagouuu.cobblesafari.rules;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleStartedEvent;
import com.cobblemon.mod.common.api.events.entity.SpawnEvent;
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.item.PokeBallItem;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import com.vagouuu.cobblesafari.config.ZoneText;
import com.vagouuu.cobblesafari.progress.SafariProgress;
import com.vagouuu.cobblesafari.session.SafariPayment;
import com.vagouuu.cobblesafari.session.SessionManager;
import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.world.ZoneLayout;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Academy-style Safari rules, enforced through Cobblemon's and Fabric's own event systems
 * (no per-tick scanning): only Safari Balls, no battles, protected terrain.
 * Also feeds Safari captures into the progress tracking used by FTB Quests.
 */
public final class SafariRules {
    private SafariRules() {
    }

    public static void register() {
        // --- Only Safari Balls -------------------------------------------------------------
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide() || !(stack.getItem() instanceof PokeBallItem)) return InteractionResultHolder.pass(stack);
            if (SafariWorld.isSafari(level)) {
                if (!ballAllowed(stack.getItem()) && !bypass(player)) {
                    player.displayClientMessage(Component.translatable("cobblesafari.rule.only_safari_balls").withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
            } else if (SessionManager.isIssued(stack)) {
                // Balls handed out at the gate only work inside the Safari (e.g. if one was smuggled out in a backpack).
                player.setItemInHand(hand, ItemStack.EMPTY);
                player.displayClientMessage(Component.translatable("cobblesafari.rule.issued_ball_confiscated").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(ItemStack.EMPTY);
            }
            return InteractionResultHolder.pass(stack);
        });
        // A missed throw drops a fresh Safari Ball item without the "issued" marker. Re-mark Safari Balls that
        // appear as items inside the Safari so they are still taken back at the exit.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ItemEntity item && SafariWorld.isSafari(level) && !(item.getOwner() instanceof Player)
                    && ConfigManager.config().safariBalls.removeIssuedOnExit) {
                ItemStack stack = item.getItem();
                if (!SessionManager.isIssued(stack) && SafariPayment.item(ConfigManager.config().safariBalls.item)
                        .map(stack::is).orElse(false)) {
                    item.setItem(SessionManager.markIssued(stack.copy()));
                }
            }
        });
        // Second line of defence (e.g. balls thrown before entering, dispensers).
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.HIGH, (ThrownPokeballHitEvent event) -> {
            if (!SafariWorld.isSafari(event.getPokemon().level())) return;
            if (!ConfigManager.config().rules.onlySafariBalls) return;
            ResourceLocation ball = event.getPokeBall().getPokeBall().getName();
            if (!ConfigManager.config().safariBalls.allowedBalls.contains(ball.toString())) {
                Entity owner = event.getPokeBall().getOwner();
                if (owner instanceof ServerPlayer player && bypass(player)) return;
                event.cancel();
                if (owner instanceof ServerPlayer player) {
                    player.displayClientMessage(Component.translatable("cobblesafari.rule.only_safari_balls").withStyle(ChatFormatting.RED), true);
                }
            }
        });

        // --- No battles --------------------------------------------------------------------
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(Priority.HIGH, (BattleStartedEvent.Pre event) -> {
            if (!ConfigManager.config().rules.blockBattles) return;
            for (ServerPlayer player : event.getBattle().getPlayers()) {
                if (SafariWorld.isSafari(player.level()) && !bypass(player)) {
                    Component reason = Component.translatable("cobblesafari.rule.no_battles").withStyle(ChatFormatting.RED);
                    event.setReason(reason.copy());
                    event.cancel();
                    for (ServerPlayer p : event.getBattle().getPlayers()) p.displayClientMessage(reason, true);
                    return;
                }
            }
        });

        // --- Capture tracking --------------------------------------------------------------
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, (PokemonCapturedEvent event) -> {
            ServerPlayer player = event.getPlayer();
            if (!SafariWorld.isSafari(player.level())) return;
            Pokemon pokemon = event.getPokemon();
            String species = pokemon.getSpecies().getResourceIdentifier().getPath();
            // A player can cross a border during the catch animation. Credit the ball's location.
            Entity ball = event.getPokeBallEntity();
            if (ball != null && !SafariWorld.isSafari(ball.level())) return;
            Entity location = ball == null ? player : ball;
            int zoneIndex = ZoneLayout.get().zoneAt(location.getX(), location.getZ());
            String zone = zoneIndex >= 0 ? ZoneLayout.get().config().zones.get(zoneIndex).id : "hub";
            SafariProgress.onCapture(player, species, zone, pokemon.getShiny());
        });

        // --- Rare spawn announcements (event driven, Safari only) --------------------------
        CobblemonEvents.ENTITY_SPAWN.subscribe(Priority.LOWEST, (SpawnEvent<?> event) -> {
            if (event.isCanceled() || !ConfigManager.config().announceRareSpawns) return;
            if (!(event.getEntity() instanceof PokemonEntity entity)) return;
            if (!(entity.level() instanceof ServerLevel level) || !SafariWorld.isSafari(level)) return;
            Pokemon pokemon = entity.getPokemon();
            String species = pokemon.getSpecies().getResourceIdentifier().getPath();
            if (!SafariProgress.isRare(species, pokemon.getShiny())) return;
            int zoneIndex = ZoneLayout.get().zoneAt(entity.getX(), entity.getZ());
            if (zoneIndex < 0) return;
            var zone = ZoneLayout.get().config().zones.get(zoneIndex);
            Component message = Component.translatable(pokemon.getShiny() ? "cobblesafari.announce.shiny" : "cobblesafari.announce.rare",
                    pokemon.getSpecies().getTranslatedName().copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    ZoneText.label(zone.name).withStyle(style -> style.withColor(zone.color)))
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer player : level.players()) player.displayClientMessage(message, false);
        });

        // --- Protected terrain -------------------------------------------------------------
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
                !(SafariWorld.isSafari(level) && ConfigManager.config().rules.protectTerrain && !bypass(player)));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!SafariWorld.isSafari(level) || !ConfigManager.config().rules.protectTerrain || bypass(player)) {
                return InteractionResult.PASS;
            }
            Item item = player.getItemInHand(hand).getItem();
            if (item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem
                    || item instanceof FireChargeItem || item instanceof BoneMealItem || item instanceof DiggerItem) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        // Empty buckets can scoop up a source through useItem without a useBlock event.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (SafariWorld.isSafari(level) && ConfigManager.config().rules.protectTerrain
                    && !bypass(player) && stack.getItem() instanceof BucketItem) return InteractionResultHolder.fail(stack);
            return InteractionResultHolder.pass(stack);
        });
        // No setting your spawn point inside the Safari.
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) ->
                SafariWorld.isSafari(player.level()) ? Player.BedSleepingProblem.NOT_POSSIBLE_HERE : null);
    }

    private static boolean ballAllowed(Item item) {
        SafariConfig cfg = ConfigManager.config();
        if (!cfg.rules.onlySafariBalls) return true;
        String id = BuiltInRegistries.ITEM.getKey(item).toString().toLowerCase(Locale.ROOT);
        return cfg.safariBalls.allowedBalls.contains(id);
    }

    private static boolean bypass(Player player) {
        return player instanceof ServerPlayer sp ? SessionManager.isExempt(sp) : player.isCreative();
    }
}
