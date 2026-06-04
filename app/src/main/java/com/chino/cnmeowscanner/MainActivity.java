package com.chino.cnmeowscanner;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends AppCompatActivity {
    private static final String MODEL_ASSET_NAME = "cn_meow_yolov8.tflite";
    private static final String LABELS_ASSET_NAME = "labels.txt";
    private static final float CONFIDENCE_STEP = 0.05f;
    private static final int CONFIDENCE_SEEKBAR_MAX = 95;
    private static final int CONFIDENCE_SEEKBAR_MIN = 1;

    private PreviewView previewView;
    private DetectionOverlayView overlayView;
    private TextView statusText;
    private TextView confidenceText;
    private SeekBar confidenceSeekBar;
    private ExecutorService cameraExecutor;
    private YoloV8TfliteDetector detector;
    private final AtomicBoolean isProcessing = new AtomicBoolean(false);
    private long lastInferenceTimeMs = 0L;

    private final ActivityResultLauncher<String> cameraPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) {
                    startCamera();
                } else {
                    Toast.makeText(this, getString(R.string.camera_permission_required), Toast.LENGTH_LONG).show();
                    statusText.setText(R.string.camera_permission_required);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        previewView = findViewById(R.id.previewView);
        overlayView = findViewById(R.id.overlayView);
        statusText = findViewById(R.id.statusText);
        confidenceText = findViewById(R.id.confidenceText);
        confidenceSeekBar = findViewById(R.id.confidenceSeekBar);
        cameraExecutor = Executors.newSingleThreadExecutor();

        initDetector();
        initConfidenceControls();
        requestCameraPermissionIfNeeded();
    }

    private void initDetector() {
        try {
            detector = new YoloV8TfliteDetector(this, MODEL_ASSET_NAME, LABELS_ASSET_NAME);
            statusText.setText("模型已加载，等待相机启动...");
        } catch (IOException | RuntimeException error) {
            detector = null;
            statusText.setText(getString(R.string.model_missing));
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void initConfidenceControls() {
        Button decreaseButton = findViewById(R.id.decreaseConfidenceButton);
        Button resetButton = findViewById(R.id.resetConfidenceButton);
        Button increaseButton = findViewById(R.id.increaseConfidenceButton);

        confidenceSeekBar.setMax(CONFIDENCE_SEEKBAR_MAX);
        setConfidenceThreshold(YoloV8TfliteDetector.DEFAULT_CONFIDENCE_THRESHOLD);

        confidenceSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    setConfidenceThreshold(progressToConfidence(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        decreaseButton.setOnClickListener(v -> setConfidenceThreshold(currentConfidenceThreshold() - CONFIDENCE_STEP));
        resetButton.setOnClickListener(v -> setConfidenceThreshold(YoloV8TfliteDetector.DEFAULT_CONFIDENCE_THRESHOLD));
        increaseButton.setOnClickListener(v -> setConfidenceThreshold(currentConfidenceThreshold() + CONFIDENCE_STEP));
    }

    private void setConfidenceThreshold(float threshold) {
        float clamped = Math.max(0.01f, Math.min(0.95f, threshold));
        if (detector != null) {
            detector.setConfidenceThreshold(clamped);
        }
        int progress = confidenceToProgress(clamped);
        if (confidenceSeekBar.getProgress() != progress) {
            confidenceSeekBar.setProgress(progress);
        }
        confidenceText.setText(String.format(Locale.CHINA, "置信度阈值：%.2f", clamped));
    }

    private float currentConfidenceThreshold() {
        if (detector != null) {
            return detector.getConfidenceThreshold();
        }
        return progressToConfidence(confidenceSeekBar.getProgress());
    }

    private int confidenceToProgress(float confidence) {
        return Math.max(CONFIDENCE_SEEKBAR_MIN, Math.min(CONFIDENCE_SEEKBAR_MAX, Math.round(confidence * 100f)));
    }

    private float progressToConfidence(int progress) {
        int clamped = Math.max(CONFIDENCE_SEEKBAR_MIN, Math.min(CONFIDENCE_SEEKBAR_MAX, progress));
        return clamped / 100f;
    }

    private void requestCameraPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build();
                imageAnalysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
                statusText.setText(detector == null ? getString(R.string.model_missing) : "相机已启动，正在识别...");
            } catch (Exception error) {
                statusText.setText("相机启动失败：" + error.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyzeFrame(@NonNull ImageProxy imageProxy) {
        if (detector == null || !isProcessing.compareAndSet(false, true)) {
            imageProxy.close();
            return;
        }

        try {
            Bitmap bitmap = ImageUtils.imageProxyToBitmap(imageProxy);
            int overlayWidth = Math.max(1, overlayView.getWidth());
            int overlayHeight = Math.max(1, overlayView.getHeight());
            long start = SystemClock.elapsedRealtime();
            List<Detection> detections = detector.detect(bitmap, overlayWidth, overlayHeight);
            lastInferenceTimeMs = SystemClock.elapsedRealtime() - start;
            bitmap.recycle();

            runOnUiThread(() -> {
                overlayView.setDetections(detections);
                String debugInfo = detector == null ? "" : detector.getLastDebugInfo();
                statusText.setText(
                        String.format(Locale.CHINA, "检测到 %d 个目标 | 推理 %d ms\n%s", detections.size(), lastInferenceTimeMs,
                                debugInfo));
            });
        } catch (Exception error) {
            runOnUiThread(() -> {
                overlayView.setDetections(Collections.emptyList());
                statusText.setText("推理失败：" + error.getMessage());
            });
        } finally {
            isProcessing.set(false);
            imageProxy.close();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (detector != null) {
            detector.close();
        }
    }
}
