package com.mymonkmindset.monk.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.mymonkmindset.monk.R;
import com.mymonkmindset.monk.dto.SigninDto;
import com.mymonkmindset.monk.utils.SessionManager;

import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private SessionManager sessionManager;

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNavigationView;
    private TextView tvUserAvatar;
    private TextView tvUserName;
    private TextView tvUserEmail;
    private TextView tvSessionBadge;
    private Button btnSignOut;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionManager = new SessionManager(this);

        toolbar = findViewById(R.id.toolbar);
        tvUserAvatar = findViewById(R.id.tvUserAvatar);
        tvUserName = findViewById(R.id.tvUserName);
        tvUserEmail = findViewById(R.id.tvUserEmail);
        tvSessionBadge = findViewById(R.id.tvSessionBadge);
        btnSignOut = findViewById(R.id.btnSignOut);

        toolbar.setNavigationOnClickListener(v -> finish());

        loadUserProfile();
        setupBottomNavigation();

        btnSignOut.setOnClickListener(v -> performSignOut());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bottomNavigationView != null) {
            bottomNavigationView.setSelectedItemId(R.id.nav_profile);
        }
    }

    private void setupBottomNavigation() {
        bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setSelectedItemId(R.id.nav_profile);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                Intent intent = new Intent(this, HomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            } else if (itemId == R.id.nav_notifications) {
                Intent intent = new Intent(this, NotificationActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            } else if (itemId == R.id.nav_profile) {
                return true;
            }
            return false;
        });
    }

    private void loadUserProfile() {
        SigninDto user = sessionManager.getUser();
        if (user != null) {
            String name = (user.getFullname() != null && !user.getFullname().trim().isEmpty())
                    ? user.getFullname()
                    : "Monk User";
            String email = (user.getWebsite() != null && !user.getWebsite().trim().isEmpty())
                    ? user.getWebsite()
                    : "user@mymonkmindset.com";
            String role = (user.getRole() != null && !user.getRole().trim().isEmpty())
                    ? user.getRole()
                    : "Member";

            tvUserName.setText(name);
            tvUserEmail.setText(email);
            tvSessionBadge.setText("Role: " + role);

            String initial = name.trim().substring(0, 1).toUpperCase(Locale.getDefault());
            tvUserAvatar.setText(initial);
        } else {
            tvUserName.setText(R.string.placeholder_user_name);
            tvUserEmail.setText(R.string.placeholder_user_email);
            tvSessionBadge.setText(R.string.not_signed_in);
            tvUserAvatar.setText(R.string.default_avatar_initial);
        }
    }

    private void performSignOut() {
        sessionManager.clearSession();
        Toast.makeText(this, "Signed out successfully", Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
