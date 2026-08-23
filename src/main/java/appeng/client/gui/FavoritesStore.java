/*
 * This file is part of Applied Energistics 2.
 * Copyright (c) 2013 - 2026, AlgorithmX2, All rights reserved.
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

package appeng.client.gui;


import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;


/**
 * Stores per-player "favorite" (pinned) items and fluids for terminal GUIs.
 * Pinned entries are kept at the very top of the terminal item/fluid list.
 * Persisted as a JSON file in the config directory, mirroring the pattern used
 * by {@link appeng.client.gui.recentsearch.SearchHistoryStore}.
 */
public final class FavoritesStore {

    private static final String FILE_NAME = "appliedenergistics2_favorites.json";
    private static final String UNKNOWN_PLAYER = "unknown";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Map<String, List<ItemStack>> ITEM_FAVORITES = new HashMap<>();
    private static final Map<String, List<FluidStack>> FLUID_FAVORITES = new HashMap<>();
    private static String loadedPlayerKey;
    private static boolean loaded;

    private FavoritesStore() {
    }

    // --- Public API ---

    public static boolean isFavorite(final IAEItemStack stack) {
        if (stack == null) {
            return false;
        }
        ensureLoaded();
        final List<ItemStack> favorites = currentItemFavorites();
        if (favorites.isEmpty()) {
            return false;
        }
        for (final ItemStack favorite : favorites) {
            if (stack.isSameType(favorite)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isFavorite(final IAEFluidStack stack) {
        if (stack == null) {
            return false;
        }
        ensureLoaded();
        final List<FluidStack> favorites = currentFluidFavorites();
        if (favorites.isEmpty()) {
            return false;
        }
        final FluidStack fluid = stack.getFluidStack();
        for (final FluidStack favorite : favorites) {
            if (favorite.isFluidEqual(fluid)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasFavorites() {
        ensureLoaded();
        return !currentItemFavorites().isEmpty() || !currentFluidFavorites().isEmpty();
    }

    public static void toggle(final IAEItemStack stack) {
        if (stack == null) {
            return;
        }
        ensureLoaded();
        final List<ItemStack> favorites = mutableItemFavorites();
        final ItemStack definition = stack.getDefinition();

        final Iterator<ItemStack> iterator = favorites.iterator();
        while (iterator.hasNext()) {
            if (stack.isSameType(iterator.next())) {
                iterator.remove();
                save();
                return;
            }
        }

        favorites.add(definition.copy());
        save();
    }

    public static void toggle(final IAEFluidStack stack) {
        if (stack == null) {
            return;
        }
        ensureLoaded();
        final List<FluidStack> favorites = mutableFluidFavorites();
        final FluidStack fluid = stack.getFluidStack();

        final Iterator<FluidStack> iterator = favorites.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().isFluidEqual(fluid)) {
                iterator.remove();
                save();
                return;
            }
        }

        favorites.add(fluid.copy());
        save();
    }

    // --- Internal ---

    private static List<ItemStack> currentItemFavorites() {
        return ITEM_FAVORITES.getOrDefault(loadedPlayerKey, Collections.emptyList());
    }

    private static List<FluidStack> currentFluidFavorites() {
        return FLUID_FAVORITES.getOrDefault(loadedPlayerKey, Collections.emptyList());
    }

    private static List<ItemStack> mutableItemFavorites() {
        return ITEM_FAVORITES.computeIfAbsent(loadedPlayerKey, key -> new ArrayList<>());
    }

    private static List<FluidStack> mutableFluidFavorites() {
        return FLUID_FAVORITES.computeIfAbsent(loadedPlayerKey, key -> new ArrayList<>());
    }

    private static void ensureLoaded() {
        final String playerKey = currentPlayerKey();
        if (loaded && playerKey.equals(loadedPlayerKey)) {
            return;
        }
        loaded = true;
        loadedPlayerKey = playerKey;
        ITEM_FAVORITES.clear();
        FLUID_FAVORITES.clear();
        load();
    }

    private static String currentPlayerKey() {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getSession() == null) {
            return UNKNOWN_PLAYER;
        }
        final UUID profileId = mc.getSession().getProfile().getId();
        return profileId != null ? profileId.toString() : mc.getSession().getProfile().getName();
    }

    private static Path filePath() {
        final File mcDir = Minecraft.getMinecraft().gameDir;
        return new File(mcDir, "config").toPath().resolve(FILE_NAME);
    }

    private static void load() {
        final Path path = filePath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        try {
            final String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            final JsonObject root = new JsonParser().parse(content).getAsJsonObject();
            final JsonObject players = root.getAsJsonObject("players");
            if (players == null) {
                return;
            }

            for (final Map.Entry<String, JsonElement> entry : players.entrySet()) {
                if (!entry.getValue().isJsonObject()) {
                    continue;
                }
                final JsonObject player = entry.getValue().getAsJsonObject();

                final List<ItemStack> items = new ArrayList<>();
                final JsonArray itemArray = player.getAsJsonArray("items");
                if (itemArray != null) {
                    for (final JsonElement element : itemArray) {
                        final ItemStack stack = parseItemStack(element);
                        if (stack != null && !stack.isEmpty()) {
                            items.add(stack);
                        }
                    }
                }
                ITEM_FAVORITES.put(entry.getKey(), items);

                final List<FluidStack> fluids = new ArrayList<>();
                final JsonArray fluidArray = player.getAsJsonArray("fluids");
                if (fluidArray != null) {
                    for (final JsonElement element : fluidArray) {
                        final FluidStack stack = parseFluidStack(element);
                        if (stack != null) {
                            fluids.add(stack);
                        }
                    }
                }
                FLUID_FAVORITES.put(entry.getKey(), fluids);
            }
        } catch (final IOException e) {
            // Ignore malformed files; favorites will just start empty.
        }
    }

    private static void save() {
        final JsonObject root = new JsonObject();
        final JsonObject players = new JsonObject();
        root.add("players", players);

        final JsonObject player = new JsonObject();

        final JsonArray items = new JsonArray();
        for (final ItemStack stack : mutableItemFavorites()) {
            items.add(stack.serializeNBT().toString());
        }
        player.add("items", items);

        final JsonArray fluids = new JsonArray();
        for (final FluidStack stack : mutableFluidFavorites()) {
            final NBTTagCompound tag = new NBTTagCompound();
            stack.writeToNBT(tag);
            fluids.add(tag.toString());
        }
        player.add("fluids", fluids);

        players.add(loadedPlayerKey, player);

        try {
            final Path path = filePath();
            Files.createDirectories(path.getParent());
            Files.write(path, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
        } catch (final IOException e) {
            // Ignore write errors; favorites simply won't persist.
        }
    }

    private static ItemStack parseItemStack(final JsonElement element) {
        try {
            final NBTTagCompound compound = JsonToNBT.getTagFromJson(element.getAsString());
            return new ItemStack(compound);
        } catch (final NBTException | RuntimeException e) {
            return null;
        }
    }

    private static FluidStack parseFluidStack(final JsonElement element) {
        try {
            final NBTTagCompound compound = JsonToNBT.getTagFromJson(element.getAsString());
            return FluidStack.loadFluidStackFromNBT(compound);
        } catch (final NBTException | RuntimeException e) {
            return null;
        }
    }
}
