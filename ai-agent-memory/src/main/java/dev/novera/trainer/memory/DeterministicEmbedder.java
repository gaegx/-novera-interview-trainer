package dev.novera.trainer.memory;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hash embedder. Same idea as a LangChain FakeEmbeddings: deterministic, offline, no API key. */
public final class DeterministicEmbedder {
    public static final int DIMS = 32;
    private static final Pattern TOKEN = Pattern.compile("[a-z0-9]+");

    public float[] embed(String text) {
        float[] vector = new float[DIMS];
        if (text == null) {
            return vector;
        }
        Matcher matcher = TOKEN.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String token = stem(matcher.group());
            int hash = token.hashCode();
            int index = Math.floorMod(hash, DIMS);
            vector[index] += (hash & 1) == 0 ? 1f : -1f;
        }
        return normalize(vector);
    }

    public static double cosine(float[] left, float[] right) {
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < left.length; i++) {
            dot += left[i] * right[i];
            leftNorm += left[i] * left[i];
            rightNorm += right[i] * right[i];
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private static String stem(String token) {
        if (token.length() > 3 && token.endsWith("s")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }

    private static float[] normalize(float[] vector) {
        double norm = 0;
        for (float value : vector) {
            norm += value * value;
        }
        if (norm == 0) {
            return vector;
        }
        float scale = (float) (1.0 / Math.sqrt(norm));
        for (int i = 0; i < vector.length; i++) {
            vector[i] *= scale;
        }
        return vector;
    }
}
