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

package appeng.client.gui.implementations;


import appeng.client.gui.ProviderOrderStore;
import appeng.core.sync.network.NetworkHandler;
import appeng.core.sync.packets.PacketProviderPatternUpload;
import appeng.util.RecipeNameUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentString;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;


/**
 * 供应器选择界面，支持搜索、分页、映射维护和上下键自由排序。
 * 在某个供应器按钮上悬停并按 ↑/↓ 键，可以将该按钮在列表中上移或下移。
 */
public class GuiProviderSelect extends GuiScreen {

    private static final int BUTTON_PREV = 100;
    private static final int BUTTON_NEXT = 101;
    private static final int BUTTON_RELOAD = 102;
    private static final int BUTTON_ADD = 103;
    private static final int BUTTON_DELETE = 104;
    private static final int BUTTON_CLOSE = 105;
    private static final int ENTRY_BUTTON_BASE = 200;
    private static final int PAGE_SIZE = 6;

    private final GuiScreen parent;
    private final List<Long> ids;
    private final List<String> names;
    private final List<Integer> emptySlots;

    private final List<GroupEntry> groups = new ArrayList<>();
    private final List<GroupEntry> filtered = new ArrayList<>();

    private GuiTextField searchBox;
    private GuiTextField mappingField;
    private String query = "";
    private int page = 0;
    private boolean needsRefresh = false;
    private String lastAddedMappingName = null;

    private int lastMouseX;
    private int lastMouseY;

    private static class GroupEntry {
        long id;
        String name;
        int totalSlots;
        int count;
        int bestSlots;
    }

    public GuiProviderSelect(GuiScreen parent, List<Long> ids, List<String> names, List<Integer> emptySlots) {
        this.parent = parent;
        this.ids = ids;
        this.names = names;
        this.emptySlots = emptySlots;

        String recent = RecipeNameUtil.getLastRecipeName();
        if (recent != null && !recent.isEmpty()) {
            this.query = recent;
            RecipeNameUtil.clearLastRecipeName();
        }

        buildGroups();
        applyFilter();
    }

    private void buildGroups() {
        Map<String, GroupEntry> map = new LinkedHashMap<>();
        for (int i = 0; i < names.size(); i++) {
            String rawName = names.get(i);
            String name = RecipeNameUtil.normalizeProviderName(rawName);
            long id = ids.get(i);
            int slots = Math.max(0, emptySlots.get(i));
            if (slots <= 0) {
                continue;
            }

            GroupEntry entry = map.computeIfAbsent(name, k -> {
                GroupEntry ge = new GroupEntry();
                ge.name = name;
                return ge;
            });
            entry.count++;
            entry.totalSlots += slots;
            if (slots > entry.bestSlots || entry.id == 0L) {
                entry.bestSlots = slots;
                entry.id = id;
            }
        }
        groups.clear();
        groups.addAll(map.values());

        // 将新出现的名称追加到排序记录末尾，再按保存的顺序重排列表
        List<String> groupNames = new ArrayList<>();
        for (GroupEntry entry : groups) {
            groupNames.add(entry.name);
        }
        ProviderOrderStore.ensureNames(groupNames);
        groups.sort(Comparator.comparingInt(entry -> ProviderOrderStore.indexOf(entry.name)));
    }

    private void applyFilter() {
        filtered.clear();
        String q = query == null ? "" : query.trim().toLowerCase();
        for (GroupEntry entry : groups) {
            if (q.isEmpty() || entry.name.toLowerCase().contains(q)) {
                filtered.add(entry);
            }
        }
        if (!q.isEmpty() && filtered.isEmpty()) {
            filtered.addAll(groups);
        }
    }

    @Override
    public void initGui() {
        this.buttonList.clear();

        int centerX = this.width / 2;
        int startY = this.height / 2 - 70;

        if (this.searchBox == null) {
            this.searchBox = new GuiTextField(0, this.mc.fontRenderer, centerX - 120, startY - 25, 240, 18);
            this.searchBox.setMaxStringLength(64);
        } else {
            this.searchBox.x = centerX - 120;
            this.searchBox.y = startY - 25;
        }
        this.searchBox.setText(query);

        int navY = startY + PAGE_SIZE * 25 + 10;
        if (this.mappingField == null) {
            this.mappingField = new GuiTextField(1, this.mc.fontRenderer, centerX - 240, navY + 30, 180, 18);
            this.mappingField.setMaxStringLength(64);
        } else {
            this.mappingField.x = centerX - 240;
            this.mappingField.y = navY + 30;
        }

        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, filtered.size());
        for (int i = start; i < end; i++) {
            int localIndex = i - start;
            GroupEntry entry = filtered.get(i);
            String label = buildLabel(entry);
            GuiButton button = new GuiButton(ENTRY_BUTTON_BASE + localIndex, centerX - 120, startY + localIndex * 25, 240, 20, label);
            this.buttonList.add(button);
        }
        GuiButton prevBtn = new GuiButton(BUTTON_PREV, centerX - 60, navY, 20, 20, "<");
        GuiButton nextBtn = new GuiButton(BUTTON_NEXT, centerX + 40, navY, 20, 20, ">");
        prevBtn.enabled = page > 0;
        nextBtn.enabled = (page + 1) * PAGE_SIZE < filtered.size();
        this.buttonList.add(prevBtn);
        this.buttonList.add(nextBtn);

