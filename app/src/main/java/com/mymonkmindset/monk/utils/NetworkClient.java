package com.mymonkmindset.monk.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.mymonkmindset.monk.dto.ApiResponse;
import com.mymonkmindset.monk.dto.SigninDto;

import java.io.IOException;
import java.lang.reflect.Type;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class NetworkClient {
    private static final OkHttpClient client = new OkHttpClient();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static final String OPENINGSTOCK_GOOGLE_URL = "https://api.openingstock.in/auth/google";
    public static final String OPENINGSTOCK_ORIGIN = "https://www.openingstock.in/";

    public interface HttpResponseCallback {
        void onSuccess(String responseBody, String requestDetails);
        void onFailure(String errorMessage, String requestDetails);
    }

    public interface ApiAuthCallback {
        void onSuccess(SigninDto signinDto, String rawResponse, String requestDetails);
        void onFailure(String errorMessage, String requestDetails);
    }

    // 1. GET Request
    public static void makeGetRequest(String url, HttpResponseCallback callback) {
        Request request = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build();

        String requestDetails = "GET " + url + "\nHeader: Accept = application/json";

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage(), requestDetails));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                if (response.isSuccessful()) {
                    try (ResponseBody responseBody = response.body()) {
                        String responseData = responseBody != null ? responseBody.string() : "";
                        mainHandler.post(() -> callback.onSuccess(responseData, requestDetails));
                    } catch (IOException e) {
                        mainHandler.post(() -> callback.onFailure("Failed to read response body: " + e.getMessage(), requestDetails));
                    }
                } else {
                    mainHandler.post(() -> callback.onFailure("Server error code: " + response.code(), requestDetails));
                }
            }
        });
    }

    public static void post(String url, String jsonPayload, HttpResponseCallback callback) {
        MediaType JSON = MediaType.get("application/json; charset=utf-8");
        RequestBody body = RequestBody.create(jsonPayload, JSON);

        Request request = new Request.Builder()
                .header("Origin", "http://localhost:3000/")
                .url(url)
                .post(body)
                .build();

        String requestDetails = "POST " + url + "\nHeader: Origin = http://localhost:3000/\nPayload:\n" + jsonPayload;

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage(), requestDetails));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                if (response.isSuccessful()) {
                    try (ResponseBody responseBody = response.body()) {
                        String responseData = responseBody != null ? responseBody.string() : "";
                        mainHandler.post(() -> callback.onSuccess(responseData, requestDetails));
                    } catch (IOException e) {
                        mainHandler.post(() -> callback.onFailure("Failed to read response body: " + e.getMessage(), requestDetails));
                    }
                } else {
                    mainHandler.post(() -> callback.onFailure("Server error code: " + response.code(), requestDetails));
                }
            }
        });
    }

    // 2. POST Request (Sending JSON Body with explicit token)
    public static void makePostRequest(String url, String token, String jsonPayload, HttpResponseCallback callback) {
        MediaType JSON = MediaType.get("application/json; charset=utf-8");
        RequestBody body = RequestBody.create(jsonPayload, JSON);

        Request request = new Request.Builder()
                .header("Authorization", "Bearer " + token)
                .url(url)
                .post(body)
                .build();

        String requestDetails = "POST " + url + "\nHeader: Authorization = Bearer " + token + "\nPayload:\n" + jsonPayload;

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage(), requestDetails));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                if (response.isSuccessful()) {
                    try (ResponseBody responseBody = response.body()) {
                        String responseData = responseBody != null ? responseBody.string() : "";
                        mainHandler.post(() -> callback.onSuccess(responseData, requestDetails));
                    } catch (IOException e) {
                        mainHandler.post(() -> callback.onFailure("Failed to read response body: " + e.getMessage(), requestDetails));
                    }
                } else {
                    mainHandler.post(() -> callback.onFailure("Server error code: " + response.code(), requestDetails));
                }
            }
        });
    }

    // 3. Authenticate with Openingstock using Google Token
    public static void authenticateWithGoogleToken(Context context, String googleToken, ApiAuthCallback callback) {
        MediaType JSON = MediaType.get("application/json; charset=utf-8");
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("token", googleToken);
        jsonObject.addProperty("type", "BACKEND");

        String requestPayload = jsonObject.toString();
        RequestBody body = RequestBody.create(requestPayload, JSON);

        Request request = new Request.Builder()
                .url(OPENINGSTOCK_GOOGLE_URL)
                .header("Origin", OPENINGSTOCK_ORIGIN)
                .post(body)
                .build();

        String requestDetails = "POST " + OPENINGSTOCK_GOOGLE_URL + "\n"
                + "Header: Origin = " + OPENINGSTOCK_ORIGIN + "\n"
                + "Header: Content-Type = application/json\n"
                + "Payload:\n" + requestPayload;

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage(), requestDetails));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody responseBody = response.body()) {
                    if (response.isSuccessful() && responseBody != null) {
                        String responseData = responseBody.string();
                        Gson gson = new Gson();
                        SigninDto signinDto = null;
                        String openingstockToken = null;

                        // Try parsing ApiResponse<SigninDto>
                        try {
                            Type type = new TypeToken<ApiResponse<SigninDto>>() {}.getType();
                            ApiResponse<SigninDto> apiResponse = gson.fromJson(responseData, type);
                            if (apiResponse != null && apiResponse.data != null) {
                                signinDto = apiResponse.data;
                                openingstockToken = signinDto.token;
                            }
                        } catch (Exception ignored) {
                        }

                        // Fallback: direct SigninDto
                        if (signinDto == null) {
                            try {
                                signinDto = gson.fromJson(responseData, SigninDto.class);
                                if (signinDto != null) {
                                    openingstockToken = signinDto.token;
                                }
                            } catch (Exception ignored) {
                            }
                        }

                        // Fallback: direct JSON object property
                        if (openingstockToken == null || openingstockToken.isEmpty()) {
                            try {
                                JsonObject obj = gson.fromJson(responseData, JsonObject.class);
                                if (obj.has("token")) {
                                    openingstockToken = obj.get("token").getAsString();
                                } else if (obj.has("data") && obj.getAsJsonObject("data").has("token")) {
                                    openingstockToken = obj.getAsJsonObject("data").get("token").getAsString();
                                }
                            } catch (Exception ignored) {
                            }
                        }

                        if (openingstockToken != null && !openingstockToken.isEmpty()) {
                            SessionManager sessionManager = new SessionManager(context);
                            if (signinDto != null) {
                                signinDto.token = openingstockToken;
                                sessionManager.saveUser(signinDto);
                            } else {
                                sessionManager.saveAuthToken(openingstockToken);
                            }
                            SigninDto finalSigninDto = signinDto;
                            mainHandler.post(() -> callback.onSuccess(finalSigninDto, responseData, requestDetails));
                        } else {
                            mainHandler.post(() -> callback.onFailure("No token received from openingstock API response.", requestDetails));
                        }
                    } else {
                        String err = responseBody != null ? responseBody.string() : "";
                        mainHandler.post(() -> callback.onFailure("Server error code: " + response.code() + (err.isEmpty() ? "" : " - " + err), requestDetails));
                    }
                } catch (IOException e) {
                    mainHandler.post(() -> callback.onFailure("Error reading response: " + e.getMessage(), requestDetails));
                }
            }
        });
    }

    // 4. Authenticated GET Request using saved Openingstock token
    public static void makeAuthenticatedGetRequest(Context context, String url, HttpResponseCallback callback) {
        SessionManager sessionManager = new SessionManager(context);
        String token = sessionManager.getAuthToken();
        if (token == null || token.isEmpty()) {
            callback.onFailure("User is not authenticated (no saved token).", "GET " + url);
            return;
        }

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .build();

        String requestDetails = "GET " + url + "\nHeader: Authorization = Bearer " + token;

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage(), requestDetails));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                if (response.isSuccessful()) {
                    try (ResponseBody responseBody = response.body()) {
                        String responseData = responseBody != null ? responseBody.string() : "";
                        mainHandler.post(() -> callback.onSuccess(responseData, requestDetails));
                    } catch (IOException e) {
                        mainHandler.post(() -> callback.onFailure("Failed to read response: " + e.getMessage(), requestDetails));
                    }
                } else {
                    mainHandler.post(() -> callback.onFailure("Server error code: " + response.code(), requestDetails));
                }
            }
        });
    }

    // 5. Authenticated POST Request using saved Openingstock token
    public static void makeAuthenticatedPostRequest(Context context, String url, String jsonPayload, HttpResponseCallback callback) {
        SessionManager sessionManager = new SessionManager(context);
        String token = sessionManager.getAuthToken();
        if (token == null || token.isEmpty()) {
            callback.onFailure("User is not authenticated (no saved token).", "POST " + url);
            return;
        }
        makePostRequest(url, token, jsonPayload, callback);
    }
}
