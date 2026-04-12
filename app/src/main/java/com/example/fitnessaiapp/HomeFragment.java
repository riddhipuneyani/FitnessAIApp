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
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.button.MaterialButton;

public class HomeFragment extends Fragment {

    private TextView textTodayActivity;
    private TextView textLastSession;
    private TextView textUserWelcome;
    private MaterialButton buttonQuickStart;
    private SessionManager sessionManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        sessionManager = new SessionManager(requireContext());

        textTodayActivity = view.findViewById(R.id.text_today_activity);
        textLastSession = view.findViewById(R.id.text_last_session);
        textUserWelcome = view.findViewById(R.id.text_user_welcome);
        buttonQuickStart = view.findViewById(R.id.button_quick_start);

        // Setup mock data for demonstration
        setupDashboardData();

        // Quick start button - navigates to Workout tab
        buttonQuickStart.setOnClickListener(v -> {
            // Navigate to Workout tab
            ((MainActivity) requireActivity()).getBottomNavigationView().setSelectedItemId(R.id.nav_workout);
        });

        // Last Session card click - opens session details
        view.findViewById(R.id.card_last_session).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), SessionDetailsActivity.class);
            intent.putExtra("exercise_name", "Squats");
            intent.putExtra("total_reps", 15);
            intent.putExtra("form_score", 85);
            intent.putExtra("timestamp", "Apr 12, 2026");
            startActivity(intent);
        });

        return view;
    }

    private void setupDashboardData() {
        // Set user welcome message
        String userName = sessionManager.getUserName();
        if (!userName.isEmpty()) {
            textUserWelcome.setText("Welcome back, " + userName + "!");
        } else {
            textUserWelcome.setText("Welcome back!");
        }

        // Mock data for Today's Activity
        textTodayActivity.setText("No workouts today yet\nStart your fitness journey!");

        // Mock data for Last Session
        textLastSession.setText("Last Session: Squats\nReps: 15\nForm Score: 85%\nGreat job!");
    }
}
