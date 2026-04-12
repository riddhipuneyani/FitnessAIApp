package com.example.fitnessaiapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "fitness.db";
    private static final int DATABASE_VERSION = 3;
    
    // Table and column names
    private static final String TABLE_WORKOUT_HISTORY = "workout_history";
    private static final String TABLE_USER_PROGRESS = "user_progress";
    private static final String COLUMN_ID = "id";
    private static final String COLUMN_USER_ID = "user_id";
    private static final String COLUMN_EXERCISE = "exercise";
    private static final String COLUMN_REPS = "reps";
    private static final String COLUMN_SCORE = "score";
    private static final String COLUMN_TIMESTAMP = "timestamp";
    private static final String COLUMN_WEIGHT = "weight";
    private static final String COLUMN_HEIGHT = "height";
    private static final String COLUMN_DATE = "date";
    
    // Create table statements
    private static final String CREATE_TABLE_WORKOUT_HISTORY = 
        "CREATE TABLE " + TABLE_WORKOUT_HISTORY + " (" +
        COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COLUMN_USER_ID + " TEXT, " +
        COLUMN_EXERCISE + " TEXT, " +
        COLUMN_REPS + " INTEGER, " +
        COLUMN_SCORE + " INTEGER, " +
        COLUMN_TIMESTAMP + " LONG" +
        ")";

    private static final String CREATE_TABLE_USER_PROGRESS = 
        "CREATE TABLE " + TABLE_USER_PROGRESS + " (" +
        COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COLUMN_USER_ID + " TEXT, " +
        COLUMN_WEIGHT + " FLOAT, " +
        COLUMN_HEIGHT + " FLOAT, " +
        COLUMN_DATE + " LONG" +
        ")";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE_WORKOUT_HISTORY);
        db.execSQL(CREATE_TABLE_USER_PROGRESS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Add new user_progress table for version 2
            db.execSQL(CREATE_TABLE_USER_PROGRESS);
        }
        if (oldVersion < 3) {
            // Add user_id columns to existing tables for version 3
            db.execSQL("ALTER TABLE " + TABLE_WORKOUT_HISTORY + " ADD COLUMN " + COLUMN_USER_ID + " TEXT DEFAULT 'default_user'");
            db.execSQL("ALTER TABLE " + TABLE_USER_PROGRESS + " ADD COLUMN " + COLUMN_USER_ID + " TEXT DEFAULT 'default_user'");
        }
    }

    /**
     * Insert workout data into database
     */
    public void insertWorkout(String exercise, int reps, int score, String userId) {
        SQLiteDatabase db = this.getWritableDatabase();
        
        ContentValues values = new ContentValues();
        values.put(COLUMN_USER_ID, userId);
        values.put(COLUMN_EXERCISE, exercise);
        values.put(COLUMN_REPS, reps);
        values.put(COLUMN_SCORE, score);
        values.put(COLUMN_TIMESTAMP, System.currentTimeMillis());
        
        db.insert(TABLE_WORKOUT_HISTORY, null, values);
        db.close();
    }

    /**
     * Get all workout data ordered by latest first
     * @param userId The user ID to filter data
     * @return ArrayList of formatted workout strings
     */
    public ArrayList<String> getWorkoutData(String userId) {
        ArrayList<String> workoutList = new ArrayList<>();
        
        SQLiteDatabase db = null;
        Cursor cursor = null;
        
        try {
            db = this.getReadableDatabase();
            
            String query = "SELECT * FROM " + TABLE_WORKOUT_HISTORY + 
                          " WHERE " + COLUMN_USER_ID + " = ?" +
                          " ORDER BY " + COLUMN_TIMESTAMP + " DESC";
            
            cursor = db.rawQuery(query, new String[]{userId});
            
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    int exerciseIndex = cursor.getColumnIndex(COLUMN_EXERCISE);
                    int repsIndex = cursor.getColumnIndex(COLUMN_REPS);
                    int scoreIndex = cursor.getColumnIndex(COLUMN_SCORE);
                    
                    if (exerciseIndex != -1 && repsIndex != -1 && scoreIndex != -1) {
                        String exercise = cursor.getString(exerciseIndex);
                        int reps = cursor.getInt(repsIndex);
                        int score = cursor.getInt(scoreIndex);
                        
                        String formattedWorkout = exercise + " - " + reps + " reps - Score " + score;
                        workoutList.add(formattedWorkout);
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) {
                cursor.close();
            }
            if (db != null) {
                db.close();
            }
        }
        
        return workoutList;
    }

    /**
     * Get total workout count
     */
    public int getTotalWorkoutCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        
        String query = "SELECT COUNT(*) FROM " + TABLE_WORKOUT_HISTORY;
        Cursor cursor = db.rawQuery(query, null);
        
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        
        cursor.close();
        db.close();
        
        return count;
    }

    /**
     * Get average form score
     */
    public float getAverageFormScore() {
        SQLiteDatabase db = this.getReadableDatabase();
        
        String query = "SELECT AVG(" + COLUMN_SCORE + ") FROM " + TABLE_WORKOUT_HISTORY;
        Cursor cursor = db.rawQuery(query, null);
        
        float averageScore = 0;
        if (cursor.moveToFirst()) {
            averageScore = cursor.getFloat(0);
        }
        
        cursor.close();
        db.close();
        
        return averageScore;
    }

    /**
     * Get total reps across all workouts
     */
    public int getTotalReps() {
        SQLiteDatabase db = this.getReadableDatabase();
        
        String query = "SELECT SUM(" + COLUMN_REPS + ") FROM " + TABLE_WORKOUT_HISTORY;
        Cursor cursor = db.rawQuery(query, null);
        
        int totalReps = 0;
        if (cursor.moveToFirst()) {
            totalReps = cursor.getInt(0);
        }
        
        cursor.close();
        db.close();
        
        return totalReps;
    }

    /**
     * Get all form scores ordered by ID (chronological order)
     * @return ArrayList of scores
     */
    public ArrayList<Integer> getScores() {
        ArrayList<Integer> scores = new ArrayList<>();
        
        SQLiteDatabase db = this.getReadableDatabase();
        
        String query = "SELECT " + COLUMN_SCORE + " FROM " + TABLE_WORKOUT_HISTORY + 
                      " ORDER BY " + COLUMN_ID + " ASC";
        
        Cursor cursor = db.rawQuery(query, null);
        
        if (cursor.moveToFirst()) {
            do {
                int score = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SCORE));
                scores.add(score);
            } while (cursor.moveToNext());
        }
        
        cursor.close();
        db.close();
        
        return scores;
    }

    /**
     * Insert weight entry into database
     */
    public void insertWeightEntry(float weight, float height, long date, String userId) {
        SQLiteDatabase db = this.getWritableDatabase();
        
        ContentValues values = new ContentValues();
        values.put(COLUMN_USER_ID, userId);
        values.put(COLUMN_WEIGHT, weight);
        values.put(COLUMN_HEIGHT, height);
        values.put(COLUMN_DATE, date);
        
        db.insert(TABLE_USER_PROGRESS, null, values);
        db.close();
    }

    /**
     * Get all weight data ordered by date (chronological order)
     * @param userId The user ID to filter data
     * @return ArrayList of weights
     */
    public ArrayList<Float> getWeightData(String userId) {
        ArrayList<Float> weights = new ArrayList<>();
        
        SQLiteDatabase db = null;
        Cursor cursor = null;
        
        try {
            db = this.getReadableDatabase();
            
            String query = "SELECT " + COLUMN_WEIGHT + " FROM " + TABLE_USER_PROGRESS + 
                          " WHERE " + COLUMN_USER_ID + " = ?" +
                          " ORDER BY " + COLUMN_DATE + " ASC";
            
            cursor = db.rawQuery(query, new String[]{userId});
            
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    int weightIndex = cursor.getColumnIndex(COLUMN_WEIGHT);
                    if (weightIndex != -1) {
                        float weight = cursor.getFloat(weightIndex);
                        weights.add(weight);
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) {
                cursor.close();
            }
            if (db != null) {
                db.close();
            }
        }
        
        return weights;
    }

    /**
     * Get the latest weight entry
     * @return latest weight or 0 if no data
     */
    public float getLatestWeight() {
        SQLiteDatabase db = this.getReadableDatabase();
        
        String query = "SELECT " + COLUMN_WEIGHT + " FROM " + TABLE_USER_PROGRESS + 
                      " ORDER BY " + COLUMN_DATE + " DESC LIMIT 1";
        
        Cursor cursor = db.rawQuery(query, null);
        
        float weight = 0;
        if (cursor.moveToFirst()) {
            weight = cursor.getFloat(cursor.getColumnIndexOrThrow(COLUMN_WEIGHT));
        }
        
        cursor.close();
        db.close();
        
        return weight;
    }
}
