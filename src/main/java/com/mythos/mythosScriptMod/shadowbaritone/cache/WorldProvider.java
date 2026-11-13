/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Baritone is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Baritone.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.mythos.mythosScriptMod.shadowbaritone.cache;

import com.mythos.mythosScriptMod.shadowbaritone.Baritone;
import com.mythos.mythosScriptMod.shadowbaritone.api.cache.IWorldProvider;
import com.mythos.mythosScriptMod.shadowbaritone.api.utils.IPlayerContext;
import com.mythos.mythosScriptMod.shadowbaritone.utils.accessor.IAnvilChunkLoader;
import com.mythos.mythosScriptMod.shadowbaritone.utils.accessor.IChunkProviderServer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.Tuple;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.apache.commons.lang3.SystemUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * @author Brady
 * @since 8/4/2018
 */
public class WorldProvider implements IWorldProvider {

    private static final Map<Path, WorldCacheEntry> worldCache = new HashMap<>();

    private static final class WorldCacheEntry {
        final WorldData data;
        int references;

        WorldCacheEntry(WorldData data) {
            this.data = data;
            this.references = 1;
        }
    }

    private final Baritone baritone;
    private final IPlayerContext ctx;
    private WorldData currentWorld;

    /**
     * This lets us detect a broken load/unload hook.
     * 
     * @see #detectAndHandleBrokenLoading()
     */
    private World mcWorld;

    public WorldProvider(Baritone baritone) {
        this.baritone = baritone;
        this.ctx = baritone.getPlayerContext();
    }

    @Override
    public final WorldData getCurrentWorld() {
        this.detectAndHandleBrokenLoading();
        return this.currentWorld;
    }

    /**
     * Called when a new world is initialized to discover the
     *
     * @param world The new world
     */
    public final void initWorld(World world) {
        if (this.currentWorld != null) {
            if (this.mcWorld == world) {
                return;
            }
            this.closeWorld();
        }
        this.mcWorld = world;
        this.getSaveDirectories(world).ifPresent(dirs -> {
            final Path worldDir = dirs.getFirst();
            final Path readmeDir = dirs.getSecond();

            try {
                // lol wtf is this baritone folder in my minecraft save?
                // good thing we have a readme
                Files.createDirectories(readmeDir);
                Files.write(
                        readmeDir.resolve("readme.txt"),
                        "https://github.com/cabaletta/baritone\n".getBytes(StandardCharsets.US_ASCII));
            } catch (IOException ignored) {
            }

            // We will actually store the world data in a subfolder: "DIM<id>"
            final Path worldDataDir = this.getWorldDataDirectory(worldDir, world);
            try {
                Files.createDirectories(worldDataDir);
            } catch (IOException ignored) {
            }

            System.out.println("Baritone world data dir: " + worldDataDir);
            synchronized (worldCache) {
                final int dimension = world.provider.getDimensionType().getId();
                WorldCacheEntry entry = worldCache.get(worldDataDir);
                if (entry == null) {
                    entry = new WorldCacheEntry(new WorldData(worldDataDir, dimension));
                    worldCache.put(worldDataDir, entry);
                } else {
                    entry.references++;
                }
                this.currentWorld = entry.data;
            }
        });
    }

    public final void closeWorld() {
        WorldData world = this.currentWorld;
        this.currentWorld = null;
        this.mcWorld = null;
        if (world == null) {
            return;
        }
        boolean shouldClose = false;
        synchronized (worldCache) {
            WorldCacheEntry entry = worldCache.get(world.directory);
            if (entry == null || entry.data != world) {
                shouldClose = true;
            } else if (--entry.references <= 0) {
                worldCache.remove(world.directory);
                shouldClose = true;
            }
        }
        if (shouldClose) {
            world.onClose();
        }
    }

    private Path getWorldDataDirectory(Path parent, World world) {
        return parent.resolve("DIM" + world.provider.getDimensionType().getId());
    }

