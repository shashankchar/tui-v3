package ohi.andre.consolelauncher.cameraascii;

import androidx.camera.core.ImageProxy;

import java.nio.ByteBuffer;

public class AsciiProcessor {
    private byte[] yBufferCache;
    private StringBuilder builder = new StringBuilder();

    public String process(ImageProxy image, AsciiSettings settings, int rotationDegrees) {
        ImageProxy.PlaneProxy[] planes = image.getPlanes();
        if (planes == null || planes.length == 0) {
            return "";
        }

        ByteBuffer yBuffer = planes[0].getBuffer();
        int remaining = yBuffer.remaining();
        if (yBufferCache == null || yBufferCache.length < remaining) {
            yBufferCache = new byte[remaining];
        }
        yBuffer.get(yBufferCache, 0, remaining);

        int width = image.getWidth();
        int height = image.getHeight();
        int rowStride = planes[0].getRowStride();
        int rotatedWidth = rotationDegrees == 90 || rotationDegrees == 270 ? height : width;
        int rotatedHeight = rotationDegrees == 90 || rotationDegrees == 270 ? width : height;
        int squareSize = Math.min(rotatedWidth, rotatedHeight);
        int left = (rotatedWidth - squareSize) / 2;
        int top = (rotatedHeight - squareSize) / 2;
        int targetSize = settings.resolution;
        int expectedLength = targetSize * (targetSize + 1);
        if (builder.capacity() < expectedLength) {
            builder = new StringBuilder(expectedLength);
        } else {
            builder.setLength(0);
        }

        for (int outY = 0; outY < targetSize; outY++) {
            int rotatedTop = top + (outY * squareSize / targetSize);
            int rotatedBottom = top + ((outY + 1) * squareSize / targetSize);
            for (int outX = 0; outX < targetSize; outX++) {
                int rotatedLeft = left + (outX * squareSize / targetSize);
                int rotatedRight = left + ((outX + 1) * squareSize / targetSize);
                int gray = sampleGray(
                        yBufferCache,
                        rowStride,
                        width,
                        height,
                        rotatedLeft,
                        rotatedTop,
                        rotatedRight,
                        rotatedBottom,
                        rotationDegrees,
                        settings.quality.sampleRadius
                );
                gray = adjustGray(gray, settings);
                int charIndex = gray * (settings.mode.chars.length - 1) / 255;
                builder.append(settings.mode.chars[charIndex]);
            }
            builder.append('\n');
        }

        return builder.toString();
    }

    private int sampleGray(byte[] data, int rowStride, int width, int height, int rotatedLeft, int rotatedTop, int rotatedRight, int rotatedBottom, int rotationDegrees, int sampleRadius) {
        int sum = 0;
        int count = 0;
        int xSteps = sampleRadius >= 2 ? 3 : (sampleRadius == 1 ? 2 : 1);
        int ySteps = xSteps;

        for (int stepY = 0; stepY < ySteps; stepY++) {
            int rotatedY = interpolate(rotatedTop, rotatedBottom, stepY, ySteps);
            for (int stepX = 0; stepX < xSteps; stepX++) {
                int rotatedX = interpolate(rotatedLeft, rotatedRight, stepX, xSteps);
                int sourceX;
                int sourceY;

                switch (rotationDegrees) {
                    case 90:
                        sourceX = rotatedY;
                        sourceY = height - 1 - rotatedX;
                        break;
                    case 180:
                        sourceX = width - 1 - rotatedX;
                        sourceY = height - 1 - rotatedY;
                        break;
                    case 270:
                        sourceX = width - 1 - rotatedY;
                        sourceY = rotatedX;
                        break;
                    case 0:
                    default:
                        sourceX = rotatedX;
                        sourceY = rotatedY;
                        break;
                }

                sourceX = clamp(sourceX, 0, width - 1);
                sourceY = clamp(sourceY, 0, height - 1);
                sum += data[(sourceY * rowStride) + sourceX] & 0xFF;
                count++;
            }
        }
        return count == 0 ? 0 : sum / count;
    }

    private int interpolate(int start, int end, int step, int totalSteps) {
        if (totalSteps <= 1 || end <= start) {
            return start;
        }
        int span = Math.max(1, end - start);
        return start + ((span - 1) * step / (totalSteps - 1));
    }

    private int adjustGray(int gray, AsciiSettings settings) {
        int adjusted = gray + (settings.brightness * 24);
        adjusted = (int) (((adjusted - 128) * settings.contrast.factor) + 128);
        adjusted = clamp(adjusted, 0, 255);
        if (settings.invert) {
            adjusted = 255 - adjusted;
        }
        return adjusted;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
