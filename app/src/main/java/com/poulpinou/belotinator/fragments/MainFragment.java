package com.poulpinou.belotinator.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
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
        // A curtain of suits falls, the logo appears, and the new game screen is revealed.
        View.OnClickListener newGame = v -> SuitEffects.playCurtain(this.requireActivity(), () -> {
            if (this.isAdded()) {
                NavHostFragment.findNavController(this).navigate(R.id.action_MainFragment_to_BeloteFragment, BeloteFragment.args(null));
            }
        });
        this.binding.buttonNewGame.setOnClickListener(newGame);
        this.binding.fabAddGame.setOnClickListener(newGame);
        // The floating button only appears once the big button of the header is scrolled away.
        this.binding.scroll.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, x, y, oldX, oldY) -> {
            if (this.binding == null) return;
            if (y > this.binding.hero.getBottom() - this.binding.buttonNewGame.getHeight()) {
                this.binding.fabAddGame.show();
            } else {
                this.binding.fabAddGame.hide();
            }
            // The name of the app goes back in the top bar once the header is scrolled away.
            androidx.appcompat.app.ActionBar actionBar = ((androidx.appcompat.app.AppCompatActivity) this.requireActivity()).getSupportActionBar();
            if (actionBar != null) {
                actionBar.setTitle(y > this.binding.hero.getHeight() / 2 ? this.getString(R.string.app_name) : " ");
            }
        });
        CharSequence suits = suits(this.requireContext());
        this.binding.textSuits.setText(suits);
        this.binding.textEmptySuits.setText(suits);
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
        this.binding.layoutNoOngoing.setVisibility(ongoing == 0 ? View.VISIBLE : View.GONE);
        this.binding.textOngoingCount.setVisibility(ongoing == 0 ? View.GONE : View.VISIBLE);
        this.binding.textOngoingCount.setText(String.valueOf(ongoing));
    }

    /**
     * @return "♠ ♥ ♦ ♣" with the hearts and diamonds in red.
     */
    private static CharSequence suits(@NonNull Context context) {
        String[] symbols = {"♠\uFE0E", "♥\uFE0E", "♦\uFE0E", "♣\uFE0E"};
        SpannableStringBuilder builder = new SpannableStringBuilder();
        for (int i = 0; i < symbols.length; i++) {
            if (i > 0) builder.append(' ');
            int start = builder.length();
            builder.append(symbols[i]);
            boolean red = i == 1 || i == 2;
            int color = red
                    ? ContextCompat.getColor(context, R.color.suit_red)
                    : ContextCompat.getColor(context, R.color.on_app_bar_variant);
            builder.setSpan(new ForegroundColorSpan(color), start, builder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return builder;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        this.binding = null;
    }
}
