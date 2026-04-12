package com.example.fitnessaiapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;

public class WorkoutFragment extends Fragment {

    private TextView textExerciseName;
    private TextView textRepCount;
    private TextView textFormScore;
    private TextView textFeedback;
    private MaterialButton buttonStartWorkout;
    private MaterialButton buttonPostureCheck;
    private MaterialButton buttonExerciseDetect;
    private MaterialButton buttonRepCount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_workout, container, false);

        textExerciseName = view.findViewById(R.id.text_exercise_name);
        textRepCount = view.findViewById(R.id.text_rep_count);
        textFormScore = view.findViewById(R.id.text_form_score);
        textFeedback = view.findViewById(R.id.text_feedback);
        
        buttonStartWorkout = view.findViewById(R.id.button_start_workout);
        buttonPostureCheck = view.findViewById(R.id.button_posture_check);
        buttonExerciseDetect = view.findViewById(R.id.button_exercise_detect);
        buttonRepCount = view.findViewById(R.id.button_rep_count);

        // Setup click listeners
        buttonStartWorkout.setOnClickListener(v -> openRoutineConfig());
        buttonPostureCheck.setOnClickListener(v -> openCamera(CameraActivity.MODE_POSTURE));
        buttonExerciseDetect.setOnClickListener(v -> openCamera(CameraActivity.MODE_EXERCISE));
        buttonRepCount.setOnClickListener(v -> openCamera(CameraActivity.MODE_REPS));

        // Initialize with placeholder data
        initializeWorkoutDisplay();

        return view;
    }

    private void initializeWorkoutDisplay() {
        textExerciseName.setText("No active exercise");
        textRepCount.setText("Reps: 0");
        textFormScore.setText("Form Score: --");
        textFeedback.setText("Start a workout to begin tracking");
    }

    private void openCamera(String mode) {
        Intent intent = new Intent(requireContext(), CameraActivity.class);
        intent.putExtra(CameraActivity.EXTRA_MODE, mode);
        startActivity(intent);
    }

    private void openRoutineConfig() {
        Intent intent = new Intent(requireContext(), RoutineConfigActivity.class);
        startActivity(intent);
    }

    // This method can be called from CameraActivity to update the display
    public void updateWorkoutStats(String exercise, int reps, int formScore, String feedback) {
        if (textExerciseName != null) {
            textExerciseName.setText(exercise);
        }
        if (textRepCount != null) {
            textRepCount.setText("Reps: " + reps);
        }
        if (textFormScore != null) {
            textFormScore.setText("Form Score: " + formScore + "%");
        }
        if (textFeedback != null) {
            textFeedback.setText(feedback);
        }
    }
}
