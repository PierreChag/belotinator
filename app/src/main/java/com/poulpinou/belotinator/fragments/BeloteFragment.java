package com.poulpinou.belotinator.fragments;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.transition.TransitionManager;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Belote;
import com.poulpinou.belotinator.core.DeclarationType;
import com.poulpinou.belotinator.core.Player;
import com.poulpinou.belotinator.core.Round;
import com.poulpinou.belotinator.core.RoundType;
import com.poulpinou.belotinator.core.Utils;
import com.poulpinou.belotinator.databinding.DialogDeclarationBinding;
import com.poulpinou.belotinator.databinding.DialogRoundDetailsBinding;
import com.poulpinou.belotinator.databinding.FragmentBeloteBinding;
import com.poulpinou.belotinator.databinding.ItemDeclarationTileBinding;
import com.poulpinou.belotinator.databinding.ItemRoundBinding;
import com.poulpinou.belotinator.databinding.ItemSeatBinding;
import com.poulpinou.belotinator.databinding.ItemTrumpBinding;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Screen of a Belote game: choice of the players for a new game, then the scoreboard (always
 * visible), the list of the rounds and the form to add a new round.
 */
public class BeloteFragment extends Fragment {

    public static final String ARG_BELOTE_ID = "beloteId";
    private static final int UNDO_DURATION_MS = 6000;
    private static final int TILES_PER_ROW = 4;

    private FragmentBeloteBinding binding;
    private BeloteViewModel viewModel;
    @Nullable
    private Belote belote;
    /** True while the UI is updated from the model, to ignore the listeners. */
    private boolean updatingUi;
    private boolean newRoundFormReady;
    private final Map<RoundType, ItemTrumpBinding> trumpCards = new EnumMap<>(RoundType.class);

