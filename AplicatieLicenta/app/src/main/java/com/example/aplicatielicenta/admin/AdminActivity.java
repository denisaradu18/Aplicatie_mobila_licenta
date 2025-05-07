package com.example.aplicatielicenta.admin;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.databinding.ActivityAdminBinding;

public class AdminActivity extends AppCompatActivity {

    ActivityAdminBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        replaceFragment(new AdminUsersFragment()); // default

        binding.bottomNavAdmin.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.admin_users) {
                replaceFragment(new AdminUsersFragment());
                return true;
            } else if (item.getItemId() == R.id.admin_products) {
                replaceFragment(new AdminPostsFragment());
                return true;
            } else if (item.getItemId() == R.id.admin_reports) {
                replaceFragment(new AdminReportsFragment());
                return true;
            } else if (item.getItemId() == R.id.admin_stats) {
                replaceFragment(new AdminStatsFragment());
                return true;
            }
            return false;
        });
    }

    private void replaceFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.admin_fragment_container, fragment)
                .commit();
    }
}
