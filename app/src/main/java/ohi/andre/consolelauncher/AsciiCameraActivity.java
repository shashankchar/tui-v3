package ohi.andre.consolelauncher;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ohi.andre.consolelauncher.cameraascii.AsciiProcessor;
import ohi.andre.consolelauncher.cameraascii.AsciiSettings;
import ohi.andre.consolelauncher.cameraascii.CameraAnalyzer;

public class AsciiCameraActivity extends AppCompatActivity {

    private static final Integer[] RESOLUTION_OPTIONS = new Integer[]{40, 60, 80};
    private static final Integer[] BRIGHTNESS_OPTIONS = new Integer[]{-2, -1, 0, 1, 2};
    private static final Integer[] FPS_OPTIONS = new Integer[]{8, 10, 15};
    private static final Float[] ZOOM_OPTIONS = new Float[]{1.0f, 1.5f, 2.0f};
    private static final Float[] PREVIEW_SCALE_OPTIONS = new Float[]{1.0f, 1.25f, 1.5f, 2.0f};

    private PreviewView previewView;
    private View previewContainer;
    private TextView asciiOutputView;
    private TextView statusView;
    private View colorPreviewView;
    private TextView redLabel;
    private TextView greenLabel;
    private TextView blueLabel;
    private Spinner modeSpinner;
    private Spinner resolutionSpinner;
    private Spinner brightnessSpinner;
    private Spinner contrastSpinner;
    private Spinner lensSpinner;
    private Spinner zoomSpinner;
    private Spinner fpsSpinner;
    private Spinner qualitySpinner;
    private Spinner previewScaleSpinner;
    private SeekBar redSeek;
    private SeekBar greenSeek;
    private SeekBar blueSeek;
    private SwitchCompat invertSwitch;

