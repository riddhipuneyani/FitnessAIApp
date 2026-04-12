package com.example.fitnessaiapp;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

public class HomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        MaterialButton checkPosture = findViewById(R.id.buttonCheckPosture);
        MaterialButton detectExercise = findViewById(R.id.buttonDetectExercise);
        MaterialButton countReps = findViewById(R.id.buttonCountReps);
        MaterialButton buttonRoutine = findViewById(R.id.buttonStartRoutine);

        checkPosture.setOnClickListener(v -> openCamera(CameraActivity.MODE_POSTURE));
        detectExercise.setOnClickListener(v -> openCamera(CameraActivity.MODE_EXERCISE));
        countReps.setOnClickListener(v -> openCamera(CameraActivity.MODE_REPS));
        buttonRoutine.setOnClickListener(v -> {
            startActivity(new Intent(this, RoutineConfigActivity.class));
        });
    }

    private void openCamera(String mode) {
        Intent intent = new Intent(this, CameraActivity.class);
        intent.putExtra(CameraActivity.EXTRA_MODE, mode);
        startActivity(intent);
    }
}
