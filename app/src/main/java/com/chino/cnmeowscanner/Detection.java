package com.chino.cnmeowscanner;

import android.graphics.RectF;

public class Detection {
    private final RectF box;
    private final String label;
    private final float confidence;
    private final int classIndex;

    public Detection(RectF box, String label, float confidence, int classIndex) {
        this.box = box;
        this.label = label;
        this.confidence = confidence;
        this.classIndex = classIndex;
    }

    public RectF getBox() {
        return box;
    }

    public String getLabel() {
        return label;
    }

    public float getConfidence() {
        return confidence;
    }

    public int getClassIndex() {
        return classIndex;
    }
}
