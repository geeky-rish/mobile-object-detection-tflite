package com.example.object_detection;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.util.Log;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

public class Classifier {

    private static final String TAG = "Classifier";
    private static final String MODEL_FILE = "model.tflite";
    private static final String LABELS_FILE = "labels.txt";

    private static final int INPUT_SIZE = 224;
    private static final int NUM_CLASSES = 1001;
    private static final float IMAGE_MEAN = 128.0f;
    private static final float IMAGE_STD = 128.0f;

    private Interpreter interpreter;
    private List<String> labels;
    private ByteBuffer inputBuffer;

    public Classifier(Context context) throws IOException {
        Log.d(TAG, "Loading model from assets: " + MODEL_FILE);
        MappedByteBuffer modelBuffer = loadModelFile(context);
        interpreter = new Interpreter(modelBuffer);
        Log.d(TAG, "Interpreter created successfully");

        // Pre-allocate the input ByteBuffer: 1 * 224 * 224 * 3 * 4 bytes (float32)
        inputBuffer = ByteBuffer.allocateDirect(1 * INPUT_SIZE * INPUT_SIZE * 3 * 4);
        inputBuffer.order(ByteOrder.nativeOrder());

        labels = loadLabels(context);
        Log.d(TAG, "Loaded " + labels.size() + " labels");
    }

    private MappedByteBuffer loadModelFile(Context context) throws IOException {
        AssetFileDescriptor fileDescriptor =
                context.getAssets().openFd(MODEL_FILE);

        FileInputStream inputStream =
                new FileInputStream(fileDescriptor.getFileDescriptor());

        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();

        return fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                startOffset,
                declaredLength
        );
    }

    private List<String> loadLabels(Context context) {
        List<String> labelList = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open(LABELS_FILE)))) {
            String line;
            while ((line = reader.readLine()) != null) {
                labelList.add(line.trim());
            }
        } catch (IOException e) {
            Log.w(TAG, "Could not load labels file: " + e.getMessage());
        }
        return labelList;
    }

    /**
     * Classify a Bitmap image captured from the camera.
     * Resizes to 224x224, normalizes pixel values to [-1, 1], runs inference.
     *
     * @return human-readable result string with top-3 predictions
     */
    public String classifyImage(Bitmap bitmap) {
        // Resize the bitmap to 224x224
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);

        // Fill the input ByteBuffer with normalized pixel values
        inputBuffer.rewind();
        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);

        for (int pixel : pixels) {
            // Extract RGB and normalize to [-1, 1]
            inputBuffer.putFloat((((pixel >> 16) & 0xFF) - IMAGE_MEAN) / IMAGE_STD);
            inputBuffer.putFloat((((pixel >> 8) & 0xFF) - IMAGE_MEAN) / IMAGE_STD);
            inputBuffer.putFloat(((pixel & 0xFF) - IMAGE_MEAN) / IMAGE_STD);
        }

        // Run inference
        float[][] output = new float[1][NUM_CLASSES];
        interpreter.run(inputBuffer, output);

        // Get top-3 predictions
        return getTopPredictions(output, 3);
    }

    /**
     * Returns the top-N predictions as a formatted string.
     */
    private String getTopPredictions(float[][] output, int topN) {
        int[] topIndices = new int[topN];
        float[] topProbs = new float[topN];

        for (int i = 0; i < topN; i++) {
            topProbs[i] = -Float.MAX_VALUE;
        }

        for (int i = 0; i < output[0].length; i++) {
            for (int j = 0; j < topN; j++) {
                if (output[0][i] > topProbs[j]) {
                    // Shift everything down
                    for (int k = topN - 1; k > j; k--) {
                        topProbs[k] = topProbs[k - 1];
                        topIndices[k] = topIndices[k - 1];
                    }
                    topProbs[j] = output[0][i];
                    topIndices[j] = i;
                    break;
                }
            }
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < topN; i++) {
            String label;
            if (labels != null && topIndices[i] < labels.size()) {
                label = labels.get(topIndices[i]);
            } else {
                label = "Class " + topIndices[i];
            }
            float confidence = topProbs[i] * 100f;
            if (confidence < 0) confidence = 0;
            sb.append(String.format("%d. %s (%.1f%%)\n", i + 1, label, confidence));
        }
        return sb.toString().trim();
    }

    public boolean isModelLoaded() {
        return interpreter != null;
    }

    public void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
    }
}
