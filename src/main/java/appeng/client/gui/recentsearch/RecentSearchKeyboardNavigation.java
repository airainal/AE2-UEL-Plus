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

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;


/**
 * Manages keyboard navigation (UP/DOWN arrow) through the recent-search overlay.
 */
public final class RecentSearchKeyboardNavigation {

    private static final Map<MEGuiTextField, String> SELECTED_VALUES = new WeakHashMap<>();

    private RecentSearchKeyboardNavigation() {
    }

    /**
     * Moves the keyboard selection by the given direction (+1 = down, -1 = up).
     *
     * @return true if the selection was moved
     */
    public static boolean moveSelection(MEGuiTextField searchField, int direction) {
        if (!isNavigationAvailable(searchField)) {
            clear(searchField);
            return false;
        }

        List<SearchHistoryStore.SearchEntry> entries = SearchHistoryStore.getVisibleEntries();
        if (entries.isEmpty()) {
            clear(searchField);
            return false;
        }

        int currentIndex = selectedIndex(entries, SELECTED_VALUES.get(searchField));
        int nextIndex;
        if (currentIndex < 0) {
            nextIndex = direction > 0 ? 0 : entries.size() - 1;
        } else {
            nextIndex = Math.floorMod(currentIndex + direction, entries.size());
        }

        SELECTED_VALUES.put(searchField, entries.get(nextIndex).value);
        return true;
    }

    public static RecentSearchOverlay.ClickTarget selectedTarget(MEGuiTextField searchField) {
        String value = selectedValue(searchField);
        return value == null
                ? null
                : new RecentSearchOverlay.ClickTarget(RecentSearchOverlay.ClickTargetType.ENTRY, value);
    }

    public static String selectedValue(MEGuiTextField searchField) {
        if (!isNavigationAvailable(searchField)) {
            clear(searchField);
            return null;
        }

        List<SearchHistoryStore.SearchEntry> entries = SearchHistoryStore.getVisibleEntries();
        String value = SELECTED_VALUES.get(searchField);
        if (selectedIndex(entries, value) < 0) {
            clear(searchField);
            return null;
        }

        return value;
    }

    public static void clear(MEGuiTextField searchField) {
        if (searchField != null) {
            SELECTED_VALUES.remove(searchField);
        }
    }

    private static boolean isNavigationAvailable(MEGuiTextField searchField) {
        return SearchHistoryStore.isKeyboardNavigationEnabled()
                && RecentSearchOverlay.shouldShow(searchField);
    }

    private static int selectedIndex(List<SearchHistoryStore.SearchEntry> entries, String value) {
        if (value == null) {
            return -1;
        }

        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).value.equals(value)) {
                return i;
            }
        }

        return -1;
    }
}
