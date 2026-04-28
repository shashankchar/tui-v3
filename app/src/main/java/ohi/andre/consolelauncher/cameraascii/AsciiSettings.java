package ohi.andre.consolelauncher.cameraascii;

public class AsciiSettings {

    public enum Mode {
        DENSE("@#S%?*+;:,."),
        NORMAL("#*+=-:."),
        LIGHT(" .:-");

        public final char[] chars;

        Mode(String chars) {
            this.chars = chars.toCharArray();
        }
    }

    public enum Contrast {
        LOW(0.85f),
        MEDIUM(1.0f),
        HIGH(1.2f);

        public final float factor;

        Contrast(float factor) {
            this.factor = factor;
        }
    }

    public enum Quality {
        PERFORMANCE(0),
        BALANCED(1),
        QUALITY(2);

        public final int sampleRadius;

        Quality(int sampleRadius) {
            this.sampleRadius = sampleRadius;
        }
    }

    public enum Lens {
        BACK,
        FRONT
    }

    public Mode mode = Mode.DENSE;
    public int resolution = 60;
    public int brightness = 0;
    public Contrast contrast = Contrast.MEDIUM;
    public boolean invert = false;
    public Lens lens = Lens.BACK;
    public float zoom = 1.0f;
    public int fps = 10;
    public Quality quality = Quality.BALANCED;

    public AsciiSettings copy() {
        AsciiSettings copy = new AsciiSettings();
        copy.mode = mode;
        copy.resolution = resolution;
        copy.brightness = brightness;
        copy.contrast = contrast;
        copy.invert = invert;
        copy.lens = lens;
        copy.zoom = zoom;
        copy.fps = fps;
        copy.quality = quality;
        return copy;
    }
}
