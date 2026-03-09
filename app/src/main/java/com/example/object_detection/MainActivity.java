package com.example.object_detection;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.Collections;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final int CAMERA_PERMISSION_CODE = 100;
    private static final long CLASSIFY_INTERVAL_MS = 500; // run inference every 500ms

    private TextureView cameraView;
    private TextView resultText;

    private Classifier classifier;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;

    private HandlerThread backgroundThread;
    private Handler backgroundHandler;

    private final Handler classifyHandler = new Handler();
    private boolean isClassifying = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cameraView = findViewById(R.id.cameraView);
        resultText = findViewById(R.id.resultText);

        // Load model
        try {
            classifier = new Classifier(this);
            resultText.setText("Model loaded. Starting camera...");
        } catch (Exception e) {
            resultText.setText("Error loading model: " + e.getMessage());
            Log.e(TAG, "Model load failed", e);
            return;
        }

        // Check camera permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCameraWhenReady();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    // ─── Camera Permission ────────────────────────────────────────────

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCameraWhenReady();
            } else {
                resultText.setText("Camera permission denied");
                Toast.makeText(this, "Camera permission is required", Toast.LENGTH_LONG).show();
            }
        }
    }

    // ─── Camera Setup ─────────────────────────────────────────────────

    private void startCameraWhenReady() {
        if (cameraView.isAvailable()) {
            openCamera();
        } else {
            cameraView.setSurfaceTextureListener(surfaceTextureListener);
        }
    }

    private final TextureView.SurfaceTextureListener surfaceTextureListener =
            new TextureView.SurfaceTextureListener() {
                @Override
                public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface,
                                                      int width, int height) {
                    openCamera();
                }

                @Override
                public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface,
                                                        int width, int height) { }

                @Override
                public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
                    return true;
                }

                @Override
                public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) { }
            };

    private void openCamera() {
        CameraManager manager = (CameraManager) getSystemService(CAMERA_SERVICE);
        try {
            // Find the back-facing camera
            String cameraId = null;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics chars = manager.getCameraCharacteristics(id);
                Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id;
                    break;
                }
            }
            if (cameraId == null) {
                cameraId = manager.getCameraIdList()[0]; // fallback
            }

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }

            startBackgroundThread();
            manager.openCamera(cameraId, cameraStateCallback, backgroundHandler);

        } catch (CameraAccessException e) {
            Log.e(TAG, "Cannot open camera", e);
            resultText.setText("Error opening camera: " + e.getMessage());
        }
    }

    private final CameraDevice.StateCallback cameraStateCallback =
            new CameraDevice.StateCallback() {
                @Override
                public void onOpened(@NonNull CameraDevice camera) {
                    cameraDevice = camera;
                    startPreview();
                }

                @Override
                public void onDisconnected(@NonNull CameraDevice camera) {
                    camera.close();
                    cameraDevice = null;
                }

                @Override
                public void onError(@NonNull CameraDevice camera, int error) {
                    camera.close();
                    cameraDevice = null;
                    Log.e(TAG, "Camera error: " + error);
                }
            };

    private void startPreview() {
        try {
            SurfaceTexture texture = cameraView.getSurfaceTexture();
            if (texture == null) return;

            texture.setDefaultBufferSize(640, 480);
            Surface surface = new Surface(texture);

            final CaptureRequest.Builder builder =
                    cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            builder.addTarget(surface);

            cameraDevice.createCaptureSession(
                    Collections.singletonList(surface),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(@NonNull CameraCaptureSession session) {
                            captureSession = session;
                            try {
                                builder.set(CaptureRequest.CONTROL_AF_MODE,
                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                                session.setRepeatingRequest(builder.build(),
                                        null, backgroundHandler);

                                // Start classifying frames
                                startClassifying();

                            } catch (CameraAccessException e) {
                                Log.e(TAG, "Preview failed", e);
                            }
                        }

                        @Override
                        public void onConfigureFailed(@NonNull CameraCaptureSession session) {
                            Log.e(TAG, "Camera configuration failed");
                            runOnUiThread(() ->
                                    resultText.setText("Camera configuration failed"));
                        }
                    },
                    backgroundHandler
            );

        } catch (CameraAccessException e) {
            Log.e(TAG, "Cannot start preview", e);
        }
    }

    // ─── Real-Time Classification ─────────────────────────────────────

    private void startClassifying() {
        isClassifying = true;
        classifyHandler.post(classifyRunnable);
    }

    private final Runnable classifyRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isClassifying || classifier == null || !classifier.isModelLoaded()) return;

            // Grab a frame from the TextureView
            Bitmap bitmap = cameraView.getBitmap();
            if (bitmap != null) {
                // Run inference (this is fast enough on the main handler for MobileNet)
                final String result = classifier.classifyImage(bitmap);
                bitmap.recycle();

                runOnUiThread(() -> resultText.setText(result));
            }

            // Schedule the next classification
            if (isClassifying) {
                classifyHandler.postDelayed(this, CLASSIFY_INTERVAL_MS);
            }
        }
    };

    // ─── Background Thread ────────────────────────────────────────────

    private void startBackgroundThread() {
        backgroundThread = new HandlerThread("CameraBackground");
        backgroundThread.start();
        backgroundHandler = new Handler(backgroundThread.getLooper());
    }

    private void stopBackgroundThread() {
        if (backgroundThread != null) {
            backgroundThread.quitSafely();
            try {
                backgroundThread.join();
            } catch (InterruptedException e) {
                Log.e(TAG, "Background thread interrupted", e);
            }
            backgroundThread = null;
            backgroundHandler = null;
        }
    }

    // ─── Lifecycle ────────────────────────────────────────────────────

    @Override
    protected void onResume() {
        super.onResume();
        if (classifier != null && cameraDevice == null) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                startCameraWhenReady();
            }
        }
    }

    @Override
    protected void onPause() {
        isClassifying = false;
        classifyHandler.removeCallbacks(classifyRunnable);

        if (captureSession != null) {
            captureSession.close();
            captureSession = null;
        }
        if (cameraDevice != null) {
            cameraDevice.close();
            cameraDevice = null;
        }
        stopBackgroundThread();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (classifier != null) {
            classifier.close();
        }
    }
}