package com.autoporter;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Migration26_4Test {
    @TempDir Path temp;

    @Test void sourcePatcherAppliesVerifiedExactRenamesAndMoves() throws Exception {
        Path root = temp.resolve("mod");
        Path src = root.resolve("src/main/java/example/Example.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, """
            package example;

            import net.minecraft.client.renderer.RenderPipelines;
            import net.minecraft.util.CryptException;
            import net.minecraft.server.packs.repository.DownloadQueue;

            class Example {
                ClientboundHelloPacket hello;
                ClientboundLoginCompressionPacket compression;
                void migrate() {
                    DefaultDispenseItemBehavior.INSTANCE;
                    EquipmentDispenseItemBehavior.INSTANCE;
                    PathType.TRAPDOOR.toString();
                    PathType.STICKY_HONEY.toString();
                    SoundEvents.BUBBLE_POP.toString();
                    SharedConstants.DEBUG_LARGE_DRIPSTONE;
                    Mth.clamp(0, 1, 2);
                    entity.wasEyeInWater();
                    MapRenderer.render(map, pose, poseStack);
                    new ForbiddenSymlinkInfo();
                }
            }
            """);

        PatchResult result = new SourcePatcher().patch(root, "26.3", "26.4", false);
        String updated = Files.readString(src);

        assertTrue(result.changes().size() >= 10, result.changes().toString());
        assertTrue(updated.contains("import net.minecraft.client.renderer.pipeline.RenderPipelines;"));
        assertTrue(updated.contains("import net.minecraft.util.crypto.CryptException;"));
        assertTrue(updated.contains("import net.minecraft.client.resources.server.DownloadQueue;"));
        assertTrue(updated.contains("ClientboundKeyPacket hello;"));
        assertTrue(updated.contains("ClientboundSetupCompressionPacket compression;"));
        assertTrue(updated.contains("DropItemDispenseBehavior.INSTANCE;"));
        assertTrue(updated.contains("EquipDispenseBehavior.INSTANCE;"));
        assertTrue(updated.contains("PathType.DROP_DOWN"));
        assertTrue(updated.contains("PathType.STICKY"));
        assertTrue(updated.contains("SoundEvents.HUD_BUBBLE_POP"));
        assertTrue(updated.contains("SharedConstants.DEBUG_LARGE_SPELEOTHEM"));
        assertTrue(updated.contains("Math.clamp(0, 1, 2);"));
        assertTrue(updated.contains("entity.isEyeInFluid();"));
        assertTrue(updated.contains("MapRenderer.submit(map, pose, poseStack);"));
        assertTrue(updated.contains("new ForbiddenLinkInfo();"));
    }

    @Test void resourcePatcherUpdatesPackFormatsAndRenamesFreezingTag() throws Exception {
        Path root = temp.resolve("pack");
        Path dataDir = root.resolve("data");
        Path tag = dataDir.resolve("minecraft/tags/entity_type/freeze_immune_entity_types.json");
        Files.createDirectories(tag.getParent());
        Files.createDirectories(root.resolve("assets/example"));
        Files.writeString(root.resolve("pack.mcmeta"), """
            {"pack":{"pack_format":97.1,"description":"test"}}
            """);
        Files.writeString(tag, """
            {"replace":false,"values":["minecraft:blaze"]}
            """);

        PatchResult result = new ResourcePatcher().patch(root, "26.3", "26.4", false);

        assertTrue(Files.readString(root.resolve("pack.mcmeta")).contains("\"pack_format\": 104"));
        assertFalse(Files.exists(tag));
        assertTrue(Files.exists(dataDir.resolve("minecraft/tags/entity_type/immune_to_freezing.json")));
        assertTrue(result.changes().stream().anyMatch(s -> s.contains("immune_to_freezing.json")));
    }

    @Test void warningScannerReports264SemanticChanges() throws Exception {
        Path root = temp.resolve("warnings");
        Path src = root.resolve("src/main/java/example/Legacy.java");
        Path sounds = root.resolve("src/main/resources/assets/example/sounds.json");
        Files.createDirectories(src.getParent());
        Files.createDirectories(sounds.getParent());
        Files.writeString(src, """
            import net.minecraft.sounds.SoundType;
            class Legacy {
                SoundType type;
                void run() {
                    DispenserBlock.registerBehavior(null, null);
                    ArgumentTypeInfo<?> info;
                    EntityRendererRegistry.register(null, null);
                    FluidIds.FLOWING_WATER;
                }
            }
            """);
        Files.writeString(sounds, """
            {"sounds":[{"name":"minecraft:intentionally_empty"}]}
            """);

        PatchResult result = new MigrationWarningScanner().scan(root, "26.3", "26.4");

        assertTrue(result.changes().stream().anyMatch(s -> s.contains("SoundType")));
        assertTrue(result.changes().stream().anyMatch(s -> s.contains("DispenserBlock.registerBehavior")));
        assertTrue(result.changes().stream().anyMatch(s -> s.contains("ArgumentTypeInfo")));
        assertTrue(result.changes().stream().anyMatch(s -> s.contains("EntityRendererRegistry")));
        assertTrue(result.changes().stream().anyMatch(s -> s.contains("FluidIds")));
        assertTrue(result.changes().stream().anyMatch(s -> s.contains("minecraft:intentionally_empty")));
    }

    @Test void longUpgradePathReaches264PackFormats() throws Exception {
        Path root = temp.resolve("long-pack");
        Files.createDirectories(root.resolve("assets/example"));
        Files.writeString(root.resolve("pack.mcmeta"), """
            {"pack":{"pack_format":84,"description":"test"}}
            """);

        new ResourcePatcher().patch(root, "1.21.1", "26.4", false);

        assertTrue(Files.readString(root.resolve("pack.mcmeta")).contains("\"pack_format\": 104"));
    }

    @Test void hotfixTo2641KeepsPackFormatsAndReportsNoResourceRules() throws Exception {
        Path root = temp.resolve("hotfix-pack");
        Files.createDirectories(root.resolve("assets/example"));
        Files.writeString(root.resolve("pack.mcmeta"), """
            {"pack":{"pack_format":104,"description":"test"}}
            """);

        PatchResult result = new ResourcePatcher().patch(root, "26.4", "26.4.1", false);

        assertTrue(result.changes().isEmpty(), result.changes().toString());
        assertTrue(Files.readString(root.resolve("pack.mcmeta")).contains("\"pack_format\":104"));
    }
}