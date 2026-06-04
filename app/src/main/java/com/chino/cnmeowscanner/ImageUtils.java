package com.chino.cnmeowscanner;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.YuvImage;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageProxy;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public final class ImageUtils {
    private ImageUtils() {
    }

    public static Bitmap imageProxyToBitmap(@NonNull ImageProxy imageProxy) {
        if (imageProxy.getFormat() != ImageFormat.YUV_420_888) {
            throw new IllegalArgumentException("Only YUV_420_888 ImageProxy is supported.");
        }

        byte[] nv21 = yuv420888ToNv21(imageProxy);
        YuvImage yuvImage = new YuvImage(
                nv21,
                ImageFormat.NV21,
                imageProxy.getWidth(),
                imageProxy.getHeight(),
                null);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        yuvImage.compressToJpeg(new Rect(0, 0, imageProxy.getWidth(), imageProxy.getHeight()), 90, out);
        byte[] imageBytes = out.toByteArray();
        Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);

        int rotationDegrees = imageProxy.getImageInfo().getRotationDegrees();
        if (rotationDegrees == 0) {
            return bitmap;
        }
        Matrix matrix = new Matrix();
        matrix.postRotate(rotationDegrees);
        Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        if (rotated != bitmap) {
            bitmap.recycle();
        }
        return rotated;
    }

    private static byte[] yuv420888ToNv21(@NonNull ImageProxy imageProxy) {
        int width = imageProxy.getWidth();
        int height = imageProxy.getHeight();
        int ySize = width * height;
        int uvSize = width * height / 2;
        byte[] nv21 = new byte[ySize + uvSize];

        ImageProxy.PlaneProxy yPlane = imageProxy.getPlanes()[0];
        ImageProxy.PlaneProxy uPlane = imageProxy.getPlanes()[1];
        ImageProxy.PlaneProxy vPlane = imageProxy.getPlanes()[2];

        copyYPlane(yPlane.getBuffer(), nv21, width, height, yPlane.getRowStride());
        copyUvPlanes(
                uPlane.getBuffer(),
                vPlane.getBuffer(),
                nv21,
                width,
                height,
                uPlane.getRowStride(),
                uPlane.getPixelStride(),
                vPlane.getRowStride(),
                vPlane.getPixelStride());
        return nv21;
    }

    private static void copyYPlane(ByteBuffer yBuffer, byte[] output, int width, int height, int rowStride) {
        ByteBuffer buffer = yBuffer.duplicate();
        int outputOffset = 0;
        for (int row = 0; row < height; row++) {
            int inputOffset = row * rowStride;
            buffer.position(inputOffset);
            buffer.get(output, outputOffset, width);
            outputOffset += width;
        }
    }

    private static void copyUvPlanes(
            ByteBuffer uBuffer,
            ByteBuffer vBuffer,
            byte[] output,
            int width,
            int height,
            int uRowStride,
            int uPixelStride,
            int vRowStride,
            int vPixelStride) {
        ByteBuffer u = uBuffer.duplicate();
        ByteBuffer v = vBuffer.duplicate();
        int chromaHeight = height / 2;
        int chromaWidth = width / 2;
        int outputOffset = width * height;

        for (int row = 0; row < chromaHeight; row++) {
            for (int col = 0; col < chromaWidth; col++) {
                int uIndex = row * uRowStride + col * uPixelStride;
                int vIndex = row * vRowStride + col * vPixelStride;
                output[outputOffset++] = v.get(vIndex);
                output[outputOffset++] = u.get(uIndex);
            }
        }
    }

    public static Bitmap letterbox(Bitmap source, int targetWidth, int targetHeight) {
        Bitmap output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(output);
        canvas.drawColor(android.graphics.Color.rgb(114, 114, 114));

        float scale = Math.min(targetWidth / (float) source.getWidth(), targetHeight / (float) source.getHeight());
        int newWidth = Math.round(source.getWidth() * scale);
        int newHeight = Math.round(source.getHeight() * scale);
        Bitmap resized = Bitmap.createScaledBitmap(source, newWidth, newHeight, true);
        float dx = (targetWidth - newWidth) / 2f;
        float dy = (targetHeight - newHeight) / 2f;
        canvas.drawBitmap(resized, dx, dy, null);
        if (resized != source) {
            resized.recycle();
        }
        return output;
    }
}
