/*
 * This file is part of ViaProxy - https://github.com/RaphiMC/ViaProxy
 * Copyright (C) 2021-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package git.prayoadmii.viaproxyplus.saves.impl;

import com.viaversion.nbt.io.NBTIO;
import com.viaversion.nbt.limiter.TagLimiter;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import git.prayoadmii.viaproxyplus.ViaProxy;
import net.lenni0451.mcping.MCPing;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ServersSave {

    private static final int MAX_NBT_BYTES = 4 * 1024 * 1024;
    private static final int MAX_NBT_DEPTH = 64;

    private final Path file = new java.io.File(ViaProxy.getCwd(), "servers.dat").toPath();
    private final List<ServerEntry> servers = new ArrayList<>();

    public void load() throws IOException {
        if (!Files.exists(this.file)) return;
        final List<ServerEntry> loadedServers = readServers(this.file);
        this.servers.clear();
        this.servers.addAll(loadedServers);
    }

    public List<ServerEntry> getServers() {
        return Collections.unmodifiableList(this.servers);
    }

    public void addServer(final ServerEntry server) throws IOException {
        this.servers.add(server);
        try {
            this.save();
        } catch (IOException e) {
            this.servers.remove(this.servers.size() - 1);
            throw e;
        }
    }

    public void addServers(final List<ServerEntry> servers) throws IOException {
        this.servers.addAll(servers);
        try {
            this.save();
        } catch (IOException e) {
            for (int i = 0; i < servers.size(); i++) this.servers.remove(this.servers.size() - 1);
            throw e;
        }
    }

    public void updateServer(final int index, final ServerEntry server) throws IOException {
        final ServerEntry oldServer = this.servers.set(index, server);
        try {
            this.save();
        } catch (IOException e) {
            this.servers.set(index, oldServer);
            throw e;
        }
    }

    public void removeServer(final int index) throws IOException {
        final ServerEntry server = this.servers.remove(index);
        try {
            this.save();
        } catch (IOException e) {
            this.servers.add(index, server);
            throw e;
        }
    }

    public void moveServer(final int fromIndex, final int toIndex) throws IOException {
        if (fromIndex == toIndex) return;
        final ServerEntry server = this.servers.remove(fromIndex);
        this.servers.add(toIndex, server);
        try {
            this.save();
        } catch (IOException e) {
            this.servers.remove(toIndex);
            this.servers.add(fromIndex, server);
            throw e;
        }
    }

    public void save() throws IOException {
        final CompoundTag root = new CompoundTag();
        final ListTag<CompoundTag> serverList = new ListTag<>(CompoundTag.class);
        for (ServerEntry server : this.servers) {
            final CompoundTag entry = new CompoundTag();
            entry.putString("name", server.getName());
            entry.putString("ip", server.getAddress());
            entry.putBoolean("acceptTextures", server.acceptsTextures());
            entry.putBoolean("hidden", server.isHidden());
            if (server.getIconData() != null && !server.getIconData().isBlank()) {
                final String iconData = server.getIconData();
                final int dataPrefix = iconData.startsWith("data:") ? iconData.indexOf(',') : -1;
                entry.putString("icon", dataPrefix >= 0 ? iconData.substring(dataPrefix + 1) : iconData);
            }
            if (server.getAcceptedCodeOfConduct() != null) {
                entry.putInt("acceptedCodeOfConduct", server.getAcceptedCodeOfConduct());
            }
            if (server.preventsChatReports() != null) {
                entry.putBoolean("preventsChatReports", server.preventsChatReports());
            }
            serverList.add(entry);
        }
        root.put("servers", serverList);
        NBTIO.writer().named().write(this.file, root, false);
    }

    public List<ServerEntry> importServers(final Path file) throws IOException {
        return readServers(file);
    }

    private static List<ServerEntry> readServers(final Path file) throws IOException {
        final CompoundTag root = readRoot(file, isGzipCompressed(file));
        final ListTag<CompoundTag> serverList = root.getListTag("servers", CompoundTag.class);

        final List<ServerEntry> entries = new ArrayList<>();
        for (CompoundTag tag : serverList) {
            final String name = tag.getString("name", "").trim();
            final String address = tag.getString("ip", "").trim();
            if (name.isEmpty() || address.isEmpty()) continue;
            try {
                MCPing.pingModern().address(address);
                entries.add(new ServerEntry(
                        name,
                        address,
                        tag.getString("icon", null),
                        tag.getBoolean("acceptTextures", true),
                        tag.getBoolean("hidden", false),
                        tag.contains("acceptedCodeOfConduct") ? tag.getInt("acceptedCodeOfConduct") : null,
                        tag.contains("preventsChatReports") ? tag.getBoolean("preventsChatReports") : null
                ));
            } catch (IllegalArgumentException e) {
                git.prayoadmii.viaproxyplus.util.logging.Logger.LOGGER.warn("Skipping an invalid server address in {}", file, e);
            }
        }
        return entries;
    }

    private static boolean isGzipCompressed(final Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            return input.read() == 0x1f && input.read() == 0x8b;
        }
    }

    private static CompoundTag readRoot(final Path file, final boolean gzipCompressed) throws IOException {
        IOException namedReadError = null;
        try {
            final CompoundTag namedRoot = NBTIO.reader(CompoundTag.class)
                    .tagLimiter(TagLimiter.create(MAX_NBT_BYTES, MAX_NBT_DEPTH))
                    .named()
                    .read(file, gzipCompressed);
            if (namedRoot.getListTag("servers", CompoundTag.class) != null) return namedRoot;
        } catch (IOException e) {
            namedReadError = e;
        }

        try {
            final CompoundTag unnamedRoot = NBTIO.reader(CompoundTag.class)
                    .tagLimiter(TagLimiter.create(MAX_NBT_BYTES, MAX_NBT_DEPTH))
                    .read(file, gzipCompressed);
            if (unnamedRoot.getListTag("servers", CompoundTag.class) != null) return unnamedRoot;
        } catch (IOException e) {
            if (namedReadError != null) e.addSuppressed(namedReadError);
            throw e;
        }
        throw new IOException("The file does not contain a Minecraft server list", namedReadError);
    }

}
