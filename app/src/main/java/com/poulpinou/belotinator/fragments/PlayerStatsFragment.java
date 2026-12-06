package com.poulpinou.belotinator.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Player;
import com.poulpinou.belotinator.core.PlayerInsights;
import com.poulpinou.belotinator.core.RoundType;
import com.poulpinou.belotinator.databinding.FragmentPlayerStatsBinding;
import com.poulpinou.belotinator.databinding.ItemStatRowBinding;
import com.poulpinou.belotinator.databinding.ItemStatTileBinding;
import com.poulpinou.belotinator.databinding.ItemStatTrumpBinding;

import java.util.UUID;

public class PlayerStatsFragment extends Fragment {

    private static final String ARG_PLAYER_UUID = "playerUuid";

    private FragmentPlayerStatsBinding binding;
    private Player player;

    @NonNull
    public static Bundle args(@NonNull Player player) {
        Bundle bundle = new Bundle();
        bundle.putString(ARG_PLAYER_UUID, player.getUuid().toString());
        return bundle;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        this.binding = FragmentPlayerStatsBinding.inflate(inflater, container, false);
        return this.binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        this.player = findPlayer(this.getArguments());
        if (this.player == null) {
            // The player doesn't exist anymore (deleted, or invalid state after a restore).
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        ActionBar actionBar = ((AppCompatActivity) this.requireActivity()).getSupportActionBar();
        if (actionBar != null) {
            actionBar.setTitle(this.player.getName());
        }
        this.setupMenu();
        this.bindStats();
    }

    @Nullable
    private static Player findPlayer(@Nullable Bundle args) {
        if (args == null || args.getString(ARG_PLAYER_UUID) == null) return null;
        try {
            return Player.findByUUID(UUID.fromString(args.getString(ARG_PLAYER_UUID)));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void setupMenu() {
        this.requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_delete, menu);
                menu.findItem(R.id.action_delete).setTitle(R.string.delete_player);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.action_delete) {
                    confirmDelete();
                    return true;
                }
                return false;
            }
        }, this.getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this.requireContext())
                .setTitle(this.getString(R.string.confirm_player_delete_title, this.player.getName()))
                .setMessage(R.string.confirm_player_delete)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    Player.removePlayer(this.player);
                    NavHostFragment.findNavController(this).navigateUp();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void bindStats() {
        Player p = this.player;
        PlayersFragment.bindPlayerSummary(this, p, this.binding.textAvatar, this.binding.textName, this.binding.textSummary);

        boolean hasStats = p.getPlayedGames() > 0;
        this.binding.textEmpty.setVisibility(hasStats ? View.GONE : View.VISIBLE);
        this.binding.layoutStats.setVisibility(hasStats ? View.VISIBLE : View.GONE);
        if (!hasStats) return;

        this.bindTile(this.binding.tileWinRate, this.percent(p.getWonGames(), p.getPlayedGames()), R.string.stats_wins,
                p.getWonGames() + " / " + p.getPlayedGames());
        this.bindTile(this.binding.tileRoundsTaken, UiUtils.formatPoints(p.getRoundsTakenAsLeader()), R.string.stats_rounds_taken, null);
        this.bindTile(this.binding.tileLeaderSuccess, this.percent(p.getRoundsWonAsLeader(), p.getRoundsTakenAsLeader()), R.string.stats_leader_success,
                p.getRoundsWonAsLeader() + " / " + p.getRoundsTakenAsLeader());
        this.bindTile(this.binding.tileDefenseSuccess, this.percent(p.getRoundsWonAsDefender(), p.getRoundsAsDefender()), R.string.stats_defense_success,
                p.getRoundsWonAsDefender() + " / " + p.getRoundsAsDefender());
        this.bindTile(this.binding.tileDeclarations, UiUtils.formatPoints(p.getTotalDeclarationPoints()), R.string.stats_declarations, null);
        this.bindTile(this.binding.tileSquareJacks, String.valueOf(p.getSquaredJacks()), R.string.stats_square_jacks, null);

        Player teammate = p.getBestTeammate();
        Player.StatsWithPlayer together = teammate == null ? null : p.getStatsWith(teammate);
        if (together == null) {
            this.binding.cardBestTeammate.setVisibility(View.GONE);
        } else {
            this.binding.textBestTeammate.setText(this.getString(R.string.stats_best_teammate_value, teammate.getName(),
                    UiUtils.percent(together.numberOfBelotesWonInMyTeam, together.numberOfBelotesInMyTeam)));
        }

        this.binding.layoutByTrump.removeAllViews();
        for (RoundType type : RoundType.values()) {
            ItemStatTrumpBinding row = ItemStatTrumpBinding.inflate(this.getLayoutInflater(), this.binding.layoutByTrump, false);
            UiUtils.bindTrumpIcon(row.imageTrump, type);
            row.textTrump.setText(type.getLabelRes());
            int taken = p.getRoundsTakenAsLeader(type);
            int won = p.getRoundsWonAsLeader(type);
            row.textDetail.setText(this.getString(R.string.dot_separated,
                    this.getResources().getQuantityString(R.plurals.stats_rounds_taken, taken, taken),
                    this.getResources().getQuantityString(R.plurals.stats_rounds_won, won, won)));
            row.textRate.setText(this.percent(won, taken));
            this.binding.layoutByTrump.addView(row.getRoot());
        }

        this.bindFunFacts(PlayerInsights.compute(p));
    }

    /**
     * A few amusing statistics, computed from the finished games.
     */
    private void bindFunFacts(@NonNull PlayerInsights insights) {
        this.binding.layoutFunFacts.removeAllViews();
        this.addFunFact(R.string.stat_best_streak, String.valueOf(insights.bestWinStreak));
        if (insights.nemesis != null) {
            this.addFunFact(R.string.stat_nemesis, this.getString(R.string.stat_nemesis_value, insights.nemesis.getName(),
                    UiUtils.percent(insights.nemesisWins, insights.nemesisGames)));
        }
        if (insights.favoriteTrump != null) {
            this.addFunFact(R.string.stat_favorite_trump, this.getString(R.string.stat_favorite_trump_value,
                    this.getString(insights.favoriteTrump.getLabelRes()), insights.favoriteTrumpCount));
        }
        this.addFunFact(R.string.stat_take_rate, this.percent(insights.roundsTaken, insights.roundsPlayed));
        this.addFunFact(R.string.stat_average_taken, insights.roundsTaken == 0 ? "–"
                : UiUtils.formatPoints(Math.round((float) insights.pointsWhenTaking / insights.roundsTaken)));
        this.addFunFact(R.string.stat_failed, String.valueOf(insights.roundsFailed));
        this.addFunFact(R.string.stat_capots, String.valueOf(insights.capots));
        this.addFunFact(R.string.stat_belotes, String.valueOf(insights.belotes));
        this.addFunFact(R.string.stat_biggest_round, UiUtils.formatPoints(insights.biggestRound));
    }

    private void addFunFact(int labelRes, @NonNull String value) {
        ItemStatRowBinding row = ItemStatRowBinding.inflate(this.getLayoutInflater(), this.binding.layoutFunFacts, false);
        row.textLabel.setText(labelRes);
        row.textValue.setText(value);
        this.binding.layoutFunFacts.addView(row.getRoot());
    }

    /**
     * @return the rate in percent, or a dash if there is no data.
     */
    private String percent(int part, int total) {
        if (total <= 0) return "–";
        return this.getString(R.string.percent, UiUtils.percent(part, total));
    }

    private void bindTile(@NonNull ItemStatTileBinding tile, @NonNull String value, int labelRes, @Nullable String detail) {
        tile.textValue.setText(value);
        tile.textLabel.setText(labelRes);
        tile.textDetail.setVisibility(detail == null ? View.GONE : View.VISIBLE);
        tile.textDetail.setText(detail);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        this.binding = null;
    }
}
