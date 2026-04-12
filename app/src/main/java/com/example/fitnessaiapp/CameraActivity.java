package com.example.fitnessaiapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.PoseLandmark;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CameraActivity extends AppCompatActivity {

    private DatabaseHelper databaseHelper;

    public static final String EXTRA_MODE = "extra_mode";
    public static final String MODE_POSTURE = "posture";
    public static final String MODE_EXERCISE = "exercise";
    public static final String MODE_REPS = "reps";
    public static final String MODE_ROUTINE = "routine";

    private java.util.ArrayList<String> routineList;
    private int currentRoutineIndex = 0;
    private String routineCurrentExercise;
    private int routineTargetReps;
    private int routineRepCount = 0;
    private boolean routineInTargetPose = false;
    private boolean routineResting = false;
    private TextView textRestTimer;
    private TextView textRoutineStatus;

    private static final int REQUEST_CAMERA_PERMISSION = 10;
    private static final long FEEDBACK_INTERVAL_MS = 1000L;
    /** Larger horizontal shoulder–hip offset reduces score (pixels, analysis frame). */
    private static final float SCORE_MISALIGNMENT_SCALE = 0.4f;
    /** Sum of (kneeY - hipY) for both legs; larger ≈ standing straighter. */
    private static final float SQUAT_LEG_SUM_DOWN = 140f;
    private static final float SQUAT_LEG_SUM_UP = 220f;

    private static final String TAG = "CameraActivity";

    /** After smoothed label is chosen, hold it to prevent flicker. */
    private static final long EXERCISE_LOCK_DURATION_MS = 1000L;

    private static final int EXERCISE_VOTE_WINDOW = 3;
    /** Minimum samples in the vote window before applying majority smoothing. */
    private static final int EXERCISE_VOTE_MIN = 2;

    private final ArrayDeque<String> exerciseVoteWindow = new ArrayDeque<>();

    /** Confirmed exercise name shown while locked (no "Exercise: " prefix). */
    @Nullable
    private String currentExercise;
    /** {@link SystemClock#elapsedRealtime()} value when the lock expires. */
    private long exerciseLockTime;
    private boolean isLocked;

    private PreviewView previewView;
    private PoseOverlayView poseOverlayView;
    private TextView feedbackText;
    private TextView mlExerciseText;
    private TextView formScoreText;
    private TextView qualityText;

    private ExecutorService cameraExecutor;
    private PoseDetector poseDetector;

    private String mode = MODE_POSTURE;
    private int repCount;
    private boolean squatDownPhase;

    private long lastPostureUiElapsedMs;
    private long lastExerciseUiElapsedMs;

    private float lastElbowAngle = -1f;
    private float lastKneeAngle = -1f;
    private float lastHipAngle = -1f;
    private int unstableCounter = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera);
        
        databaseHelper = new DatabaseHelper(this);

        previewView = findViewById(R.id.previewView);
        poseOverlayView = findViewById(R.id.poseOverlay);
        feedbackText = findViewById(R.id.textFeedback);
        mlExerciseText = findViewById(R.id.textMlExercise);
        formScoreText = findViewById(R.id.textFormScore);
        qualityText = findViewById(R.id.textQuality);
        textRestTimer = findViewById(R.id.textRestTimer);
        textRoutineStatus = findViewById(R.id.textRoutineStatus);

        String requested = getIntent().getStringExtra(EXTRA_MODE);
        if (MODE_ROUTINE.equals(requested)) {
            mode = MODE_ROUTINE;
            routineList = getIntent().getStringArrayListExtra("routine_list");
            if (routineList == null || routineList.isEmpty()) { finish(); return; }
            setupNextRoutineExercise();
            feedbackText.setVisibility(View.VISIBLE);
            feedbackText.setText("");
            mlExerciseText.setVisibility(View.GONE);
            formScoreText.setVisibility(View.VISIBLE);
            formScoreText.setText("Form Score: --");
            qualityText.setVisibility(View.VISIBLE);
            qualityText.setText("Stability: -- | Risk: --");
            textRoutineStatus.setVisibility(View.VISIBLE);
        } else if (MODE_EXERCISE.equals(requested)) {
            mode = MODE_EXERCISE;
            feedbackText.setVisibility(View.VISIBLE);
            feedbackText.setText("");
            mlExerciseText.setVisibility(View.VISIBLE);
            mlExerciseText.setText("Exercise: …");
            formScoreText.setVisibility(View.VISIBLE);
            formScoreText.setText("Form Score: --");
            qualityText.setVisibility(View.VISIBLE);
            qualityText.setText("Stability: -- | Risk: --");
        } else if (MODE_REPS.equals(requested)) {
            mode = MODE_REPS;
            repCount = 0;
            squatDownPhase = false;
            feedbackText.setText(R.string.reps_initial);
            formScoreText.setVisibility(View.GONE);
            qualityText.setVisibility(View.GONE);
        } else {
            mode = MODE_POSTURE;
            formScoreText.setVisibility(View.VISIBLE);
            qualityText.setVisibility(View.VISIBLE);
            formScoreText.setText(R.string.form_score_waiting);
            qualityText.setText(R.string.quality_waiting);
            feedbackText.setText(R.string.pose_feedback);
        }

        cameraExecutor = Executors.newSingleThreadExecutor();

        PoseDetectorOptions options =
                new PoseDetectorOptions.Builder()
                        .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                        .build();

        poseDetector = PoseDetection.getClient(options);

        if (allPermissionsGranted()) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION
            );
        }
    }

    private boolean allPermissionsGranted() {
        return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCameraUseCases(@NonNull ProcessCameraProvider cameraProvider) {
        CameraSelector cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;

        Preview preview = new Preview.Builder()
                .build();

        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ImageAnalysis imageAnalysis =
                new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(480, 640))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

        imageAnalysis.setAnalyzer(cameraExecutor, this::analyzeImage);

        cameraProvider.unbindAll();
        cameraProvider.bindToLifecycle(
                (LifecycleOwner) this,
                cameraSelector,
                preview,
                imageAnalysis
        );
    }

    private void analyzeImage(@NonNull ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }

        InputImage image =
                InputImage.fromMediaImage(
                        imageProxy.getImage(),
                        imageProxy.getImageInfo().getRotationDegrees()
                );

        poseDetector.process(image)
                .addOnSuccessListener(pose -> {
                    List<PoseLandmark> landmarks = pose.getAllPoseLandmarks();
                    runOnUiThread(() -> {
                        poseOverlayView.setLandmarks(landmarks);
                        switch (mode) {
                            case MODE_ROUTINE:
                                updateRoutineFeedback(pose);
                                break;
                            case MODE_EXERCISE:
                                updateExerciseFeedback(pose);
                                break;
                            case MODE_REPS:
                                updateRepsFeedback(pose);
                                break;
                            case MODE_POSTURE:
                            default:
                                updatePostureFeedback(pose);
                                break;
                        }
                    });
                })
                .addOnFailureListener(Throwable::printStackTrace)
                .addOnCompleteListener(task -> imageProxy.close());
    }

    private boolean shouldRefreshFeedback(long lastUpdateElapsedMs) {
        long now = SystemClock.elapsedRealtime();
        if (lastUpdateElapsedMs != 0L && now - lastUpdateElapsedMs < FEEDBACK_INTERVAL_MS) {
            return false;
        }
        return true;
    }

    private void updatePostureFeedback(Pose pose) {
        if (!shouldRefreshFeedback(lastPostureUiElapsedMs)) {
            return;
        }
        lastPostureUiElapsedMs = SystemClock.elapsedRealtime();

        int score = computePostureScore(pose);
        if (score < 0) {
            formScoreText.setText(R.string.form_score_waiting);
            qualityText.setText(R.string.quality_waiting);
            feedbackText.setText(R.string.pose_feedback);
            return;
        }

        formScoreText.setText(getString(R.string.form_score_line, score));
        qualityText.setText(getString(R.string.quality_line, qualityLabelForScore(score)));

        if (score > 80) {
            feedbackText.setText(R.string.feedback_good_posture);
        } else {
            feedbackText.setText(R.string.feedback_stand_straight);
        }
    }

    /**
     * @return 0–100 from alignment, or -1 if shoulders/hips are missing.
     */
    private static int computePostureScore(Pose pose) {
        PoseLandmark leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER);
        PoseLandmark leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP);
        PoseLandmark rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER);
        PoseLandmark rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP);

        float sum = 0f;
        int count = 0;
        if (leftShoulder != null && leftHip != null) {
            sum += Math.abs(leftShoulder.getPosition().x - leftHip.getPosition().x);
            count++;
        }
        if (rightShoulder != null && rightHip != null) {
            sum += Math.abs(rightShoulder.getPosition().x - rightHip.getPosition().x);
            count++;
        }
        if (count == 0) {
            return -1;
        }
        float avgDiff = sum / count;
        float raw = 100f - SCORE_MISALIGNMENT_SCALE * avgDiff;
        return Math.max(0, Math.min(100, Math.round(raw)));
    }

    @NonNull
    private String qualityLabelForScore(int score) {
        if (score > 80) {
            return getString(R.string.quality_good);
        }
        if (score > 60) {
            return getString(R.string.quality_average);
        }
        return getString(R.string.quality_poor);
    }

    private void updateExerciseFeedback(Pose pose) {
        if (!shouldRefreshFeedback(lastExerciseUiElapsedMs)) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        lastExerciseUiElapsedMs = now;

        syncExerciseLockExpiry();

        float[] leftAnglesDeg = extractLeftJointAnglesDegrees(pose);
        float[] rightAnglesDeg = extractRightJointAnglesDegrees(pose);
        
        float leftElbowAngle = leftAnglesDeg[0];
        float rightElbowAngle = rightAnglesDeg[0];
        float elbowAngle = minValidAngle(leftElbowAngle, rightElbowAngle);
        
        float leftKneeAngle = leftAnglesDeg[1];
        float rightKneeAngle = rightAnglesDeg[1];
        float kneeAngle = minValidAngle(leftKneeAngle, rightKneeAngle);
        
        float leftHipAngle = leftAnglesDeg[2];
        float rightHipAngle = rightAnglesDeg[2];
        float hipAngle = minValidAngle(leftHipAngle, rightHipAngle);

        float deltaElbow = (lastElbowAngle > 0 && elbowAngle > 0) ? Math.abs(elbowAngle - lastElbowAngle) : 0;
        float deltaKnee = (lastKneeAngle > 0 && kneeAngle > 0) ? Math.abs(kneeAngle - lastKneeAngle) : 0;
        float deltaHip = (lastHipAngle > 0 && hipAngle > 0) ? Math.abs(hipAngle - lastHipAngle) : 0;

        lastElbowAngle = elbowAngle;
        lastKneeAngle = kneeAngle;
        lastHipAngle = hipAngle;

        boolean isJittery = deltaElbow > 20f || deltaKnee > 20f || deltaHip > 20f;
        if (isJittery) {
            unstableCounter = 3;
        } else if (unstableCounter > 0) {
            unstableCounter--;
        }

        String stability = unstableCounter > 0 ? "Unstable" : "Stable";
        String risk = ExerciseLogicDetector.evaluateInjuryRisk(elbowAngle, kneeAngle, hipAngle);

        if (qualityText != null) {
            qualityText.setText(String.format(Locale.US, "Stability: %s | Risk: %s", stability, risk));
        }

        if (isLocked && currentExercise != null) {
            refreshExerciseLabelUi();
            ExerciseLogicDetector.FormFeedback fb = ExerciseLogicDetector.evaluateForm(
                    currentExercise, elbowAngle, kneeAngle, hipAngle);
            if (formScoreText != null) formScoreText.setText("Form Score: " + fb.score);
            if (feedbackText != null) feedbackText.setText(fb.message);
            return;
        } else if (isLocked) {
            refreshExerciseLabelUi();
            return;
        }

        float shoulderY = averageShoulderY(pose);
        float leftWristY = getWristY(pose, PoseLandmark.LEFT_WRIST);
        float rightWristY = getWristY(pose, PoseLandmark.RIGHT_WRIST);
        float ankleDistance = horizontalAnkleDistance(pose);

        String raw =
                ExerciseLogicDetector.detectExerciseRaw(
                        elbowAngle,
                        kneeAngle,
                        hipAngle,
                        leftWristY,
                        rightWristY,
                        shoulderY,
                        ankleDistance
                );
                
        Log.d(TAG, String.format(Locale.US,
                "Debug: leftElbow=%.1f rightElbow=%.1f | leftKnee=%.1f rightKnee=%.1f | " +
                "finalElbow=%.1f finalKnee=%.1f finalHip=%.1f detected=%s",
                leftElbowAngle, rightElbowAngle, leftKneeAngle, rightKneeAngle,
                elbowAngle, kneeAngle, hipAngle, raw));

        exerciseVoteWindow.addLast(raw);
        while (exerciseVoteWindow.size() > EXERCISE_VOTE_WINDOW) {
            exerciseVoteWindow.removeFirst();
        }

        String smoothed = majorityVoteLabel();
        if (smoothed == null) {
            refreshExerciseLabelUi();
            if (formScoreText != null) formScoreText.setText("Form Score: --");
            if (feedbackText != null) feedbackText.setText("");
            return;
        }

        Log.d(
                TAG,
                String.format(
                        Locale.US,
                        "exercise: elbow=%.1f knee=%.1f hip=%.1f ankleDistance=%.1f detected=%s",
                        elbowAngle,
                        kneeAngle,
                        hipAngle,
                        ankleDistance,
                        smoothed
                )
        );

        if (ExerciseLogicDetector.NONE.equals(smoothed)) {
            if (mlExerciseText != null) {
                mlExerciseText.setText("No exercise detected");
            }
            if (formScoreText != null) formScoreText.setText("Form Score: --");
            if (feedbackText != null) feedbackText.setText("");
            return;
        }

        currentExercise = smoothed;
        isLocked = true;
        exerciseLockTime = now + EXERCISE_LOCK_DURATION_MS;
        exerciseVoteWindow.clear();
        if (mlExerciseText != null) {
            mlExerciseText.setText("Exercise: " + currentExercise);
        }

        ExerciseLogicDetector.FormFeedback fb = ExerciseLogicDetector.evaluateForm(
                currentExercise, elbowAngle, kneeAngle, hipAngle);
        if (formScoreText != null) formScoreText.setText("Form Score: " + fb.score);
        if (feedbackText != null) feedbackText.setText(fb.message);
    }

    /**
     * Majority over the last {@link #EXERCISE_VOTE_WINDOW} logic outputs; ties broken by the
     * most recent matching label. Returns null until {@link #EXERCISE_VOTE_MIN} samples exist.
     */
    @Nullable
    private String majorityVoteLabel() {
        if (exerciseVoteWindow.size() < EXERCISE_VOTE_MIN) {
            return null;
        }
        Map<String, Integer> counts = new HashMap<>();
        for (String s : exerciseVoteWindow) {
            counts.merge(s, 1, Integer::sum);
        }
        int max = 0;
        for (int c : counts.values()) {
            max = Math.max(max, c);
        }
        String[] order = exerciseVoteWindow.toArray(new String[0]);
        for (int i = order.length - 1; i >= 0; i--) {
            if (counts.get(order[i]) == max) {
                return order[i];
            }
        }
        return ExerciseLogicDetector.NONE;
    }

    private void resetExerciseLockState() {
        currentExercise = null;
        exerciseLockTime = 0L;
        isLocked = false;
    }

    /** Clears lock when {@link #exerciseLockTime} has passed. */
    private void syncExerciseLockExpiry() {
        if (isLocked && SystemClock.elapsedRealtime() >= exerciseLockTime) {
            isLocked = false;
            currentExercise = null;
        }
    }

    private void refreshExerciseLabelUi() {
        if (mlExerciseText == null) {
            return;
        }
        if (isLocked && currentExercise != null) {
            mlExerciseText.setText("Exercise: " + currentExercise);
        } else {
            mlExerciseText.setText("Exercise: …");
        }
    }

    /** Horizontal distance between ankles (px), or 0 if either landmark missing. */
    private static float horizontalAnkleDistance(@NonNull Pose pose) {
        PoseLandmark left = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE);
        PoseLandmark right = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE);
        if (left == null || right == null) {
            return 0f;
        }
        return Math.abs(right.getPosition().x - left.getPosition().x);
    }

    private static float averageShoulderY(@NonNull Pose pose) {
        PoseLandmark ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER);
        PoseLandmark rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER);
        if (ls != null && rs != null) {
            return (ls.getPosition().y + rs.getPosition().y) * 0.5f;
        }
        if (ls != null) {
            return ls.getPosition().y;
        }
        if (rs != null) {
            return rs.getPosition().y;
        }
        return -1f;
    }

    private static float getWristY(@NonNull Pose pose, int landmarkType) {
        PoseLandmark w = pose.getPoseLandmark(landmarkType);
        return w != null ? w.getPosition().y : -1f;
    }

    private static float minValidAngle(float a, float b) {
        if (a > 0f && b > 0f) return Math.min(a, b);
        if (a > 0f) return a;
        if (b > 0f) return b;
        return 0f;
    }

    /**
     * Angle at point (bx, by) between the segments to (ax, ay) and (cx, cy), in degrees (0–180).
     */
    private static float angleDegrees(
            float ax,
            float ay,
            float bx,
            float by,
            float cx,
            float cy
    ) {
        float v1x = ax - bx;
        float v1y = ay - by;
        float v2x = cx - bx;
        float v2y = cy - by;
        double len1 = Math.hypot(v1x, v1y);
        double len2 = Math.hypot(v2x, v2y);
        if (len1 < 1e-3 || len2 < 1e-3) {
            return 0f;
        }
        double cos = (v1x * v2x + v1y * v2y) / (len1 * len2);
        cos = Math.max(-1d, Math.min(1d, cos));
        return (float) Math.toDegrees(Math.acos(cos));
    }

    /**
     * Left-side joint angles (degrees): elbow, knee, hip; 0 if landmarks missing.
     */
    @NonNull
    private static float[] extractLeftJointAnglesDegrees(@NonNull Pose pose) {
        PoseLandmark leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER);
        PoseLandmark leftElbow = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW);
        PoseLandmark leftWrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST);
        PoseLandmark leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP);
        PoseLandmark leftKnee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE);
        PoseLandmark leftAnkle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE);

        float elbow;
        if (leftShoulder != null && leftElbow != null && leftWrist != null) {
            elbow =
                    angleDegrees(
                            leftShoulder.getPosition().x,
                            leftShoulder.getPosition().y,
                            leftElbow.getPosition().x,
                            leftElbow.getPosition().y,
                            leftWrist.getPosition().x,
                            leftWrist.getPosition().y
                    );
        } else {
            elbow = 0f;
        }

        float knee;
        if (leftHip != null && leftKnee != null && leftAnkle != null) {
            knee =
                    angleDegrees(
                            leftHip.getPosition().x,
                            leftHip.getPosition().y,
                            leftKnee.getPosition().x,
                            leftKnee.getPosition().y,
                            leftAnkle.getPosition().x,
                            leftAnkle.getPosition().y
                    );
        } else {
            knee = 0f;
        }

        float hip;
        if (leftShoulder != null && leftHip != null && leftKnee != null) {
            hip =
                    angleDegrees(
                            leftShoulder.getPosition().x,
                            leftShoulder.getPosition().y,
                            leftHip.getPosition().x,
                            leftHip.getPosition().y,
                            leftKnee.getPosition().x,
                            leftKnee.getPosition().y
                    );
        } else {
            hip = 0f;
        }

        return new float[] {elbow, knee, hip};
    }

    @NonNull
    private static float[] extractRightJointAnglesDegrees(@NonNull Pose pose) {
        PoseLandmark rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER);
        PoseLandmark rightElbow = pose.getPoseLandmark(PoseLandmark.RIGHT_ELBOW);
        PoseLandmark rightWrist = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST);
        PoseLandmark rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP);
        PoseLandmark rightKnee = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE);
        PoseLandmark rightAnkle = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE);

        float elbow;
        if (rightShoulder != null && rightElbow != null && rightWrist != null) {
            elbow =
                    angleDegrees(
                            rightShoulder.getPosition().x,
                            rightShoulder.getPosition().y,
                            rightElbow.getPosition().x,
                            rightElbow.getPosition().y,
                            rightWrist.getPosition().x,
                            rightWrist.getPosition().y
                    );
        } else {
            elbow = 0f;
        }

        float knee;
        if (rightHip != null && rightKnee != null && rightAnkle != null) {
            knee =
                    angleDegrees(
                            rightHip.getPosition().x,
                            rightHip.getPosition().y,
                            rightKnee.getPosition().x,
                            rightKnee.getPosition().y,
                            rightAnkle.getPosition().x,
                            rightAnkle.getPosition().y
                    );
        } else {
            knee = 0f;
        }

        float hip;
        if (rightShoulder != null && rightHip != null && rightKnee != null) {
            hip =
                    angleDegrees(
                            rightShoulder.getPosition().x,
                            rightShoulder.getPosition().y,
                            rightHip.getPosition().x,
                            rightHip.getPosition().y,
                            rightKnee.getPosition().x,
                            rightKnee.getPosition().y
                    );
        } else {
            hip = 0f;
        }

        return new float[] {elbow, knee, hip};
    }

    private static float legExtensionSum(
            PoseLandmark leftHip,
            PoseLandmark rightHip,
            PoseLandmark leftKnee,
            PoseLandmark rightKnee
    ) {
        float left = leftKnee.getPosition().y - leftHip.getPosition().y;
        float right = rightKnee.getPosition().y - rightHip.getPosition().y;
        return left + right;
    }

    private void updateRepsFeedback(Pose pose) {
        PoseLandmark leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP);
        PoseLandmark rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP);
        PoseLandmark leftKnee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE);
        PoseLandmark rightKnee = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE);

        if (leftHip == null || rightHip == null || leftKnee == null || rightKnee == null) {
            feedbackText.setText(getString(R.string.reps_need_pose, repCount));
            return;
        }

        float legSum = legExtensionSum(leftHip, rightHip, leftKnee, rightKnee);

        if (!squatDownPhase && legSum < SQUAT_LEG_SUM_DOWN) {
            squatDownPhase = true;
        } else if (squatDownPhase && legSum > SQUAT_LEG_SUM_UP) {
            squatDownPhase = false;
            repCount++;
        }

        feedbackText.setText(getString(R.string.reps_count, repCount));
    }

    private void setupNextRoutineExercise() {
        if (currentRoutineIndex >= routineList.size()) {
            textRoutineStatus.setText("Routine Completed! Great job!");
            textRoutineStatus.setTextColor(android.graphics.Color.YELLOW);
            feedbackText.setText("");
            formScoreText.setVisibility(View.GONE);
            qualityText.setVisibility(View.GONE);
            mode = MODE_POSTURE;
            return;
        }
        String[] parts = routineList.get(currentRoutineIndex).split(":");
        routineCurrentExercise = parts[0];
        routineTargetReps = Integer.parseInt(parts[1]);
        routineRepCount = 0;
        routineInTargetPose = false;
        routineResting = false;
        updateRoutineUi();
    }

    private void updateRoutineUi() {
        if (textRoutineStatus != null) {
            textRoutineStatus.setText(String.format(Locale.getDefault(),
                    "[%d/%d] %s: %d / %d Reps",
                    currentRoutineIndex + 1, routineList.size(),
                    routineCurrentExercise, routineRepCount, routineTargetReps));
        }
    }

    private void updateRoutineFeedback(Pose pose) {
        if (routineResting || currentRoutineIndex >= routineList.size()) return;

        float[] leftAnglesDeg = extractLeftJointAnglesDegrees(pose);
        float[] rightAnglesDeg = extractRightJointAnglesDegrees(pose);
        float elbowAngle = minValidAngle(leftAnglesDeg[0], rightAnglesDeg[0]);
        float kneeAngle = minValidAngle(leftAnglesDeg[1], rightAnglesDeg[1]);
        float hipAngle = minValidAngle(leftAnglesDeg[2], rightAnglesDeg[2]);
        
        float deltaElbow = (lastElbowAngle > 0 && elbowAngle > 0) ? Math.abs(elbowAngle - lastElbowAngle) : 0;
        float deltaKnee = (lastKneeAngle > 0 && kneeAngle > 0) ? Math.abs(kneeAngle - lastKneeAngle) : 0;
        float deltaHip = (lastHipAngle > 0 && hipAngle > 0) ? Math.abs(hipAngle - lastHipAngle) : 0;

        lastElbowAngle = elbowAngle;
        lastKneeAngle = kneeAngle;
        lastHipAngle = hipAngle;

        boolean isJittery = deltaElbow > 20f || deltaKnee > 20f || deltaHip > 20f;
        if (isJittery) unstableCounter = 3;
        else if (unstableCounter > 0) unstableCounter--;

        String stability = unstableCounter > 0 ? "Unstable" : "Stable";
        String risk = ExerciseLogicDetector.evaluateInjuryRisk(elbowAngle, kneeAngle, hipAngle);

        if (qualityText != null) {
            qualityText.setText(String.format(Locale.US, "Stability: %s | Risk: %s", stability, risk));
        }

        float shoulderY = averageShoulderY(pose);
        float leftWristY = getWristY(pose, PoseLandmark.LEFT_WRIST);
        float rightWristY = getWristY(pose, PoseLandmark.RIGHT_WRIST);
        float ankleDistance = horizontalAnkleDistance(pose);

        String detected = ExerciseLogicDetector.detectExerciseRaw(
                elbowAngle, kneeAngle, hipAngle, leftWristY, rightWristY, shoulderY, ankleDistance);

        ExerciseLogicDetector.FormFeedback fb = ExerciseLogicDetector.evaluateForm(
                routineCurrentExercise, elbowAngle, kneeAngle, hipAngle);
        
        if (formScoreText != null) formScoreText.setText("Form Score: " + fb.score);
        if (feedbackText != null) feedbackText.setText(fb.message);

        if (routineCurrentExercise.equals(detected)) {
            if (!routineInTargetPose && fb.score >= 80) { // require decently good form to engage rep
                routineInTargetPose = true;
            }
        } else if (!routineCurrentExercise.equals(detected)) {
            if (routineInTargetPose) {
                // completed a rep!
                routineInTargetPose = false;
                routineRepCount++;
                updateRoutineUi();
                if (routineRepCount >= routineTargetReps) {
                    startRoutineRest();
                }
            }
        }
    }

    private void startRoutineRest() {
        // Save workout data to database
        if (databaseHelper != null && routineCurrentExercise != null) {
            // Calculate average form score (simplified - using last known score)
            int formScore = 85; // Default score - in real implementation, track actual scores
            try {
                String scoreText = formScoreText.getText().toString();
                if (scoreText.contains("Form Score:")) {
                    String scoreStr = scoreText.replace("Form Score: ", "").replace("%", "").trim();
                    if (!scoreStr.equals("--")) {
                        formScore = Integer.parseInt(scoreStr);
                    }
                }
            } catch (Exception e) {
                // Use default score if parsing fails
            }
            
            databaseHelper.insertWorkout(routineCurrentExercise, routineRepCount, formScore, "current_user");
        }
        
        routineResting = true;
        currentRoutineIndex++;
        if (currentRoutineIndex >= routineList.size()) {
            setupNextRoutineExercise();
            return;
        }

        textRestTimer.setVisibility(View.VISIBLE);
        new android.os.CountDownTimer(15000, 1000) {
            public void onTick(long millisUntilFinished) {
                textRestTimer.setText(String.format(Locale.getDefault(), "Rest: %ds - Next: %s",
                        millisUntilFinished / 1000,
                        routineList.get(currentRoutineIndex).split(":")[0]));
            }
            public void onFinish() {
                textRestTimer.setVisibility(View.GONE);
                setupNextRoutineExercise();
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (poseDetector != null) {
            poseDetector.close();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                finish();
            }
        }
    }
}
