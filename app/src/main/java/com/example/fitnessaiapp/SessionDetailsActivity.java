package com.example.fitnessaiapp;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

public class SessionDetailsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_session_details);
        
        // Get session details from intent
        String exerciseName = getIntent().getStringExtra("exercise_name");
        int totalReps = getIntent().getIntExtra("total_reps", 0);
        int formScore = getIntent().getIntExtra("form_score", 0);
        String timestamp = getIntent().getStringExtra("timestamp");
        
        // Set up views
        TextView textExerciseName = findViewById(R.id.text_exercise_name);
        TextView textTotalReps = findViewById(R.id.text_total_reps);
        TextView textFormScore = findViewById(R.id.text_form_score);
        TextView textTimestamp = findViewById(R.id.text_timestamp);
        
        textExerciseName.setText(exerciseName != null ? exerciseName : "Unknown Exercise");
        textTotalReps.setText("Total Reps: " + totalReps);
        textFormScore.setText("Form Score: " + formScore);
        textTimestamp.setText("Date: " + (timestamp != null ? timestamp : "Unknown"));
        
        // Setup back button
        findViewById(R.id.button_back).setOnClickListener(v -> finish());
    }
}
