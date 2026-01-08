package com.example.kdplugin;

import android.util.Log;

import de.robv.android.xposed.XSharedPreferences;

public class Xsp {
    public static String readOtherAppSP(String targetAppPackageName, String targetFileName, String str) {
        // 1. 初始化 XSharedPreferences：参数1=目标 App 包名，参数2=SP 文件名（不带.xml）
        XSharedPreferences sp = new XSharedPreferences(targetAppPackageName, targetFileName);
        sp.makeWorldReadable();
        Log.d("Xsp", "readOtherAppSP: " + targetAppPackageName + " " + targetFileName+ " " + str);
        // 2. 强制刷新（确保读取最新数据，避免缓存）
        sp.reload();

        // 3. 读取数据（用法和原生 SP 完全一致）
        if (sp.contains(str)) {
            return sp.getString(str, "dd");
        }
        return "";
    }
}
