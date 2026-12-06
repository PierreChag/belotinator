package com.poulpinou.belotinator.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Belote;
import com.poulpinou.belotinator.core.Player;
import com.poulpinou.belotinator.databinding.FragmentMainBinding;

public class MainFragment extends Fragment {

    private FragmentMainBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        this.binding = FragmentMainBinding.inflate(inflater, container, false);
        return this.binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        this.binding.cardPlayers.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_MainFragment_to_PlayersFragment));
        this.binding.cardHistory.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_MainFragment_to_HistoricFragment));
        this.binding.fabAddGame.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_MainFragment_to_BeloteFragment, BeloteFragment.args(null)));
        this.binding.scroll.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, x, y, oldX, oldY) -> {
            if (y > oldY + 10) {
                this.binding.fabAddGame.shrink();
            } else if (y < oldY - 10) {
                this.binding.fabAddGame.extend();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        this.refresh();
    }

    private void refresh() {
        int players = Player.getPlayers().size();
        int games = Belote.BELOTES_LIST.size();
        this.binding.textPlayersCount.setText(this.getResources().getQuantityString(R.plurals.players_count, players, players));
        this.binding.textGamesCount.setText(this.getResources().getQuantityString(R.plurals.games_count, games, games));

        this.binding.ongoingGames.removeAllViews();
        LayoutInflater inflater = this.getLayoutInflater();
        int ongoing = 0;
        for (Belote belote : Belote.getBelotesSortedByDate()) {
            if (!belote.isFinished()) {
                ongoing++;
                this.binding.ongoingGames.addView(GameCards.create(inflater, this.binding.ongoingGames, belote, false, v ->
                        NavHostFragment.findNavController(this).navigate(R.id.action_MainFragment_to_BeloteFragment, BeloteFragment.args(belote.getId()))));
            }
        }
        this.binding.textNoOngoing.setVisibility(ongoing == 0 ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        this.binding = null;
    }
}
