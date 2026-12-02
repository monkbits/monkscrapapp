package com.mymonkmindset.monk.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.mymonkmindset.monk.dto.SigninDto;

public class SessionManager {
    private static final String PREF_NAME = "monk_session_prefs";
    private static final String KEY_AUTH_TOKEN = "auth_token";
    private static final String KEY_USER_DATA = "user_data";

    private final SharedPreferences prefs;
    private final Gson gson;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        gson = new Gson();
    }

    public void saveAuthToken(String token) {
        prefs.edit().putString(KEY_AUTH_TOKEN, token).apply();
    }

    public String getAuthToken() {
        return prefs.getString(KEY_AUTH_TOKEN, null);
    }

    public void saveUser(SigninDto user) {
        if (user != null) {
            String json = gson.toJson(user);
            prefs.edit().putString(KEY_USER_DATA, json).apply();
            if (user.token != null && !user.token.isEmpty()) {
                saveAuthToken(user.token);
            }
        }
    }

    public SigninDto getUser() {
        String json = prefs.getString(KEY_USER_DATA, null);
        if (json != null) {
            try {
                return gson.fromJson(json, SigninDto.class);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    public boolean isLoggedIn() {
        String token = getAuthToken();
        return token != null && !token.trim().isEmpty();
    }

    public void clearSession() {
        prefs.edit().clear().apply();
    }
}