    @NonNull
    public static Bundle args(@Nullable String beloteId) {
        Bundle bundle = new Bundle();
        bundle.putString(ARG_BELOTE_ID, beloteId);
        return bundle;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        this.binding = FragmentBeloteBinding.inflate(inflater, container, false);
        return this.binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        this.newRoundFormReady = false;
        this.trumpCards.clear();
        this.viewModel = new ViewModelProvider(this).get(BeloteViewModel.class);
        if (this.viewModel.beloteId == null && this.getArguments() != null) {
            this.viewModel.beloteId = this.getArguments().getString(ARG_BELOTE_ID);
        }
        this.belote = Belote.findById(this.viewModel.beloteId);
        if (this.viewModel.beloteId != null && this.belote == null) {
            // The game was deleted in the meantime.
            this.navController().navigateUp();
            return;
        }

        this.setupMenu();
        if (this.belote == null) {
            this.setupTeamsForm();
        } else {
            this.setupNewRoundForm();
        }
        this.render(false);
        if (savedInstanceState == null && this.belote != null && !this.belote.isFinished() && !this.belote.getRoundsList().isEmpty()) {
            this.scrollToNewRound();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        this.binding = null;
    }

    private NavController navController() {
        return NavHostFragment.findNavController(this);
    }

    private Round round() {
        if (this.viewModel.newRound == null) {
            this.viewModel.newRound = new Round(this.belote == null ? 0 : this.belote.getDefaultStartingPlayerForNextRound());
        }
        return this.viewModel.newRound;
    }

    // =====================================================================================
    // Menu
    // =====================================================================================

    private void setupMenu() {
        this.requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_delete, menu);
                menu.findItem(R.id.action_delete).setTitle(R.string.delete_game);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                menu.findItem(R.id.action_delete).setVisible(belote != null);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.action_delete) {
                    confirmDeleteGame();
                    return true;
                }
                return false;
            }
        }, this.getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void confirmDeleteGame() {
        if (this.belote == null) return;
        new MaterialAlertDialogBuilder(this.requireContext())
                .setTitle(R.string.confirm_belote_delete_title)
                .setMessage(R.string.confirm_belote_delete)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    if (this.belote != null) {
                        this.belote.deleteBelote();
                    }
                    this.belote = null;
                    this.viewModel.beloteId = null;
                    this.navController().navigateUp();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // =====================================================================================
    // Players around the table (new game)
    // =====================================================================================

    private ItemSeatBinding seat(int seat) {
        return switch (seat) {
            case 1 -> this.binding.seat1;
            case 2 -> this.binding.seat2;
            case 3 -> this.binding.seat3;
            default -> this.binding.seat4;
        };
    }

    private void setupTeamsForm() {
        boolean enoughPlayers = Player.getPlayers().size() >= 4;
        this.binding.layoutNotEnoughPlayers.setVisibility(enoughPlayers ? View.GONE : View.VISIBLE);
        this.binding.layoutTable.setVisibility(enoughPlayers ? View.VISIBLE : View.GONE);
        this.binding.buttonManagePlayers.setOnClickListener(v -> this.navController().navigate(R.id.action_BeloteFragment_to_PlayersFragment));
        if (!enoughPlayers) return;

        if (this.viewModel.seats == null) {
            this.viewModel.seats = new UUID[5];
            this.prefillSeatsWithLastGame();
        }
        List<Player> players = Player.getPlayersSortedByName();
        String[] names = new String[players.size()];
        for (int i = 0; i < players.size(); i++) {
            names[i] = players.get(i).getName();
        }
        for (int seat = 1; seat <= 4; seat++) {
            final int currentSeat = seat;
            ItemSeatBinding item = this.seat(seat);
            item.inputPlayer.setSimpleItems(names);
            item.inputPlayer.setOnItemClickListener((parent, view, position, id) -> {
                Object name = parent.getItemAtPosition(position);
                for (Player player : players) {
                    if (player.getName().equals(name)) {
                        this.onSeatSelected(currentSeat, player);
                        break;
                    }
                }
            });
            // The whole coloured seat opens the menu.
            item.cardSeat.setOnClickListener(v -> item.inputPlayer.showDropDown());
        }
        this.refreshSeats();
        this.binding.buttonStart.setOnClickListener(v -> this.startGame());
    }

    /**
     * Most of the time, people play again with the same friends: the seats of the last game are proposed.
     */
    private void prefillSeatsWithLastGame() {
        for (Belote previous : Belote.getBelotesSortedByDate()) {
            UUID[] candidate = new UUID[5];
            boolean valid = true;
            for (int seat = 1; seat <= 4 && valid; seat++) {
                Player player = Player.findByUUID(previous.getPlayerFromId(seat).getUuid());
                valid = player != null;
                for (int other = 1; other < seat && valid; other++) {
                    valid = !player.getUuid().equals(candidate[other]);
                }
                if (valid) candidate[seat] = player.getUuid();
            }
            if (valid) {
                System.arraycopy(candidate, 0, this.viewModel.seats, 0, 5);
                return;
            }
        }
    }

    /**
     * Puts the player on this seat. If the player was already on another seat, the two seats are swapped.
     */
    private void onSeatSelected(int seat, @NonNull Player player) {
        UUID[] seats = this.viewModel.seats;
        if (seats == null) return;
        UUID previous = seats[seat];
        for (int other = 1; other <= 4; other++) {
            if (other != seat && player.getUuid().equals(seats[other])) {
                seats[other] = previous;
            }
        }
        seats[seat] = player.getUuid();
        this.refreshSeats();
    }

    private void refreshSeats() {
        UUID[] seats = this.viewModel.seats;
        if (seats == null) return;
        Context context = this.requireContext();
        for (int seat = 1; seat <= 4; seat++) {
            boolean teamA = Player.isTeamA(seat);
            ItemSeatBinding item = this.seat(seat);
            Player player = Player.findByUUID(seats[seat]);
            item.cardSeat.setCardBackgroundColor(UiUtils.teamContainer(context, teamA));
            item.cardSeat.setStrokeColor(UiUtils.teamFill(context, teamA));
            item.textSeatLabel.setText(this.getString(R.string.seat_label, seat,
                    this.getString(teamA ? R.string.team_a : R.string.team_b)));
            item.textSeatLabel.setTextColor(UiUtils.onTeamContainer(context, teamA));
            item.inputLayoutPlayer.setStartIconDrawable(R.drawable.ic_person);
            item.inputLayoutPlayer.setStartIconTintList(ColorStateList.valueOf(UiUtils.teamText(context, teamA)));
            item.inputLayoutPlayer.setBoxStrokeColor(UiUtils.teamText(context, teamA));
            item.inputPlayer.setText(player == null ? "" : player.getName(), false);
            item.inputPlayer.setHint(R.string.choose_player);
            if (player != null) {
                item.inputLayoutPlayer.setError(null);
            }
        }
    }

    private void startGame() {
        UUID[] seats = this.viewModel.seats;
        if (seats == null) return;
        Player[] players = new Player[5];
        for (int seat = 1; seat <= 4; seat++) {
            players[seat] = Player.findByUUID(seats[seat]);
            if (players[seat] == null) {
                // Opens the menu of the first empty seat.
                this.seat(seat).inputLayoutPlayer.setError(" ");
                this.seat(seat).inputPlayer.showDropDown();
                return;
            }
        }

        // A game of Belote Bridgée is always played in 3000 points.
        this.belote = new Belote(System.currentTimeMillis(), players[1], players[2], players[3], players[4], Utils.DEFAULT_VICTORY_POINTS);
        this.belote.saveBelote();
        this.viewModel.beloteId = this.belote.getId();
        this.viewModel.newRound = null;
        if (this.getArguments() != null) {
            // So that the game is reopened if Android kills and restores the app.
            this.getArguments().putString(ARG_BELOTE_ID, this.belote.getId());
        }
        this.setupNewRoundForm();
        this.render(true);
    }

    // =====================================================================================
    // Rendering of the game
    // =====================================================================================

    private void render(boolean animate) {
        if (this.binding == null) return;
        if (animate) {
            TransitionManager.beginDelayedTransition((ViewGroup) this.binding.getRoot());
        }
        ActionBar actionBar = ((AppCompatActivity) this.requireActivity()).getSupportActionBar();
        if (actionBar != null) {
            actionBar.setTitle(this.belote == null ? R.string.new_game_label : R.string.belote_fragment_label);
        }
        this.requireActivity().invalidateMenu();

        boolean hasGame = this.belote != null;
        this.binding.cardSetup.setVisibility(hasGame ? View.GONE : View.VISIBLE);
        this.binding.layoutGame.setVisibility(hasGame ? View.VISIBLE : View.GONE);
        this.binding.cardScoreboard.setVisibility(hasGame ? View.VISIBLE : View.GONE);
        if (!hasGame) return;

        this.renderScoreboard();
        this.renderRounds();
        boolean finished = this.belote.isFinished();
        this.binding.cardWinner.setVisibility(finished ? View.VISIBLE : View.GONE);
        this.binding.cardNewRound.setVisibility(finished ? View.GONE : View.VISIBLE);
        if (finished) {
            this.renderWinner();
        } else {
            this.renderNewRound();
        }
    }

    private void renderScoreboard() {
        Belote game = this.belote;
        Context context = this.requireContext();
        this.binding.teamAName.setText(UiUtils.teamName(context, game, true));
        this.binding.teamBName.setText(UiUtils.teamName(context, game, false));
        UiUtils.styleTeamLabel(this.binding.teamAName, true);
        UiUtils.styleTeamLabel(this.binding.teamBName, false);
        this.binding.teamAScore.setText(UiUtils.formatPoints(game.getTeamAPoints()));
        this.binding.teamBScore.setText(UiUtils.formatPoints(game.getTeamBPoints()));
        int max = this.binding.teamAProgress.getMax();
        this.binding.teamAProgress.setProgressCompat(this.progress(game.getTeamAPoints(), max), true);
        this.binding.teamBProgress.setProgressCompat(this.progress(game.getTeamBPoints(), max), true);
        this.binding.textGoal.setText("/ " + UiUtils.formatPoints(game.getVictoryPoints()));
    }

    private int progress(int points, int max) {
        long value = (long) Math.max(0, points) * max / Math.max(1, this.belote.getVictoryPoints());
        return (int) Math.min(max, value);
    }

    private void renderRounds() {
        List<Round> rounds = this.belote.getRoundsList();
        this.binding.roundsContainer.removeAllViews();
        for (int i = 0; i < rounds.size(); i++) {
            ItemRoundBinding item = ItemRoundBinding.inflate(this.getLayoutInflater(), this.binding.roundsContainer, false);
            this.bindRound(item, rounds.get(i), i);
            this.binding.roundsContainer.addView(item.getRoot());
        }
        this.binding.textNoRound.setVisibility(rounds.isEmpty() ? View.VISIBLE : View.GONE);
        this.binding.textRoundsHint.setVisibility(rounds.isEmpty() ? View.GONE : View.VISIBLE);
        this.binding.textRoundsTitle.setText(rounds.isEmpty()
                ? this.getString(R.string.rounds_title)
                : this.getResources().getQuantityString(R.plurals.rounds_count, rounds.size(), rounds.size()));
    }

    /**
     * A round shows the points of each team under its total. The side of the taker is filled with
     * the colour of its team, and says if the taker made it or failed ("dedans").
     * The capot and the declarations are shown on the side of the team concerned.
     */
    private void bindRound(@NonNull ItemRoundBinding item, @NonNull Round round, int index) {
        this.bindRoundSide(item.sideA, item.textPointsA, item.detailsA, round, true);
        this.bindRoundSide(item.sideB, item.textPointsB, item.detailsB, round, false);
        UiUtils.bindTrumpIcon(item.imageTrump, round.getType());
        item.textRoundNumber.setText(String.valueOf(index + 1));
        item.getRoot().setOnClickListener(v -> this.showRoundDetails(index));
        item.getRoot().setOnLongClickListener(v -> {
            this.showRoundDetails(index);
            return true;
        });
    }

    private void bindRoundSide(@NonNull LinearLayout side, @NonNull TextView points, @NonNull LinearLayout details,
                               @NonNull Round round, boolean teamA) {
        Context context = this.requireContext();
        int muted = MaterialColors.getColor(points, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int finalPoints = round.getFinalPoints(teamA);
        points.setText(UiUtils.formatPoints(finalPoints));
        points.setTextColor(finalPoints > 0 ? UiUtils.teamText(context, teamA) : muted);

        boolean leaderSide = round.leaderIsTeamA() == teamA;
        side.setBackgroundTintList(ColorStateList.valueOf(leaderSide
                ? UiUtils.teamContainer(context, teamA) : Color.TRANSPARENT));

        details.removeAllViews();
        List<String> texts = new ArrayList<>();
        int textColor = leaderSide ? UiUtils.onTeamContainer(context, teamA) : muted;
        boolean struck = false;
        if (leaderSide) {
            String name = round.getLeaderPlayerName(this.belote);
            if (round.isInDispute() || round.getWinner() == Utils.Result.EQUALITY) {
                texts.add(this.getString(R.string.leader_dispute, name));
            } else if (round.leaderSucceeded()) {
                texts.add(this.getString(R.string.leader_took, name));
            } else {
                texts.add(this.getString(R.string.leader_failed, name));
                textColor = MaterialColors.getColor(points, androidx.appcompat.R.attr.colorError);
                struck = true;
            }
        }
        if (round.isCapot() && round.getRawPoints(!teamA) == 0) {
            texts.add(this.getString(R.string.round_capot));
        }
        if (!texts.isEmpty()) {
            TextView text = new TextView(context);
            text.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium);
            text.setTextColor(textColor);
            text.setMaxLines(1);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setText(String.join(" · ", texts));
            if (struck) {
                text.setPaintFlags(text.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            details.addView(text, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        // Small icons of the declarations of this team.
        int size = UiUtils.dp(context, 18);
        for (Round.PlayerDeclaration declaration : round.getDeclarationList()) {
            if (declaration.isTeamA() != teamA) continue;
            ImageView icon = new ImageView(context);
            icon.setImageResource(declaration.getDeclarationType().getIdIcon());
            icon.setImageTintList(ColorStateList.valueOf(leaderSide ? UiUtils.onTeamContainer(context, teamA) : muted));
            icon.setContentDescription(this.getString(declaration.getDeclarationType().getLabelRes()));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginStart(UiUtils.dp(context, 3));
            details.addView(icon, params);
        }
    }

    private void renderWinner() {
        Context context = this.requireContext();
        boolean teamAWon = this.belote.getBeloteResult() == Utils.Result.TEAM_A_WON;
        this.binding.imageTrophy.setImageTintList(ColorStateList.valueOf(UiUtils.teamText(context, teamAWon)));
        this.binding.textWinnerTeam.setText(UiUtils.teamName(context, this.belote, teamAWon));
        UiUtils.styleTeamLabel(this.binding.textWinnerTeam, teamAWon);
        this.binding.textWinnerScore.setText(this.getString(R.string.winner_score,
                this.belote.getTeamPoints(teamAWon), this.belote.getTeamPoints(!teamAWon)));
        this.binding.buttonBackHome.setOnClickListener(v -> {
            if (!this.navController().popBackStack(R.id.MainFragment, false)) {
                this.navController().navigateUp();
            }
        });
    }

    private void scrollToNewRound() {
        this.binding.scroll.post(() -> {
            if (this.binding != null) {
                this.binding.scroll.smoothScrollTo(0, this.binding.layoutGame.getTop() + this.binding.cardNewRound.getTop());
            }
        });
    }

    // =====================================================================================
    // Details and deletion of a round
    // =====================================================================================

    private void showRoundDetails(int index) {
        if (this.belote == null || index >= this.belote.getRoundsList().size()) return;
        Context context = this.requireContext();
        Round round = this.belote.getRoundsList().get(index);
        DialogRoundDetailsBinding details = DialogRoundDetailsBinding.inflate(this.getLayoutInflater());

        UiUtils.bindTrumpIcon(details.imageTrump, round.getType());
        details.textTrump.setText(round.getType().getLabelRes());
        boolean leaderA = round.leaderIsTeamA();
        details.textLeader.setText(round.getLeaderPlayerName(this.belote));
        UiUtils.styleTeamLabel(details.textLeader, leaderA);
        if (round.isInDispute() || round.getWinner() == Utils.Result.EQUALITY) {
            details.textResult.setText(R.string.result_dispute);
            details.textResult.setTextColor(MaterialColors.getColor(details.textResult, com.google.android.material.R.attr.colorOnSurfaceVariant));
        } else if (round.leaderSucceeded()) {
            details.textResult.setText(R.string.result_took);
            details.textResult.setTextColor(UiUtils.teamText(context, leaderA));
        } else {
            details.textResult.setText(R.string.result_failed);
            details.textResult.setTextColor(MaterialColors.getColor(details.textResult, androidx.appcompat.R.attr.colorError));
        }
        details.textFirstPlayer.setText(this.getString(R.string.detail_first,
                this.belote.getPlayerFromId(round.getStartingPlayerId()).getName()));

        for (Round.PlayerDeclaration declaration : round.getDeclarationList()) {
            details.chipsDeclarations.addView(this.createDeclarationChip(details.chipsDeclarations, declaration, round.getType(), null));
        }
        details.chipsDeclarations.setVisibility(round.getDeclarationList().isEmpty() ? View.GONE : View.VISIBLE);

        details.textTeamA.setText(UiUtils.teamName(context, this.belote, true));
        details.textTeamB.setText(UiUtils.teamName(context, this.belote, false));
        UiUtils.styleTeamLabel(details.textTeamA, true);
        UiUtils.styleTeamLabel(details.textTeamB, false);
        details.textFinalA.setText(UiUtils.formatPoints(round.getFinalPoints(true)));
        details.textFinalB.setText(UiUtils.formatPoints(round.getFinalPoints(false)));
        details.textFinalA.setTextColor(UiUtils.teamText(context, true));
        details.textFinalB.setTextColor(UiUtils.teamText(context, false));
        details.textRawA.setText(this.getString(R.string.raw_points_made, round.getRawPoints(true)));
        details.textRawB.setText(this.getString(R.string.raw_points_made, round.getRawPoints(false)));
        details.sideA.setBackgroundTintList(leaderA ? ColorStateList.valueOf(UiUtils.teamContainer(context, true)) : null);
        details.sideB.setBackgroundTintList(!leaderA ? ColorStateList.valueOf(UiUtils.teamContainer(context, false)) : null);

        List<String> notes = new ArrayList<>();
        if (round.isInDispute()) notes.add(this.getString(R.string.round_dispute));
        if (round.isCapot()) notes.add(this.getString(R.string.round_capot));
        details.textNotes.setVisibility(notes.isEmpty() ? View.GONE : View.VISIBLE);
        details.textNotes.setText(String.join(" · ", notes));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(this.getString(R.string.round_number, index + 1))
                .setView(details.getRoot())
                .setPositiveButton(R.string.close, null)
                // Small button on the side, with a confirmation.
                .setNeutralButton(R.string.delete_round, (d, which) -> this.confirmDeleteRound(index))
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                .setTextColor(MaterialColors.getColor(details.getRoot(), androidx.appcompat.R.attr.colorError)));
        dialog.show();
    }

    /**
     * @return a chip "icon · player · points" coloured with the team colour.
     * @param onRemove if not null, the chip has a close icon calling it.
     */
    @NonNull
    private Chip createDeclarationChip(@NonNull ViewGroup parent, @NonNull Round.PlayerDeclaration declaration,
                                       @Nullable RoundType roundType, @Nullable Runnable onRemove) {
        DeclarationType type = declaration.getDeclarationType();
        Chip chip = (Chip) this.getLayoutInflater().inflate(R.layout.item_chip_input, parent, false);
        chip.setText(this.getString(R.string.dot_separated, declaration.getPlayerName(this.belote),
                String.valueOf(type.getValue(roundType))));
        chip.setChipIconResource(type.getIdIcon());
        chip.setContentDescription(this.getString(type.getLabelRes()));
        UiUtils.styleTeamChip(chip, declaration.isTeamA(), false);
        if (onRemove == null) {
            chip.setCloseIconVisible(false);
        } else {
            chip.setCloseIconContentDescription(this.getString(R.string.remove_declaration));
            chip.setOnCloseIconClickListener(v -> onRemove.run());
        }
        return chip;
    }

    private void confirmDeleteRound(int index) {
        if (this.belote == null) return;
        new MaterialAlertDialogBuilder(this.requireContext())
                .setTitle(this.getString(R.string.confirm_round_delete_title, index + 1))
                .setMessage(this.belote.isFinished() ? R.string.confirm_round_delete_message_finished : R.string.confirm_round_delete_message)
                .setPositiveButton(R.string.delete, (dialog, which) -> this.deleteRound(index))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void deleteRound(int index) {
        final Belote game = this.belote;
        if (game == null) return;
        boolean resetForm = this.round().isPristine();
        Round removed = game.deleteRound(index);
        if (removed == null) return;
        if (resetForm) {
            // The default first player depends on the previous round.
            this.viewModel.newRound = null;
        }
        this.render(true);

        Snackbar.make(this.binding.getRoot(), this.getString(R.string.round_deleted, index + 1), Snackbar.LENGTH_LONG)
                .setDuration(UNDO_DURATION_MS)
                .setAction(R.string.undo, v -> {
                    if (Belote.findById(game.getId()) == null) return;
                    game.insertRound(index, removed);
                    if (this.binding != null && this.belote == game) {
                        if (this.round().isPristine()) {
                            this.viewModel.newRound = null;
                        }
                        this.render(true);
                    }
                })
                .show();
    }

    // =====================================================================================
    // New round form
    // =====================================================================================

    /**
     * @return the player id (1 to 4) stored in the tag of the checked chip, 0 if none.
     */
    private static int checkedPlayerId(@NonNull ChipGroup group) {
        int checkedId = group.getCheckedChipId();
        if (checkedId == View.NO_ID) return 0;
        View chip = group.findViewById(checkedId);
        return chip != null && chip.getTag() instanceof Integer ? (Integer) chip.getTag() : 0;
    }

    private static void checkPlayerChip(@NonNull ChipGroup group, int playerId) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getTag() instanceof Integer && (Integer) child.getTag() == playerId) {
                group.check(child.getId());
                return;
            }
        }
        group.clearCheck();
    }

    /**
     * Shows a card as selected or not (trumps and declarations).
     */
    private static void styleSelectableCard(@NonNull MaterialCardView card, boolean selected) {
        Context context = card.getContext();
        card.setChecked(false);
        card.setStrokeWidth(UiUtils.dp(context, selected ? 3 : 1));
        card.setStrokeColor(MaterialColors.getColor(card, selected
                ? com.google.android.material.R.attr.colorOnSurface
                : com.google.android.material.R.attr.colorOutlineVariant));
        card.setCardBackgroundColor(MaterialColors.getColor(card, selected
                ? com.google.android.material.R.attr.colorSurfaceContainerHighest
                : com.google.android.material.R.attr.colorSurfaceContainerLowest));
    }

    private void setupNewRoundForm() {
        if (this.belote == null || this.newRoundFormReady) return;
        this.newRoundFormReady = true;
        Context context = this.requireContext();
        LayoutInflater inflater = this.getLayoutInflater();

        this.binding.chipsLeader.removeAllViews();
        this.binding.chipsFirst.removeAllViews();
        for (int playerId = 1; playerId <= 4; playerId++) {
            this.binding.chipsLeader.addView(UiUtils.createPlayerChip(inflater, this.binding.chipsLeader, this.belote, playerId));
            this.binding.chipsFirst.addView(UiUtils.createPlayerChip(inflater, this.binding.chipsFirst, this.belote, playerId));
        }
        this.binding.chipsLeader.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (this.updatingUi) return;
            this.round().setLeaderPlayer(checkedPlayerId(group));
            this.updateComputedPoints();
        });
        this.binding.chipsFirst.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (this.updatingUi) return;
            this.round().setStartingPlayer(checkedPlayerId(group));
            this.updateComputedPoints();
        });

        this.binding.layoutTrumps.removeAllViews();
        for (RoundType type : RoundType.values()) {
            ItemTrumpBinding card = ItemTrumpBinding.inflate(inflater, this.binding.layoutTrumps, false);
            card.imageIcon.setImageResource(type.getIconRes());
            card.getRoot().setContentDescription(this.getString(type.getLabelRes()));
            card.getRoot().setOnClickListener(v -> this.onTrumpChanged(type));
            this.binding.layoutTrumps.addView(card.getRoot());
            this.trumpCards.put(type, card);
        }

        this.binding.buttonAddDeclaration.setOnClickListener(v -> this.showDeclarationDialog());

        this.binding.inputLayoutPointsA.setHint(UiUtils.teamName(context, this.belote, true));
        this.binding.inputLayoutPointsB.setHint(UiUtils.teamName(context, this.belote, false));
        this.binding.inputPointsA.addTextChangedListener(UiUtils.afterTextChanged(s -> this.onPointsTyped(true, s)));
        this.binding.inputPointsB.addTextChangedListener(UiUtils.afterTextChanged(s -> this.onPointsTyped(false, s)));
        TextView.OnEditorActionListener hideKeyboardOnDone = (v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                UiUtils.hideKeyboard(v);
                return true;
            }
            return false;
        };
        this.binding.inputPointsA.setOnEditorActionListener(hideKeyboardOnDone);
        this.binding.inputPointsB.setOnEditorActionListener(hideKeyboardOnDone);

        this.binding.buttonSaveRound.setOnClickListener(v -> this.saveRound());
    }

    /**
     * Copies the whole state of the round being filled into the form.
     */
    private void renderNewRound() {
        Round round = this.round();
        this.updatingUi = true;
        this.binding.textNewRoundTitle.setText(this.getString(R.string.round_number, this.belote.getRoundsList().size() + 1));
        checkPlayerChip(this.binding.chipsLeader, round.getLeaderPlayerId());
        checkPlayerChip(this.binding.chipsFirst, round.getStartingPlayerId());
        this.renderTrumps();
        this.renderPointsInputs();
        this.updatingUi = false;
        this.renderDeclarations();
        this.updateComputedPoints();
    }

    private void renderTrumps() {
        RoundType selected = this.round().getType();
        for (Map.Entry<RoundType, ItemTrumpBinding> entry : this.trumpCards.entrySet()) {
            boolean isSelected = entry.getKey() == selected;
            MaterialCardView card = entry.getValue().getRoot();
            card.setStrokeWidth(UiUtils.dp(card.getContext(), isSelected ? 3 : 1));
            card.setStrokeColor(MaterialColors.getColor(card, isSelected
                    ? androidx.appcompat.R.attr.colorPrimary
                    : com.google.android.material.R.attr.colorOutlineVariant));
            // Not selected: faded, as the grey icons of the first version.
            entry.getValue().imageIcon.setAlpha(selected == null || isSelected ? 1f : 0.35f);
        }
        this.binding.textTrumpName.setText(selected == null ? "" : this.getString(selected.getLabelRes()));
    }

    private void renderPointsInputs() {
        Round round = this.round();
        boolean previous = this.updatingUi;
        this.updatingUi = true;
        this.setTextKeepingCursor(this.binding.inputPointsA, round.hasRawPoints() ? String.valueOf(round.getRawPoints(true)) : "");
        this.setTextKeepingCursor(this.binding.inputPointsB, round.hasRawPoints() ? String.valueOf(round.getRawPoints(false)) : "");
        this.updatingUi = previous;
    }

    private void setTextKeepingCursor(@NonNull EditText editText, @NonNull String text) {
        if (text.contentEquals(editText.getText())) return;
        editText.setText(text);
        if (editText.hasFocus()) {
            editText.setSelection(text.length());
        }
    }

    private void onTrumpChanged(@NonNull RoundType type) {
        Round round = this.round();
        if (round.getType() == type) return;
        round.setRoundType(type);
        if (round.hasRawPoints()) {
            // The total of points depends on the trump (162, 130 or 258): the points of team A are kept.
            round.setPointsTeam(true, round.getRawPoints(true));
            this.renderPointsInputs();
        }
        this.renderTrumps();
        this.renderDeclarations();
        this.updateComputedPoints();
    }

    private void onPointsTyped(boolean teamA, @NonNull Editable text) {
        if (this.updatingUi || this.belote == null) return;
        Round round = this.round();
        if (round.getType() == null) return;
        String value = text.toString().trim();
        if (value.isEmpty()) {
            round.clearPoints();
        } else {
            int points;
            try {
                points = Integer.parseInt(value);
            } catch (NumberFormatException e) {
                points = round.getType().getPointsPerRound();
            }
            round.setPointsTeam(teamA, points);
        }
        this.updatingUi = true;
        EditText typed = teamA ? this.binding.inputPointsA : this.binding.inputPointsB;
        EditText other = teamA ? this.binding.inputPointsB : this.binding.inputPointsA;
        if (round.hasRawPoints()) {
            // The value may have been clamped to the maximum of the round.
            this.setTextKeepingCursor(typed, String.valueOf(round.getRawPoints(teamA)));
            this.setTextKeepingCursor(other, String.valueOf(round.getRawPoints(!teamA)));
        } else {
            this.setTextKeepingCursor(other, "");
        }
        this.updatingUi = false;
        this.updateComputedPoints();
    }

    /**
     * Updates everything computed from the round: final points, winner, tips and the save button.
     */
    private void updateComputedPoints() {
        if (this.binding == null || this.belote == null) return;
        Round round = this.round();
        Context context = this.requireContext();
        boolean canAddPoints = round.canAddPoints();
        this.binding.inputLayoutPointsA.setEnabled(canAddPoints);
        this.binding.inputLayoutPointsB.setEnabled(canAddPoints);
        if (canAddPoints) {
            round.computesFinalPoints();
        }

        boolean hasScore = canAddPoints && round.hasRawPoints();
        this.binding.finalPointsA.setText(hasScore ? UiUtils.formatPoints(round.getFinalPoints(true)) : "–");
        this.binding.finalPointsB.setText(hasScore ? UiUtils.formatPoints(round.getFinalPoints(false)) : "–");
        Utils.Result winner = hasScore ? round.getWinner() : Utils.Result.IN_PROGRESS;
        this.binding.finalPointsA.setBackgroundTintList(winner == Utils.Result.TEAM_A_WON
                ? ColorStateList.valueOf(UiUtils.teamContainer(context, true)) : null);
        this.binding.finalPointsB.setBackgroundTintList(winner == Utils.Result.TEAM_B_WON
                ? ColorStateList.valueOf(UiUtils.teamContainer(context, false)) : null);

        List<String> tips = new ArrayList<>();
        if (round.getLeaderPlayerId() == 0) {
            tips.add(this.getString(R.string.tip_choose_leader));
        } else if (round.getType() == null) {
            tips.add(this.getString(R.string.tip_choose_trump));
        } else if (round.getStartingPlayerId() == 0) {
            tips.add(this.getString(R.string.tip_choose_first));
        } else {
            tips.add(this.getString(R.string.point_tips, round.getLeaderPlayerName(this.belote), round.getMinimalPointsForLeader()));
            if (!round.hasRawPoints()) {
                tips.add(this.getString(R.string.tip_enter_points));
            }
        }
        if (hasScore && round.isInDispute()) {
            tips.add(this.getString(R.string.tip_dispute, Math.max(round.getFinalPoints(true), round.getFinalPoints(false))));
        }
        int pointsOnHold = this.belote.getPointsInDispute();
        if (pointsOnHold > 0) {
            tips.add(this.getString(R.string.tip_points_on_hold, pointsOnHold));
        }
        this.binding.textPointsTips.setText(String.join("\n", tips));
        this.binding.buttonSaveRound.setEnabled(round.canBeSaved());
    }

    private void renderDeclarations() {
        Round round = this.round();
        LayoutInflater inflater = this.getLayoutInflater();
        this.binding.chipsDeclarations.removeAllViews();
        List<Round.PlayerDeclaration> declarations = round.getDeclarationList();
        for (int i = 0; i < declarations.size(); i++) {
            final int index = i;
            this.binding.chipsDeclarations.addView(this.createDeclarationChip(this.binding.chipsDeclarations, declarations.get(i), round.getType(), () -> {
                this.round().removeDeclaration(index);
                this.renderDeclarations();
                this.updateComputedPoints();
            }));
        }
        this.binding.chipsDeclarations.setVisibility(declarations.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showDeclarationDialog() {
        if (this.belote == null) return;
        Context context = this.requireContext();
        LayoutInflater inflater = this.getLayoutInflater();
        DialogDeclarationBinding dialogBinding = DialogDeclarationBinding.inflate(inflater);
        for (int playerId = 1; playerId <= 4; playerId++) {
            dialogBinding.chipsPlayer.addView(UiUtils.createPlayerChip(inflater, dialogBinding.chipsPlayer, this.belote, playerId));
        }
        if (this.round().getLeaderPlayerId() != 0) {
            // The taker is often the one who declares: preselected.
            checkPlayerChip(dialogBinding.chipsPlayer, this.round().getLeaderPlayerId());
        }

        RoundType roundType = this.round().getType();
        DeclarationType[] selected = new DeclarationType[1];
        List<MaterialCardView> tiles = new ArrayList<>();
        AlertDialog[] dialogHolder = new AlertDialog[1];
        Runnable updateAddButton = () -> {
            if (dialogHolder[0] != null) {
                dialogHolder[0].getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(
                        checkedPlayerId(dialogBinding.chipsPlayer) != 0 && selected[0] != null);
            }
        };
        this.addDeclarationTiles(inflater, dialogBinding.layoutSequences, DeclarationType.getSequences(), roundType, tiles, selected, updateAddButton);
        this.addDeclarationTiles(inflater, dialogBinding.layoutSquares, DeclarationType.getSquaresByValue(roundType), roundType, tiles, selected, updateAddButton);

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.add_a_declaration)
                .setView(dialogBinding.getRoot())
                .setPositiveButton(R.string.add, (d, which) -> {
                    int playerId = checkedPlayerId(dialogBinding.chipsPlayer);
                    if (playerId == 0 || selected[0] == null) return;
                    this.round().addDeclaration(playerId, selected[0]);
                    this.renderDeclarations();
                    this.updateComputedPoints();
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialogHolder[0] = dialog;
        dialog.setOnShowListener(d -> updateAddButton.run());
        dialogBinding.chipsPlayer.setOnCheckedStateChangeListener((group, ids) -> updateAddButton.run());
        dialog.show();
    }

    /**
     * Adds the declarations as big tiles, {@link #TILES_PER_ROW} per row.
     */
    private void addDeclarationTiles(@NonNull LayoutInflater inflater, @NonNull LinearLayout container, @NonNull List<DeclarationType> types,
                                     @Nullable RoundType roundType, @NonNull List<MaterialCardView> allTiles,
                                     @NonNull DeclarationType[] selected, @NonNull Runnable onSelectionChanged) {
        LinearLayout row = null;
        for (int i = 0; i < types.size(); i++) {
            if (i % TILES_PER_ROW == 0) {
                row = new LinearLayout(container.getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                container.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            DeclarationType type = types.get(i);
            ItemDeclarationTileBinding tile = ItemDeclarationTileBinding.inflate(inflater, row, false);
            tile.imageIcon.setImageResource(type.getIdIcon());
            tile.getRoot().setContentDescription(this.getString(type.getLabelRes()));
            tile.textPoints.setText(this.getString(R.string.declaration_points, type.getValue(roundType)));
            styleSelectableCard(tile.getRoot(), false);
            allTiles.add(tile.getRoot());
            tile.getRoot().setOnClickListener(v -> {
                selected[0] = type;
                for (MaterialCardView other : allTiles) {
                    styleSelectableCard(other, other == tile.getRoot());
                }
                onSelectionChanged.run();
            });
            row.addView(tile.getRoot());
        }
        // Keeps the tiles of an incomplete last row at the same width.
        int missing = (TILES_PER_ROW - types.size() % TILES_PER_ROW) % TILES_PER_ROW;
        for (int i = 0; i < missing && row != null; i++) {
            View filler = new View(container.getContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, 1, 1f);
            int margin = UiUtils.dp(container.getContext(), 4);
            params.setMargins(margin, 0, margin, 0);
            row.addView(filler, params);
        }
    }

    private void saveRound() {
        if (this.belote == null) return;
        Round round = this.round();
        if (!round.canBeSaved()) return;
        round.computesFinalPoints();
        this.belote.addRound(round);
        this.viewModel.newRound = this.belote.isFinished()
                ? null
                : new Round(this.belote.getNextStartingPlayer(round.getStartingPlayerId()));
        UiUtils.hideKeyboard(this.binding.getRoot());
        this.render(true);
        if (this.belote.isFinished()) {
            this.binding.scroll.post(() -> {
                if (this.binding != null) this.binding.scroll.smoothScrollTo(0, 0);
            });
        } else {
            this.scrollToNewRound();
        }
    }
}
