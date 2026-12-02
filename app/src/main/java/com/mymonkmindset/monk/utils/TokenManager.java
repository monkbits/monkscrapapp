package com.mymonkmindset.monk.utils;

import android.adservices.topics.EncryptedTopic;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import java.io.IOException;
import java.security.GeneralSecurityException;

public class TokenManager {

    private static final String PREFS_NAME = "secure_monk_auth_pref";
    private static final String KEY_AUTH_TOKEN = "jwt_token";
    private final SharedPreferences sharedPreferences;
    public TokenManager(Context context) throws GeneralSecurityException, IOException {
        MasterKey masterKey = new MasterKey.Builder(context.getApplicationContext())
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build();

        this.sharedPreferences = EncryptedSharedPreferences.create(
                context.getApplicationContext(),
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        );
    }

    public void saveToken(String token){
        sharedPreferences.edit().putString(KEY_AUTH_TOKEN, token).apply();
    }

    public String getToken(){
        return sharedPreferences.getString(KEY_AUTH_TOKEN, null);
    }

    public void clearToken(){
        sharedPreferences.edit().remove(KEY_AUTH_TOKEN).apply();
    }

}
