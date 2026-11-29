package com.termux.view.victorsuite;

import android.content.Context;
import android.content.SharedPreferences;
public class SaveData {
    public final static String TOOL = "toolbox_state";
    public static void saveData(String key, String values, Context mContext) {
        SharedPreferences prefs = mContext.getSharedPreferences("victorsuite", Context.MODE_PRIVATE);
        prefs.edit().putString(key, values).apply();
    }

    public static String getData(String key , Context mContext) {
        SharedPreferences prefs = mContext.getSharedPreferences("victorsuite", Context.MODE_PRIVATE);
        String def = prefs.getString(key, "def");
        return def;
    }
}
