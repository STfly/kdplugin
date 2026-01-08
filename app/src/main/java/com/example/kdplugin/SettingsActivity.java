package com.example.kdplugin;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Random;

public class SettingsActivity extends AppCompatActivity {

    public static final String PREFS_NAME = "fake_settings";
    public static final String KEY_FAKE_ANDROID_ID = "fake_android_id";
    public static final String MODULE_PACKAGE_NAME = "com.example.kdplugin";
    
    private TextView currentFakeIdView;
    private EditText editFakeId;
    private Button btnGenerateRandom;
    private Button btnSave;
    
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        
        initViews();
        initPrefs();
        loadCurrentSettings();
        setupClickListeners();
    }
    
    private void initViews() {
        currentFakeIdView = findViewById(R.id.current_fake_id_view);
        editFakeId = findViewById(R.id.edit_fake_id);
        btnGenerateRandom = findViewById(R.id.btn_generate_random);
        btnSave = findViewById(R.id.btn_save);
    }
    
    private void initPrefs() {
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }
    
    private void loadCurrentSettings() {
        String currentId = prefs.getString(KEY_FAKE_ANDROID_ID, "未设置");
        currentFakeIdView.setText(currentId);
    }
    
    private void setupClickListeners() {
        btnGenerateRandom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String randomId = generateRandomAndroidId();
                editFakeId.setText(randomId);
            }
        });
        
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String newId = editFakeId.getText().toString().trim();
                if (isValidAndroidId(newId)) {
                    prefs.edit().putString(KEY_FAKE_ANDROID_ID, newId).apply();
                    Log.d("Xsp", "fake_android_id: " + newId);
                    currentFakeIdView.setText(newId);
                    Toast.makeText(SettingsActivity.this, "设置已保存", Toast.LENGTH_SHORT).show();

                } else {
                    Toast.makeText(SettingsActivity.this, "请输入有效的16位十六进制字符串", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
    
    private String generateRandomAndroidId() {
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            int randomNum = random.nextInt(16);
            sb.append(Integer.toHexString(randomNum));
        }
        return sb.toString();
    }
    
    private boolean isValidAndroidId(String id) {
        if (id == null || id.length() != 16) {
            return false;
        }
        
        // 检查是否为有效的十六进制字符串
        for (char c : id.toCharArray()) {
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'))) {
                return false;
            }
        }
        
        return true;
    }

}