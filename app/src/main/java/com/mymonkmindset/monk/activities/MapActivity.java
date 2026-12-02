package com.mymonkmindset.monk.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.mymonkmindset.monk.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MapActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity";

    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private LocationRequest locationRequest;

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNavigationView;
    private TextView tvTrackingStatus;
    private TextView tvWaypointCount;
    private TextView tvCurrentCoordinates;
    private TextView tvDistanceTraveled;
    private Button btnPermission;
    private FloatingActionButton fabRecenter;

    private final List<LatLng> locationPath = new ArrayList<>();
    private Polyline movementPolyline;
    private Marker startMarker;
    private Marker currentMarker;
    private Location lastLocation;
    private double totalDistanceMeters = 0.0;
    private boolean isFirstFix = true;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fineGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    btnPermission.setVisibility(View.GONE);
                    enableMyLocationAndTracking();
                } else {
                    btnPermission.setVisibility(View.VISIBLE);
                    tvCurrentCoordinates.setText("Location permission denied.");
                    Toast.makeText(this, "Location permission is required to track movement.", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_map);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        toolbar = findViewById(R.id.toolbar);
        tvTrackingStatus = findViewById(R.id.tvTrackingStatus);
        tvWaypointCount = findViewById(R.id.tvWaypointCount);
        tvCurrentCoordinates = findViewById(R.id.tvCurrentCoordinates);
        tvDistanceTraveled = findViewById(R.id.tvDistanceTraveled);
        btnPermission = findViewById(R.id.btnPermission);
        fabRecenter = findViewById(R.id.fabRecenter);

        toolbar.setNavigationOnClickListener(v -> finish());
        btnPermission.setOnClickListener(v -> requestLocationPermissions());
        fabRecenter.setOnClickListener(v -> recenterMap());

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupBottomNavigation();
        initLocationCallback();
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;

        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);

        checkLocationPermissionsAndStart();
    }

    private void requestLocationPermissions() {
        locationPermissionLauncher.launch(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        });
    }

    private void checkLocationPermissionsAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            btnPermission.setVisibility(View.GONE);
            enableMyLocationAndTracking();
        } else {
            requestLocationPermissions();
        }
    }

    @SuppressLint("MissingPermission")
    private void enableMyLocationAndTracking() {
        if (googleMap != null) {
            try {
                googleMap.setMyLocationEnabled(true);
                googleMap.getUiSettings().setMyLocationButtonEnabled(false);
            } catch (SecurityException e) {
                Log.e(TAG, "SecurityException enableMyLocation: " + e.getMessage());
            }
        }
        startLocationUpdates();
    }

    private void initLocationCallback() {
        locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
                .setMinUpdateIntervalMillis(2000)
                .setMinUpdateDistanceMeters(2)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                for (Location location : locationResult.getLocations()) {
                    onNewLocationUpdate(location);
                }
            }
        };
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
            tvTrackingStatus.setText("Live Precise Tracking Active");
        } catch (SecurityException e) {
            Log.e(TAG, "SecurityException requesting location updates", e);
        }
    }

    private void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    private void onNewLocationUpdate(Location location) {
        if (location == null) return;

        LatLng newLatLng = new LatLng(location.getLatitude(), location.getLongitude());

        if (lastLocation != null) {
            double distance = lastLocation.distanceTo(location);
            if (distance > 1.0) {
                totalDistanceMeters += distance;
            }
        }
        lastLocation = location;

        locationPath.add(newLatLng);
        updateMapPathAndMarkers(newLatLng);
        updateUIStats(location);
    }

    private void updateMapPathAndMarkers(LatLng currentLatLng) {
        if (googleMap == null) return;

        if (movementPolyline == null) {
            PolylineOptions options = new PolylineOptions()
                    .addAll(locationPath)
                    .width(12f)
                    .color(Color.parseColor("#167D8D"))
                    .geodesic(true);
            movementPolyline = googleMap.addPolyline(options);
        } else {
            movementPolyline.setPoints(locationPath);
        }

        if (startMarker == null && !locationPath.isEmpty()) {
            startMarker = googleMap.addMarker(new MarkerOptions()
                    .position(locationPath.get(0))
                    .title("Start Location History")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        }

        if (currentMarker != null) {
            currentMarker.remove();
        }
        currentMarker = googleMap.addMarker(new MarkerOptions()
                .position(currentLatLng)
                .title("Current Position")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));

        if (isFirstFix) {
            isFirstFix = false;
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 17f));
        }
    }

    private void updateUIStats(Location location) {
        double distanceKm = totalDistanceMeters / 1000.0;
        tvDistanceTraveled.setText(String.format(Locale.getDefault(), "Total Distance: %.2f km", distanceKm));
        tvWaypointCount.setText(locationPath.size() + " points");
        tvCurrentCoordinates.setText(String.format(Locale.getDefault(),
                "Lat: %.5f, Lng: %.5f (Acc: %.1fm)",
                location.getLatitude(), location.getLongitude(), location.getAccuracy()));
    }

    private void recenterMap() {
        if (googleMap != null && lastLocation != null) {
            LatLng currentLatLng = new LatLng(lastLocation.getLatitude(), lastLocation.getLongitude());
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 17f));
        } else {
            Toast.makeText(this, "Acquiring location fix...", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopLocationUpdates();
    }

    private void setupBottomNavigation() {
        bottomNavigationView = findViewById(R.id.bottomNavigation);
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
                Intent intent = new Intent(this, ProfileActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }
}
