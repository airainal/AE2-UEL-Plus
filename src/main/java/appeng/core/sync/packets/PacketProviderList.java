/*
 * This file is part of Applied Energistics 2.
 * Copyright (c) 2013 - 2014, AlgorithmX2, All rights reserved.
 *
 * Applied Energistics 2 is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Applied Energistics 2 is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Applied Energistics 2.  If not, see <http://www.gnu.org/licenses/lgpl>.
 */

package appeng.core.sync.packets;


import appeng.client.gui.implementations.GuiProviderSelect;
import appeng.core.AELog;
import appeng.core.sync.AppEngPacket;
import appeng.core.sync.network.INetworkInfo;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;


/**
 * S2C: 返回供应器列表到客户端，客户端打开供应器选择界面。
 */
public class PacketProviderList extends AppEngPacket {

    private static final int MAX_PROVIDER_COUNT = 10000;
    // writeUTF 使用 2 字节长度前缀（上限 65535 字节），中文按 3 字节/字符计算留出余量
    private static final int MAX_PROVIDER_NAME_CHARS = 20000;

    private List<Long> ids;
    private List<String> names;
    private List<Integer> emptySlots;

    // automatic.
    public PacketProviderList(final ByteBuf stream) throws IOException {
        final DataInputStream dis = new DataInputStream(this.getPacketByteArray(stream, stream.readerIndex(), stream.readableBytes()));
        final int size = dis.readInt();
        if (size < 0 || size > MAX_PROVIDER_COUNT) {
            throw new IllegalArgumentException("Invalid providers list size: " + size);
        }

        this.ids = new ArrayList<>(size);
        this.names = new ArrayList<>(size);
        this.emptySlots = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            this.ids.add(dis.readLong());
            this.names.add(dis.readUTF());
            this.emptySlots.add(dis.readInt());
        }
    }

    // api
    public PacketProviderList(final List<Long> ids, final List<String> names, final List<Integer> emptySlots) throws IOException {
        this.ids = ids;
        this.names = names;
        this.emptySlots = emptySlots;

        final ByteBuf data = Unpooled.buffer();

        data.writeInt(this.getPacketID());

        final ByteArrayOutputStream bos = new ByteArrayOutputStream();
        final DataOutputStream dos = new DataOutputStream(bos);
        final int size = Math.min(ids.size(), Math.min(names.size(), emptySlots.size()));
        dos.writeInt(size);
        for (int i = 0; i < size; i++) {
            dos.writeLong(ids.get(i));
            String name = names.get(i) == null ? "" : names.get(i);
            if (name.length() > MAX_PROVIDER_NAME_CHARS) {
                name = name.substring(0, MAX_PROVIDER_NAME_CHARS);
            }
            dos.writeUTF(name);
            dos.writeInt(Math.max(0, emptySlots.get(i)));
        }

        data.writeBytes(bos.toByteArray());

        this.configureWrite(data);
    }

    @Override
    public void clientPacketData(final INetworkInfo network, final AppEngPacket packet, final EntityPlayer player) {
        final Minecraft mc = Minecraft.getMinecraft();
        try {
            mc.addScheduledTask(() -> mc.displayGuiScreen(new GuiProviderSelect(mc.currentScreen, this.ids, this.names, this.emptySlots)));
        } catch (final Throwable t) {
            AELog.error(t);
        }
    }
}
