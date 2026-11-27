package com.poulpinou.belotinator.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Player;
import com.poulpinou.belotinator.databinding.DialogNewPlayerBinding;
import com.poulpinou.belotinator.databinding.FragmentPlayersBinding;
import com.poulpinou.belotinator.databinding.ItemPlayerBinding;

import java.util.List;

public class PlayersFragment extends Fragment {

    private FragmentPlayersBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        this.binding = FragmentPlayersBinding.inflate(inflater, container, false);
        return this.binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        this.binding.fabAddPlayer.setOnClickListener(v -> this.showNewPlayerDialog());
    }

    @Override
    public void onResume() {
        super.onResume();
        this.refresh();
    }

    private void refresh() {
        this.binding.playersLayout.removeAllViews();
        List<Player> players = Player.getPlayersSortedByName();
        for (Player player : players) {
            ItemPlayerBinding item = ItemPlayerBinding.inflate(this.getLayoutInflater(), this.binding.playersLayout, false);
            bindPlayerSummary(this, player, item.textAvatar, item.textName, item.textSummary);
            item.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this)
                    .navigate(R.id.action_PlayersFragment_to_PlayerStatsFragment, PlayerStatsFragment.args(player)));
            this.binding.playersLayout.addView(item.getRoot());
        }
        this.binding.textEmpty.setVisibility(players.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /**
     * Fills the avatar, the name and the "x games, y won" summary of a player.
     */
    static void bindPlayerSummary(@NonNull Fragment fragment, @NonNull Player player, @NonNull android.widget.TextView avatar,
                                  @NonNull android.widget.TextView name, @NonNull android.widget.TextView summary) {
        avatar.setText(UiUtils.initial(player.getName()));
        name.setText(player.getName());
        int played = player.getPlayedGames();
        String games = fragment.getResources().getQuantityString(R.plurals.games_count, played, played);
        int won = player.getWonGames();
        String wonText = fragment.getResources().getQuantityString(R.plurals.games_won, won, won);
        summary.setText(fragment.getString(R.string.dot_separated, games, wonText));
    }

    private void showNewPlayerDialog() {
        DialogNewPlayerBinding dialogBinding = DialogNewPlayerBinding.inflate(this.getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(this.requireContext())
                .setTitle(R.string.create_new_player)
                .setView(dialogBinding.getRoot())
                .setPositiveButton(R.string.add, null)
                .setNegativeButton(R.string.cancel, null)
                .create();

        Runnable tryCreate = () -> {
            String name = dialogBinding.inputName.getText() == null ? "" : dialogBinding.inputName.getText().toString().trim();
            if (name.isEmpty()) {
                dialogBinding.inputLayoutName.setError(this.getString(R.string.error_name_empty));
            } else if (Player.isNameTaken(name)) {
                dialogBinding.inputLayoutName.setError(this.getString(R.string.error_name_taken));
            } else {
                Player.create(name);
                dialog.dismiss();
                this.refresh();
            }
        };

        dialogBinding.inputName.addTextChangedListener(UiUtils.afterTextChanged(s -> dialogBinding.inputLayoutName.setError(null)));
        dialogBinding.inputName.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                tryCreate.run();
                return true;
            }
            return false;
        });
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> tryCreate.run());
            dialogBinding.inputName.requestFocus();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dialog.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        this.binding = null;
    }
}
