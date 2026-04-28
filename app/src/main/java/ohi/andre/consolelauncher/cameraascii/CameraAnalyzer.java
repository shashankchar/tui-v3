package ohi.andre.consolelauncher.cameraascii;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;

public class CameraAnalyzer implements ImageAnalysis.Analyzer {

    public interface Listener {
        void onAsciiFrame(String asciiFrame);
    }

    private final AsciiProcessor processor;
    private final Listener listener;
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private final AtomicReference<AsciiSettings> settings = new AtomicReference<>(new AsciiSettings());

    private volatile long lastProcessedAt;
    private volatile long frameIntervalMs = 100L;
    private volatile boolean stopped;

    public CameraAnalyzer(AsciiProcessor processor, Listener listener) {
        this.processor = processor;
        this.listener = listener;
    }

    @Override
    public void analyze(@NonNull ImageProxy image) {
        if (stopped) {
            image.close();
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastProcessedAt < frameIntervalMs || !busy.compareAndSet(false, true)) {
            image.close();
            return;
        }

        try {
            AsciiSettings currentSettings = settings.get();
            String ascii = processor.process(image, currentSettings, image.getImageInfo().getRotationDegrees());
            lastProcessedAt = now;
            listener.onAsciiFrame(ascii);
        } catch (Throwable ignored) {
        } finally {
            busy.set(false);
            image.close();
        }
    }

    public void shutdown() {
        stopped = true;
    }

    public void updateSettings(AsciiSettings updatedSettings) {
        settings.set(updatedSettings.copy());
        frameIntervalMs = Math.max(40L, 1000L / Math.max(1, updatedSettings.fps));
    }
}
