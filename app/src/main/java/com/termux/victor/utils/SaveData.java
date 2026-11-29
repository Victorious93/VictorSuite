package com.termux.victor.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.termux.victor.util.UUtils;


public class SaveData {


    public static void saveData(String key, String values) {


        SharedPreferences prefs = UUtils.getContext().getSharedPreferences("victorsuite", Context.MODE_PRIVATE);

        prefs.edit().putString(key, values).apply();


    }

    /**
     * Like {@link #saveData} but writes synchronously and reports success. Used by the quick-SSH
     * migration so the plaintext is only considered gone once the rewrite is on disk.
     */
    public static boolean saveDataSync(String key, String values) {
        SharedPreferences prefs = UUtils.getContext().getSharedPreferences("victorsuite", Context.MODE_PRIVATE);
        return prefs.edit().putString(key, values).commit();
    }


    public static String getData(String key) {


        SharedPreferences prefs = UUtils.getContext().getSharedPreferences("victorsuite", Context.MODE_PRIVATE);

        String def = prefs.getString(key, "def");

        return def;

    }

}
