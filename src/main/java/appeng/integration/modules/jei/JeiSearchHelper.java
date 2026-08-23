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

package appeng.integration.modules.jei;


import mezz.jei.Internal;
import mezz.jei.api.IBookmarkOverlay;
import mezz.jei.api.IIngredientListOverlay;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRegistry;
import net.minecraft.item.ItemStack;


/**
 * JEI 搜索辅助：取鼠标悬停的 JEI 物品/书签并转换为可搜索的物品显示名。
 * 仅在 JEI 存在时由 {@link appeng.client.gui.implementations.GuiMEMonitorable} 调用。
 */
public final class JeiSearchHelper {

    private JeiSearchHelper() {
    }

    /**
     * @return 鼠标下方悬停的 JEI 物品或书签物品，不存在时返回 null。
     */
    public static Object getIngredientUnderMouse() {
        final IJeiRuntime runtime = Internal.getRuntime();
        if (runtime == null) {
            return null;
        }

        final IIngredientListOverlay ingredientListOverlay = runtime.getIngredientListOverlay();
        if (ingredientListOverlay != null) {
            final Object ingredient = ingredientListOverlay.getIngredientUnderMouse();
            if (ingredient != null) {
                return ingredient;
            }
        }

        final IBookmarkOverlay bookmarkOverlay = runtime.getBookmarkOverlay();
        if (bookmarkOverlay != null) {
            return bookmarkOverlay.getIngredientUnderMouse();
        }

        return null;
    }

    /**
     * @return 物品的显示名称，无法获取时返回 null。
     */
    public static String getItemDisplayName(final Object ingredient) {
        if (ingredient instanceof ItemStack) {
            final ItemStack stack = (ItemStack) ingredient;
            if (!stack.isEmpty()) {
                return stack.getDisplayName();
            }
        }

        final IIngredientRegistry ingredientRegistry = Internal.getIngredientRegistry();
        if (ingredientRegistry != null) {
            final IIngredientHelper<Object> helper = ingredientRegistry.getIngredientHelper(ingredient);
            if (helper != null) {
                return helper.getDisplayName(ingredient);
            }
        }

        return null;
    }
}
