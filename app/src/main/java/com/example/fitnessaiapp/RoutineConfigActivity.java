package com.example.fitnessaiapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;

public class RoutineConfigActivity extends AppCompatActivity {

    private final ArrayList<String> routineList = new ArrayList<>();
    private LinearLayout layoutRoutineList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_routine_config);

        Spinner spinnerExercise = findViewById(R.id.spinnerExercise);
        EditText editTargetReps = findViewById(R.id.editTargetReps);
        MaterialButton buttonAddExercise = findViewById(R.id.buttonAddExercise);
        layoutRoutineList = findViewById(R.id.layoutRoutineList);
        MaterialButton buttonStartRoutine = findViewById(R.id.buttonStartRoutine);

        String[] exercises = new String[]{
                ExerciseLogicDetector.BICEP_CURL,
                ExerciseLogicDetector.SQUAT,
                ExerciseLogicDetector.PUSH_UP,
                ExerciseLogicDetector.OVERHEAD_RAISE,
                ExerciseLogicDetector.JUMPING_JACK
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, exercises);
        spinnerExercise.setAdapter(adapter);

        buttonAddExercise.setOnClickListener(v -> {
            String exercise = (String) spinnerExercise.getSelectedItem();
            String repsStr = editTargetReps.getText().toString();
            if (repsStr.isEmpty()) {
                Toast.makeText(this, "Enter target reps", Toast.LENGTH_SHORT).show();
                return;
            }
            int reps = Integer.parseInt(repsStr);
            if (reps <= 0) {
                Toast.makeText(this, "Reps must be > 0", Toast.LENGTH_SHORT).show();
                return;
            }

            String sequenceItem = exercise + ":" + reps;
            routineList.add(sequenceItem);

            TextView tv = new TextView(this);
            tv.setText(routineList.size() + ". " + exercise + " x" + reps);
            tv.setTextSize(18f);
            tv.setPadding(0, 8, 0, 8);
            layoutRoutineList.addView(tv);

            editTargetReps.setText("");
        });

        buttonStartRoutine.setOnClickListener(v -> {
            if (routineList.isEmpty()) {
                Toast.makeText(this, "Add at least one exercise", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(this, CameraActivity.class);
            intent.putExtra(CameraActivity.EXTRA_MODE, "routine");
            intent.putStringArrayListExtra("routine_list", routineList);
            startActivity(intent);
            finish();
        });
    }
}
