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
                filterUsers(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterUsers(newText);
                return true;
            }
        });
    }

    private void setupSwipeRefresh() {
        binding.swipeRefreshUsers.setOnRefreshListener(this::loadUsers);
    }

    private void filterUsers(String query) {
        List<AdminUserModel> filtered = new ArrayList<>();
        for (AdminUserModel user : userList) {
            if (user.getName().toLowerCase().contains(query.toLowerCase()) ||
                    user.getEmail().toLowerCase().contains(query.toLowerCase())) {
                filtered.add(user);
            }
        }
        adapter.updateList(filtered);
    }

    private void loadUsers() {
        binding.progressBarUsers.setVisibility(View.VISIBLE);
        userList.clear();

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
                    userList.add(user);
                }
                adapter.updateList(userList);
                updateCounters();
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
