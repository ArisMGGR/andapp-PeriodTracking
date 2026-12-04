package com.arismggr.periodtracking.data;

public enum TagKind {
    SYMPTOM,
    MOOD;

    public static final String[] BUILT_IN_SYMPTOMS = {
            "cramps", "headache", "bloating", "acne", "tenderBreasts", "backPain", "fatigue", "nausea",
    };

    public static final String[] BUILT_IN_MOODS = {"happy", "calm", "sad", "irritable", "anxious", "energetic"};

    public String[] builtIn() {
        return this == SYMPTOM ? BUILT_IN_SYMPTOMS : BUILT_IN_MOODS;
    }
}
