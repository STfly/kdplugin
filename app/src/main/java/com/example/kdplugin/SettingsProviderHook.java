package com.example.kdplugin;

import android.content.ContentResolver;
import android.os.Bundle;
import android.database.Cursor;
import android.database.CursorWrapper;
import android.net.Uri;
import android.provider.Settings;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static com.example.kdplugin.SettingsActivity.KEY_FAKE_ANDROID_ID;
import static com.example.kdplugin.SettingsActivity.MODULE_PACKAGE_NAME;
import static com.example.kdplugin.SettingsActivity.PREFS_NAME;
public class SettingsProviderHook implements IXposedHookLoadPackage {
    private static final String TAG = "SuTian->";
    private static String fakeAndroidId;

    // Android ID 常量（和你的原代码保持一致）
    private static final String ANDROID_ID = Settings.Secure.ANDROID_ID;
    

    // 系统设置的 Uri（用于匹配 query 方法的目标 Uri）
    private static final Uri SETTINGS_SECURE_URI = Settings.Secure.CONTENT_URI;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        Log.d(TAG, "hook3");
        XposedBridge.log("Hooking Settings Provider for Android ID spoofing");
        if (!lpparam.packageName.equals("com.example.bost") && !lpparam.packageName.equals("com.ss.android.ugc.aweme")) {
            XposedBridge.log("Not matched Settings Provider for Android ID spoofing");
            return;
        }
        XposedBridge.log("hook start");
        fakeAndroidId = Xsp.readOtherAppSP(MODULE_PACKAGE_NAME, PREFS_NAME, KEY_FAKE_ANDROID_ID);
        XposedBridge.log("fakeAndroidId " + fakeAndroidId);
        // ========== 第一部分：Hook Settings$Secure.getString 方法（对应 GET_secure 逻辑） ==========
//        hookSettingsSecureGetString(lpparam);

