package com.example.aplicatielicenta.admin;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.aplicatielicenta.databinding.FragmentAdminUserBinding;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AdminUsersFragment extends Fragment {

    private FragmentAdminUserBinding binding;
    private FirebaseFirestore db;
    private AdminUserAdapter adapter;
    private List<AdminUserModel> userList;
    private List<AdminUserModel> originalUserList;

    // Filter state
    private boolean showRegularUsers = true;
    private boolean showAdminUsers = true;
    private boolean showActiveUsers = true;
    private boolean showBannedUsers = true;
    private String sortBy = "name";
    private String currentQuery = "";

    public AdminUsersFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAdminUserBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        userList = new ArrayList<>();
        originalUserList = new ArrayList<>();

        setupRecyclerView();
        setupSearch();
        setupSwipeRefresh();

        loadUsers();
    }

    private void setupRecyclerView() {
        adapter = new AdminUserAdapter(requireContext(), userList, this::onUserAction);
        binding.recyclerViewUsers.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerViewUsers.setAdapter(adapter);
    }

    private void setupSearch() {
        binding.searchViewUsers.setOnQueryTextListener(new androidx.appcompat.widget.SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                currentQuery = query.toLowerCase();
                applyFilters();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                currentQuery = newText.toLowerCase();
                applyFilters();
                return true;
            }
        });

        View searchPlate = binding.searchViewUsers.findViewById(androidx.appcompat.R.id.search_src_text);
        if (searchPlate != null && searchPlate instanceof android.widget.TextView) {
            android.widget.TextView searchText = (android.widget.TextView) searchPlate;
            searchText.setTextColor(getContext().getColor(com.example.aplicatielicenta.R.color.eco_secondary));
            searchText.setHintTextColor(getContext().getColor(com.example.aplicatielicenta.R.color.eco_secondary));
        }

        binding.btnFilterUsers.setOnClickListener(v -> {
            boolean isVisible = binding.filterPanelUsers.getVisibility() == View.VISIBLE;
            binding.filterPanelUsers.setVisibility(isVisible ? View.GONE : View.VISIBLE);
            binding.btnFilterUsers.animate()
                    .rotation(isVisible ? 0 : 180)
                    .setDuration(300)
                    .start();
        });
        setupFilterChips();
    }

    private void setupFilterChips() {
        binding.chipRegularUsers.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showRegularUsers = isChecked;
            applyFilters();
            Log.d("AdminUsersFragment", "Regular users filter: " + isChecked);
        });

        binding.chipAdminUsers.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showAdminUsers = isChecked;
            applyFilters();
            Log.d("AdminUsersFragment", "Admin users filter: " + isChecked);
        });

        binding.chipActiveUsers.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showActiveUsers = isChecked;
            applyFilters();
            Log.d("AdminUsersFragment", "Active users filter: " + isChecked);
        });

        binding.chipBannedUsers.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showBannedUsers = isChecked;
            applyFilters();
            Log.d("AdminUsersFragment", "Banned users filter: " + isChecked);
        });

        binding.chipGroupUserSort.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == com.example.aplicatielicenta.R.id.chip_sort_name) {
                sortBy = "name";
                Log.d("AdminUsersFragment", "Sort by name");
            } else if (checkedId == com.example.aplicatielicenta.R.id.chip_sort_email) {
                sortBy = "email";
                Log.d("AdminUsersFragment", "Sort by email");
            }
            applyFilters();
        });
        binding.chipRegularUsers.setChecked(true);
        binding.chipAdminUsers.setChecked(true);
        binding.chipActiveUsers.setChecked(true);
        binding.chipBannedUsers.setChecked(true);
        binding.chipSortName.setChecked(true);
    }

    private void setupSwipeRefresh() {
        binding.swipeRefreshUsers.setOnRefreshListener(this::loadUsers);
    }

    private void applyFilters() {
        if (originalUserList == null || originalUserList.isEmpty()) {
            Log.d("AdminUsersFragment", "Cannot apply filters: original list is empty");
            return;
        }

        Log.d("AdminUsersFragment", "Applying filters to " + originalUserList.size() + " users" +
                " [Regular: " + showRegularUsers +
                ", Admin: " + showAdminUsers +
                ", Active: " + showActiveUsers +
                ", Banned: " + showBannedUsers +
                ", Query: " + currentQuery +
                ", SortBy: " + sortBy + "]");

        List<AdminUserModel> filteredList = new ArrayList<>();

        for (AdminUserModel user : originalUserList) {
            boolean typeMatch = (showRegularUsers && !user.isAdmin()) ||
                    (showAdminUsers && user.isAdmin());

            boolean statusMatch = (showActiveUsers && !user.isBanned()) ||
                    (showBannedUsers && user.isBanned());

            boolean queryMatch = currentQuery.isEmpty() ||
                    (user.getName() != null && user.getName().toLowerCase().contains(currentQuery)) ||
                    (user.getEmail() != null && user.getEmail().toLowerCase().contains(currentQuery));

            if (typeMatch && statusMatch && queryMatch) {
                filteredList.add(user);
            }
        }

        if (sortBy.equals("name")) {
            filteredList.sort((u1, u2) -> {
                String name1 = u1.getName() != null ? u1.getName() : "";
                String name2 = u2.getName() != null ? u2.getName() : "";
                return name1.compareToIgnoreCase(name2);
            });
        } else if (sortBy.equals("email")) {
            filteredList.sort((u1, u2) -> {
                String email1 = u1.getEmail() != null ? u1.getEmail() : "";
                String email2 = u2.getEmail() != null ? u2.getEmail() : "";
                return email1.compareToIgnoreCase(email2);
            });
        }

        userList.clear();
        userList.addAll(filteredList);
        adapter.notifyDataSetChanged();
        updateCounters();

        Log.d("AdminUsersFragment", "Filter applied: " + filteredList.size() + " users match filters");
    }

    private void filterUsers(String query) {
        currentQuery = query.toLowerCase();
        applyFilters();
    }

    private void loadUsers() {
        binding.progressBarUsers.setVisibility(View.VISIBLE);
        userList.clear();
        originalUserList = new ArrayList<>();

        db.collection("users").get().addOnCompleteListener(task -> {
            binding.progressBarUsers.setVisibility(View.GONE);
            binding.swipeRefreshUsers.setRefreshing(false);

            if (task.isSuccessful()) {
                for (QueryDocumentSnapshot doc : task.getResult()) {
                    Map<String, Object> data = doc.getData();

                    AdminUserModel user = new AdminUserModel(
                            doc.getId(),
                            (String) data.get("username"),
                            (String) data.get("email"),
                            (String) data.get("profileImageUrl"),
                            (Boolean) data.getOrDefault("isAdmin", false),
                            (Boolean) data.getOrDefault("isBanned", false)
                    );
                    originalUserList.add(user);
                }
                applyFilters();
            } else {
                Toast.makeText(getContext(), "Failed to load users", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateCounters() {
        int total = userList.size();
        int admins = 0, banned = 0;
        for (AdminUserModel user : userList) {
            if (user.isAdmin()) admins++;
            if (user.isBanned()) banned++;
        }
        binding.textTotalUsers.setText("Total: " + total);
        binding.textAdminUsers.setText("Admins: " + admins);
        binding.textBannedUsers.setText("Banned: " + banned);
    }

    private void onUserAction(String action, AdminUserModel user) {
        switch (action) {
            case "ban":
                toggleBan(user);
                break;
            case "admin":
                toggleAdmin(user);
                break;
            case "delete":
                deleteUser(user);
                break;
            case "view":
                viewUserDetails(user);
                break;
        }
    }
    private void viewUserDetails(AdminUserModel user) {
        UserDetailsDialogFragment dialog = com.example.aplicatielicenta.admin.UserDetailsDialogFragment.newInstance(user.getUserId());
        dialog.show(getParentFragmentManager(), "UserDetailsDialog");
    }


    private void deleteUser(AdminUserModel user) {
        db.collection("users").document(user.getUserId())
                .delete()
                .addOnSuccessListener(aVoid -> {
                    userList.remove(user);
                    originalUserList.remove(user);
                    adapter.updateList(userList);
                    updateCounters();
                    Toast.makeText(getContext(), "User deleted", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), "Delete failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void toggleBan(AdminUserModel user) {
        boolean newState = !user.isBanned();
        Log.d("BAN_ACTION", "Updating isBanned for userId: " + user.getUserId() + " to " + newState);

        db.collection("users").document(user.getUserId())
                .update("isBanned", newState)
                .addOnSuccessListener(aVoid -> {
                    user.setBanned(newState);
                    adapter.notifyDataSetChanged();
                    updateCounters();
                    Toast.makeText(getContext(), (newState ? "User banned" : "User unbanned"), Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e("BAN_ACTION", "Failed to update isBanned: " + e.getMessage());
                    Toast.makeText(getContext(), "Failed to ban user: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void toggleAdmin(AdminUserModel user) {
        boolean newState = !user.isAdmin();
        db.collection("users").document(user.getUserId())
                .update("isAdmin", newState)
                .addOnSuccessListener(aVoid -> {
                    user.setAdmin(newState);
                    adapter.notifyDataSetChanged();
                    updateCounters();
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
