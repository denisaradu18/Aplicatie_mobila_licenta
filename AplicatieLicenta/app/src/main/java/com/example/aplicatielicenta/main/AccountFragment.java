package com.example.aplicatielicenta.main;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.auth.LoginActivity;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;

public class AccountFragment extends Fragment {

    private Button btnMyListings, btnFavorites;

    public AccountFragment() {
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_account, container, false);

        androidx.appcompat.widget.Toolbar toolbar = view.findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setTitle("Account");
        }
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();

        ImageView profileImage = view.findViewById(R.id.profileImage);
        TextView usernameTextView = view.findViewById(R.id.usernameTextView);
        Button btnLogout = view.findViewById(R.id.btn_logout);

        if (user != null) {
            FirebaseFirestore db = FirebaseFirestore.getInstance();

            db.collection("users")
                    .document(user.getUid())
                    .get()
                    .addOnSuccessListener(documentSnapshot -> {
                        if (documentSnapshot.exists()) {
                            String username = documentSnapshot.getString("username");
                            if (username != null && !username.isEmpty()) {
                                usernameTextView.setText(username);
                            } else {
                                usernameTextView.setText(user.getEmail());
                            }
                        } else {
                            usernameTextView.setText(user.getEmail());
                        }
                    })
                    .addOnFailureListener(e -> {
                        usernameTextView.setText(user.getEmail());
                    });
        }


        btnLogout.setOnClickListener(v -> {
            auth.signOut();
            GoogleSignIn.getClient(requireActivity(), new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()).signOut();

            Intent intent = new Intent(getActivity(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
        });
        Button btnViewImpact = view.findViewById(R.id.btn_view_impact);
        btnViewImpact.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), com.example.aplicatielicenta.main.ImpactActivity.class);
            startActivity(intent);
        });
        MaterialButton btnBadges = view.findViewById(R.id.btn_badges);
        btnBadges.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), BadgesActivity.class);
            startActivity(intent);
        });

        return view;
    }


    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        btnMyListings = view.findViewById(R.id.btn_my_listings);
        btnFavorites = view.findViewById(R.id.btn_favorites);

        btnMyListings.setOnClickListener(v -> {
            startActivity(new Intent(requireActivity(), MyListingsActivity.class));
        });

        btnFavorites.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), FavoritesActivity.class);
            startActivity(intent);
        });
    }
}
