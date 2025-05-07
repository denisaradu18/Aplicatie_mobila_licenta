package com.example.aplicatielicenta.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.aplicatielicenta.main.MainActivity;
import com.example.aplicatielicenta.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignupActivity extends AppCompatActivity {

    private static final String TAG = "SignupActivity";

    private EditText etUsername, etEmail, etPassword;
    private Button btnSignup;
    private TextView loginRedirect;
    private ProgressBar progressBar;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Legăm elementele UI folosind ID-urile din XML
        etUsername = findViewById(R.id.et_username);
        etEmail = findViewById(R.id.signup_email);
        etPassword = findViewById(R.id.signup_password);
        btnSignup = findViewById(R.id.signup_button);
        loginRedirect = findViewById(R.id.loginRedirecting);


        if (progressBar == null) {
            Log.w(TAG, "ProgressBar not found in layout. Add a ProgressBar with id 'signup_progress'");
        } else {
            progressBar.setVisibility(View.GONE);
        }

        btnSignup.setOnClickListener(v -> registerUser());

        // Redirecționare către Login dacă utilizatorul are deja un cont
        loginRedirect.setOnClickListener(v -> {
            startActivity(new Intent(SignupActivity.this, LoginActivity.class));
            finish();
        });
    }

    private void registerUser() {
        String username = etUsername.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(username)) {
            etUsername.setError("Username cannot be empty");
            return;
        }

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email cannot be empty");
            return;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Password cannot be empty");
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            return;
        }

        showLoading(true);
        btnSignup.setEnabled(false); // Dezactivăm butonul pentru a preveni click-uri multiple

        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        if (auth.getCurrentUser() != null) {
                            String userId = auth.getCurrentUser().getUid();
                            Log.d(TAG, "User registered with ID: " + userId);

                            // Creăm obiectul user pentru Firestore
                            Map<String, Object> user = new HashMap<>();
                            user.put("username", username);
                            user.put("email", email);
                            user.put("userId", userId);

                            // Salvăm utilizatorul în Firestore
                            db.collection("users").document(userId)
                                    .set(user)
                                    .addOnSuccessListener(aVoid -> {
                                        showLoading(false);
                                        Toast.makeText(SignupActivity.this, "User registered successfully!", Toast.LENGTH_SHORT).show();

                                        // Navigăm către MainActivity
                                        Intent intent = new Intent(SignupActivity.this, MainActivity.class);
                                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                        startActivity(intent);

                                        // Important: Trebuie să închizi SignupActivity
                                        finish();
                                    })
                                    .addOnFailureListener(e -> {
                                        showLoading(false);
                                        btnSignup.setEnabled(true);
                                        Log.e(TAG, "Error saving user data", e);
                                        Toast.makeText(SignupActivity.this, "Failed to save user: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                    });
                        } else {
                            showLoading(false);
                            btnSignup.setEnabled(true);
                            Toast.makeText(SignupActivity.this, "User authentication failed!", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        showLoading(false);
                        btnSignup.setEnabled(true);
                        String errorMessage = "Registration failed";
                        if (task.getException() != null) {
                            Log.e(TAG, "Registration failed", task.getException());
                            errorMessage += ": " + task.getException().getMessage();
                        }
                        Toast.makeText(SignupActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showLoading(boolean isLoading) {
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        // Asigurăm-ne că nu există referințe care pot cauza memory leaks
        super.onDestroy();
    }
}