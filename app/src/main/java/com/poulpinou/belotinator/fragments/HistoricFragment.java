package com.poulpinou.belotinator.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Belote;
import com.poulpinou.belotinator.databinding.FragmentHistoricBinding;

import java.util.List;

public class HistoricFragment extends Fragment {

    private FragmentHistoricBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        this.binding = FragmentHistoricBinding.inflate(inflater, container, false);
        return this.binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        this.binding.layoutHistoric.removeAllViews();
        List<Belote> belotes = Belote.getBelotesSortedByDate();
        LayoutInflater inflater = this.getLayoutInflater();
        for (Belote belote : belotes) {
            this.binding.layoutHistoric.addView(GameCards.create(inflater, this.binding.layoutHistoric, belote, true, v ->
                    NavHostFragment.findNavController(this).navigate(R.id.action_HistoricFragment_to_BeloteFragment, BeloteFragment.args(belote.getId()))));
        }
        this.binding.textEmpty.setVisibility(belotes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        this.binding = null;
    }
}
