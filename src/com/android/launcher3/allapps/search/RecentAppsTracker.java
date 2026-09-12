/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.allapps.search;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserHandle;
import android.text.TextUtils;

import com.android.launcher3.pm.UserCache;
import com.android.launcher3.util.ComponentKey;

import java.util.ArrayList;
import java.util.List;

/**
 * NX809J: a tiny most-recently-used list of launched apps, persisted across reboots, used by the
 * app-drawer search box to show "recently opened apps" when it is focused with an empty query
 * (Home settings -> "Recent apps on search"). Self-contained: no app-prediction service needed.
 *
 * <p>Each entry is stored as {@code flattenedComponent@userSerial} so it survives a reboot (raw
 * {@link UserHandle} does not serialize stably). Newest first, capped at {@link #MAX_RECENTS}.
 */
public final class RecentAppsTracker {

    private static final String PREFS = "nx809j_recent_apps";
    private static final String KEY = "recent";
    private static final String SEP = "\n";
    private static final String AT = "@";
    private static final int MAX_RECENTS = 8;

    private RecentAppsTracker() {}

    /** Record an app launch. Moves it to the front of the MRU list. */
    public static void recordLaunch(Context ctx, ComponentName cn, UserHandle user) {
        if (cn == null || user == null) {
            return;
        }
        long serial = UserCache.INSTANCE.get(ctx).getSerialNumberForUser(user);
        String token = cn.flattenToShortString() + AT + serial;
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ArrayList<String> list = loadTokens(sp);
        list.remove(token);
        list.add(0, token);
        while (list.size() > MAX_RECENTS) {
            list.remove(list.size() - 1);
        }
        sp.edit().putString(KEY, TextUtils.join(SEP, list)).apply();
    }

    /** The current MRU list as {@link ComponentKey}s, newest first. Never null; may be empty. */
    public static List<ComponentKey> getRecents(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        UserCache userCache = UserCache.INSTANCE.get(ctx);
        ArrayList<ComponentKey> out = new ArrayList<>();
        for (String token : loadTokens(sp)) {
            int at = token.lastIndexOf(AT);
            if (at <= 0) {
                continue;
            }
            ComponentName cn = ComponentName.unflattenFromString(token.substring(0, at));
            if (cn == null) {
                continue;
            }
            long serial;
            try {
                serial = Long.parseLong(token.substring(at + AT.length()));
            } catch (NumberFormatException e) {
                continue;
            }
            UserHandle user = userCache.getUserForSerialNumber(serial);
            if (user == null) {
                continue;
            }
            out.add(new ComponentKey(cn, user));
        }
        return out;
    }

    private static ArrayList<String> loadTokens(SharedPreferences sp) {
        ArrayList<String> list = new ArrayList<>();
        String stored = sp.getString(KEY, "");
        if (!TextUtils.isEmpty(stored)) {
            for (String t : stored.split(SEP)) {
                if (!t.isEmpty()) {
                    list.add(t);
                }
            }
        }
        return list;
    }
}
