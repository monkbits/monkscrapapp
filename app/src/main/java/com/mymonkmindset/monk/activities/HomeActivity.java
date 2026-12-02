package com.mymonkmindset.monk.activities;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.mymonkmindset.monk.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HomeActivity extends AppCompatActivity implements SensorEventListener {

    private static final String TAG = "HomeActivity";

    private BottomNavigationView bottomNavigationView;
    private TextView tvContactCount;
    private Button btnPermission;
    private TextView tvCallLogCount;
    private Button btnCallLogPermission;
    private TextView tvStepCount;
    private Button btnStepPermission;
    private FloatingActionButton btnCameraScan;
    private FloatingActionButton btnGalleryPick;
    private TextView tvExtractedNumbers;

    private SensorManager sensorManager;
    private Sensor stepCounterSensor;

    private Uri cropTempUri;
    private Uri tempSourceUri;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    loadContactCount();
                } else {
                    tvContactCount.setText("Permission Denied");
                    btnPermission.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "Permission to read contacts is required.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> requestCallLogPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    loadCallLogCount();
                } else {
                    tvCallLogCount.setText("Permission Denied");
                    btnCallLogPermission.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "Permission to read call logs is required.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> requestStepPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    initStepSensor();
                } else {
                    tvStepCount.setText("Permission Denied");
                    btnStepPermission.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "Permission for physical activity is required.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> requestCameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    openCamera();
                } else {
                    Toast.makeText(this, "Camera permission is required.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Void> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null) {
                    Uri savedUri = saveBitmapToGallery(bitmap);
                    if (savedUri != null) {
                        tempSourceUri = savedUri;
                        launchCrop(savedUri);
                    } else {
                        processImageWithMLKit(bitmap);
                    }
                } else {
                    Toast.makeText(this, "No picture taken.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> pickGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    tempSourceUri = uri;
                    launchCrop(uri);
                }
            });

    private final ActivityResultLauncher<Intent> cropLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && cropTempUri != null) {
                    processImageFromUri(cropTempUri);
                } else if (tempSourceUri != null) {
                    processImageFromUri(tempSourceUri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        bindView();

        View cardMapHistory = findViewById(R.id.cardMapHistory);
        FloatingActionButton btnOpenMap = findViewById(R.id.btnOpenMap);
        View.OnClickListener mapClickListener = v -> startActivity(new Intent(HomeActivity.this, MapActivity.class));
        if (cardMapHistory != null) cardMapHistory.setOnClickListener(mapClickListener);
        if (btnOpenMap != null) btnOpenMap.setOnClickListener(mapClickListener);

        btnPermission.setOnClickListener(v -> requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS));
        btnCallLogPermission.setOnClickListener(v -> requestCallLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG));

        if (btnStepPermission != null) {
            btnStepPermission.setOnClickListener(v -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    requestStepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION);
                } else {
                    initStepSensor();
                }
            });
        }
        btnCameraScan.setOnClickListener(v -> checkCameraPermissionAndOpen());
        btnGalleryPick.setOnClickListener(v -> pickGalleryLauncher.launch("image/*"));

        checkAndFetchContacts();
        checkAndFetchCallLogs();
        checkAndFetchSteps();
        setupBottomNavigation();
    }

    private void bindView(){
        tvContactCount = findViewById(R.id.tvContactCount);
        btnPermission = findViewById(R.id.btnPermission);
        tvCallLogCount = findViewById(R.id.tvCallLogCount);
        btnCallLogPermission = findViewById(R.id.btnCallLogPermission);
        tvStepCount = findViewById(R.id.tvStepCount);
        btnStepPermission = findViewById(R.id.btnStepPermission);
        btnCameraScan = findViewById(R.id.btnCameraScan);
        btnGalleryPick = findViewById(R.id.btnGalleryPick);
        tvExtractedNumbers = findViewById(R.id.tvExtractedNumbers);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bottomNavigationView != null) {
            bottomNavigationView.setSelectedItemId(R.id.nav_home);
        }
        if (stepCounterSensor != null && sensorManager != null) {
            sensorManager.registerListener(this, stepCounterSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null && stepCounterSensor != null) {
            sensorManager.unregisterListener(this);
        }
    }

    private void checkAndFetchContacts() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            loadContactCount();
        } else {
            tvContactCount.setText("Permission required");
            btnPermission.setVisibility(View.VISIBLE);
            requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS);
        }
    }

    private void loadContactCount() {
        btnPermission.setVisibility(View.GONE);
        try (Cursor cursor = getContentResolver().query(
                ContactsContract.Contacts.CONTENT_URI,
                null, null, null, null)) {
            int count = (cursor != null) ? cursor.getCount() : 0;
            tvContactCount.setText(String.valueOf(count));
        } catch (Exception e) {
            tvContactCount.setText("Error loading contacts");
        }
    }

    private void checkAndFetchCallLogs() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            loadCallLogCount();
        } else {
            tvCallLogCount.setText("Permission required");
            btnCallLogPermission.setVisibility(View.VISIBLE);
            requestCallLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG);
        }
    }

    private void loadCallLogCount() {
        btnCallLogPermission.setVisibility(View.GONE);
        try (Cursor cursor = getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                null, null, null, null)) {
            int count = (cursor != null) ? cursor.getCount() : 0;
            tvCallLogCount.setText(String.valueOf(count));
        } catch (Exception e) {
            Log.e(TAG, "CallLog query error: " + e.getMessage(), e);
            tvCallLogCount.setText("Error loading call logs");
        }
    }

    private void checkAndFetchSteps() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) {
                initStepSensor();
            } else {
                tvStepCount.setText("Permission required");
                btnStepPermission.setVisibility(View.VISIBLE);
                requestStepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION);
            }
        } else {
            initStepSensor();
        }
    }

    private void initStepSensor() {
        btnStepPermission.setVisibility(View.GONE);
        if (sensorManager == null) {
            sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        }
        if (sensorManager != null) {
            stepCounterSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
            if (stepCounterSensor != null) {
                sensorManager.registerListener(this, stepCounterSensor, SensorManager.SENSOR_DELAY_UI);
            } else {
                tvStepCount.setText("Step sensor unavailable");
            }
        } else {
            tvStepCount.setText("Sensor unavailable");
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_STEP_COUNTER) {
            int steps = (int) event.values[0];
            tvStepCount.setText(steps + " steps");
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // No-op
    }

    private void checkCameraPermissionAndOpen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void openCamera() {
        takePictureLauncher.launch(null);
    }

    private Uri saveBitmapToGallery(Bitmap bitmap) {
        if (bitmap == null) return null;

        // 1. Try MediaStore insertion (Android 10+ / Scoped Storage)
        try {
            ContentValues values = new ContentValues();
            String filename = "Monk_Scan_" + System.currentTimeMillis() + ".jpg";
            values.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MonkMindset");
            }

            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
                    }
                }
                Toast.makeText(this, "Picture saved to Gallery!", Toast.LENGTH_SHORT).show();
                return uri;
            }
        } catch (Exception e) {
            Log.e(TAG, "MediaStore insert error: " + e.getMessage());
        }

        // 2. Fallback using legacy MediaStore.Images.Media.insertImage
        try {
            @SuppressWarnings("deprecation")
            String savedImageURL = MediaStore.Images.Media.insertImage(
                    getContentResolver(),
                    bitmap,
                    "Monk_" + System.currentTimeMillis(),
                    "Monk Mindset Scanned Image"
            );
            if (savedImageURL != null) {
                Toast.makeText(this, "Picture saved to Gallery!", Toast.LENGTH_SHORT).show();
                return Uri.parse(savedImageURL);
            }
        } catch (Exception e) {
            Log.e(TAG, "insertImage error: " + e.getMessage());
        }

        // 3. Fallback: Save to internal app cache directory
        try {
            File file = new File(getCacheDir(), "captured_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(file)) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            }
            return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        } catch (Exception e) {
            Log.e(TAG, "Cache save error: " + e.getMessage());
        }

        return null;
    }

    private void launchCrop(Uri sourceUri) {
        if (sourceUri == null) return;
        try {
            File cropFile = new File(getCacheDir(), "crop_temp_" + System.currentTimeMillis() + ".jpg");
            cropTempUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    cropFile
            );

            Intent cropIntent = new Intent("com.android.camera.action.CROP");
            cropIntent.setDataAndType(sourceUri, "image/*");
            cropIntent.putExtra("crop", "true");
            cropIntent.putExtra("scale", true);
            cropIntent.putExtra(MediaStore.EXTRA_OUTPUT, cropTempUri);
            cropIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

            if (cropIntent.resolveActivity(getPackageManager()) != null) {
                cropLauncher.launch(cropIntent);
            } else {
                // Device does not have a native crop handler -> process source image directly
                processImageFromUri(sourceUri);
            }
        } catch (Exception e) {
            Log.e(TAG, "Crop error: " + e.getMessage());
            processImageFromUri(sourceUri);
        }
    }

    private void processImageFromUri(Uri uri) {
        try {
            @SuppressWarnings("deprecation")
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            if (bitmap != null) {
                processImageWithMLKit(bitmap);
            }
        } catch (Exception e) {
            tvExtractedNumbers.setText("Failed to load image: " + e.getMessage());
        }
    }

    private void processImageWithMLKit(Bitmap bitmap) {
        tvExtractedNumbers.setText("Scanning image for phone numbers...");
        InputImage image = InputImage.fromBitmap(bitmap, 0);
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        recognizer.process(image)
                .addOnSuccessListener(visionText -> {
                    String rawText = visionText.getText();
                    Set<String> phoneNumbers = extractPhoneNumbers(rawText);

                    if (phoneNumbers.isEmpty()) {
                        tvExtractedNumbers.setText("No phone numbers found in picture.");
                    } else {
                        StringBuilder sb = new StringBuilder("Found Phone Numbers:\n");
                        for (String number : phoneNumbers) {
                            sb.append("• ").append(number).append("\n");
                        }
                        tvExtractedNumbers.setText(sb.toString().trim());
                    }
                })
                .addOnFailureListener(e -> {
                    tvExtractedNumbers.setText("Failed to extract text: " + e.getLocalizedMessage());
                });
    }

    private Set<String> extractPhoneNumbers(String text) {
        Set<String> numbers = new LinkedHashSet<>();
        if (text == null || text.trim().isEmpty()) {
            return numbers;
        }

        Pattern pattern = Pattern.compile("(?:\\+?\\d{1,3}[-.\\s]?)?\\(?\\d{3,5}\\)?[-.\\s]?\\d{3,4}[-.\\s]?\\d{3,5}");
        Matcher matcher = pattern.matcher(text);

        while (matcher.find()) {
            String match = matcher.group().trim();
            String digitsOnly = match.replaceAll("\\D", "");
            if (digitsOnly.length() >= 7 && digitsOnly.length() <= 15) {
                numbers.add(match);
            }
        }
        return numbers;
    }

    private void setupBottomNavigation() {
        bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setSelectedItemId(R.id.nav_home);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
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