        GuiButton addBtn = new GuiButton(BUTTON_ADD, centerX - 50, navY + 30, 50, 20, translate("gui.appliedenergistics2.providerselect.add"));
        GuiButton reloadBtn = new GuiButton(BUTTON_RELOAD, centerX + 10, navY + 30, 60, 20, translate("gui.appliedenergistics2.providerselect.reload"));
        GuiButton delBtn = new GuiButton(BUTTON_DELETE, centerX + 80, navY + 30, 50, 20, translate("gui.appliedenergistics2.providerselect.delete"));
        GuiButton closeBtn = new GuiButton(BUTTON_CLOSE, centerX + 140, navY + 30, 60, 20, translate("gui.appliedenergistics2.providerselect.cancel"));

        this.buttonList.add(addBtn);
        this.buttonList.add(reloadBtn);
        this.buttonList.add(delBtn);
        this.buttonList.add(closeBtn);
    }

    private String buildLabel(GroupEntry entry) {
        return entry.name + " (" + entry.totalSlots + ") x" + entry.count;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) {
            return;
        }
        int start = page * PAGE_SIZE;
        if (button.id >= ENTRY_BUTTON_BASE && button.id < ENTRY_BUTTON_BASE + PAGE_SIZE) {
            int idx = start + (button.id - ENTRY_BUTTON_BASE);
            if (idx >= 0 && idx < filtered.size()) {
                long providerId = filtered.get(idx).id;
                NetworkHandler.instance().sendToServer(new PacketProviderPatternUpload(providerId));
                restoreParentScreen();
            }
            return;
        }

        switch (button.id) {
            case BUTTON_PREV:
                changePage(-1);
                break;
            case BUTTON_NEXT:
                changePage(1);
                break;
            case BUTTON_RELOAD:
                reloadMappings();
                break;
            case BUTTON_ADD:
                addMappingFromUI();
                break;
            case BUTTON_DELETE:
                deleteMappingFromUI();
                break;
            case BUTTON_CLOSE:
                restoreParentScreen();
                break;
            default:
                break;
        }
    }

    private void changePage(int delta) {
        int newPage = page + delta;
        if (newPage < 0) {
            return;
        }
        if (newPage * PAGE_SIZE >= filtered.size()) {
            return;
        }
        page = newPage;
        needsRefresh = true;
    }

    private void reloadMappings() {
        RecipeNameUtil.reloadMappings();
        if (lastAddedMappingName != null && !lastAddedMappingName.isEmpty()) {
            query = lastAddedMappingName;
            page = 0;
        }
        applyFilter();
        needsRefresh = true;
        sendClientMessage(translate("gui.appliedenergistics2.providerselect.info.mappings_reloaded"));
    }

    private void addMappingFromUI() {
        String key = query == null ? "" : query.trim();
        String value = mappingField == null ? "" : mappingField.getText().trim();
        if (key.isEmpty()) {
            sendClientMessage(translate("gui.appliedenergistics2.providerselect.info.enter_keyword"));
            return;
        }
        if (value.isEmpty()) {
            sendClientMessage(translate("gui.appliedenergistics2.providerselect.info.enter_mapping_name"));
            return;
        }
        if (RecipeNameUtil.addOrUpdateMapping(key, value)) {
            sendClientMessage(String.format(translate("gui.appliedenergistics2.providerselect.info.mapping_added"), key, value));
            lastAddedMappingName = value;
            RecipeNameUtil.reloadMappings();
            applyFilter();
            needsRefresh = true;
        } else {
            sendClientMessage(translate("gui.appliedenergistics2.providerselect.info.mapping_add_failed"));
        }
    }

    private void deleteMappingFromUI() {
        String value = mappingField == null ? "" : mappingField.getText().trim();
        if (value.isEmpty()) {
            sendClientMessage(translate("gui.appliedenergistics2.providerselect.info.enter_mapping_name"));
            return;
        }
        int removed = RecipeNameUtil.removeMappingsByValue(value);
        if (removed > 0) {
            sendClientMessage(String.format(translate("gui.appliedenergistics2.providerselect.info.mapping_deleted"), removed));
            RecipeNameUtil.reloadMappings();
            applyFilter();
            needsRefresh = true;
        } else {
            sendClientMessage(translate("gui.appliedenergistics2.providerselect.info.mapping_not_found"));
        }
    }

    private void sendClientMessage(String msg) {
        if (this.mc != null && this.mc.player != null) {
            this.mc.player.sendStatusMessage(new TextComponentString(msg), true);
        }
    }

    @Override
    public void updateScreen() {
        if (searchBox != null) {
            searchBox.updateCursorCounter();
        }
        if (mappingField != null) {
            mappingField.updateCursorCounter();
        }
        if (needsRefresh) {
            needsRefresh = false;
            initGui();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (searchBox != null) {
            searchBox.mouseClicked(mouseX, mouseY, mouseButton);
        }
        if (mappingField != null) {
            mappingField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        if (mouseButton == 1 && searchBox != null) {
            if (isPointInRegion(searchBox.x, searchBox.y, searchBox.width, searchBox.height, mouseX, mouseY)) {
                if (!searchBox.getText().isEmpty()) {
                    searchBox.setText("");
                    query = "";
                    page = 0;
                    applyFilter();
                    needsRefresh = true;
                }
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1 || this.mc.gameSettings.keyBindInventory.isActiveAndMatches(keyCode)) {
            restoreParentScreen();
            return;
        }

        // 鼠标悬停供应器按钮时，按 ↑/↓ 键将其在列表中上移或下移
        if ((keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN)
                && (searchBox == null || !searchBox.isFocused())
                && (mappingField == null || !mappingField.isFocused())) {
            int idx = hoveredEntryIndex();
            if (idx >= 0) {
                String movedName = filtered.get(idx).name;
                boolean moved = false;
                if (keyCode == Keyboard.KEY_UP && idx > 0) {
                    moved = ProviderOrderStore.moveBefore(movedName, filtered.get(idx - 1).name);
                } else if (keyCode == Keyboard.KEY_DOWN && idx < filtered.size() - 1) {
                    moved = ProviderOrderStore.moveAfter(movedName, filtered.get(idx + 1).name);
                }
                if (moved) {
                    // groups 只在构造时按保存顺序排过一次，这里必须按新顺序重新排序，
                    // 否则 applyFilter 生成的可视列表仍是旧的顺序。
                    resortGroups();
                    applyFilter();
                    int newIdx = indexOfName(movedName);
                    keepEntryVisible(newIdx >= 0 ? newIdx : idx);
                    needsRefresh = true;
                }
                return;
            }
        }

        boolean handled = false;
        if (searchBox != null && searchBox.textboxKeyTyped(typedChar, keyCode)) {
            String newQuery = searchBox.getText();
            if (!Objects.equals(newQuery, query)) {
                query = newQuery;
                page = 0;
                applyFilter();
                needsRefresh = true;
            }
            handled = true;
        }
        if (mappingField != null && mappingField.textboxKeyTyped(typedChar, keyCode)) {
            handled = true;
        }
        if (!handled) {
            super.keyTyped(typedChar, keyCode);
        }
    }

    /**
     * 返回鼠标当前悬停的供应器按钮在完整过滤列表中的序号，没有悬停任何按钮时返回 -1。
     */
    private int hoveredEntryIndex() {
        for (GuiButton button : this.buttonList) {
            if (button.id >= ENTRY_BUTTON_BASE && button.id < ENTRY_BUTTON_BASE + PAGE_SIZE) {
                if (button.mousePressed(this.mc, this.lastMouseX, this.lastMouseY)) {
                    return page * PAGE_SIZE + (button.id - ENTRY_BUTTON_BASE);
                }
            }
        }
        return -1;
    }

    /** 按保存的供应器顺序重新排序 groups，使上下键移动立即反映到界面上。 */
    private void resortGroups() {
        groups.sort(Comparator.comparingInt(entry -> ProviderOrderStore.indexOf(entry.name)));
    }

    private int indexOfName(String name) {
        for (int i = 0; i < filtered.size(); i++) {
            if (filtered.get(i).name.equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 排序后若移动的条目离开了当前页，将页码调整到该条目所在页，保持其在屏幕上可见。
     */
    private void keepEntryVisible(int idx) {
        if (idx < page * PAGE_SIZE || idx >= (page + 1) * PAGE_SIZE) {
            page = idx / PAGE_SIZE;
        }
    }

    private boolean isPointInRegion(int x, int y, int width, int height, int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        this.drawDefaultBackground();
        String title = translate("gui.appliedenergistics2.providerselect.title");
        this.mc.fontRenderer.drawStringWithShadow(title,
                this.width / 2 - this.mc.fontRenderer.getStringWidth(title) / 2,
                this.height / 2 - 130, 0xFFFFFF);

        String hint = translate("gui.appliedenergistics2.providerselect.sort_hint");
        this.mc.fontRenderer.drawStringWithShadow(hint,
                this.width / 2 - this.mc.fontRenderer.getStringWidth(hint) / 2,
                this.height / 2 - 114, 0xA0A0A0);

        if (searchBox != null) {
            searchBox.drawTextBox();
        }
        if (mappingField != null) {
            mappingField.drawTextBox();
        }

        String mappingLabel = translate("gui.appliedenergistics2.providerselect.mapping_label");
        this.mc.fontRenderer.drawString(mappingLabel,
                this.mappingField.x - this.mc.fontRenderer.getStringWidth(mappingLabel) - 4,
                this.mappingField.y + 2, 0xFFFFFF);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void restoreParentScreen() {
        if (this.mc != null) {
            this.mc.displayGuiScreen(this.parent);
        }
    }

    private static String translate(String key) {
        return I18n.format(key);
    }
}
