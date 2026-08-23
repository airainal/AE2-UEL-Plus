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


import appeng.api.AEApi;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.container.implementations.ContainerPatternEncoder;
import appeng.core.sync.AppEngPacket;
import appeng.core.sync.network.INetworkInfo;
import appeng.container.slot.AppEngSlot;
import appeng.container.slot.SlotRestrictedInput;
import appeng.helpers.IContainerCraftingPacket;
import appeng.util.helpers.ProviderUtil;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.items.IItemHandler;

import java.io.DataInputStream;
import java.io.IOException;


/**
 * C2S: 将编码终端中已编码的样板上传到指定供应器。
 */
public class PacketProviderPatternUpload extends AppEngPacket {

    private static final ResourceLocation AE2FC_DENSE_PATTERN_ID = new ResourceLocation("ae2fc", "dense_encoded_pattern");

    private long providerId;

    // automatic.
    public PacketProviderPatternUpload(final ByteBuf stream) throws IOException {
        final DataInputStream dis = new DataInputStream(this.getPacketByteArray(stream, stream.readerIndex(), stream.readableBytes()));
        this.providerId = dis.readLong();
    }

    // api
    public PacketProviderPatternUpload(final long providerId) throws IOException {
        this.providerId = providerId;

        final ByteBuf data = Unpooled.buffer();

        data.writeInt(this.getPacketID());

        data.writeLong(providerId);

        this.configureWrite(data);
    }

    @Override
    public void serverPacketData(final INetworkInfo manager, final AppEngPacket packet, final EntityPlayer player) {
        final EntityPlayerMP pmp = (EntityPlayerMP) player;
        final Container container = pmp.openContainer;

        if (!(container instanceof ContainerPatternEncoder)) {
            return;
        }

        final ContainerPatternEncoder encoder = (ContainerPatternEncoder) container;
        IItemHandler patternInventory = encoder.getInventoryByName("pattern");
        if (patternInventory == null) {
            // 无线样板终端在容器内部持有 pattern 库存（槽位 1 为已编码样板输出）
            for (Slot slot : container.inventorySlots) {
                if (slot instanceof SlotRestrictedInput
                        && ((SlotRestrictedInput) slot).getPlaceableItemType() == SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN
                        && slot.getSlotIndex() == 1) {
                    patternInventory = ((AppEngSlot) slot).getItemHandler();
                    break;
                }
            }
        }
        if (patternInventory == null) {
            return;
        }

        // 槽位 1 是已编码的样板输出
        final ItemStack encodedPattern = patternInventory.getStackInSlot(1);
        if (encodedPattern == null || encodedPattern.isEmpty() || !isSupportedPattern(encodedPattern)) {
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

        try {
            final ICraftingProvider targetProvider = ProviderUtil.findProvider(grid, this.providerId);
            if (targetProvider == null) {
                return;
            }

            if (ProviderUtil.insertPattern(targetProvider, encodedPattern)) {
                // 上传成功后清空编码终端的样板输出槽位
                patternInventory.extractItem(1, 1, false);
            }
        } catch (final Throwable t) {
            t.printStackTrace();
        }
    }

    private static boolean isSupportedPattern(final ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }

        if (AEApi.instance().definitions().items().encodedPattern().isSameAs(stack)) {
            return true;
        }

        // 兼容 AE2FluidCraft 的致密样板
        final ResourceLocation registryName = stack.getItem().getRegistryName();
        return registryName != null && AE2FC_DENSE_PATTERN_ID.equals(registryName);
    }
}
