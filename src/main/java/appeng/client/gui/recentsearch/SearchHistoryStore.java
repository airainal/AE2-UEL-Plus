/*
 * This file is part of Applied Energistics 2.
 * Copyright (c) 2013 - 2015, AlgorithmX2, All rights reserved.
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

package appeng.client.gui.recentsearch;


import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;


/**
 * Stores per-player search history with favorites support.
 * Persisted as JSON in the config directory.
 */
public final class SearchHistoryStore {

    public static final int MAX_VISIBLE_ENTRIES = 10;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String UNKNOWN_PLAYER = "unknown";
    private static final String FILE_NAME = "appliedenergistics2_search_history.json";

    private static final Map<String, PlayerHistory> HISTORY_BY_PLAYER = new HashMap<>();
    private static String loadedPlayerKey;
    private static boolean loaded;

    private SearchHistoryStore() {
    }

    // --- Public API ---

    public static List<SearchEntry> getVisibleEntries() {
        ensureLoaded();
        PlayerHistory history = currentHistory();
        List<SearchEntry> entries = history.entries();
        List<SearchEntry> visibleEntries = history.favoritesEnabled
                ? favoriteEntriesFirst(entries)
                : entries;
        int count = Math.min(MAX_VISIBLE_ENTRIES, visibleEntries.size());
        return Collections.unmodifiableList(new ArrayList<>(visibleEntries.subList(0, count)));
    }

    public static boolean isEnabled() {
        ensureLoaded();
        return currentHistory().enabled;
    }

    public static void setEnabled(boolean enabled) {
        ensureLoaded();
        currentHistory().enabled = enabled;
        save();
    }

    public static boolean isApplyOnClick() {
        ensureLoaded();
        return currentHistory().applyOnClick;
    }

    public static void setApplyOnClick(boolean applyOnClick) {
        ensureLoaded();
        currentHistory().applyOnClick = applyOnClick;
        save();
    }

    public static boolean isDeleteButtonsEnabled() {
        ensureLoaded();
        return currentHistory().deleteButtonsEnabled;
    }

    public static void setDeleteButtonsEnabled(boolean deleteButtonsEnabled) {
        ensureLoaded();
        currentHistory().deleteButtonsEnabled = deleteButtonsEnabled;
        save();
    }

    public static boolean isFavoritesEnabled() {
        ensureLoaded();
        return currentHistory().favoritesEnabled;
    }

    public static void setFavoritesEnabled(boolean favoritesEnabled) {
        ensureLoaded();
        currentHistory().favoritesEnabled = favoritesEnabled;
        save();
    }

    public static boolean isKeyboardNavigationEnabled() {
        ensureLoaded();
        return currentHistory().keyboardNavigationEnabled;
    }

    public static void setKeyboardNavigationEnabled(boolean keyboardNavigationEnabled) {
        ensureLoaded();
        currentHistory().keyboardNavigationEnabled = keyboardNavigationEnabled;
        save();
    }

    public static void record(String value) {
        if (!isEnabled() || value == null || value.trim().isEmpty()) {
            return;
        }

        ensureLoaded();
        List<SearchEntry> history = currentHistory().entries();
        boolean favorite = false;
        for (int i = 0; i < history.size(); i++) {
            SearchEntry entry = history.get(i);
            if (entry.value.equals(value)) {
                favorite = entry.favorite;
                history.remove(i);
                break;
            }
        }

        history.add(0, new SearchEntry(value, favorite));
        save();
    }

