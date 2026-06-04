package com.chino.cnmeowscanner;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.util.Log;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class YoloV8TfliteDetector implements AutoCloseable {
    private static final String TAG = "YoloV8Detector";
    public static final float DEFAULT_CONFIDENCE_THRESHOLD = 0.20f;
    private static final float IOU_THRESHOLD = 0.45f;
    private static final int MAX_DETECTIONS = 20;

    private final Interpreter interpreter;
    private final List<String> labels;
    private final int inputWidth;
    private final int inputHeight;
    private final int inputChannels;
    private final DataType inputType;
    private final Tensor.QuantizationParams inputQuantizationParams;
    private final int[] outputShape;
    private final DataType outputType;
    private volatile float confidenceThreshold = DEFAULT_CONFIDENCE_THRESHOLD;
    private String lastDebugInfo = "等待推理...";

    public YoloV8TfliteDetector(Context context, String modelAssetName, String labelsAssetName) throws IOException {
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(Math.max(2, Runtime.getRuntime().availableProcessors() / 2));
        this.interpreter = new Interpreter(loadModelFile(context, modelAssetName), options);
        this.labels = loadLabels(context, labelsAssetName);

        Tensor inputTensor = interpreter.getInputTensor(0);
        int[] inputShape = inputTensor.shape();
        this.inputType = inputTensor.dataType();
        this.inputQuantizationParams = inputTensor.quantizationParams();
        if (inputShape.length != 4) {
            throw new IllegalStateException("Unexpected input tensor shape: " + shapeToString(inputShape));
        }
        this.inputHeight = inputShape[1];
        this.inputWidth = inputShape[2];
        this.inputChannels = inputShape[3];

        Tensor outputTensor = interpreter.getOutputTensor(0);
        this.outputShape = outputTensor.shape();
        this.outputType = outputTensor.dataType();

        lastDebugInfo = "input=" + shapeToString(inputShape) + " " + inputType
                + ", output=" + shapeToString(outputShape) + " " + outputType
                + ", labels=" + labels.size();
        Log.i(TAG, "Model loaded. " + lastDebugInfo);
    }

    public List<Detection> detect(Bitmap cameraBitmap, int overlayWidth, int overlayHeight) {
        Bitmap modelBitmap = ImageUtils.letterbox(cameraBitmap, inputWidth, inputHeight);
        ByteBuffer inputBuffer = bitmapToInputBuffer(modelBitmap);
        if (modelBitmap != cameraBitmap) {
            modelBitmap.recycle();
        }

        Object output = createOutputBuffer();
        Map<Integer, Object> outputs = new HashMap<>();
        outputs.put(0, output);
        interpreter.runForMultipleInputsOutputs(new Object[] { inputBuffer }, outputs);

        return parseOutput(output, cameraBitmap.getWidth(), cameraBitmap.getHeight(), overlayWidth, overlayHeight);
    }

    public String getLastDebugInfo() {
        return lastDebugInfo;
    }

    public float getConfidenceThreshold() {
        return confidenceThreshold;
    }

    public void setConfidenceThreshold(float confidenceThreshold) {
        this.confidenceThreshold = clamp(confidenceThreshold, 0.01f, 0.95f);
    }

    private ByteBuffer bitmapToInputBuffer(Bitmap bitmap) {
        int bytesPerChannel = inputType == DataType.UINT8 || inputType == DataType.INT8 ? 1 : 4;
        ByteBuffer buffer = ByteBuffer.allocateDirect(inputWidth * inputHeight * inputChannels * bytesPerChannel);
        buffer.order(ByteOrder.nativeOrder());

        int[] pixels = new int[inputWidth * inputHeight];
        bitmap.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight);

        float inputScale = inputQuantizationParams.getScale();
        int inputZeroPoint = inputQuantizationParams.getZeroPoint();
        if (inputScale == 0f) {
            inputScale = 1f / 255f;
        }

        for (int pixel : pixels) {
            int r = (pixel >> 16) & 0xFF;
            int g = (pixel >> 8) & 0xFF;
            int b = pixel & 0xFF;
            if (inputType == DataType.FLOAT32) {
                buffer.putFloat(r / 255f);
                buffer.putFloat(g / 255f);
                buffer.putFloat(b / 255f);
            } else if (inputType == DataType.UINT8) {
                buffer.put((byte) quantizeUnsigned(r / 255f, inputScale, inputZeroPoint));
                buffer.put((byte) quantizeUnsigned(g / 255f, inputScale, inputZeroPoint));
                buffer.put((byte) quantizeUnsigned(b / 255f, inputScale, inputZeroPoint));
            } else if (inputType == DataType.INT8) {
                buffer.put((byte) quantizeSigned(r / 255f, inputScale, inputZeroPoint));
                buffer.put((byte) quantizeSigned(g / 255f, inputScale, inputZeroPoint));
                buffer.put((byte) quantizeSigned(b / 255f, inputScale, inputZeroPoint));
            } else {
                throw new IllegalStateException("Unsupported input type: " + inputType);
            }
        }
        buffer.rewind();
        return buffer;
    }

    private int quantizeUnsigned(float value, float scale, int zeroPoint) {
        return Math.max(0, Math.min(255, Math.round(value / scale) + zeroPoint));
    }

    private int quantizeSigned(float value, float scale, int zeroPoint) {
        return Math.max(-128, Math.min(127, Math.round(value / scale) + zeroPoint));
    }

    private Object createOutputBuffer() {
        if (outputShape.length != 3) {
            throw new IllegalStateException("Unexpected output tensor shape: " + shapeToString(outputShape));
        }
        int dim1 = outputShape[1];
        int dim2 = outputShape[2];
        if (outputType == DataType.FLOAT32) {
            return new float[1][dim1][dim2];
        }
        if (outputType == DataType.UINT8) {
            return new byte[1][dim1][dim2];
        }
        if (outputType == DataType.INT8) {
            return new byte[1][dim1][dim2];
        }
        throw new IllegalStateException("Unsupported output type: " + outputType);
    }

    private List<Detection> parseOutput(Object output, int imageWidth, int imageHeight, int overlayWidth,
            int overlayHeight) {
        float[][] values = outputToFloatMatrix(output);
        int rows = values.length;
        int cols = values[0].length;
        int candidateCount;
        boolean channelsFirst;

        if (rows <= labels.size() + 5 && cols > rows) {
            channelsFirst = true;
            candidateCount = cols;
        } else {
            channelsFirst = false;
            candidateCount = rows;
        }

        List<Detection> candidates = new ArrayList<>();
        float scale = Math.min(inputWidth / (float) imageWidth, inputHeight / (float) imageHeight);
        float padX = (inputWidth - imageWidth * scale) / 2f;
        float padY = (inputHeight - imageHeight * scale) / 2f;
        float overlayScaleX = overlayWidth / (float) imageWidth;
        float overlayScaleY = overlayHeight / (float) imageHeight;
        float maxScore = 0f;
        int maxClass = -1;
        int scorePassedCount = 0;
        int invalidBoxCount = 0;
        int normalizedBoxCount = 0;

        for (int i = 0; i < candidateCount; i++) {
            float cx = getValue(values, channelsFirst, i, 0);
            float cy = getValue(values, channelsFirst, i, 1);
            float w = getValue(values, channelsFirst, i, 2);
            float h = getValue(values, channelsFirst, i, 3);

            boolean normalizedBox = cx <= 2f && cy <= 2f && w <= 2f && h <= 2f;
            if (normalizedBox) {
                normalizedBoxCount++;
                cx *= inputWidth;
                w *= inputWidth;
                cy *= inputHeight;
                h *= inputHeight;
            }

            int classStart = 4;
            float objectness = 1f;
            if ((channelsFirst ? rows : cols) == labels.size() + 5) {
                objectness = getValue(values, channelsFirst, i, 4);
                classStart = 5;
            }

            int bestClass = -1;
            float bestScore = 0f;
            for (int classIndex = 0; classIndex < labels.size(); classIndex++) {
                float classScore = getValue(values, channelsFirst, i, classStart + classIndex) * objectness;
                if (classScore > bestScore) {
                    bestScore = classScore;
                    bestClass = classIndex;
                }
            }

            if (bestScore > maxScore) {
                maxScore = bestScore;
                maxClass = bestClass;
            }

            if (bestClass < 0 || bestScore < confidenceThreshold) {
                continue;
            }
            scorePassedCount++;

            float left = (cx - w / 2f - padX) / scale;
            float top = (cy - h / 2f - padY) / scale;
            float right = (cx + w / 2f - padX) / scale;
            float bottom = (cy + h / 2f - padY) / scale;

            left = clamp(left, 0f, imageWidth) * overlayScaleX;
            top = clamp(top, 0f, imageHeight) * overlayScaleY;
            right = clamp(right, 0f, imageWidth) * overlayScaleX;
            bottom = clamp(bottom, 0f, imageHeight) * overlayScaleY;

            if (right <= left || bottom <= top) {
                invalidBoxCount++;
                continue;
            }
            candidates.add(
                    new Detection(new RectF(left, top, right, bottom), labels.get(bestClass), bestScore, bestClass));
        }

        List<Detection> result = nms(candidates);
        String maxLabel = maxClass >= 0 && maxClass < labels.size() ? labels.get(maxClass) : "none";
        lastDebugInfo = String.format(Locale.CHINA,
                "conf=%.2f src=%dx%d input=%dx%d cand=%d pass=%d norm=%d invalid=%d preNms=%d det=%d max=%s %.3f type=%s/%s",
                confidenceThreshold,
                imageWidth,
                imageHeight,
                inputWidth,
                inputHeight,
                candidateCount,
                scorePassedCount,
                normalizedBoxCount,
                invalidBoxCount,
                candidates.size(),
                result.size(),
                maxLabel,
                maxScore,
                inputType,
                outputType);
        Log.d(TAG, lastDebugInfo);
        return result;
    }

    private float[][] outputToFloatMatrix(Object output) {
        int dim1 = outputShape[1];
        int dim2 = outputShape[2];
        float[][] values = new float[dim1][dim2];

        if (output instanceof float[][][]) {
            float[][][] typed = (float[][][]) output;
            for (int i = 0; i < dim1; i++) {
                System.arraycopy(typed[0][i], 0, values[i], 0, dim2);
            }
            return values;
        }

        byte[][][] typed = (byte[][][]) output;
        Tensor outputTensor = interpreter.getOutputTensor(0);
        float scale = outputTensor.quantizationParams().getScale();
        int zeroPoint = outputTensor.quantizationParams().getZeroPoint();
        if (scale == 0f) {
            scale = 1f;
        }
        for (int i = 0; i < dim1; i++) {
            for (int j = 0; j < dim2; j++) {
                int raw = outputType == DataType.UINT8 ? typed[0][i][j] & 0xFF : typed[0][i][j];
                values[i][j] = (raw - zeroPoint) * scale;
            }
        }
        return values;
    }

    private float getValue(float[][] values, boolean channelsFirst, int candidateIndex, int channelIndex) {
        if (channelsFirst) {
            if (channelIndex >= values.length) {
                return 0f;
            }
            return values[channelIndex][candidateIndex];
        }
        if (channelIndex >= values[candidateIndex].length) {
            return 0f;
        }
        return values[candidateIndex][channelIndex];
    }

    private List<Detection> nms(List<Detection> detections) {
        detections.sort(Comparator.comparing(Detection::getConfidence).reversed());
        List<Detection> selected = new ArrayList<>();
        boolean[] removed = new boolean[detections.size()];

        for (int i = 0; i < detections.size(); i++) {
            if (removed[i]) {
                continue;
            }
            Detection current = detections.get(i);
            selected.add(current);
            if (selected.size() >= MAX_DETECTIONS) {
                break;
            }
            for (int j = i + 1; j < detections.size(); j++) {
                if (!removed[j]
                        && current.getClassIndex() == detections.get(j).getClassIndex()
                        && iou(current.getBox(), detections.get(j).getBox()) > IOU_THRESHOLD) {
                    removed[j] = true;
                }
            }
        }
        return selected;
    }

    private float iou(RectF a, RectF b) {
        float left = Math.max(a.left, b.left);
        float top = Math.max(a.top, b.top);
        float right = Math.min(a.right, b.right);
        float bottom = Math.min(a.bottom, b.bottom);
        float intersection = Math.max(0f, right - left) * Math.max(0f, bottom - top);
        float union = a.width() * a.height() + b.width() * b.height() - intersection;
        return union <= 0f ? 0f : intersection / union;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String shapeToString(int[] shape) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < shape.length; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(shape[i]);
        }
        builder.append(']');
        return builder.toString();
    }

    private static MappedByteBuffer loadModelFile(Context context, String assetName) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(assetName);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    private static List<String> loadLabels(Context context, String assetName) throws IOException {
        List<String> result = new ArrayList<>();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open(assetName), StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        reader.close();
        return result;
    }

    @Override
    public void close() {
        interpreter.close();
    }
}