    /**
     * @param world The world
     * @return An {@link Optional} containing the world's baritone dir and readme
     *         dir, or {@link Optional#empty()} if
     *         the world isn't valid for caching.
     */
    private Optional<Tuple<Path, Path>> getSaveDirectories(World world) {
        Path worldDir;
        Path readmeDir;

        // If there is an integrated server running (Aka Singleplayer) then do magic to
        // find the world save file
        if (ctx.minecraft().isSingleplayer()) {
            final int dimension = world.provider.getDimensionType().getId();
            final WorldServer localServerWorld = ctx.minecraft().getIntegratedServer().getWorld(dimension);
            if (localServerWorld != null
                    && localServerWorld.getChunkProvider() instanceof IChunkProviderServer) {
                final IChunkProviderServer provider = (IChunkProviderServer) localServerWorld.getChunkProvider();
                if (provider.getChunkLoader() instanceof IAnvilChunkLoader) {
                    final IAnvilChunkLoader loader = (IAnvilChunkLoader) provider.getChunkLoader();
                    worldDir = loader.getChunkSaveLocation().toPath();

                    // Gets the "depth" of this directory relative to the game's run directory, 2 is
                    // the location of the world
                    if (worldDir.relativize(ctx.minecraft().mcDataDir.toPath()).getNameCount() != 2) {
                        // subdirectory of the main save directory for this world
                        worldDir = worldDir.getParent();
                    }

                    worldDir = worldDir.resolve("shadowbaritone");
                    readmeDir = worldDir;
                    return Optional.of(new Tuple<>(worldDir, readmeDir));
                }
            }

            worldDir = baritone.getDirectory().resolve("singleplayer");
            readmeDir = worldDir;
        } else { // Otherwise, the server must be remote...
            String folderName;
            final ServerData serverData = ctx.minecraft().getCurrentServerData();
            if (serverData != null) {
                folderName = serverData.serverIP;
            } else {
                // replaymod causes null currentServerData and false singleplayer.
                System.out.println("World seems to be a replay. Not loading Baritone cache.");
                currentWorld = null;
                mcWorld = ctx.world();
                return Optional.empty();
            }
            // 服务器地址可能带端口、尾随空格、颜色码甚至路径分隔符（有些服的服名/地址里就有），
            // 直接 resolve 会抛 InvalidPathException（Trailing char < > at index N），
            // 每个区块包都抛一次，最后被 Nexus 的熔断器判成 packet failure 直接断线。
            folderName = sanitizeFolderName(folderName);
            // TODO: This should probably be in "baritone/servers"
            worldDir = baritone.getDirectory().resolve(folderName);
            // Just write the readme to the baritone directory instead of each server save
            // in it
            readmeDir = baritone.getDirectory();
        }

        return Optional.of(new Tuple<>(worldDir, readmeDir));
    }

    /**
     * 把服务器地址洗成能当目录名的字符串。
     * 原版只把 ':' 换成 '_'，但实际服里见过尾随空格、颜色码、
     * '/' '\\' '?' '*' 之类的字符，Path.resolve 会直接抛
     * InvalidPathException，整个 Baritone 缓存初始化就炸了。
     */
    private static String sanitizeFolderName(String raw) {
        if (raw == null) {
            return "unknown_server";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c < 0x20 || c == 0x7F) {
                continue;
            }
            switch (c) {
                case ':':
                case '/':
                case '\\':
                case '*':
                case '?':
                case '"':
                case '<':
                case '>':
                case '|':
                case '\u00a7':
                    sb.append('_');
                    break;
                default:
                    sb.append(c);
            }
        }
        String name = sb.toString().replace("\u00a7", "").trim();
        // Windows 不允许目录名以点或空格结尾
        while (name.endsWith(".") || name.endsWith(" ")) {
            name = name.substring(0, name.length() - 1);
        }
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            return "unknown_server";
        }
        if (name.length() > 120) {
            name = name.substring(0, 120);
        }
        return name;
    }

    /**
     * Why does this exist instead of fixing the event? Some mods break the event.
     * Lol.
     */
    private void detectAndHandleBrokenLoading() {
        // When Mythos-Nexus is swapping mc.world between bot sessions
        // (withContext push/pop), mcWorld briefly points at a different
        // session's WorldClient — not a real load/unload. Skip detection
        // so we don't teardown/reinit the cache on every packet dispatch.
        // SessionPlayerContext's world() is a pinned Supplier (not mc.world),
        // so no swap can happen on a bot tick thread — let it detect normally
        // or worldData stays null forever and bsi.isLoaded() returns false
        // for every chunk, starving A* to 2-5 node paths.
        if (ctx instanceof com.mythos.mythosScriptMod.shadowbaritone.utils.player.BaritonePlayerContext
                && com.mythos.mythosScriptMod.mythosScriptMod.nexusInBackgroundContext()) return;
        if (this.mcWorld != ctx.world()) {
            if (this.currentWorld != null) {
                System.out.println("mc.world unloaded unnoticed! Unloading Baritone cache now.");
                closeWorld();
            }
            if (ctx.world() != null) {
                System.out.println("mc.world loaded unnoticed! Loading Baritone cache now.");
                initWorld(ctx.world());
            }
        } else if (this.currentWorld == null && ctx.world() != null
                && (ctx.minecraft().isSingleplayer() || ctx.minecraft().getCurrentServerData() != null)) {
            System.out.println("Retrying to load Baritone cache");
            initWorld(ctx.world());
        }
    }
}