    public static void remove(String value) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }

        ensureLoaded();
        if (removeEntry(value)) {
            save();
        }
    }

    public static void setFavorite(String value, boolean favorite) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }

        ensureLoaded();
        List<SearchEntry> history = currentHistory().entries();
        for (int i = 0; i < history.size(); i++) {
            SearchEntry entry = history.get(i);
            if (!entry.value.equals(value)) {
                continue;
            }

            if (entry.favorite == favorite) {
                return;
            }

            history.set(i, new SearchEntry(value, favorite));
            if (favorite) {
                SearchEntry updated = history.remove(i);
                history.add(0, updated);
            }
            save();
            return;
        }
    }

    public static void toggleFavorite(String value) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }

        ensureLoaded();
        List<SearchEntry> history = currentHistory().entries();
        for (int i = 0; i < history.size(); i++) {
            SearchEntry entry = history.get(i);
            if (!entry.value.equals(value)) {
                continue;
            }

            if (entry.favorite) {
                history.set(i, new SearchEntry(value, false));
            } else {
                history.remove(i);
                history.add(0, new SearchEntry(value, true));
            }
            save();
            return;
        }
    }

    public static void toggleFavoriteForSearch(String value) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }

        ensureLoaded();
        List<SearchEntry> history = currentHistory().entries();
        for (int i = 0; i < history.size(); i++) {
            SearchEntry entry = history.get(i);
            if (!entry.value.equals(value)) {
                continue;
            }

            if (entry.favorite) {
                history.set(i, new SearchEntry(value, false));
            } else {
                history.remove(i);
                history.add(0, new SearchEntry(value, true));
            }
            save();
            return;
        }

        history.add(0, new SearchEntry(value, true));
        save();
    }

    public static boolean isFavorite(String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }

        ensureLoaded();
        for (SearchEntry entry : currentHistory().entries()) {
            if (entry.value.equals(value)) {
                return entry.favorite;
            }
        }

        return false;
    }

    public static void clear() {
        ensureLoaded();
        currentHistory().entries().clear();
        save();
    }

    // --- Internal ---

    private static PlayerHistory currentHistory() {
        PlayerHistory h = HISTORY_BY_PLAYER.get(currentPlayerKey());
        if (h == null) {
            h = new PlayerHistory();
            HISTORY_BY_PLAYER.put(currentPlayerKey(), h);
        }
        return h;
    }

    private static List<SearchEntry> favoriteEntriesFirst(List<SearchEntry> entries) {
        List<SearchEntry> ordered = new ArrayList<>(entries.size());
        for (SearchEntry entry : entries) {
            if (entry.favorite) {
                ordered.add(entry);
            }
        }
        for (SearchEntry entry : entries) {
            if (!entry.favorite) {
                ordered.add(entry);
            }
        }
        return ordered;
    }

    private static void ensureLoaded() {
        String playerKey = currentPlayerKey();
        if (loaded && playerKey.equals(loadedPlayerKey)) {
            return;
        }

        loaded = true;
        loadedPlayerKey = playerKey;
        HISTORY_BY_PLAYER.clear();
        load();
    }

    private static String currentPlayerKey() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getSession() == null) {
            return UNKNOWN_PLAYER;
        }

        UUID profileId = mc.getSession().getProfile().getId();
        return profileId != null ? profileId.toString() : mc.getSession().getProfile().getName();
    }

    private static Path filePath() {
        File mcDir = Minecraft.getMinecraft().gameDir;
        return new File(mcDir, "config").toPath().resolve(FILE_NAME);
    }

    private static void load() {
        Path path = filePath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        try {
            String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            JsonObject root = new JsonParser().parse(content).getAsJsonObject();
            JsonObject players = root.getAsJsonObject("players");
            if (players == null) {
                return;
            }

            for (Map.Entry<String, JsonElement> entry : players.entrySet()) {
                if (!entry.getValue().isJsonArray()) {
                    continue;
                }

                PlayerHistory history = new PlayerHistory();
                Map<String, SearchEntry> values = new LinkedHashMap<>();
                for (JsonElement element : entry.getValue().getAsJsonArray()) {
                    SearchEntry parsed = parseEntry(element);
                    if (parsed == null) {
                        continue;
                    }

                    SearchEntry existing = values.get(parsed.value);
                    if (existing == null || (!existing.favorite && parsed.favorite)) {
                        values.put(parsed.value, parsed);
                    }
                }

                history.entries().addAll(values.values());
                HISTORY_BY_PLAYER.put(entry.getKey(), history);
            }

            JsonObject settings = root.getAsJsonObject("settings");
            if (settings != null) {
                for (Map.Entry<String, JsonElement> entry : settings.entrySet()) {
                    if (!entry.getValue().isJsonObject()) {
                        continue;
                    }

                    JsonObject state = entry.getValue().getAsJsonObject();
                    PlayerHistory history = HISTORY_BY_PLAYER.get(entry.getKey());
                    if (history == null) {
                        history = new PlayerHistory();
                        HISTORY_BY_PLAYER.put(entry.getKey(), history);
                    }
                    if (state.has("enabled")) {
                        history.enabled = state.get("enabled").getAsBoolean();
                    }
                    if (state.has("applyOnClick")) {
                        history.applyOnClick = state.get("applyOnClick").getAsBoolean();
                    }
                    if (state.has("deleteButtonsEnabled")) {
                        history.deleteButtonsEnabled = state.get("deleteButtonsEnabled").getAsBoolean();
                    }
                    if (state.has("favoritesEnabled")) {
                        history.favoritesEnabled = state.get("favoritesEnabled").getAsBoolean();
                    }
                    if (state.has("keyboardNavigationEnabled")) {
                        history.keyboardNavigationEnabled = state.get("keyboardNavigationEnabled").getAsBoolean();
                    }
                }
            }
        } catch (Exception ignored) {
            // A malformed local history should never prevent the game from starting.
        }
    }

    private static SearchEntry parseEntry(JsonElement element) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            return new SearchEntry(element.getAsString(), false);
        }

        if (!element.isJsonObject()) {
            return null;
        }

        JsonObject object = element.getAsJsonObject();
        if (!object.has("value")
                || !object.get("value").isJsonPrimitive()
                || !object.get("value").getAsJsonPrimitive().isString()) {
            return null;
        }

        String value = object.get("value").getAsString();
        boolean favorite = object.has("favorite") && object.get("favorite").getAsBoolean();
        return new SearchEntry(value, favorite);
    }

    private static void save() {
        Path path = filePath();
        try {
            Files.createDirectories(path.getParent());

            JsonObject players = new JsonObject();
            JsonObject settings = new JsonObject();
            for (Map.Entry<String, PlayerHistory> entry : HISTORY_BY_PLAYER.entrySet()) {
                JsonArray values = new JsonArray();
                for (SearchEntry historyEntry : entry.getValue().entries()) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("value", historyEntry.value);
                    obj.addProperty("favorite", historyEntry.favorite);
                    values.add(obj);
                }
                players.add(entry.getKey(), values);

                JsonObject state = new JsonObject();
                state.addProperty("enabled", entry.getValue().enabled);
                state.addProperty("applyOnClick", entry.getValue().applyOnClick);
                state.addProperty("deleteButtonsEnabled", entry.getValue().deleteButtonsEnabled);
                state.addProperty("favoritesEnabled", entry.getValue().favoritesEnabled);
                state.addProperty("keyboardNavigationEnabled", entry.getValue().keyboardNavigationEnabled);
                settings.add(entry.getKey(), state);
            }

            JsonObject root = new JsonObject();
            root.add("players", players);
            root.add("settings", settings);
            Files.write(path, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Search history is optional local convenience data.
        }
    }

    private static boolean removeEntry(String value) {
        List<SearchEntry> history = currentHistory().entries();
        for (int i = 0; i < history.size(); i++) {
            if (history.get(i).value.equals(value)) {
                history.remove(i);
                return true;
            }
        }
        return false;
    }

    // --- Inner classes ---

    public static final class SearchEntry {
        public final String value;
        public final boolean favorite;

        public SearchEntry(String value, boolean favorite) {
            this.value = value;
            this.favorite = favorite;
        }
    }

    private static final class PlayerHistory {
        private final List<SearchEntry> entries = new ArrayList<>();
        boolean enabled = true;
        boolean applyOnClick = true;
        boolean deleteButtonsEnabled = true;
        boolean favoritesEnabled = true;
        boolean keyboardNavigationEnabled = true;

        List<SearchEntry> entries() {
            return entries;
        }
    }
}
