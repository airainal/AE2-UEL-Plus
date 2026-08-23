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


import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.core.sync.AppEngPacket;
import appeng.core.sync.network.INetworkInfo;
import appeng.core.sync.network.NetworkHandler;
import appeng.helpers.IContainerCraftingPacket;
import appeng.util.helpers.ProviderUtil;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;


/**
 * C2S: 请求当前网络中的可用供应器列表。
 * 当玩家点击编码终端上的上传按钮时发送此包。
 */
public class PacketProviderListRequest extends AppEngPacket {

    // automatic.
    public PacketProviderListRequest(final ByteBuf stream) throws IOException {
    }

    // api
    public PacketProviderListRequest() throws IOException {
        final ByteBuf data = Unpooled.buffer();

        data.writeInt(this.getPacketID());

        this.configureWrite(data);
    }

    @Override
    public void serverPacketData(final INetworkInfo manager, final AppEngPacket packet, final EntityPlayer player) {
        final EntityPlayerMP pmp = (EntityPlayerMP) player;
        final Container container = pmp.openContainer;

        if (!(container instanceof IContainerCraftingPacket)) {
            return;
        }

        final IGridNode node = ((IContainerCraftingPacket) container).getNetworkNode();
        if (node == null) {
            return;
        }

        final IGrid grid = node.getGrid();
        if (grid == null) {
            return;
        }

        final List<Long> ids = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        final List<Integer> slots = new ArrayList<>();

        try {
            ProviderUtil.collectProviders(grid, ids, names, slots);
            NetworkHandler.instance().sendTo(new PacketProviderList(ids, names, slots), pmp);
        } catch (final Throwable t) {
            t.printStackTrace();
        }
    }
}
