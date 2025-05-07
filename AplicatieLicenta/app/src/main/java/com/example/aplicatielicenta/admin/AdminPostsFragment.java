package com.example.aplicatielicenta.admin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.databinding.FragmentAdminPostsBinding;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class AdminPostsFragment extends Fragment {

    private FragmentAdminPostsBinding binding;
    private FirebaseFirestore db;
    private AdminPostAdapter adapter;
    private List<AdminPostModel> postList;

    private String selectedStatus = "all";
    private String selectedCategory = "all";

    public AdminPostsFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAdminPostsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        postList = new ArrayList<>();

        setupRecyclerView();
        setupSpinners();
        setupSearch();
        setupSwipeRefresh();

        loadPosts();
    }

    private void setupRecyclerView() {
        adapter = new AdminPostAdapter(postList, requireContext(), this::onPostAction);
        binding.recyclerViewPosts.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerViewPosts.setAdapter(adapter);
    }

    private void setupSpinners() {
        ArrayAdapter<CharSequence> statusAdapter = ArrayAdapter.createFromResource(requireContext(), R.array.post_statuses, android.R.layout.simple_spinner_item);
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerStatus.setAdapter(statusAdapter);

        ArrayAdapter<CharSequence> categoryAdapter = ArrayAdapter.createFromResource(requireContext(), R.array.product_categories, android.R.layout.simple_spinner_item);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerCategory.setAdapter(categoryAdapter);

        binding.spinnerStatus.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedStatus = parent.getItemAtPosition(position).toString().toLowerCase();
                loadPosts();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        binding.spinnerCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedCategory = parent.getItemAtPosition(position).toString().toLowerCase();
                loadPosts();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void setupSearch() {
        binding.searchViewPosts.setOnQueryTextListener(new androidx.appcompat.widget.SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                filterPosts(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterPosts(newText);
                return true;
            }
        });
    }

    private void setupSwipeRefresh() {
        binding.swipeRefreshPosts.setOnRefreshListener(this::loadPosts);
    }

    private void loadPosts() {
        binding.progressBarPosts.setVisibility(View.VISIBLE);
        postList.clear();

        db.collection("products").get().addOnCompleteListener(task -> {
            binding.progressBarPosts.setVisibility(View.GONE);
            binding.swipeRefreshPosts.setRefreshing(false);

            if (task.isSuccessful()) {
                for (QueryDocumentSnapshot doc : task.getResult()) {
                    AdminPostModel post = doc.toObject(AdminPostModel.class);
                    post.setPostId(doc.getId());

                    boolean matchesCategory = selectedCategory.equals("all") || post.getCategory().equalsIgnoreCase(selectedCategory);
                    boolean matchesStatus = selectedStatus.equals("all") ||
                            (selectedStatus.equals("active") && post.isActive()) ||
                            (selectedStatus.equals("inactive") && !post.isActive());

                    if (matchesCategory && matchesStatus) {
                        postList.add(post);
                    }
                }
                adapter.updateList(postList);
                updateStats();
            } else {
                Toast.makeText(getContext(), "Failed to load posts", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateStats() {
        int total = postList.size();
        int active = 0, inactive = 0;
        for (AdminPostModel post : postList) {
            if (post.isActive()) active++;
            else inactive++;
        }
        binding.textTotalPosts.setText("Total: " + total);
        binding.textActivePosts.setText("Active: " + active);
        binding.textInactivePosts.setText("Inactive: " + inactive);
    }

    private void filterPosts(String query) {
        List<AdminPostModel> filtered = new ArrayList<>();
        for (AdminPostModel post : postList) {
            if (post.getTitle().toLowerCase().contains(query.toLowerCase())) {
                filtered.add(post);
            }
        }
        adapter.updateList(filtered);
    }

    private void onPostAction(String action, AdminPostModel post) {
        // TODO: implement view/edit/delete/deactivate post logic
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
