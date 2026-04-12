package com.example.fitnessaiapp;

import androidx.annotation.NonNull;

/**
 * Angle + pose feature rules. Priority: Bicep Curl → Squat → Push Up → Overhead Raise →
 * Jumping Jack → None. No ML; outputs are smoothed/locked in {@link CameraActivity}.
 */
public final class ExerciseLogicDetector {

    public static final String BICEP_CURL = "Bicep Curl";
    public static final String SQUAT = "Squat";
    public static final String PUSH_UP = "Push Up";
    public static final String OVERHEAD_RAISE = "Overhead Raise";
    public static final String JUMPING_JACK = "Jumping Jack";
    public static final String NONE = "None";

    /** Min horizontal ankle span (px) for jumping jack (legs apart). */
    private static final float JUMPING_JACK_ANKLE_DISTANCE_MIN_PX = 90f;

    private ExerciseLogicDetector() {}

    /**
     * Single-frame label before smoothing. Angles in degrees (0 = missing).
     * Image Y increases downward; arms up ⇒ {@code wristY < shoulderY}.
     * {@code ankleDistance}: horizontal |left ankle x − right ankle x|, or 0 if invalid.
     */
    @NonNull
    public static String detectExerciseRaw(
            float elbowAngle,
            float kneeAngle,
            float hipAngle,
            float leftWristY,
            float rightWristY,
            float shoulderY,
            float ankleDistance
    ) {
        if (elbowAngle > 0f && elbowAngle < 70f) {
            return BICEP_CURL;
        }
        if (kneeAngle > 0f && kneeAngle < 140f) {
            return SQUAT;
        }
        if (elbowAngle > 0f && hipAngle > 0f && elbowAngle < 80f && hipAngle > 150f) {
            return PUSH_UP;
        }
        
        boolean leftWristAbove = leftWristY > 0f && shoulderY > 0f && leftWristY < shoulderY;
        boolean rightWristAbove = rightWristY > 0f && shoulderY > 0f && rightWristY < shoulderY;
        
        if (leftWristAbove && rightWristAbove) {
            return OVERHEAD_RAISE;
        }
        
        if ((leftWristAbove || rightWristAbove)
                && ankleDistance > JUMPING_JACK_ANKLE_DISTANCE_MIN_PX) {
            return JUMPING_JACK;
        }
        
        
        return NONE;
    }

    public static class FormFeedback {
        public final int score;
        public final String message;

        public FormFeedback(int score, String message) {
            this.score = score;
            this.message = message;
        }
    }

    @NonNull
    public static FormFeedback evaluateForm(String exercise, float elbowAngle, float kneeAngle, float hipAngle) {
        if (exercise == null || NONE.equals(exercise)) {
            return new FormFeedback(0, "No exercise detected");
        }

        switch (exercise) {
            case BICEP_CURL:
                if (elbowAngle > 0f && elbowAngle < 40f) {
                    return new FormFeedback(100, "Good form");
                } else if (elbowAngle >= 40f) {
                    int score = Math.max(0, 100 - (int) (((elbowAngle - 40f) / 30f) * 40f));
                    return new FormFeedback(score, "Bend arm more");
                }
                break;
            case SQUAT:
                if (kneeAngle > 0f && kneeAngle < 90f) {
                    return new FormFeedback(100, "Good form");
                } else if (kneeAngle >= 90f) {
                    int score = Math.max(0, 100 - (int) (((kneeAngle - 90f) / 50f) * 40f));
                    return new FormFeedback(score, "Squat lower");
                }
                break;
            case PUSH_UP:
                if (hipAngle > 0f && hipAngle < 160f) {
                    return new FormFeedback(70, "Straighten back");
                } else if (elbowAngle > 60f) {
                    return new FormFeedback(85, "Lower more");
                } else {
                    return new FormFeedback(100, "Good form");
                }
            case OVERHEAD_RAISE:
            case JUMPING_JACK:
                return new FormFeedback(100, "Good form");
        }
        return new FormFeedback(0, "");
    }

    public static String evaluateInjuryRisk(float elbowAngle, float kneeAngle, float hipAngle) {
        int severeExtremes = 0;
        int moderateExtremes = 0;

        if (elbowAngle > 0f && elbowAngle < 20f) severeExtremes++;
        else if (elbowAngle > 0f && elbowAngle < 30f) moderateExtremes++;

        if (kneeAngle > 0f && kneeAngle < 45f) severeExtremes++;
        else if (kneeAngle > 0f && kneeAngle < 60f) moderateExtremes++;

        if (hipAngle > 0f && hipAngle < 50f) severeExtremes++;
        else if (hipAngle > 0f && hipAngle < 70f) moderateExtremes++;

        if (severeExtremes > 0) return "High Risk";
        if (moderateExtremes > 0) return "Medium Risk";
        return "Low Risk";
    }
}
