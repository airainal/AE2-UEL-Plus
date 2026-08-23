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


import appeng.client.gui.widgets.MEGuiTextField;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


/**
 * Renders the recent-search dropdown overlay and handles hit-testing for clicks.
 * Adapted from AE2-Recent-Search (1.21.1) for Forge 1.12.2.
 */
public final class RecentSearchOverlay {

    private static final int PADDING = 2;
    private static final int ROW_HEIGHT = 14;
    private static final int ACTION_BUTTON_SIZE = 10;
    private static final int TEXT_BUTTON_GAP = 4;
    private static final int SEARCH_FAVORITE_HIT_SIZE = 12;
    private static final int SEARCH_FAVORITE_RIGHT_OFFSET = 4;
    private static final int OVERLAY_X_OFFSET = -1;
    private static final int OVERLAY_WIDTH_OFFSET = 8;
    private static final int FAVORITE_BUTTON_X_OFFSET = 11;
    private static final int FAVORITE_BUTTON_Y_OFFSET = -1;

    // Colors (ARGB)
    private static final int TEXT_COLOR = 0xFF303040;
    private static final int TEXT_HOVER_COLOR = 0xFF101020;
    private static final int BACKGROUND_COLOR = 0xFFE1E4F0;
    private static final int INNER_BACKGROUND_COLOR = 0xFFD2D6E6;
    private static final int HIGHLIGHT_BORDER_COLOR = 0xFFFFFFFF;
    private static final int SHADOW_BORDER_COLOR = 0xFF6F7488;
    private static final int HOVER_COLOR = 0xFFC1C8DE;
    private static final int KEYBOARD_SELECTED_COLOR = 0xFFAEB8D0;
    private static final int KEYBOARD_SELECTED_MARKER_COLOR = 0xFF5E6F99;
    private static final int SEPARATOR_COLOR = 0xFFB6BCCF;
    private static final int GROUP_SEPARATOR_COLOR = 0xFF9298AC;

    private static final int ACTION_BACKGROUND_COLOR = 0xFFDCE1EE;
    private static final int ACTION_HOVER_BACKGROUND_COLOR = 0xFFF0F3F9;
    private static final int ACTION_BORDER_LIGHT = 0xFFFFFFFF;
    private static final int ACTION_BORDER_DARK = 0xFF7A7F93;
    private static final int FAVORITE_ICON_COLOR = 0xFFE0B84C;
    private static final int FAVORITE_HOVER_COLOR = 0xFFFFD86A;
    private static final int FAVORITE_INACTIVE_COLOR = 0xFF8A8F9E;
    private static final int DELETE_ICON_COLOR = 0xFFC85E68;
    private static final int DELETE_HOVER_COLOR = 0xFFE9757D;

    private RecentSearchOverlay() {
    }

    // --- Visibility ---

    public static boolean shouldShow(MEGuiTextField searchField) {
        return SearchHistoryStore.isEnabled()
                && searchField != null
                && searchField.getVisible()
                && searchField.isFocused()
                && !SearchHistoryStore.getVisibleEntries().isEmpty();
    }

    // --- Rendering ---

    /**
     * Renders the search-favorite star icon and the dropdown overlay.
     * Must be called with GL texture state disabled for solid-color drawing.
     */
    public static void renderScreen(FontRenderer font, MEGuiTextField searchField, int mouseX, int mouseY) {
        renderSearchFavoriteButton(searchField, mouseX, mouseY);
        if (!shouldShow(searchField)) {
            return;
        }

        GroupedEntries groupedEntries = groupEntries(SearchHistoryStore.getVisibleEntries());
        int x = screenX(searchField);
        int y = screenY(searchField);
        int width = width(searchField);
        int height = overlayHeight(groupedEntries);
        String selectedValue = RecentSearchKeyboardNavigation.selectedValue(searchField);

        // Background
        fill(x, y, x + width, y + height, BACKGROUND_COLOR);
        fill(x + 1, y + 1, x + width - 1, y + height - 1, INNER_BACKGROUND_COLOR);
        // Borders
        hLine(x, x + width - 1, y, HIGHLIGHT_BORDER_COLOR);
        vLine(x, y, y + height - 1, HIGHLIGHT_BORDER_COLOR);
        hLine(x, x + width - 1, y + height - 1, SHADOW_BORDER_COLOR);
        vLine(x + width - 1, y, y + height - 1, SHADOW_BORDER_COLOR);

        int rowY = y + PADDING;
        rowY = renderEntries(font, x, width, rowY, groupedEntries.favorites, selectedValue, mouseX, mouseY);
        if (groupedEntries.hasSeparator()) {
            hLine(x + 3, x + width - 4, rowY + 1, GROUP_SEPARATOR_COLOR);
            rowY += 4;
        }
        renderEntries(font, x, width, rowY, groupedEntries.recents, selectedValue, mouseX, mouseY);
    }

