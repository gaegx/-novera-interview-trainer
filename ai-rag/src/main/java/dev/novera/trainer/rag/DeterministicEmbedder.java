package dev.novera.trainer.rag;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hash embedder used everywhere in this module so tests stay offline. LangChain calls this FakeEmbeddings. */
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
            int hash = matcher.group().hashCode();
            vector[Math.floorMod(hash, DIMS)] += (hash & 1) == 0 ? 1f : -1f;
        }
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

    public static double cosine(float[] left, float[] right) {
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < left.length; i++) {
            dot += left[i] * (double) right[i];
            leftNorm += left[i] * (double) left[i];
            rightNorm += right[i] * (double) right[i];
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }
}
