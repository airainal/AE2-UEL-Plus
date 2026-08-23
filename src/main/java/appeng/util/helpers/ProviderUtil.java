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

package appeng.util.helpers;


import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.helpers.IInterfaceHost;
import appeng.parts.misc.PartInterface;
import appeng.tile.misc.TileInterface;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/**
 * 从 ME 网络中收集供应器（接口等）并上传样板到指定供应器的服务器端工具。
 */
public final class ProviderUtil {

    private static final String DEFAULT_PROVIDER_NAME = "Crafting Provider";

    private ProviderUtil() {
    }

    /**
     * 收集当前网格中的可用供应器。
     */
    public static void collectProviders(final IGrid grid, final List<Long> ids, final List<String> names, final List<Integer> slots) {
        final Set<Long> seenProviderIds = new HashSet<>();

        // 显式收集 block / part 形态的接口，可以稳定拿到 part 接口上的终端名与真实样板空槽数。
        collectInterfaceHosts(grid.getMachines(TileInterface.class), ids, names, slots, seenProviderIds);
        collectInterfaceHosts(grid.getMachines(PartInterface.class), ids, names, slots, seenProviderIds);

        // 再回退遍历网络中的其他供应器（ICraftingProvider）
        for (Class<? extends IGridHost> hostClass : grid.getMachinesClasses()) {
            if (!ICraftingProvider.class.isAssignableFrom(hostClass)) {
                continue;
            }

            for (IGridNode machineNode : grid.getMachines(hostClass)) {
                if (machineNode == null) {
                    continue;
                }

                Object machine = machineNode.getMachine();
                if (!(machine instanceof ICraftingProvider)) {
                    continue;
                }

                final long providerId = (long) machineNode.hashCode();
                if (!seenProviderIds.add(providerId)) {
                    continue;
                }

                String providerName = DEFAULT_PROVIDER_NAME;
                if (machine instanceof TileEntity) {
                    final TileEntity te = (TileEntity) machine;
                    if (te.getDisplayName() != null) {
                        providerName = te.getDisplayName().getUnformattedText();
                    }
                }

                ids.add(providerId);
                names.add(providerName);
                slots.add(getEmptyPatternSlots(machine));
            }
        }
    }

    /**
     * 根据 providerId（网络节点 hashCode）在网格中查找目标供应器。
     */
    public static ICraftingProvider findProvider(final IGrid grid, final long providerId) {
        for (Class<? extends IGridHost> hostClass : grid.getMachinesClasses()) {
            if (!ICraftingProvider.class.isAssignableFrom(hostClass)) {
                continue;
            }

            for (IGridNode machineNode : grid.getMachines(hostClass)) {
                if (machineNode == null) {
                    continue;
                }

                Object machine = machineNode.getMachine();
                if (!(machine instanceof ICraftingProvider)) {
                    continue;
                }

                if ((long) machineNode.hashCode() == providerId) {
                    return (ICraftingProvider) machine;
                }
            }
        }
        return null;
    }

    /**
     * 获取供应器上的样板库存（名称为 "patterns"）。
     */
    public static IItemHandler getPatternInventory(final Object provider) {
        if (provider instanceof TileInterface) {
            return ((TileInterface) provider).getInventoryByName("patterns");
        }
        if (provider instanceof PartInterface) {
            return ((PartInterface) provider).getInventoryByName("patterns");
        }

        // 兼容其他同样实现了 getInventoryByName 的供应器
        try {
            final Method getInventoryByNameMethod = provider.getClass().getMethod("getInventoryByName", String.class);
            final Object inv = getInventoryByNameMethod.invoke(provider, "patterns");
            if (inv instanceof IItemHandler) {
                return (IItemHandler) inv;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * 计算供应器上的样板库存中空槽的数量。
     */
    public static int getEmptyPatternSlots(final Object provider) {
        final IItemHandler patterns = getPatternInventory(provider);
        if (patterns == null) {
            return 0;
        }

        int emptySlots = 0;
        for (int i = 0; i < patterns.getSlots(); i++) {
            if (patterns.getStackInSlot(i).isEmpty()) {
                emptySlots++;
            }
        }
        return emptySlots;
    }

    /**
     * 将已编码样板插入供应器样板的第一个空槽位，成功返回 true。
     */
    public static boolean insertPattern(final Object provider, final ItemStack encodedPattern) {
        final IItemHandler patterns = getPatternInventory(provider);
        if (patterns != null) {
            for (int i = 0; i < patterns.getSlots(); i++) {
                final ItemStack slot = patterns.getStackInSlot(i);
                if (slot == null || slot.isEmpty()) {
                    final ItemStack copy = encodedPattern.copy();
                    copy.setCount(1);
                    final ItemStack remainder = patterns.insertItem(i, copy, false);
                    if (remainder == null || remainder.isEmpty()) {
                        return true;
                    }
                }
            }
        }

        // 备选方案：直接操作 IItemHandlerModifiable
        if (provider instanceof TileEntity && provider instanceof IItemHandlerModifiable) {
            final IItemHandlerModifiable inventory = (IItemHandlerModifiable) provider;
            for (int i = 0; i < inventory.getSlots(); i++) {
                final ItemStack slot = inventory.getStackInSlot(i);
                if (slot == null || slot.isEmpty()) {
                    final ItemStack copy = encodedPattern.copy();
                    copy.setCount(1);
                    inventory.setStackInSlot(i, copy);
                    return true;
                }
            }
        }
        return false;
    }

    private static void collectInterfaceHosts(final Iterable<IGridNode> machineNodes,
                                              final List<Long> ids,
                                              final List<String> names,
                                              final List<Integer> slots,
                                              final Set<Long> seenProviderIds) {
        if (machineNodes == null) {
            return;
        }

        for (IGridNode machineNode : machineNodes) {
            if (machineNode == null || !machineNode.isActive()) {
                continue;
            }

            final Object machine = machineNode.getMachine();
            if (!(machine instanceof IInterfaceHost)) {
                continue;
            }

            final IInterfaceHost interfaceHost = (IInterfaceHost) machine;
            final long providerId = (long) machineNode.hashCode();
            if (!seenProviderIds.add(providerId)) {
                continue;
            }

            final String providerName = interfaceHost.getInterfaceDuality().getTermName();
            ids.add(providerId);
            names.add(providerName);
            slots.add(getEmptyPatternSlots(interfaceHost));
        }
    }
}