    // --- Hit testing ---

    public static boolean isMouseOver(MEGuiTextField searchField, int mouseX, int mouseY) {
        if (!shouldShow(searchField)) {
            return false;
        }

        GroupedEntries groupedEntries = groupEntries(SearchHistoryStore.getVisibleEntries());
        int x = screenX(searchField);
        int y = screenY(searchField);
        int width = width(searchField);
        int height = overlayHeight(groupedEntries);
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public static boolean isMouseOverSearchOrOverlay(MEGuiTextField searchField, int mouseX, int mouseY) {
        return (isFavoriteButtonVisible(searchField) && isSearchFavoriteHovered(searchField, mouseX, mouseY))
                || (shouldShow(searchField)
                && (searchField.isMouseIn(mouseX, mouseY) || isMouseOver(searchField, mouseX, mouseY)));
    }

    public static ClickTarget getClickedTarget(MEGuiTextField searchField, int mouseX, int mouseY) {
        if (isFavoriteButtonVisible(searchField) && isSearchFavoriteHovered(searchField, mouseX, mouseY)) {
            return new ClickTarget(ClickTargetType.SEARCH_FAVORITE, searchField.getText());
        }

        if (!shouldShow(searchField)) {
            return null;
        }

        GroupedEntries groupedEntries = groupEntries(SearchHistoryStore.getVisibleEntries());
        int x = screenX(searchField);
        int y = screenY(searchField);
        int width = width(searchField);
        boolean showDelete = SearchHistoryStore.isDeleteButtonsEnabled();

        int rowY = y + PADDING;
        ClickTarget target = getGroupClickTarget(groupedEntries.favorites, x, width, rowY, mouseX, mouseY, showDelete);
        if (target != null) {
            return target;
        }

        rowY += groupedEntries.favorites.size() * ROW_HEIGHT;
        if (groupedEntries.hasSeparator()) {
            rowY += 4;
        }

        return getGroupClickTarget(groupedEntries.recents, x, width, rowY, mouseX, mouseY, showDelete);
    }

    public static String getClickedValue(MEGuiTextField searchField, int mouseX, int mouseY) {
        ClickTarget target = getClickedTarget(searchField, mouseX, mouseY);
        return target != null && target.type == ClickTargetType.ENTRY ? target.value : null;
    }

    // --- Internal rendering helpers ---

    private static int renderEntries(
            FontRenderer font,
            int x, int width, int rowY,
            List<SearchHistoryStore.SearchEntry> entries,
            String selectedValue,
            int mouseX, int mouseY) {
        boolean showDelete = SearchHistoryStore.isDeleteButtonsEnabled();
        for (SearchHistoryStore.SearchEntry entry : entries) {
            drawEntryRow(font, x, width, rowY, entry, selectedValue, mouseX, mouseY, showDelete);
            rowY += ROW_HEIGHT;
        }
        return rowY;
    }

    private static void drawEntryRow(
            FontRenderer font,
            int x, int width, int rowY,
            SearchHistoryStore.SearchEntry entry,
            String selectedValue,
            int mouseX, int mouseY,
            boolean showDelete) {
        ButtonLayout layout = buttonLayout(x, width, showDelete);
        boolean hovered = isRowHovered(x, width, rowY, mouseX, mouseY);
        boolean selected = entry.value.equals(selectedValue);

        if (selected) {
            fill(x + 1, rowY, x + width - 1, rowY + ROW_HEIGHT, KEYBOARD_SELECTED_COLOR);
            fill(x + 1, rowY + 1, x + 3, rowY + ROW_HEIGHT - 1, KEYBOARD_SELECTED_MARKER_COLOR);
        }
        if (hovered) {
            fill(x + 1, rowY, x + width - 1, rowY + ROW_HEIGHT, HOVER_COLOR);
        }

        int textWidth = Math.max(0, width - 2 * PADDING - layout.textReserveWidth);
        String value = font.trimStringToWidth(entry.value, textWidth);
        int textColor = (hovered || selected) ? TEXT_HOVER_COLOR : TEXT_COLOR;
        font.drawString(value, x + PADDING, rowY + 3, textColor);

        if (showDelete) {
            boolean deleteHovered = isButtonHovered(layout.deleteX, rowY, mouseX, mouseY);
            drawDeleteButton(layout.deleteX, rowY + 2, deleteHovered);
        }

        hLine(x + 2, x + width - 3, rowY + ROW_HEIGHT - 1, SEPARATOR_COLOR);
    }

    private static void renderSearchFavoriteButton(
            MEGuiTextField searchField,
            int mouseX, int mouseY) {
        if (!isFavoriteButtonVisible(searchField)) {
            return;
        }

        int x = searchFavoriteX(searchField);
        int y = searchFavoriteY(searchField);
        boolean hovered = isSearchFavoriteHovered(searchField, mouseX, mouseY);
        String value = searchField.getText();
        boolean favorite = SearchHistoryStore.isFavorite(value);
        int iconColor = hovered ? FAVORITE_HOVER_COLOR : favorite ? FAVORITE_ICON_COLOR : FAVORITE_INACTIVE_COLOR;
        drawPixelStar(x + 2, y + 2, iconColor);
    }

    private static void drawDeleteButton(int x, int y, boolean hovered) {
        drawSmallButtonFrame(x, y, hovered);
        drawPixelX(x + 2, y + 2, hovered ? DELETE_HOVER_COLOR : DELETE_ICON_COLOR);
    }

    private static void drawSmallButtonFrame(int x, int y, boolean hovered) {
        int bgColor = hovered ? ACTION_HOVER_BACKGROUND_COLOR : ACTION_BACKGROUND_COLOR;
        fill(x, y, x + ACTION_BUTTON_SIZE, y + ACTION_BUTTON_SIZE, bgColor);
        hLine(x, x + ACTION_BUTTON_SIZE - 1, y, ACTION_BORDER_LIGHT);
        vLine(x, y, y + ACTION_BUTTON_SIZE - 1, ACTION_BORDER_LIGHT);
        hLine(x, x + ACTION_BUTTON_SIZE - 1, y + ACTION_BUTTON_SIZE - 1, ACTION_BORDER_DARK);
        vLine(x + ACTION_BUTTON_SIZE - 1, y, y + ACTION_BUTTON_SIZE - 1, ACTION_BORDER_DARK);
    }

    private static void drawPixelX(int x, int y, int color) {
        for (int i = 0; i < 6; i++) {
            fill(x + i, y + i, x + i + 1, y + i + 1, color);
            fill(x + 5 - i, y + i, x + 6 - i, y + i + 1, color);
        }
    }

    private static void drawPixelStar(int x, int y, int color) {
        fill(x + 3, y, x + 4, y + 1, color);
        fill(x + 3, y + 1, x + 4, y + 2, color);
        fill(x + 1, y + 2, x + 6, y + 3, color);
        fill(x + 2, y + 3, x + 5, y + 4, color);
        fill(x + 1, y + 4, x + 6, y + 5, color);
        fill(x + 1, y + 5, x + 3, y + 6, color);
        fill(x + 4, y + 5, x + 6, y + 6, color);
    }

    // --- Low-level draw primitives (using Gui.drawRect) ---

    private static void fill(int x1, int y1, int x2, int y2, int color) {
        Gui.drawRect(x1, y1, x2, y2, color);
    }

    private static void hLine(int x1, int x2, int y, int color) {
        Gui.drawRect(x1, y, x2 + 1, y + 1, color);
    }

    private static void vLine(int x, int y1, int y2, int color) {
        Gui.drawRect(x, y1, x + 1, y2 + 1, color);
    }

    // --- Hit-test helpers ---

    private static boolean isRowHovered(int x, int width, int rowY, int mouseX, int mouseY) {
        return mouseX >= x
                && mouseX < x + width
                && mouseY >= rowY
                && mouseY < rowY + ROW_HEIGHT;
    }

    private static boolean isButtonHovered(int buttonX, int rowY, int mouseX, int mouseY) {
        return buttonX >= 0
                && mouseX >= buttonX
                && mouseX < buttonX + ACTION_BUTTON_SIZE
                && mouseY >= rowY + 2
                && mouseY < rowY + 2 + ACTION_BUTTON_SIZE;
    }

    private static ClickTarget getGroupClickTarget(
            List<SearchHistoryStore.SearchEntry> entries,
            int x, int width, int rowY,
            int mouseX, int mouseY,
            boolean showDelete) {
        for (SearchHistoryStore.SearchEntry entry : entries) {
            ButtonLayout layout = buttonLayout(x, width, showDelete);
            if (showDelete && isButtonHovered(layout.deleteX, rowY, mouseX, mouseY)) {
                return new ClickTarget(ClickTargetType.DELETE, entry.value);
            }

            if (mouseX >= x
                    && mouseX < x + width
                    && mouseY >= rowY
                    && mouseY < rowY + ROW_HEIGHT) {
                return new ClickTarget(ClickTargetType.ENTRY, entry.value);
            }

            rowY += ROW_HEIGHT;
        }

        return null;
    }

    // --- Grouping ---

    private static GroupedEntries groupEntries(List<SearchHistoryStore.SearchEntry> entries) {
        if (!SearchHistoryStore.isFavoritesEnabled()) {
            return new GroupedEntries(Collections.<SearchHistoryStore.SearchEntry>emptyList(), entries);
        }

        List<SearchHistoryStore.SearchEntry> favorites = new ArrayList<>();
        List<SearchHistoryStore.SearchEntry> recents = new ArrayList<>();
        for (SearchHistoryStore.SearchEntry entry : entries) {
            if (entry.favorite) {
                favorites.add(entry);
            } else {
                recents.add(entry);
            }
        }

        return new GroupedEntries(
                Collections.unmodifiableList(favorites),
                Collections.unmodifiableList(recents));
    }

    private static int overlayHeight(GroupedEntries groupedEntries) {
        int rowCount = groupedEntries.favorites.size() + groupedEntries.recents.size();
        int separatorHeight = groupedEntries.hasSeparator() ? 4 : 0;
        return rowCount * ROW_HEIGHT + separatorHeight + 2 * PADDING;
    }

    private static ButtonLayout buttonLayout(int x, int width, boolean showDelete) {
        if (!showDelete) {
            return new ButtonLayout(-1, 0);
        }
        return new ButtonLayout(x + width - PADDING - ACTION_BUTTON_SIZE, ACTION_BUTTON_SIZE + TEXT_BUTTON_GAP);
    }

    private static boolean isFavoriteButtonVisible(MEGuiTextField searchField) {
        return SearchHistoryStore.isEnabled()
                && SearchHistoryStore.isFavoritesEnabled()
                && searchField != null
                && searchField.getVisible();
    }

    private static boolean isSearchFavoriteHovered(MEGuiTextField searchField, int mouseX, int mouseY) {
        int x = searchFavoriteX(searchField);
        int y = searchFavoriteY(searchField);
        return mouseX >= x
                && mouseX < x + SEARCH_FAVORITE_HIT_SIZE
                && mouseY >= y
                && mouseY < y + SEARCH_FAVORITE_HIT_SIZE;
    }

    private static int searchFavoriteX(MEGuiTextField searchField) {
        return searchField.x + searchField.width
                - SEARCH_FAVORITE_HIT_SIZE
                - SEARCH_FAVORITE_RIGHT_OFFSET
                + FAVORITE_BUTTON_X_OFFSET;
    }

    private static int searchFavoriteY(MEGuiTextField searchField) {
        return searchField.y
                + Math.max(1, (searchField.height - SEARCH_FAVORITE_HIT_SIZE) / 2)
                + FAVORITE_BUTTON_Y_OFFSET;
    }

    private static int screenX(MEGuiTextField searchField) {
        return searchField.x + OVERLAY_X_OFFSET;
    }

    private static int screenY(MEGuiTextField searchField) {
        return searchField.y + searchField.height + 3;
    }

    private static int width(MEGuiTextField searchField) {
        return Math.max(40, searchField.width + OVERLAY_WIDTH_OFFSET);
    }

    // --- Inner types ---

    public enum ClickTargetType {
        ENTRY,
        SEARCH_FAVORITE,
        DELETE
    }

    public static final class ClickTarget {
        public final ClickTargetType type;
        public final String value;

        public ClickTarget(ClickTargetType type, String value) {
            this.type = type;
            this.value = value;
        }
    }

    private static final class GroupedEntries {
        final List<SearchHistoryStore.SearchEntry> favorites;
        final List<SearchHistoryStore.SearchEntry> recents;

        GroupedEntries(List<SearchHistoryStore.SearchEntry> favorites, List<SearchHistoryStore.SearchEntry> recents) {
            this.favorites = favorites;
            this.recents = recents;
        }

        boolean hasSeparator() {
            return !favorites.isEmpty() && !recents.isEmpty();
        }
    }

    private static final class ButtonLayout {
        final int deleteX;
        final int textReserveWidth;

        ButtonLayout(int deleteX, int textReserveWidth) {
            this.deleteX = deleteX;
            this.textReserveWidth = textReserveWidth;
        }
    }
}
