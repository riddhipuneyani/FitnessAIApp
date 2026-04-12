package com.example.fitnessaiapp;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class SmartAssistFragment extends Fragment {

    // UI Components
    private MaterialButton buttonKnee;
    private MaterialButton buttonBack;
    private MaterialButton buttonShoulder;
    private MaterialButton buttonInjuryRelief;
    private MaterialButton buttonAlternatives;
    private MaterialButton buttonSurpriseMe;
    private MaterialButton buttonStrength;
    private MaterialButton buttonYoga;
    private MaterialButton buttonCardio;
    private MaterialButton buttonToggleMood;
    private MaterialButton buttonToggleInjury;
    
    // View containers
    private View layoutInjurySection;
    private View layoutWorkoutSection;
    
    // State
    private String selectedInjury = null;
    private Random random = new Random();
    
    // Query mappings
    private Map<String, List<String>> injuryReliefQueries = new HashMap<>();
    private Map<String, List<String>> alternativeQueries = new HashMap<>();
    private Map<String, List<String>> moodQueries = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_smart_assist, container, false);
        
        initializeQueryMappings();
        initializeViews(view);
        setupClickListeners();
        
        // Show initial state
        showInjurySelection();
        
        return view;
    }
    
    private void initializeQueryMappings() {
        // Injury relief queries
        injuryReliefQueries.put("knee", List.of(
            "knee pain relief exercises",
            "knee massage therapy",
            "knee strengthening exercises"
        ));
        
        injuryReliefQueries.put("back", List.of(
            "lower back pain relief exercises",
            "back stretching routine",
            "spine mobility exercises"
        ));
        
        injuryReliefQueries.put("shoulder", List.of(
            "shoulder mobility exercises",
            "shoulder pain relief stretches",
            "rotator cuff exercises"
        ));
        
        // Alternative workout queries
        alternativeQueries.put("knee", List.of(
            "upper body workout at home",
            "seated cardio exercises",
            "arm workout without legs"
        ));
        
        alternativeQueries.put("back", List.of(
            "light cardio workout",
            "gentle stretching routine",
            "low impact exercises"
        ));
        
        alternativeQueries.put("shoulder", List.of(
            "lower body workout",
            "core workout no arms",
            "leg day workout"
        ));
        
        // Mood workout queries
        moodQueries.put("strength", List.of(
            "home strength workout",
            "bodyweight strength training"
        ));
        
        moodQueries.put("yoga", List.of(
            "relaxing yoga session",
            "morning yoga flow"
        ));
        
        moodQueries.put("cardio", List.of(
            "zumba workout",
            "dance cardio workout"
        ));
    }
    
    private void initializeViews(View view) {
        // Injury selection buttons
        buttonKnee = view.findViewById(R.id.button_knee);
        buttonBack = view.findViewById(R.id.button_back);
        buttonShoulder = view.findViewById(R.id.button_shoulder);
        
        // Injury action buttons
        buttonInjuryRelief = view.findViewById(R.id.button_injury_relief);
        buttonAlternatives = view.findViewById(R.id.button_alternatives);
        buttonSurpriseMe = view.findViewById(R.id.button_surprise_me);
        
        // Mood selection buttons
        buttonStrength = view.findViewById(R.id.button_strength);
        buttonYoga = view.findViewById(R.id.button_yoga);
        buttonCardio = view.findViewById(R.id.button_cardio);
        
        // Toggle buttons
        buttonToggleMood = view.findViewById(R.id.button_toggle_mood);
        buttonToggleInjury = view.findViewById(R.id.button_toggle_injury);
        
        // Layout containers
        layoutInjurySection = view.findViewById(R.id.layout_injury_section);
        layoutWorkoutSection = view.findViewById(R.id.layout_workout_section);
    }
    
    private void setupClickListeners() {
        // Toggle buttons
        buttonToggleInjury.setOnClickListener(v -> showInjurySelection());
        buttonToggleMood.setOnClickListener(v -> showMoodSelection());
        
        // Injury selection
        buttonKnee.setOnClickListener(v -> selectInjury("knee"));
        buttonBack.setOnClickListener(v -> selectInjury("back"));
        buttonShoulder.setOnClickListener(v -> selectInjury("shoulder"));
        
        // Injury actions
        buttonInjuryRelief.setOnClickListener(v -> openYouTubeSearch(getRandomQuery(injuryReliefQueries.get(selectedInjury))));
        buttonAlternatives.setOnClickListener(v -> openYouTubeSearch(getRandomQuery(alternativeQueries.get(selectedInjury))));
        buttonSurpriseMe.setOnClickListener(v -> handleSurpriseMe());
        
        // Mood selection
        buttonStrength.setOnClickListener(v -> openYouTubeSearch(getRandomQuery(moodQueries.get("strength"))));
        buttonYoga.setOnClickListener(v -> openYouTubeSearch(getRandomQuery(moodQueries.get("yoga"))));
        buttonCardio.setOnClickListener(v -> openYouTubeSearch(getRandomQuery(moodQueries.get("cardio"))));
    }
    
    private void selectInjury(String injury) {
        selectedInjury = injury;
        showInjuryActions();
    }
    
    private void handleSurpriseMe() {
        // Randomly choose between relief or alternative
        boolean chooseRelief = random.nextBoolean();
        
        List<String> queries;
        if (chooseRelief) {
            queries = injuryReliefQueries.get(selectedInjury);
        } else {
            queries = alternativeQueries.get(selectedInjury);
        }
        
        openYouTubeSearch(getRandomQuery(queries));
    }
    
    private String getRandomQuery(List<String> queries) {
        if (queries == null || queries.isEmpty()) {
            return "fitness workout";
        }
        return queries.get(random.nextInt(queries.size()));
    }
    
    private void openYouTubeSearch(String query) {
        String encodedQuery = Uri.encode(query);
        String url = "https://www.youtube.com/results?search_query=" + encodedQuery;
        
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(intent);
    }
    
    private void showInjurySelection() {
        layoutInjurySection.setVisibility(View.VISIBLE);
        layoutWorkoutSection.setVisibility(View.GONE);
    }
    
    private void showInjuryActions() {
        // In the new layout, injury actions are inside the injury section
        // We'll need to find the injury actions layout within the injury section
        View injuryActions = layoutInjurySection.findViewById(R.id.layout_injury_actions);
        if (injuryActions != null) {
            injuryActions.setVisibility(View.VISIBLE);
        }
        layoutWorkoutSection.setVisibility(View.GONE);
    }
    
    private void showMoodSelection() {
        layoutInjurySection.setVisibility(View.GONE);
        layoutWorkoutSection.setVisibility(View.VISIBLE);
    }
}
