package com.example.aplicatielicenta.admin;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.example.aplicatielicenta.R;
import com.google.firebase.firestore.FirebaseFirestore;

public class UserDetailsDialogFragment extends DialogFragment {

    private static final String ARG_USER_ID = "userId";

    public static UserDetailsDialogFragment newInstance(String userId) {
        UserDetailsDialogFragment fragment = new UserDetailsDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_USER_ID, userId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        String userId = requireArguments().getString(ARG_USER_ID);

        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_user_details, null);
        TextView nameText = view.findViewById(R.id.text_user_name);
        TextView emailText = view.findViewById(R.id.text_user_email);
        TextView roleText = view.findViewById(R.id.text_user_role);
        TextView statusText = view.findViewById(R.id.text_user_status);

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        nameText.setText("Name: " + snapshot.getString("username"));
                        emailText.setText("Email: " + snapshot.getString("email"));
                        boolean isAdmin = snapshot.getBoolean("isAdmin") != null && snapshot.getBoolean("isAdmin");
                        boolean isBanned = snapshot.getBoolean("isBanned") != null && snapshot.getBoolean("isBanned");

                        roleText.setText("Role: " + (isAdmin ? "Admin" : "User"));
                        statusText.setText("Status: " + (isBanned ? "Banned" : "Active"));
                    }
                });

        return new AlertDialog.Builder(requireContext())
                .setTitle("User Details")
                .setView(view)
                .setPositiveButton("Close", (dialog, which) -> dismiss())
                .create();
    }
}