    private ProcessCameraProvider cameraProvider;
    private ExecutorService analyzerExecutor;
    private CameraAnalyzer cameraAnalyzer;
    private Camera camera;
    private final AsciiSettings settings = new AsciiSettings();
    private boolean controlsReady;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    Toast.makeText(this, R.string.ascii_camera_permission_denied, Toast.LENGTH_SHORT).show();
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ascii_camera);

        bindViews();
        analyzerExecutor = Executors.newSingleThreadExecutor();
        cameraAnalyzer = new CameraAnalyzer(new AsciiProcessor(), asciiFrame ->
                runOnUiThread(() -> {
                    asciiOutputView.setText(asciiFrame);
                    statusView.setText(R.string.ascii_camera_live);
                })
        );

        setupControls();
        applyColorPreview();
        pushAnalyzerSettings();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void bindViews() {
        previewView = findViewById(R.id.camera_preview);
        previewContainer = findViewById(R.id.ascii_preview_container);
        asciiOutputView = findViewById(R.id.ascii_output);
        statusView = findViewById(R.id.ascii_status);
        colorPreviewView = findViewById(R.id.color_preview);
        redLabel = findViewById(R.id.red_label);
        greenLabel = findViewById(R.id.green_label);
        blueLabel = findViewById(R.id.blue_label);
        modeSpinner = findViewById(R.id.mode_spinner);
        resolutionSpinner = findViewById(R.id.resolution_spinner);
        brightnessSpinner = findViewById(R.id.brightness_spinner);
        contrastSpinner = findViewById(R.id.contrast_spinner);
        lensSpinner = findViewById(R.id.lens_spinner);
        zoomSpinner = findViewById(R.id.zoom_spinner);
        fpsSpinner = findViewById(R.id.fps_spinner);
        qualitySpinner = findViewById(R.id.quality_spinner);
        previewScaleSpinner = findViewById(R.id.preview_scale_spinner);
        redSeek = findViewById(R.id.red_seek);
        greenSeek = findViewById(R.id.green_seek);
        blueSeek = findViewById(R.id.blue_seek);
        invertSwitch = findViewById(R.id.invert_switch);
    }

    private void setupControls() {
        settings.resolution = autoResolutionForScreen();
        int defaultResolutionIndex = resolutionIndexFor(settings.resolution);

        bindSpinner(modeSpinner, new String[]{"dense", "normal", "light"}, 0, position -> {
            settings.mode = AsciiSettings.Mode.values()[position];
            pushAnalyzerSettings();
        });
        bindSpinner(resolutionSpinner, new String[]{"40", "60", "80"}, defaultResolutionIndex, position -> {
            settings.resolution = RESOLUTION_OPTIONS[position];
            updateTextSize();
            pushAnalyzerSettings();
        });
        bindSpinner(brightnessSpinner, new String[]{"-2", "-1", "0", "+1", "+2"}, 2, position -> {
            settings.brightness = BRIGHTNESS_OPTIONS[position];
            pushAnalyzerSettings();
        });
        bindSpinner(contrastSpinner, new String[]{"low", "medium", "high"}, 1, position -> {
            settings.contrast = AsciiSettings.Contrast.values()[position];
            pushAnalyzerSettings();
        });
        bindSpinner(lensSpinner, new String[]{"back", "front"}, 0, position -> {
            AsciiSettings.Lens newLens = position == 0 ? AsciiSettings.Lens.BACK : AsciiSettings.Lens.FRONT;
            if (settings.lens != newLens) {
                settings.lens = newLens;
                pushAnalyzerSettings();
                rebindCamera();
            }
        });
        bindSpinner(zoomSpinner, new String[]{"1x", "1.5x", "2x"}, 0, position -> {
            settings.zoom = ZOOM_OPTIONS[position];
            applyZoom();
        });
        bindSpinner(fpsSpinner, new String[]{"8", "10", "15"}, 1, position -> {
            settings.fps = FPS_OPTIONS[position];
            pushAnalyzerSettings();
        });
        bindSpinner(qualitySpinner, new String[]{"performance", "balanced", "quality"}, 1, position -> {
            settings.quality = AsciiSettings.Quality.values()[position];
            pushAnalyzerSettings();
        });
        bindSpinner(previewScaleSpinner, new String[]{"1.0x", "1.25x", "1.5x", "2.0x"}, 0, position -> applyPreviewScale(PREVIEW_SCALE_OPTIONS[position]));

        bindColorSeek(redSeek, redLabel, "Red", 230);
        bindColorSeek(greenSeek, greenLabel, "Green", 230);
        bindColorSeek(blueSeek, blueLabel, "Blue", 230);
        invertSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!controlsReady) {
                return;
            }
            settings.invert = isChecked;
            pushAnalyzerSettings();
        });

        controlsReady = true;
        updateTextSize();
        previewContainer.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> updateTextSize());
        applyPreviewScale(PREVIEW_SCALE_OPTIONS[0]);
    }

    private void bindSpinner(Spinner spinner, String[] items, int selectedIndex, OnSelectionChanged callback) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selectedIndex, false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (controlsReady) {
                    callback.onSelected(position);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void bindColorSeek(SeekBar seekBar, TextView label, String name, int initialValue) {
        seekBar.setProgress(initialValue);
        label.setText(name + ": " + initialValue);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                label.setText(name + ": " + progress);
                applyColorPreview();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void applyColorPreview() {
        int color = Color.rgb(redSeek.getProgress(), greenSeek.getProgress(), blueSeek.getProgress());
        asciiOutputView.setTextColor(color);
        colorPreviewView.setBackgroundColor(color);
    }

    private void updateTextSize() {
        int width = previewContainer != null ? previewContainer.getWidth() - asciiOutputView.getPaddingLeft() - asciiOutputView.getPaddingRight() : 0;
        int height = previewContainer != null ? previewContainer.getHeight() - asciiOutputView.getPaddingTop() - asciiOutputView.getPaddingBottom() : 0;
        if (width <= 0 || height <= 0) {
            return;
        }

        float charWidthPx = width / (float) settings.resolution;
        float charHeightPx = height / (float) settings.resolution;
        float textSizePx = Math.min(charWidthPx * 1.62f, charHeightPx * 0.96f);
        asciiOutputView.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx);
        asciiOutputView.setLetterSpacing(0f);
        asciiOutputView.setLineSpacing(0f, 1f);
    }

    private void applyPreviewScale(float scale) {
        asciiOutputView.setScaleX(scale);
        asciiOutputView.setScaleY(scale);
    }

    private void pushAnalyzerSettings() {
        if (cameraAnalyzer != null) {
            cameraAnalyzer.updateSettings(settings.copy());
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases();
            } catch (Exception e) {
                Toast.makeText(this, R.string.ascii_camera_unavailable, Toast.LENGTH_SHORT).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void rebindCamera() {
        if (cameraProvider == null) {
            return;
        }
        try {
            bindCameraUseCases();
        } catch (Exception ignored) {
        }
    }

    private void bindCameraUseCases() {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build();
        imageAnalysis.setAnalyzer(analyzerExecutor, cameraAnalyzer);

        CameraSelector selector = new CameraSelector.Builder()
                .requireLensFacing(settings.lens == AsciiSettings.Lens.FRONT
                        ? CameraSelector.LENS_FACING_FRONT
                        : CameraSelector.LENS_FACING_BACK)
                .build();

        cameraProvider.unbindAll();
        camera = cameraProvider.bindToLifecycle(this, selector, preview, imageAnalysis);
        applyZoom();
        statusView.setText(R.string.ascii_camera_warming_up);
    }

    private void applyZoom() {
        if (camera != null) {
            camera.getCameraControl().setZoomRatio(settings.zoom);
        }
    }

    private int autoResolutionForScreen() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        if (screenWidth >= 1080) {
            return 80;
        } else if (screenWidth >= 720) {
            return 60;
        }
        return 40;
    }

    private int resolutionIndexFor(int resolution) {
        for (int index = 0; index < RESOLUTION_OPTIONS.length; index++) {
            if (RESOLUTION_OPTIONS[index] == resolution) {
                return index;
            }
        }
        return 1;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        if (cameraAnalyzer != null) {
            cameraAnalyzer.shutdown();
        }
        if (analyzerExecutor != null) {
            analyzerExecutor.shutdownNow();
        }
    }

    @Override
    public void onBackPressed() {
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        super.onBackPressed();
    }

    private interface OnSelectionChanged {
        void onSelected(int position);
    }
}