        // ========== 第二部分：Hook ContentProvider.query 方法（对应 Cursor 包装逻辑） ==========
//        hookContentProviderQuery(lpparam);
//        Map<String, String> map = new HashMap<>();
//        hookRegister(lpparam, map);
    }

    /**
     * Hook Settings.Secure.getString 方法（拦截直接调用的场景）
     */
    private void hookSettingsSecureGetString(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            // 找到 Settings$Secure 内部类
            Class<?> secureClass = XposedHelpers.findClass(
                    "android.provider.Settings$Secure",
                    lpparam.classLoader
            );

            // Hook getString(ContentResolver, String) 方法
            XposedHelpers.findAndHookMethod(
                    secureClass,
                    "getString",
                    ContentResolver.class,
                    String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            super.afterHookedMethod(param);

                            // 获取第二个参数（设置项名称，如 ANDROID_ID）
                            String settingName = (String) param.args[1];
                            Log.d(TAG, "hook getString3 " + settingName + " " + param.getResult());
                            if (ANDROID_ID.equals(settingName)) {

                                // 替换返回值为伪造的 Android ID
                                String originalResult = (String) param.getResult();
                                Log.d(TAG, "Replacing Android ID: original=\"" + originalResult + "\", fake=\"" + fakeAndroidId + "\"");
                                param.setResult(fakeAndroidId);
                                XposedBridge.log("[AndroidIdHook] 替换 Settings.getString 中的 Android ID 成功: " + fakeAndroidId);
                            }
                        }
                    }
            );

            // 兼容 Hook getStringForUser 方法（部分安卓版本/应用会调用）
            XposedHelpers.findAndHookMethod(
                    secureClass,
                    "getStringForUser",
                    ContentResolver.class,
                    String.class,
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            super.afterHookedMethod(param);
                            String settingName = (String) param.args[1];
                            Log.d(TAG, "hook getStringForUser " + settingName + " " + param.getResult());
                            if (ANDROID_ID.equals(settingName)) {
                                // 从ContentResolver获取Context并读取fakeAndroidId
                                // 首先尝试从ContentResolver获取Context
                                param.setResult(fakeAndroidId);
                            }
                        }
                    }
            );
        } catch (Throwable e) {
            XposedBridge.log("[AndroidIdHook] Hook Settings.getString 失败: " + e.getMessage());
        }
    }

    /**
     * Hook ContentProvider.query 方法（拦截通过 Cursor 查询的场景）
     */
    private void hookContentProviderQuery(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            // 找到 ContentProvider 类（系统核心类，所有内容提供者的父类）
            Class<?> contentProviderClass = XposedHelpers.findClass(
                    "android.content.ContentProvider",
                    lpparam.classLoader
            );

            XposedHelpers.findAndHookMethod(
                    contentProviderClass,
                    "query",
                    Uri.class,               // 参数1: url
                    String[].class,          // 参数2: projection
                    String.class,            // 参数3: selection
                    String[].class,          // 参数4: selectionArgs
                    String.class,            // 参数5: sortOrder
                    Bundle.class,            // 参数6: originQueryArgs（安卓11+新增）
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            super.afterHookedMethod(param);
                            Uri uri = (Uri) param.args[0];
                            if (!SETTINGS_SECURE_URI.equals(uri)) {
                                return;
                            }
                            Cursor originalCursor = (Cursor) param.getResult();
                            if (originalCursor == null) {
                                return;
                            }
                            Cursor wrappedCursor = new CursorWrapper(originalCursor) {
                                @Override
                                public String getString(int columnIndex) {
                                    try {
                                        String columnName = getColumnName(columnIndex);
                                        String originValue = super.getString(columnIndex);
                                        Log.d(TAG, "hook ContentProviderQuery bundle getString " + originValue);
                                        if (ANDROID_ID.equals(columnName)) {
                                            XposedBridge.log("[AndroidIdHook] 替换 Cursor 中的 Android ID 成功: " + fakeAndroidId);
                                            return fakeAndroidId;
                                        }
                                        return originValue;
                                    } catch (Throwable e) {
                                        return super.getString(columnIndex);
                                    }
                                }
                            };
                            param.setResult(wrappedCursor);
                        }
                    }
            );

            // 兼容 Hook 无 Bundle 参数的 query 方法（低安卓版本）
            XposedHelpers.findAndHookMethod(
                    contentProviderClass,
                    "query",
                    Uri.class,
                    String[].class,
                    String.class,
                    String[].class,
                    String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            super.afterHookedMethod(param);
                            Uri uri = (Uri) param.args[0];
                            if (uri == null || !SETTINGS_SECURE_URI.equals(uri)) {
                                return;
                            }
                            Cursor originalCursor = (Cursor) param.getResult();
                            if (originalCursor == null) {
                                return;
                            }
                            Cursor wrappedCursor = new CursorWrapper(originalCursor) {
                                @Override
                                public String getString(int columnIndex) {
                                    try {
                                        String columnName = getColumnName(columnIndex);
                                        String originValue = super.getString(columnIndex);
                                        Log.d(TAG, "hook ContentProviderQuery no bundle getString " + originValue);
                                        if (ANDROID_ID.equals(columnName)) {
                                            return fakeAndroidId;
                                        }
                                        return originValue;
                                    } catch (Throwable e) {
                                        return super.getString(columnIndex);
                                    }
                                }
                            };
                            param.setResult(wrappedCursor);
                        }
                    }
            );
        } catch (Throwable e) {
            XposedBridge.log("[AndroidIdHook] Hook ContentProvider.query 失败: " + e.getMessage());
        }
    }
    /**
     * 通用的 Activity onCreate hook 方法
     */
    private void hookRegister(XC_LoadPackage.LoadPackageParam lpparam, Map map) {

        try {
            XposedHelpers.findAndHookMethod("J.N",
                    lpparam.classLoader,
                    "MgN9hn8A",
                    long.class,
                    "java.lang.Object",
                    "java.lang.String",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            super.beforeHookedMethod(param);
                            String res = param.args[2].toString();
                            Log.d(TAG, "dy_res: " + res);
                            if (res.contains("device_register")) {
                                Log.d(TAG, "device_register: " + res);
                            }
                            ;
                            if (res.contains("app_alert_check")) {
                                Log.d(TAG, "app_alert_check: " + res);
                            }
                            if (map.size() < 3) {

                                Log.d(TAG, "getInstallId1: " + res);

                                // 抓取核心设备参数
                                if (res.contains("device_id")) {
                                    // 匹配当前正则表达式
                                    Matcher device_id_matcher = Pattern.compile("device_id=(\\d+)&").matcher(res);
                                    Matcher iid_matcher = Pattern.compile("iid=(\\d+)&").matcher(res);
                                    Matcher openudid_matcher = Pattern.compile("openudid=(.{16})&").matcher(res);
                                    // 判断是否可以找到匹配正则表达式的字符
                                    if (device_id_matcher.find()) {
                                        // 将匹配当前正则表达式的字符串即文件名称进行赋值
                                        String device_id = device_id_matcher.group(1);
                                        Log.d(TAG, "device_id " + device_id);
                                        map.put("did", device_id);
                                    }
                                    if (iid_matcher.find()) {
                                        // 将匹配当前正则表达式的字符串即文件名称进行赋值
                                        String device_id = iid_matcher.group(1);
                                        Log.d(TAG, "iid " + device_id);
                                        map.put("iid", device_id);
                                    }
                                    if (openudid_matcher.find()) {
                                        // 将匹配当前正则表达式的字符串即文件名称进行赋值
                                        String openudid = openudid_matcher.group(1);
                                        Log.d(TAG, "openudid " + openudid);
                                        map.put("openudid", openudid);
                                    }

                                    if (map.size() >= 2) {
                                        map.put("userid", fakeAndroidId);
                                        Log.d(TAG, "map: " + map.toString());
                                    }
                                }
                            }
                        }
                    });

        } catch (Throwable e) {
            XposedBridge.log("MgN9hn8A 失败: " + e.getMessage());
        }
        try {
            XposedHelpers.findAndHookMethod(
                    "J.N",
                    lpparam.classLoader,
                    "MnXVOzVo",
                    "java.lang.Object",
                    long.class, "java.lang.String", int.class, int.class, boolean.class, boolean.class, boolean.class, int.class, boolean.class, int.class, int.class, long.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            super.beforeHookedMethod(param);
                            String res = param.args[2].toString();
                            Log.d(TAG, "dy_regis: " + res);
                            if (res.contains("device_register")) {
                                Log.d(TAG, "device_register: " + res);
                            }
                            ;
                            if (res.contains("app_alert_check")) {
                                Log.d(TAG, "app_alert_check: " + res);
                            }
                            if (map.size() < 3) {

                                Log.d(TAG, "getInstallId1: " + res);

                                // 抓取核心设备参数
                                if (res.contains("device_id")) {
                                    // 匹配当前正则表达式
                                    Matcher device_id_matcher = Pattern.compile("device_id=(\\d+)&").matcher(res);
                                    Matcher iid_matcher = Pattern.compile("iid=(\\d+)&").matcher(res);
                                    Matcher openudid_matcher = Pattern.compile("openudid=(.{16})&").matcher(res);
                                    // 判断是否可以找到匹配正则表达式的字符
                                    if (device_id_matcher.find()) {
                                        // 将匹配当前正则表达式的字符串即文件名称进行赋值
                                        String device_id = device_id_matcher.group(1);
                                        Log.d(TAG, "device_id " + device_id);
                                        map.put("did", device_id);
                                    }
                                    if (iid_matcher.find()) {
                                        // 将匹配当前正则表达式的字符串即文件名称进行赋值
                                        String device_id = iid_matcher.group(1);
                                        Log.d(TAG, "iid " + device_id);
                                        map.put("iid", device_id);
                                    }
                                    if (openudid_matcher.find()) {
                                        // 将匹配当前正则表达式的字符串即文件名称进行赋值
                                        String openudid = openudid_matcher.group(1);
                                        Log.d(TAG, "openudid " + openudid);
                                        map.put("openudid", openudid);
                                    }
                                    if (map.size() >= 2) {
                                        map.put("userid", fakeAndroidId);
                                        Log.d(TAG, "map: " + map.toString());
                                    }
                                }
                            }
                        }
                    });
        } catch (Throwable e) {
            XposedBridge.log("MnXVOzVo 失败: " + e.getMessage());
        }

        try {
            // Hook IdProviderImpl类的getOAID方法
            XposedHelpers.findAndHookMethod("com.android.id.impl.IdProviderImpl", lpparam.classLoader,
                    "getOAID", android.content.Context.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            super.afterHookedMethod(param);
                            // 伪造OAID返回值
                            String fakeOaid = "f5b23d328f38c217"; // 32位全零OAID
                            param.setResult(fakeOaid);
                            XposedBridge.log("Intercepted IdProviderImpl.getOAID(), returning fake OAID: " + fakeOaid);
                        }
                    });
        } catch (Throwable e) {
            XposedBridge.log("Failed to hook IdProviderImpl.getOAID(): " + e.getMessage());
        }
    }


    private String generateUserIdentifier() {
        // 在实际应用中，这应该从应用的配置中获取
        // 这里简单生成一个UUID作为示例
        return UUID.randomUUID().toString();
    }

    private static String generateFakeAndroidId(String userIdentifier) {
        // 基于用户标识符和 "ANDROID_ID" 生成哈希值，然后生成随机数
        String combined = userIdentifier + "ANDROID_ID";
        int hash = combined.hashCode();
        Random random = new Random(hash);
        return Long.toHexString(random.nextLong());
    }

    private String generateFakeMSA(String input) {
        if (input == null) {
            return input;
        }

        // 基于输入和哈希生成UUID
        String key = "HUAWEI_OAID:" + input.hashCode();
        java.util.UUID uuid = java.util.UUID.nameUUIDFromBytes(key.getBytes());
        return uuid.toString();
    }
}