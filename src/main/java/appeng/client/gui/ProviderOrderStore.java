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

package appeng.client.gui;


import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraftforge.fml.common.Loader;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * 供应器选择界面中的自由排序状态的持久化存储。
 * 记录供应器名称的显示顺序，供上下键排序功能使用。
 */
public final class ProviderOrderStore {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private static final List<String> ORDER = new ArrayList<>();
    private static final Path CONFIG_FILE;

    static {
        final Path configDir = Loader.instance().getConfigDir().toPath();
        CONFIG_FILE = configDir.resolve("appliedenergistics2").resolve("provider_order.json");
        load();
    }

    private ProviderOrderStore() {
    }

    /**
     * 将新出现的供应器名称追加到顺序列表的末尾，保持已有顺序不变。
     */
    public static void ensureNames(final Collection<String> names) {
        boolean changed = false;
        for (String name : names) {
            if (name != null && !name.isEmpty() && !ORDER.contains(name)) {
                ORDER.add(name);
                changed = true;
            }
        }
        if (changed) {
            save();
        }
    }

    public static int indexOf(final String name) {
        return ORDER.indexOf(name);
    }

    /**
     * 将名称移动到参考名称的前面（用于上移）。返回 true 表示顺序发生了改变。
     */
    public static boolean moveBefore(final String name, final String reference) {
        final int current = ORDER.indexOf(name);
        final int refIdx = ORDER.indexOf(reference);
        if (current < 0 || refIdx < 0) {
            return false;
        }
        if (current == refIdx - 1) {
            return false;
        }
        ORDER.remove(current);
        ORDER.add(ORDER.indexOf(reference), name);
        save();
        return true;
    }

    /**
     * 将名称移动到参考名称的后面（用于下移）。返回 true 表示顺序发生了改变。
     */
    public static boolean moveAfter(final String name, final String reference) {
        final int current = ORDER.indexOf(name);
        final int refIdx = ORDER.indexOf(reference);
        if (current < 0 || refIdx < 0) {
            return false;
        }
        if (current == refIdx + 1) {
            return false;
        }
        ORDER.remove(current);
        ORDER.add(ORDER.indexOf(reference) + 1, name);
        save();
        return true;
    }

    public static List<String> getOrder() {
        return new ArrayList<>(ORDER);
    }

    private static void load() {
        ORDER.clear();

        if (!Files.exists(CONFIG_FILE)) {
            return;
        }

        try (InputStreamReader reader = new InputStreamReader(Files.newInputStream(CONFIG_FILE), StandardCharsets.UTF_8)) {
            final JsonObject obj = GSON.fromJson(reader, JsonObject.class);
            if (obj == null) {
                return;
            }
            final JsonElement orderElement = obj.get("order");
            if (orderElement == null || !orderElement.isJsonArray()) {
                return;
            }
            for (JsonElement element : orderElement.getAsJsonArray()) {
                if (element.isJsonPrimitive() && !element.getAsString().isEmpty()) {
                    ORDER.add(element.getAsString());
                }
            }
        } catch (IOException e) {
            System.err.println("[AE2 Provider Order] Failed to read order: " + e.getMessage());
        }
    }

    private static void save() {
        final JsonArray array = new JsonArray();
        for (String name : ORDER) {
            array.add(name);
        }
        final JsonObject obj = new JsonObject();
        obj.add("order", array);

        try {
            final Path parent = CONFIG_FILE.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            final String json = GSON.toJson(obj);
            try (OutputStreamWriter writer = new OutputStreamWriter(Files.newOutputStream(CONFIG_FILE), StandardCharsets.UTF_8)) {
                writer.write(json);
            }
        } catch (IOException e) {
            System.err.println("[AE2 Provider Order] Failed to write order: " + e.getMessage());
        }
    }
}
