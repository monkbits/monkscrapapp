package com.mymonkmindset.monk.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.mymonkmindset.monk.R;
import com.mymonkmindset.monk.dto.SigninDto;
import com.mymonkmindset.monk.utils.NetworkClient;
import com.mymonkmindset.monk.utils.SessionManager;

import java.util.Locale;
import java.util.Objects;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";

    private CredentialManager credentialManager;
    private SessionManager sessionManager;

    private LinearLayout layoutSignedOut;
    private LinearLayout layoutSignedIn;
    private Button btnGoogleSignIn;
    private Button btnSignOut;
    private Button btnLogin;
    private ProgressBar pbLoading;

    private TextView tvUserAvatar;
    private TextView tvUserName;
    private TextView tvUserEmail;
    private TextView tvSessionBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize Credential Manager & Session Manager
        credentialManager = CredentialManager.create(this);
        sessionManager = new SessionManager(this);

        // Bind Views
        layoutSignedOut = findViewById(R.id.layoutSignedOut);
        layoutSignedIn = findViewById(R.id.layoutSignedIn);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);
        btnSignOut = findViewById(R.id.btnSignOut);
        btnLogin = findViewById(R.id.btnLogin);
        pbLoading = findViewById(R.id.pbLoading);

        tvUserAvatar = findViewById(R.id.tvUserAvatar);
        tvUserName = findViewById(R.id.tvUserName);
        tvUserEmail = findViewById(R.id.tvUserEmail);
        tvSessionBadge = findViewById(R.id.tvSessionBadge);

        btnGoogleSignIn.setOnClickListener(v -> performGoogleSignIn());
        btnSignOut.setOnClickListener(v -> signOut());
        if (btnLogin != null) {
            btnLogin.setOnClickListener(v -> {
                Intent home = new Intent(MainActivity.this, HomeActivity.class);
                startActivity(home);
                finish();
            });
        }

        // Check active session
        checkExistingSession();
    }

    private void checkExistingSession() {
        if (sessionManager.isLoggedIn()) {
            Intent home = new Intent(this, HomeActivity.class);
            startActivity(home);
            finish();
        } else {
            showSignedOutState();
        }
    }

    private void showSignedInState(String name, String email, String role) {
        layoutSignedOut.setVisibility(View.GONE);
        layoutSignedIn.setVisibility(View.VISIBLE);
        pbLoading.setVisibility(View.GONE);

        tvUserName.setText(name);
        tvUserEmail.setText(email);
        tvSessionBadge.setText("Role: " + role + " • Openingstock Session Active");

        String initial = (name != null && !name.trim().isEmpty())
                ? name.trim().substring(0, 1).toUpperCase(Locale.getDefault())
                : "M";
        tvUserAvatar.setText(initial);

        Intent home = new Intent(this, HomeActivity.class);
        startActivity(home);
        finish();
    }

    private void showSignedOutState() {
        layoutSignedOut.setVisibility(View.VISIBLE);
        layoutSignedIn.setVisibility(View.GONE);
        pbLoading.setVisibility(View.GONE);
        btnGoogleSignIn.setEnabled(true);
    }

    private void performGoogleSignIn() {
        String webClientId = getString(R.string.default_web_client_id);
        
        btnGoogleSignIn.setEnabled(false);
        pbLoading.setVisibility(View.VISIBLE);

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleSignInResult(result);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        Log.e(TAG, "Google Sign-In failed", e);
                        showSignedOutState();
                        Toast.makeText(MainActivity.this, "Google Sign-In canceled or failed.", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void handleSignInResult(GetCredentialResponse result) {
        Credential credential = result.getCredential();
        if (credential instanceof CustomCredential &&
                Objects.equals(credential.getType(), GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)) {
            try {
                GoogleIdTokenCredential googleIdTokenCredential =
                        GoogleIdTokenCredential.createFrom(credential.getData());

                String googleIdToken = googleIdTokenCredential.getIdToken();
                @SuppressWarnings("deprecation")
                String email = googleIdTokenCredential.getId();
                String displayName = googleIdTokenCredential.getDisplayName();

                // Hit api.openingstock.in/google with Origin: www.openingstock.in
                NetworkClient.authenticateWithGoogleToken(this, googleIdToken, new NetworkClient.ApiAuthCallback() {
                    @Override
                    public void onSuccess(SigninDto signinDto, String rawResponse, String requestDetails) {
                        String name = (signinDto != null && signinDto.getFullname() != null)
                                ? signinDto.getFullname()
                                : (displayName != null ? displayName : "User");
                        String userEmail = (signinDto != null && signinDto.getWebsite() != null)
                                ? signinDto.getWebsite()
                                : email;
                        String role = (signinDto != null && signinDto.getRole() != null)
                                ? signinDto.getRole()
                                : "Member";

                        showSignedInState(name, userEmail, role);
                        Toast.makeText(MainActivity.this, "Welcome to monk!", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onFailure(String errorMessage, String requestDetails) {
                        Log.e(TAG, "Openingstock Auth Failed: " + errorMessage);
                        showSignedOutState();
                        Toast.makeText(MainActivity.this, "Authentication failed: " + errorMessage, Toast.LENGTH_LONG).show();
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Failed to parse Google ID Token", e);
                showSignedOutState();
                Toast.makeText(this, "Failed to parse sign-in credential.", Toast.LENGTH_SHORT).show();
            }
        } else {
            Log.e(TAG, "Unexpected credential type: " + credential.getType());
            showSignedOutState();
        }
    }

    private void signOut() {
        ClearCredentialStateRequest clearRequest = new ClearCredentialStateRequest();
        credentialManager.clearCredentialStateAsync(
                clearRequest,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) {
                        sessionManager.clearSession();
                        showSignedOutState();
                        Toast.makeText(MainActivity.this, "Signed out successfully", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.e(TAG, "Sign-out error", e);
                        sessionManager.clearSession();
                        showSignedOutState();
                    }
                }
        );
    }
}
