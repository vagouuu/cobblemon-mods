package com.vagouuu.cobblesafari.session;

import com.mojang.serialization.JsonOps;
import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.compat.NumismaticCompat;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

/**
 * Charges for Safari access using the modpack's existing items:
 * the Academy Safari Ticket, or Numismatic Overhaul Gold (coin item, purse, or equivalent coins).
 */
public final class SafariPayment {
    public enum Method {
        TICKET, GOLD
    }

    private SafariPayment() {
    }

    public static Optional<Item> item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(key).filter(item -> item != Items.AIR);
    }

    /** Logs configuration problems once at startup, so a wrong item id is easy to spot. */
    public static void validate() {
        SafariConfig cfg = ConfigManager.config();
        if (cfg.ticket.enabled && item(ticketId()).isEmpty()) {
            CobbleSafari.LOGGER.error("Safari Ticket item '{}' does not exist. Set ticket.item in config/cobblesafari/config.json "
                    + "(hold the ticket and press F3+H to see its id).", cfg.ticket.item);
        }
        if (cfg.gold.enabled && item(cfg.gold.item).isEmpty() && !NumismaticCompat.available()) {
            CobbleSafari.LOGGER.error("Gold item '{}' does not exist and Numismatic Overhaul is not loaded.", cfg.gold.item);
        }
        if (item(cfg.safariBalls.item).isEmpty()) {
            CobbleSafari.LOGGER.error("Safari Ball item '{}' does not exist.", cfg.safariBalls.item);
        }
    }

    /** Some Academy packs use one ticket item with a component for the tier. */
    public static String ticketId() {
        String id = ConfigManager.config().ticket.item;
        if (id.equals("academy:safari_ticket_base") && item(id).isEmpty()
                && item("academy:safari_ticket").isPresent() && ticketTier().isPresent()) {
            return "academy:safari_ticket";
        }
        return id;
    }

    private static Optional<DataComponentType<?>> ticketTier() {
        return BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(ResourceLocation.parse("academy:safari_ticket_entry"));
    }

    private static <T> boolean baseTier(ItemStack stack, DataComponentType<T> type) {
        T value = stack.get(type);
        return value != null && type.codec() != null && type.codec().encodeStart(JsonOps.INSTANCE, value)
                .result().filter(json -> json.isJsonPrimitive() && "base".equals(json.getAsString())).isPresent();
    }

    private static boolean acceptsTicket(ItemStack stack, Item ticket) {
        if (!stack.is(ticket)) return false;
        if (!"academy:safari_ticket".equals(BuiltInRegistries.ITEM.getKey(ticket).toString())) return true;
        return ticketTier().map(type -> baseTier(stack, type)).orElse(true);
    }

    public static int ticketCount(ServerPlayer player) {
        Item ticket = item(ticketId()).orElse(null);
        if (ticket == null) return 0;
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (acceptsTicket(stack, ticket)) count += stack.getCount();
        }
        return count;
    }

    public static boolean canPayTicket(ServerPlayer player) {
        SafariConfig.Ticket cfg = ConfigManager.config().ticket;
        return cfg.enabled && cfg.cost > 0 && ticketCount(player) >= cfg.cost;
    }

    public static boolean canPayGold(ServerPlayer player) {
        SafariConfig.Gold cfg = ConfigManager.config().gold;
        if (!cfg.enabled || cfg.cost <= 0) return false;
        Optional<Item> coin = item(cfg.item);
        if (coin.isPresent() && player.getInventory().countItem(coin.get()) >= cfg.cost) return true;
        long value = cfg.cost * NumismaticCompat.goldValue();
        if (cfg.usePurse && NumismaticCompat.purseValue(player) >= value) return true;
        return cfg.acceptEquivalentCoins && NumismaticCompat.inventoryCoinValue(player) >= value;
    }

    /** Takes the price from the player. Returns an error message, or null on success. */
    public static Component charge(ServerPlayer player, Method method) {
        SafariConfig cfg = ConfigManager.config();
        if (method == Method.TICKET && (!cfg.ticket.enabled || cfg.ticket.cost <= 0))
            return Component.translatable("cobblesafari.entry.ticket_disabled");
        if (method == Method.GOLD && (!cfg.gold.enabled || cfg.gold.cost <= 0))
            return Component.translatable("cobblesafari.entry.gold_disabled");
        if (SessionManager.isExempt(player)) return null;
        return method == Method.TICKET ? chargeTicket(player, cfg.ticket) : chargeGold(player, cfg.gold);
    }

    private static Component chargeTicket(ServerPlayer player, SafariConfig.Ticket cfg) {
        Optional<Item> ticket = item(ticketId());
        if (ticket.isEmpty()) return Component.translatable("cobblesafari.entry.ticket_missing_item", cfg.item);
        if (ticketCount(player) < cfg.cost) {
            return Component.translatable("cobblesafari.entry.not_enough_tickets", cfg.cost);
        }
        player.getInventory().clearOrCountMatchingItems(stack -> acceptsTicket(stack, ticket.get()), cfg.cost,
                player.inventoryMenu.getCraftSlots());
        return null;
    }

    private static Component chargeGold(ServerPlayer player, SafariConfig.Gold cfg) {
        // 1) Actual gold coin items.
        Optional<Item> coin = item(cfg.item);
        if (coin.isPresent() && player.getInventory().countItem(coin.get()) >= cfg.cost) {
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(coin.get()), cfg.cost,
                    player.inventoryMenu.getCraftSlots());
            return null;
        }
        long value = cfg.cost * NumismaticCompat.goldValue();
        // 2) Numismatic Overhaul purse.
        if (cfg.usePurse && NumismaticCompat.takeFromPurse(player, value)) return null;
        // 3) Any coins / money bags worth the same; NO gives change back.
        if (cfg.acceptEquivalentCoins && NumismaticCompat.takeFromInventoryCoins(player, value)) return null;
        return Component.translatable("cobblesafari.entry.not_enough_gold", cfg.cost);
    }
}
