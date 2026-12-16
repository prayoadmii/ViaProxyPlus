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

import javax.swing.*;
import java.awt.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import git.prayoadmii.viaproxyplus.util.logging.Logger;

public class ServerEntry {

    private String name;
    private String address;
    private String iconData;
    private final boolean acceptTextures;
    private final boolean hidden;
    private final Integer acceptedCodeOfConduct;
    private final Boolean preventsChatReports;
    private String motd = "";
    private Icon icon;
    private boolean iconLoaded;

    public ServerEntry(final String name, final String address) {
        this(name, address, null, true, false, null);
    }

    public ServerEntry(final String name, final String address, final String iconData, final boolean acceptTextures, final boolean hidden) {
        this(name, address, iconData, acceptTextures, hidden, null);
    }

    public ServerEntry(final String name, final String address, final String iconData, final boolean acceptTextures, final boolean hidden, final Integer acceptedCodeOfConduct) {
        this(name, address, iconData, acceptTextures, hidden, acceptedCodeOfConduct, null);
    }

    public ServerEntry(final String name, final String address, final String iconData, final boolean acceptTextures, final boolean hidden, final Integer acceptedCodeOfConduct, final Boolean preventsChatReports) {
        this.name = name;
        this.address = address;
        this.iconData = iconData;
        this.acceptTextures = acceptTextures;
        this.hidden = hidden;
        this.acceptedCodeOfConduct = acceptedCodeOfConduct;
        this.preventsChatReports = preventsChatReports;
    }

    public String getName() {
        return this.name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public String getAddress() {
        return this.address;
    }

    public void setAddress(final String address) {
        if (!this.address.equals(address)) {
            this.address = address;
            this.motd = "";
            this.setIconData(null);
        }
    }

    public String getIconData() {
        return this.iconData;
    }

    public void setIconData(final String iconData) {
        this.iconData = iconData;
        this.icon = null;
        this.iconLoaded = false;
    }

    public boolean acceptsTextures() {
        return this.acceptTextures;
    }

    public boolean isHidden() {
        return this.hidden;
    }

    public Integer getAcceptedCodeOfConduct() {
        return this.acceptedCodeOfConduct;
    }

    public Boolean preventsChatReports() {
        return this.preventsChatReports;
    }

    public String getMotd() {
        return this.motd;
    }

    public void setMotd(final String motd) {
        this.motd = motd;
    }

    public Icon getIcon() {
        if (this.iconLoaded) return this.icon;
        this.iconLoaded = true;
        if (this.iconData == null || this.iconData.isBlank()) return null;

        try {
            final int commaIndex = this.iconData.indexOf(',');
            final String encoded = commaIndex >= 0 ? this.iconData.substring(commaIndex + 1) : this.iconData;
            final Image image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(encoded)));
            if (image != null) {
                this.icon = new ImageIcon(image.getScaledInstance(32, 32, Image.SCALE_SMOOTH));
            } else {
                Logger.LOGGER.warn("Unsupported image data in a Minecraft server icon");
            }
        } catch (IllegalArgumentException | IOException e) {
            Logger.LOGGER.warn("Failed to decode a Minecraft server icon", e);
        }
        return this.icon;
    }

}
