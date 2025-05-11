package com.example.aplicatielicenta.auth;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.aplicatielicenta.main.MainActivity;
import com.example.aplicatielicenta.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private EditText loginEmail, loginPassword;
    private Button loginButton;
    private TextView signupRedirecting;
    private TextView tvForgotPassword;
    private ImageButton passwordToggle;
    private ProgressBar progressBar;
    private ExecutorService executor;
    private Handler mainHandler;
    private Handler timeoutHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            auth.signOut();
        }
        executor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
        timeoutHandler = new Handler(Looper.getMainLooper());

        loginEmail = findViewById(R.id.login_email);
        loginPassword = findViewById(R.id.login_password);
        loginButton = findViewById(R.id.login_button);
        signupRedirecting = findViewById(R.id.signup_Redirecting);
        tvForgotPassword = findViewById(R.id.forgot_password);
        passwordToggle = findViewById(R.id.password_toggle);
        progressBar = findViewById(R.id.login_progress);

        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            goToMainActivity();
        }

        passwordToggle.setOnClickListener(v -> {
            if (loginPassword.getInputType() == (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD)) {
                loginPassword.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                passwordToggle.setImageResource(android.R.drawable.ic_menu_delete);
            } else {
                loginPassword.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                passwordToggle.setImageResource(android.R.drawable.ic_menu_view);
            }
            loginPassword.setSelection(loginPassword.getText().length());
        });

        loginButton.setOnClickListener(v -> {
            String email = loginEmail.getText().toString().trim();
            String pass = loginPassword.getText().toString().trim();

            if (!validateInput(email, pass)) return;

            if (!isNetworkAvailable()) {
                Toast.makeText(LoginActivity.this, "No internet connection. Please check your network settings.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            showLoading(true);

            timeoutHandler.postDelayed(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    showLoading(false);
                    Toast.makeText(LoginActivity.this, "Login timed out. Please try again.",
                            Toast.LENGTH_LONG).show();
                }
            }, 15000);
            performLogin(email, pass);
        });

        signupRedirecting.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, SignupActivity.class));
            finish();
        });

        tvForgotPassword.setOnClickListener(v -> {
            showPasswordResetDialog();
        });
    }

    private boolean validateInput(String email, String pass) {
        if (email.isEmpty()) {
            loginEmail.setError("Email cannot be empty");
            return false;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            loginEmail.setError("Please enter a valid email");
            return false;
        }

        if (pass.isEmpty()) {
            loginPassword.setError("Password cannot be empty");
            return false;
        }

        if (pass.length() < 6) {
            loginPassword.setError("Password must be at least 6 characters");
            return false;
        }

        return true;
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
            return activeNetworkInfo != null && activeNetworkInfo.isConnected();
        }
        return false;
    }

    private void performLogin(String email, String password) {
        executor.execute(() -> {
            auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        timeoutHandler.removeCallbacksAndMessages(null); // 🔹 Anulează timeout-ul

                        mainHandler.post(() -> {
                            showLoading(false);
                            if (task.isSuccessful()) {
                                FirebaseUser user = auth.getCurrentUser();
                                if (user != null) {
                                    FirebaseFirestore.getInstance()
                                            .collection("users")
                                            .document(user.getUid())
                                            .get()
                                            .addOnSuccessListener(documentSnapshot -> {
                                                Boolean isAdmin = documentSnapshot.getBoolean("isAdmin");
                                                if (Boolean.TRUE.equals(isAdmin)) {
                                                    // User este admin ➜ mergem la AdminActivity
                                                    Intent intent = new Intent(LoginActivity.this, com.example.aplicatielicenta.admin.AdminActivity.class);
                                                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                                    startActivity(intent);
                                                } else {
                                                    // User normal ➜ mergem la MainActivity
                                                    goToMainActivity();
                                                }
                                            })
                                            .addOnFailureListener(e -> {
                                                Toast.makeText(LoginActivity.this, "Could not check user role.", Toast.LENGTH_SHORT).show();
                                            });
                                }
                            } else {
                                String errorMessage = "Login Failed";
                                if (task.getException() != null) {
                                    errorMessage += ": " + task.getException().getMessage();
                                }
                                Toast.makeText(LoginActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                            }
                        });
                    });
        });
    }


    private void showLoading(boolean isLoading) {
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
        loginButton.setEnabled(!isLoading);
    }

    private void goToMainActivity() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showPasswordResetDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Reset Password");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_password_reset, null);
        EditText emailInput = dialogView.findViewById(R.id.et_reset_email);
        Button btnReset = dialogView.findViewById(R.id.btn_reset);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel);

        if (loginEmail.getText() != null && !loginEmail.getText().toString().isEmpty()) {
            emailInput.setText(loginEmail.getText().toString());
        }

        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        dialog.show();

        btnReset.setOnClickListener(v -> {
            String email = emailInput.getText().toString().trim();

            if (email.isEmpty()) {
                emailInput.setError("Please enter your email");
                return;
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                emailInput.setError("Please enter a valid email");
                return;
            }

            dialog.dismiss();
            resetPassword(email);
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
    }

    private void resetPassword(String email) {
        showLoading(true);

        auth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    showLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(LoginActivity.this, "Password reset email sent to " + email, Toast.LENGTH_LONG).show();
                    } else {
                        String errorMessage = "Failed to send reset email";
                        if (task.getException() != null) {
                            errorMessage += ": " + task.getException().getMessage();
                        }
                        Toast.makeText(LoginActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    protected void onDestroy() {
        timeoutHandler.removeCallbacksAndMessages(null);
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
        super.onDestroy();
    }
}
