package com.example.fitnessaiapp;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private TextInputEditText editWeight;
    private TextInputEditText editHeight;
    private TextInputEditText editDate;
    private TextView textCurrentWeight;
    private LineChart chartWeightProgress;
    private SwitchMaterial switchDarkMode;
    private MaterialButton buttonLogout;
    private DatabaseHelper databaseHelper;
    private SharedPreferences sharedPreferences;
    private Calendar selectedDate;
    private SimpleDateFormat dateFormat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        databaseHelper = new DatabaseHelper(this);
        sharedPreferences = getSharedPreferences("app_prefs", MODE_PRIVATE);

        // Initialize date formatter and set default date to today
        dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        selectedDate = Calendar.getInstance();

        initializeViews();
        setupThemeToggle();
        loadCurrentWeight();
        setupWeightChart();
    }

    private void initializeViews() {
        editWeight = findViewById(R.id.edit_weight);
        editHeight = findViewById(R.id.edit_height);
        editDate = findViewById(R.id.edit_date);
        textCurrentWeight = findViewById(R.id.text_current_weight);
        chartWeightProgress = findViewById(R.id.chart_weight_progress);
        switchDarkMode = findViewById(R.id.switch_dark_mode);
        buttonLogout = findViewById(R.id.button_logout);

        // Set default date to today
        editDate.setText(dateFormat.format(selectedDate.getTime()));

        // Setup date picker click listener
        editDate.setOnClickListener(v -> showDatePicker());

        // Setup save button
        findViewById(R.id.button_save).setOnClickListener(v -> saveWeightEntry());

        // Setup logout button
        buttonLogout.setOnClickListener(v -> logout());
    }

    private void setupThemeToggle() {
        // Load current theme preference
        boolean isDarkMode = sharedPreferences.getBoolean("dark_mode", false);
        switchDarkMode.setChecked(isDarkMode);

        // Setup toggle listener
        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            // Check if theme actually changed to prevent infinite loop
            int currentNightMode = AppCompatDelegate.getDefaultNightMode();
            boolean shouldApplyDarkMode = isChecked;
            
            // Only apply if theme actually changed
            if ((shouldApplyDarkMode && currentNightMode != AppCompatDelegate.MODE_NIGHT_YES) ||
                (!shouldApplyDarkMode && currentNightMode != AppCompatDelegate.MODE_NIGHT_NO)) {
                
                // Save preference
                SharedPreferences.Editor editor = sharedPreferences.edit();
                editor.putBoolean("dark_mode", isChecked);
                editor.apply();

                // Apply theme ONCE
                if (isChecked) {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                } else {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                }
                
                // Recreate activity to apply theme
                recreate();
            }
        });
    }

    private void loadCurrentWeight() {
        runOnUiThread(() -> {
            try {
                ArrayList<Float> weights = databaseHelper.getWeightData("current_user");
                if (weights != null && !weights.isEmpty()) {
                    float currentWeight = weights.get(weights.size() - 1);
                    textCurrentWeight.setText("Current Weight: " + currentWeight + " kg");
                } else {
                    textCurrentWeight.setText("No weight data yet");
                }
            } catch (Exception e) {
                e.printStackTrace();
                textCurrentWeight.setText("Error loading weight data");
            }
        });
    }

    private void setupWeightChart() {
        ArrayList<Float> weights = databaseHelper.getWeightData("current_user");
        
        if (weights == null || weights.isEmpty()) {
            chartWeightProgress.setNoDataText("No weight data yet");
            chartWeightProgress.invalidate();
            return;
        }

        // Convert weights to Entry list
        ArrayList<Entry> entries = new ArrayList<>();
        for (int i = 0; i < weights.size(); i++) {
            entries.add(new Entry(i + 1, weights.get(i))); // i+1 for 1-based indexing
        }

        // Create LineDataSet
        LineDataSet dataSet = new LineDataSet(entries, "Weight Progress");
        dataSet.setLineWidth(2f);
        dataSet.setColor(android.graphics.Color.GREEN);
        dataSet.setCircleColor(android.graphics.Color.GREEN);
        dataSet.setCircleRadius(4f);
        dataSet.setDrawCircleHole(false);
        dataSet.setValueTextSize(10f);
        dataSet.setDrawValues(true);

        // Create LineData
        LineData lineData = new LineData(dataSet);
        
        // Set data to chart
        chartWeightProgress.setData(lineData);
        chartWeightProgress.getDescription().setEnabled(false);
        chartWeightProgress.getLegend().setEnabled(false);
        chartWeightProgress.setTouchEnabled(true);
        chartWeightProgress.setDragEnabled(true);
        chartWeightProgress.setScaleEnabled(true);
        chartWeightProgress.setPinchZoom(true);
        
        // Refresh chart
        chartWeightProgress.invalidate();
    }

    private void saveWeightEntry() {
        String weightStr = editWeight.getText().toString().trim();
        String heightStr = editHeight.getText().toString().trim();

        if (weightStr.isEmpty()) {
            editWeight.setError("Please enter weight");
            return;
        }

        float weight;
        try {
            weight = Float.parseFloat(weightStr);
        } catch (NumberFormatException e) {
            editWeight.setError("Invalid weight format");
            return;
        }

        float height = 0;
        if (!heightStr.isEmpty()) {
            try {
                height = Float.parseFloat(heightStr);
            } catch (NumberFormatException e) {
                editHeight.setError("Invalid height format");
                return;
            }
        }

        // Save to database with selected date
        databaseHelper.insertWeightEntry(weight, height, selectedDate.getTimeInMillis(), "current_user");

        // Show confirmation
        Toast.makeText(this, "Weight entry saved", Toast.LENGTH_SHORT).show();

        // Clear inputs
        editWeight.setText("");
        editHeight.setText("");

        // Refresh display
        loadCurrentWeight();
        setupWeightChart();
    }

    private void showDatePicker() {
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDate.set(Calendar.YEAR, year);
                    selectedDate.set(Calendar.MONTH, month);
                    selectedDate.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    editDate.setText(dateFormat.format(selectedDate.getTime()));
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    private void logout() {
        // Clear session
        SessionManager sessionManager = new SessionManager(this);
        sessionManager.logoutUser();

        // Navigate to LoginActivity
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
