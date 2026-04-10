package com.example.aplicatielicenta.admin;

import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.databinding.ActivityAdminBinding;

public class AdminActivity extends AppCompatActivity {

    private static final String TAG = "AdminActivity";
    ActivityAdminBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        Log.d(TAG, "AdminActivity created, loading default fragment");
        replaceFragment(new AdminUsersFragment());

        binding.bottomNavAdmin.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.admin_users) {
                Log.d(TAG, "Users menu item selected");
                replaceFragment(new AdminUsersFragment());
                return true;
            } else if (item.getItemId() == R.id.admin_products) {
                Log.d(TAG, "Products menu item selected");
                replaceFragment(new AdminPostsFragment());
                return true;
            } else if (item.getItemId() == R.id.admin_reports) {
                Log.d(TAG, "Reports menu item selected");
                replaceFragment(new AdminReportsFragment());
                Toast.makeText(this, "Loading reports...", Toast.LENGTH_SHORT).show();
                return true;
            } else if (item.getItemId() == R.id.admin_stats) {
                Log.d(TAG, "Stats menu item selected");
                replaceFragment(new AdminStatsFragment());
                return true;
            }
            return false;
        });
    }

    private void replaceFragment(Fragment fragment) {
        Log.d(TAG, "Replacing fragment with: " + fragment.getClass().getSimpleName());
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.admin_fragment_container, fragment)
                .commit();
    }
}