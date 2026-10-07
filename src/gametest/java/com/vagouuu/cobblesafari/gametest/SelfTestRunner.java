package com.vagouuu.cobblesafari.gametest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Runs {@link SafariGameTests} on a normal dedicated server (./gradlew runSelftest).
 * Vanilla's dedicated GameTest server builds its world without data-pack dimensions, so the
 * Safari dimension only exists on a regular server; this runner starts the tests there,
 * writes selftest-report.txt in the run directory and stops the server.
 */
public class SelfTestRunner implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("cobblesafari-selftest");

    private int ticks;
    private Collection<GameTestInfo> tests;
    private MultipleTestTracker tracker;
    private boolean finished;

    @Override
    public void onInitialize() {
        if (!Boolean.getBoolean("cobblesafari.selftest")) return;
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        if (finished) return;
        ticks++;
        if (tracker == null) {
            if (ticks < 100) return; // let the world settle; the hub is built on SERVER_STARTED
            ServerLevel level = server.overworld();
            List<TestFunction> functions = GameTestRegistry.getAllTestFunctions().stream()
                    .filter(f -> f.testName().toLowerCase(Locale.ROOT).contains("safarigametests"))
                    .toList();
            Collection<GameTestBatch> batches = GameTestBatchFactory.fromTestFunction(functions, level);
            BlockPos origin = level.getSharedSpawnPos().offset(32, 0, 32);
            GameTestRunner runner = GameTestRunner.Builder.fromBatches(batches, level)
                    .newStructureSpawner(new StructureGridSpawner(origin, 4, false))
                    .build();
            tests = runner.getTestInfos();
            tracker = new MultipleTestTracker(tests);
            LOGGER.info("Running {} Safari tests in {} batches", functions.size(), batches.size());
            runner.start();
            return;
        }
        if (!tracker.isDone()) return;

        finished = true;
        List<String> lines = new ArrayList<>();
        int failed = 0;
        for (GameTestInfo info : tests) {
            if (info.hasFailed()) {
                failed++;
                lines.add("FAIL " + info.getTestName() + " :: " + info.getError());
            } else {
                lines.add("PASS " + info.getTestName());
            }
        }
        lines.add(String.format(Locale.ROOT, "SUMMARY %d/%d passed", tests.size() - failed, tests.size()));
        lines.forEach(line -> LOGGER.info("[selftest] {}", line));
        try {
            Files.write(Path.of("selftest-report.txt"), lines);
        } catch (IOException e) {
            LOGGER.error("Could not write the report", e);
        }
        server.halt(false);
    }
}
