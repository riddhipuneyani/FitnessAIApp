package com.example.fitnessaiapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import java.util.ArrayList;

public class AnalyticsFragment extends Fragment {

    private TextView textTotalWorkouts;
    private TextView textAverageFormScore;
    private TextView textTotalReps;
    private TextView textLastSession;
    private LineChart chartFormScore;
    private DatabaseHelper databaseHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_analytics, container, false);

        textTotalWorkouts = view.findViewById(R.id.text_total_workouts);
        textAverageFormScore = view.findViewById(R.id.text_average_form_score);
        textTotalReps = view.findViewById(R.id.text_total_reps);
        textLastSession = view.findViewById(R.id.text_last_session);
        chartFormScore = view.findViewById(R.id.chart_form_score);

        databaseHelper = new DatabaseHelper(requireContext());
        
        // Load real data from database
        setupAnalyticsData();

        return view;
    }

    private void setupAnalyticsData() {
        // Get real data from database
        ArrayList<Integer> scores = databaseHelper.getScores();
        ArrayList<String> workoutData = databaseHelper.getWorkoutData("current_user");

        // Calculate stats
        int totalWorkouts = scores.size();
        float averageScore = 0;
        int totalReps = databaseHelper.getTotalReps();

        // Calculate average score
        if (totalWorkouts > 0) {
            float sum = 0;
            for (int score : scores) {
                sum += score;
            }
            averageScore = sum / totalWorkouts;
        }

        // Update UI with real data
        textTotalWorkouts.setText(String.valueOf(totalWorkouts));
        
        if (averageScore > 0) {
            textAverageFormScore.setText(String.format("%.0f%%", averageScore));
        } else {
            textAverageFormScore.setText("--");
        }
        
        textTotalReps.setText(String.valueOf(totalReps));

        // Show last session
        if (workoutData.size() > 0) {
            textLastSession.setText("Last Session:\n" + workoutData.get(0));
        } else {
            textLastSession.setText("Last Session: No data yet");
        }

        // Setup chart
        setupFormScoreChart(scores);
    }

    private void setupFormScoreChart(ArrayList<Integer> scores) {
        if (scores == null || scores.isEmpty()) {
            // Show empty chart
            chartFormScore.setNoDataText("No workout data yet");
            chartFormScore.invalidate();
            return;
        }

        // Convert scores to Entry list
        ArrayList<Entry> entries = new ArrayList<>();
        for (int i = 0; i < scores.size(); i++) {
            entries.add(new Entry(i + 1, scores.get(i))); // i+1 for 1-based indexing
        }

        // Create LineDataSet
        LineDataSet dataSet = new LineDataSet(entries, "Form Score Progress");
        dataSet.setLineWidth(2f);
        dataSet.setColor(android.graphics.Color.BLUE);
        dataSet.setCircleColor(android.graphics.Color.BLUE);
        dataSet.setCircleRadius(4f);
        dataSet.setDrawCircleHole(false);
        dataSet.setValueTextSize(10f);
        dataSet.setDrawValues(true);

        // Create LineData
        LineData lineData = new LineData(dataSet);
        
        // Set data to chart
        chartFormScore.setData(lineData);
        chartFormScore.getDescription().setEnabled(false);
        chartFormScore.getLegend().setEnabled(false);
        chartFormScore.setTouchEnabled(true);
        chartFormScore.setDragEnabled(true);
        chartFormScore.setScaleEnabled(true);
        chartFormScore.setPinchZoom(true);
        
        // Refresh chart
        chartFormScore.invalidate();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Clean up database helper if needed
        databaseHelper = null;
    }
}
