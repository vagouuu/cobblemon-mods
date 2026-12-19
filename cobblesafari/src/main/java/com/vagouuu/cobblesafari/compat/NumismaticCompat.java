package com.vagouuu.cobblesafari.compat;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/**
 * Bridge to Numismatic Overhaul's existing currency (the modpack's "Gold").
 * Uses NO's public API by reflection so this mod neither bundles nor hard-depends on it:
 * <ul>
 *     <li>{@code ModComponents.CURRENCY.get(player)} - the player's purse ({@code CurrencyComponent})</li>
 *     <li>{@code CurrencyComponent#getValue()} / {@code #modify(long)}</li>
 *     <li>{@code CurrencyHelper.getMoneyInInventory(player, false)} - value of coins/money bags carried</li>
 *     <li>{@code CurrencyHelper.deductFromInventory(player, value)} - pays from coins/money bags and gives change</li>
 *     <li>{@code Currency.GOLD_VALUE} - raw value of one gold coin (10000)</li>
 * </ul>
 * (verified against numismatic-overhaul 0.3.x for 1.21.1)
 */
public final class NumismaticCompat {
    private static boolean available;
    private static Object currencyKey;
    private static Method keyGet;
    private static Method getValue;
    private static Method modify;
    private static Method deductFromInventory;
    private static Method moneyInInventory;
    private static long goldValue = 10_000L;

    private NumismaticCompat() {
    }

    public static void init() {
        if (!FabricLoader.getInstance().isModLoaded("numismatic-overhaul")) {
            CobbleSafari.LOGGER.info("Numismatic Overhaul not found; Gold payments will only use gold coin items.");
            return;
        }
        try {
            Class<?> components = Class.forName("com.glisco.numismaticoverhaul.ModComponents");
            currencyKey = components.getField("CURRENCY").get(null);
            keyGet = Class.forName("org.ladysnake.cca.api.v3.component.ComponentKey").getMethod("get", Object.class);
            Class<?> component = Class.forName("com.glisco.numismaticoverhaul.currency.CurrencyComponent");
            getValue = component.getMethod("getValue");
            modify = component.getMethod("modify", long.class);
            Class<?> helper = Class.forName("com.glisco.numismaticoverhaul.currency.CurrencyHelper");
            deductFromInventory = helper.getMethod("deductFromInventory", Player.class, long.class);
            moneyInInventory = helper.getMethod("getMoneyInInventory", Player.class, boolean.class);
            Class<?> currency = Class.forName("com.glisco.numismaticoverhaul.currency.Currency");
            goldValue = currency.getField("GOLD_VALUE").getLong(null);
            available = true;
            CobbleSafari.LOGGER.info("Hooked into Numismatic Overhaul currency (1 gold = {}).", goldValue);
        } catch (ReflectiveOperationException | LinkageError e) {
            CobbleSafari.LOGGER.warn("Numismatic Overhaul API changed; purse payments disabled: {}", e.toString());
            available = false;
        }
    }

    public static boolean available() {
        return available;
    }

    public static long goldValue() {
        return goldValue;
    }

    public static long purseValue(Player player) {
        if (!available) return 0;
        try {
            return (long) getValue.invoke(keyGet.invoke(currencyKey, player));
        } catch (ReflectiveOperationException e) {
            CobbleSafari.LOGGER.warn("Could not read Numismatic purse: {}", e.toString());
            return 0;
        }
    }

    public static boolean takeFromPurse(Player player, long value) {
        if (!available || purseValue(player) < value) return false;
        try {
            modify.invoke(keyGet.invoke(currencyKey, player), -value);
            return true;
        } catch (ReflectiveOperationException e) {
            CobbleSafari.LOGGER.warn("Could not charge Numismatic purse: {}", e.toString());
            return false;
        }
    }

    public static long inventoryCoinValue(Player player) {
        if (!available) return 0;
        try {
            return (long) moneyInInventory.invoke(null, player, false);
        } catch (ReflectiveOperationException e) {
            CobbleSafari.LOGGER.warn("Could not count Numismatic coins: {}", e.toString());
            return 0;
        }
    }

    /** Pays {@code value} from any Numismatic coins/money bags in the inventory, giving change. */
    public static boolean takeFromInventoryCoins(Player player, long value) {
        if (!available) return false;
        try {
            return (boolean) deductFromInventory.invoke(null, player, value);
        } catch (ReflectiveOperationException e) {
            CobbleSafari.LOGGER.warn("Could not charge Numismatic coins: {}", e.toString());
            return false;
        }
    }
}
